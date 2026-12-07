-- Rollback for Migration 0011 (0011_security_rls_hardening.sql)
-- Byte-for-byte identical in both siraj and siraj-reborn repositories.
-- Reverts triggers, functions, and policies introduced by 0011 back to 0001..0009 behavior.
-- Non-destructive: DOES NOT drop any tables (including e2ee_bundle_claim_rate_limits) or delete user data.
-- Transaction handling: NO BEGIN/COMMIT inside this file; wrap manually in BEGIN; ... COMMIT;
--   if executing via Supabase SQL Editor, or run with psql -1 -v ON_ERROR_STOP=1 -f.
-- Note: Reborn-only reborn_bubble_notes rollback lives in siraj-reborn:
--       supabase/migrations/rollback/1001_reborn_bubble_notes_rls.rollback.sql
-- WARNING: Applying this rollback re-opens Phase 0 findings C-01, C-02, C-06, and H-08.
-- Use ONLY for emergency regression recovery while diagnosing an issue.

-- 1. Drop triggers & helper guard functions added by 0011
drop trigger if exists trg_guard_message_update on public.messages;
drop trigger if exists trg_enforce_social_posts_author on public.social_posts;
drop trigger if exists trg_enforce_social_comments_author on public.social_comments;
drop trigger if exists trg_enforce_social_stories_author on public.social_stories;
drop trigger if exists trg_guard_profile_sensitive_columns on public.profiles;
drop trigger if exists trg_guard_conversation_member_update on public.conversation_members;

drop function if exists public.guard_message_update();
drop function if exists public.enforce_social_author_identity();
drop function if exists public.guard_profile_sensitive_columns();
drop function if exists public.guard_conversation_member_update();

-- 2. Restore prior social policies from 0008
drop policy if exists "social_comments_delete_own" on public.social_comments;
drop policy if exists "social_stories_delete_own" on public.social_stories;
drop policy if exists "social_comments_select_visible_post" on public.social_comments;
create policy "social_comments_select_auth"
  on public.social_comments for select
  to authenticated
  using (true);

-- 3. Restore prior Storage policies from 0007
do $$
begin
  if to_regclass('storage.objects') is not null then
    execute 'drop policy if exists "siraj_media_select_member_or_owner" on storage.objects';
    execute 'drop policy if exists "siraj_media_update_own" on storage.objects';
    execute 'drop policy if exists "siraj_media_insert_own" on storage.objects';

    execute $pol$
      create policy "siraj_media_insert_own"
        on storage.objects for insert
        to authenticated
        with check (
          bucket_id = 'siraj-media'
          and (storage.foldername(name))[1] = auth.uid()::text
        )
    $pol$;

    execute $pol$
      create policy "siraj_media_select_authenticated"
        on storage.objects for select
        to authenticated
        using (bucket_id = 'siraj-media')
    $pol$;
  end if;
end;
$$;

-- 4. Restore prior create_siraj_group, join_group_by_invite & claim_peer_e2ee_bundle from 0008 & 0006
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
        'GRP-' || upper(substr(replace(gen_random_uuid()::text, '-', ''), 1, 6))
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

create or replace function public.join_group_by_invite(p_invite_code text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_clean text := upper(regexp_replace(coalesce(p_invite_code, ''), '[^A-Z0-9-]', '', 'g'));
    v_meta record;
begin
    if v_uid is null then
        raise exception 'Not authenticated';
    end if;
    select * into v_meta from public.group_metadata where invite_code = v_clean limit 1;
    if not found then
        return null;
    end if;

    insert into public.conversation_members (conversation_id, user_id, role)
    values (v_meta.conversation_id, v_uid, 'member')
    on conflict (conversation_id, user_id) do nothing;

    return jsonb_build_object(
        'conversationId', v_meta.conversation_id,
        'title', v_meta.title,
        'description', v_meta.description,
        'inviteCode', v_meta.invite_code,
        'isPublic', v_meta.is_public,
        'pinnedAnnouncement', v_meta.pinned_announcement
    );
end;
$$;

create or replace function public.claim_peer_e2ee_bundle(p_peer_handle text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_clean_handle text := lower(regexp_replace(trim(both '@' from coalesce(p_peer_handle, '')), '[^a-z0-9._-]', '', 'g'));
    v_peer_id uuid;
    v_bundle record;
    v_opk record;
begin
    if auth.uid() is null then
        raise exception 'Not authenticated';
    end if;

    select p.id into v_peer_id
    from public.profiles p
    where lower(p.siraj_id) = v_clean_handle
    limit 1;

    if v_peer_id is null then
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

revoke all on function public.join_group_by_invite(text) from anon, public;
grant execute on function public.join_group_by_invite(text) to authenticated;

revoke all on function public.claim_peer_e2ee_bundle(text) from anon, public;
grant execute on function public.claim_peer_e2ee_bundle(text) to authenticated;

-- 5. Drop UUID helper last (after policies referencing it are dropped)
drop function if exists public.is_valid_uuid(text);

-- Note: conversation_members_role_check intentionally retains 'moderator' if any rows now use it,
-- and public.e2ee_bundle_claim_rate_limits is intentionally kept (RLS-locked) to remain non-destructive.
