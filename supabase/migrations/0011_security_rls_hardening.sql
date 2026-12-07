-- Siraj / Siraj Reborn — Migration 0011: Additive Security & RLS Hardening
-- Closes Phase 0 Audit Findings: C-01, C-02, C-06, H-08, and conditional 0010 hardening.
-- Additive & idempotent: DOES NOT modify historical migrations 0001..0010 or delete user data.
-- Companion rollback file: supabase/migrations/rollback/0011_security_rls_hardening.rollback.sql
-- Manual 2-account verification suite: docs/RLS_TEST_MATRIX_0011.md

-- =========================================================================
-- 0. HELPER: Safe UUID syntax check (prevents cast errors on legacy paths)
-- =========================================================================
create or replace function public.is_valid_uuid(p_text text)
returns boolean
language sql
immutable
as $$
  select coalesce(p_text, '') ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$';
$$;

revoke all on function public.is_valid_uuid(text) from public;
grant execute on function public.is_valid_uuid(text) to authenticated;

-- =========================================================================
-- 1. C-01: HARDEN STORAGE RLS ON siraj-media (WITH LEGACY ATTACHMENT TRANSITION)
-- =========================================================================
-- Standard client upload path (verified in SirajCloudClient.kt:509):
--   <uploader_uid>/<conversation_uuid>/<safe_filename>
-- Legacy transition plan:
--   - Existing 7-day signed URLs remain valid until expiry (no sudden link break).
--   - Standard paths (<uid>/<conv_uuid>/<file>) are authorized for uploader OR conversation members.
--   - Legacy non-UUID paths (if any exist) remain readable ONLY for uploader OR members of a
--     conversation whose messages.media_url references that exact object path.
--   - After migrating any non-UUID legacy paths, the legacy branch below can be retired in 0012+.

do $$
begin
  if to_regclass('storage.objects') is not null then
    execute 'drop policy if exists "siraj_media_select_authenticated" on storage.objects';
    execute 'drop policy if exists "siraj_media_select_member_or_owner" on storage.objects';
    execute $pol$
      create policy "siraj_media_select_member_or_owner"
        on storage.objects for select
        to authenticated
        using (
          bucket_id = 'siraj-media'
          and (
            -- (a) Uploader owns folder segment [1]
            (storage.foldername(name))[1] = auth.uid()::text
            -- (b) Standard path <uid>/<conversation_uuid>/<file>: caller is conversation member
            or (
              public.is_valid_uuid((storage.foldername(name))[2])
              and public.is_conversation_member(((storage.foldername(name))[2])::uuid)
            )
            -- (c) Legacy transition fallback for pre-UUID object paths referenced in member messages
            or (
              not public.is_valid_uuid((storage.foldername(name))[2])
              and exists (
                select 1
                from public.messages m
                where public.is_conversation_member(m.conversation_id)
                  and m.media_url is not null
                  and position(storage.objects.name in m.media_url) > 0
              )
            )
          )
        )
    $pol$;

    -- Tighten INSERT so uploader must also be a member when targeting a conversation UUID folder
    execute 'drop policy if exists "siraj_media_insert_own" on storage.objects';
    execute $pol$
      create policy "siraj_media_insert_own"
        on storage.objects for insert
        to authenticated
        with check (
          bucket_id = 'siraj-media'
          and (storage.foldername(name))[1] = auth.uid()::text
          and (
            not public.is_valid_uuid((storage.foldername(name))[2])
            or public.is_conversation_member(((storage.foldername(name))[2])::uuid)
          )
        )
    $pol$;

    -- Allow owner-scoped UPDATE for x-upsert uploads without exposing cross-user objects
    execute 'drop policy if exists "siraj_media_update_own" on storage.objects';
    execute $pol$
      create policy "siraj_media_update_own"
        on storage.objects for update
        to authenticated
        using (
          bucket_id = 'siraj-media'
          and (storage.foldername(name))[1] = auth.uid()::text
        )
        with check (
          bucket_id = 'siraj-media'
          and (storage.foldername(name))[1] = auth.uid()::text
        )
    $pol$;
  end if;
end;
$$;

-- =========================================================================
-- 2. C-02: BLOCK ROLE SELF-ESCALATION & PROFILE SELF-VERIFICATION
-- =========================================================================

-- 2a. Align conversation_members.role CHECK constraint with 0008 ('moderator') safely
do $$
declare
  v_conname text;
begin
  for v_conname in
    select c.conname
    from pg_constraint c
    where c.conrelid = 'public.conversation_members'::regclass
      and c.contype = 'c'
      and pg_get_constraintdef(c.oid) ilike '%role%'
  loop
    execute format('alter table public.conversation_members drop constraint if exists %I', v_conname);
  end loop;

  alter table public.conversation_members
    add constraint conversation_members_role_check
    check (role in ('owner', 'admin', 'moderator', 'member'));
end;
$$;

-- 2b. Guard conversation_members UPDATE: block self-promotion and immutable key changes
create or replace function public.guard_conversation_member_update()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_caller_role text;
begin
  -- Allow administrative/service maintenance sessions where auth.uid() is null
  if v_uid is null then
    return new;
  end if;

  if new.conversation_id <> old.conversation_id or new.user_id <> old.user_id then
    raise exception 'Cannot reassign conversation_id or user_id on conversation_members';
  end if;

  if new.role is distinct from old.role then
    -- Never allow self-escalation
    if old.user_id = v_uid then
      raise exception 'Users cannot change their own conversation role';
    end if;

    select cm.role into v_caller_role
    from public.conversation_members cm
    where cm.conversation_id = old.conversation_id
      and cm.user_id = v_uid;

    if v_caller_role is null or v_caller_role not in ('owner', 'admin') then
      raise exception 'Only group owners or admins can modify member roles';
    end if;

    if (old.role = 'owner' or new.role = 'owner') and v_caller_role <> 'owner' then
      raise exception 'Only a group owner can assign or modify the owner role';
    end if;
  end if;

  return new;
end;
$$;

drop trigger if exists trg_guard_conversation_member_update on public.conversation_members;
create trigger trg_guard_conversation_member_update
  before update on public.conversation_members
  for each row execute function public.guard_conversation_member_update();

-- 2c. Guard profiles UPDATE: prevent client self-verification and timestamp spoofing
create or replace function public.guard_profile_sensitive_columns()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if auth.uid() is null then
    return new;
  end if;

  if new.id <> old.id then
    raise exception 'Cannot change profile id';
  end if;

  if new.verified is distinct from old.verified then
    raise exception 'Users cannot modify their own verification badge';
  end if;

  if new.created_at is distinct from old.created_at then
    raise exception 'Cannot modify profile created_at';
  end if;

  -- Prevent clearing or backdating cooldown timestamps directly
  if old.name_changed_at is not null
     and (new.name_changed_at is null or new.name_changed_at < old.name_changed_at) then
    raise exception 'Cannot clear or backdate name_changed_at';
  end if;

  if old.id_changed_at is not null
     and (new.id_changed_at is null or new.id_changed_at < old.id_changed_at) then
    raise exception 'Cannot clear or backdate id_changed_at';
  end if;

  return new;
end;
$$;

drop trigger if exists trg_guard_profile_sensitive_columns on public.profiles;
create trigger trg_guard_profile_sensitive_columns
  before update on public.profiles
  for each row execute function public.guard_profile_sensitive_columns();

-- =========================================================================
-- 3. C-06: PREVENT SOCIAL AUTHOR SPOOFING & LEAKED FOLLOWERS-ONLY COMMENTS
-- =========================================================================

create or replace function public.enforce_social_author_identity()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_profile record;
  v_clean_submitted text;
begin
  if v_uid is null then
    return new;
  end if;

  if new.author_id <> v_uid then
    raise exception 'author_id must match authenticated user';
  end if;

  select siraj_id, display_name into v_profile
  from public.profiles
  where id = v_uid;

  if not found then
    raise exception 'Author profile not found';
  end if;

  v_clean_submitted := lower(regexp_replace(trim(coalesce(new.author_handle, '')), '^@+', ''));
  if v_clean_submitted <> '' and v_clean_submitted <> lower(v_profile.siraj_id) then
    raise exception 'Cannot spoof another user''s author_handle';
  end if;

  -- Preserve optional leading '@' style while binding handle & display name to verified profile
  if left(trim(coalesce(new.author_handle, '')), 1) = '@' then
    new.author_handle := '@' || v_profile.siraj_id;
  else
    new.author_handle := v_profile.siraj_id;
  end if;
  new.author_name := v_profile.display_name;

  return new;
end;
$$;

drop trigger if exists trg_enforce_social_posts_author on public.social_posts;
create trigger trg_enforce_social_posts_author
  before insert on public.social_posts
  for each row execute function public.enforce_social_author_identity();

drop trigger if exists trg_enforce_social_comments_author on public.social_comments;
create trigger trg_enforce_social_comments_author
  before insert on public.social_comments
  for each row execute function public.enforce_social_author_identity();

drop trigger if exists trg_enforce_social_stories_author on public.social_stories;
create trigger trg_enforce_social_stories_author
  before insert on public.social_stories
  for each row execute function public.enforce_social_author_identity();

-- Restrict comment reads to comments whose parent post is visible to auth.uid()
drop policy if exists "social_comments_select_auth" on public.social_comments;
drop policy if exists "social_comments_select_visible_post" on public.social_comments;
create policy "social_comments_select_visible_post"
  on public.social_comments for select
  to authenticated
  using (
    exists (
      select 1
      from public.social_posts sp
      where sp.id = social_comments.post_id
        and (
          sp.audience = 'PUBLIC'
          or sp.author_id = auth.uid()
          or exists (
            select 1
            from public.user_follows uf
            where uf.follower_id = auth.uid()
              and lower(regexp_replace(uf.following_handle, '^@+', '')) =
                  lower(regexp_replace(sp.author_handle, '^@+', ''))
          )
        )
    )
  );

-- Allow owners to delete their own comments and active stories
drop policy if exists "social_comments_delete_own" on public.social_comments;
create policy "social_comments_delete_own"
  on public.social_comments for delete
  to authenticated
  using (auth.uid() = author_id);

drop policy if exists "social_stories_delete_own" on public.social_stories;
create policy "social_stories_delete_own"
  on public.social_stories for delete
  to authenticated
  using (auth.uid() = author_id);

-- =========================================================================
-- 4. H-08: MESSAGE IMMUTABILITY GUARD, STRONGER GROUP INVITES & PREKEY BLOCK GUARD
-- =========================================================================

create or replace function public.guard_message_update()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if auth.uid() is null then
    return new;
  end if;

  if new.id <> old.id
     or new.conversation_id <> old.conversation_id
     or new.sender_id <> old.sender_id
     or new.created_at is distinct from old.created_at
     or new.reply_to_id is distinct from old.reply_to_id
     or new.core_envelope_id is distinct from old.core_envelope_id
     or new.client_msg_id is distinct from old.client_msg_id then
    raise exception 'Immutable message metadata columns cannot be modified';
  end if;

  -- Prevent extending or removing an expiration timer on an already-expiring message
  if old.expires_at is not null
     and (new.expires_at is null or new.expires_at > old.expires_at) then
    raise exception 'Cannot extend or remove expires_at on an expiring message';
  end if;

  return new;
end;
$$;

drop trigger if exists trg_guard_message_update on public.messages;
create trigger trg_guard_message_update
  before update on public.messages
  for each row execute function public.guard_message_update();

-- Upgrade auto-generated group invite codes from 24-bit (6 hex) to 64-bit (16 hex) via pgcrypto
-- Existing 6-char codes continue to work cleanly in join_group_by_invite.
create or replace function public.create_siraj_group(
    p_title text,
    p_description text default '',
    p_is_public boolean default false,
    p_invite_code text default null
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_conv_id uuid;
    v_code text := coalesce(
        nullif(upper(regexp_replace(coalesce(p_invite_code, ''), '[^A-Z0-9-]', '', 'g')), ''),
        'GRP-' || upper(encode(gen_random_bytes(8), 'hex'))
    );
begin
    if v_uid is null then
        raise exception 'Not authenticated';
    end if;
    if length(trim(coalesce(p_title, ''))) < 2 then
        raise exception 'Group title too short';
    end if;

    insert into public.conversations (kind, title, created_by)
    values ('group', trim(p_title), v_uid)
    returning id into v_conv_id;

    insert into public.conversation_members (conversation_id, user_id, role)
    values (v_conv_id, v_uid, 'owner');

    insert into public.group_metadata (conversation_id, title, description, invite_code, is_public, created_by)
    values (v_conv_id, trim(p_title), coalesce(p_description, ''), v_code, coalesce(p_is_public, false), v_uid);

    return jsonb_build_object(
        'conversationId', v_conv_id,
        'title', trim(p_title),
        'inviteCode', v_code,
        'isPublic', coalesce(p_is_public, false)
    );
end;
$$;

-- Reject claiming peer E2EE one-time prekeys when a mutual block exists
create or replace function public.claim_peer_e2ee_bundle(p_peer_handle text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_caller uuid := auth.uid();
    v_clean_handle text := lower(regexp_replace(trim(both '@' from coalesce(p_peer_handle, '')), '[^a-z0-9._-]', '', 'g'));
    v_peer_id uuid;
    v_bundle record;
    v_opk record;
begin
    if v_caller is null then
        raise exception 'Not authenticated';
    end if;

    select p.id into v_peer_id
    from public.profiles p
    where lower(p.siraj_id) = v_clean_handle
    limit 1;

    if v_peer_id is null then
        return null;
    end if;

    if exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_peer_id and b.blocked_id = v_caller)
           or (b.blocker_id = v_caller and b.blocked_id = v_peer_id)
    ) then
        return null;
    end if;

    select * into v_bundle
    from public.user_e2ee_bundles
    where user_id = v_peer_id
    order by updated_at desc
    limit 1;

    if not found then
        return null;
    end if;

    select prekey_id, prekey_pub into v_opk
    from public.user_e2ee_prekeys
    where user_id = v_peer_id
      and device_id = v_bundle.device_id
      and claimed_at is null
    order by prekey_id asc
    limit 1
    for update skip locked;

    if found then
        update public.user_e2ee_prekeys
        set claimed_at = now()
        where user_id = v_peer_id
          and device_id = v_bundle.device_id
          and prekey_id = v_opk.prekey_id;
    end if;

    return jsonb_build_object(
        'deviceId', v_bundle.device_id,
        'identityDhPubB64', v_bundle.identity_dh_pub,
        'identitySignPubB64', v_bundle.identity_sign_pub,
        'signedPreKeyId', v_bundle.signed_prekey_id,
        'signedPreKeyPubB64', v_bundle.signed_prekey_pub,
        'signedPreKeySigB64', v_bundle.signed_prekey_sig,
        'oneTimePreKeys', case
            when v_opk.prekey_id is not null then jsonb_build_array(
                jsonb_build_object('id', v_opk.prekey_id, 'publicKeyB64', v_opk.prekey_pub)
            )
            else '[]'::jsonb
        end
    );
end;
$$;

revoke all on function public.create_siraj_group(text, text, boolean, text) from anon, public;
grant execute on function public.create_siraj_group(text, text, boolean, text) to authenticated;

revoke all on function public.claim_peer_e2ee_bundle(text) from anon, public;
grant execute on function public.claim_peer_e2ee_bundle(text) to authenticated;

revoke all on function public.guard_conversation_member_update() from public, anon, authenticated;
revoke all on function public.guard_profile_sensitive_columns() from public, anon, authenticated;
revoke all on function public.enforce_social_author_identity() from public, anon, authenticated;
revoke all on function public.guard_message_update() from public, anon, authenticated;

-- =========================================================================
-- 5. CONDITIONAL 0010 HARDENING: public.reborn_bubble_notes (IF PRESENT)
-- =========================================================================
-- Safe on both siraj (without 0010) and siraj-reborn (with optional 0010).
-- Restricts reading 24h Thought Bubbles to non-blocked contacts (shared conversation
-- or followed handle) plus the author themselves.

do $$
begin
  if to_regclass('public.reborn_bubble_notes') is not null then
    execute 'drop policy if exists "reborn_notes_read_authenticated" on public.reborn_bubble_notes';
    execute 'drop policy if exists "reborn_notes_read_non_blocked_contacts" on public.reborn_bubble_notes';
    execute $pol$
      create policy "reborn_notes_read_non_blocked_contacts"
        on public.reborn_bubble_notes for select
        to authenticated
        using (
          expires_at > now()
          and (
            user_id = auth.uid()
            or (
              not exists (
                select 1 from public.user_blocks b
                where (b.blocker_id = reborn_bubble_notes.user_id and b.blocked_id = auth.uid())
                   or (b.blocker_id = auth.uid() and b.blocked_id = reborn_bubble_notes.user_id)
              )
              and (
                exists (
                  select 1
                  from public.conversation_members m1
                  join public.conversation_members m2
                    on m2.conversation_id = m1.conversation_id
                  where m1.user_id = auth.uid()
                    and m2.user_id = reborn_bubble_notes.user_id
                )
                or exists (
                  select 1
                  from public.profiles p
                  join public.user_follows uf
                    on lower(regexp_replace(uf.following_handle, '^@+', '')) = lower(p.siraj_id)
                  where p.id = reborn_bubble_notes.user_id
                    and uf.follower_id = auth.uid()
                )
              )
            )
          )
        )
    $pol$;
  end if;
end;
$$;
