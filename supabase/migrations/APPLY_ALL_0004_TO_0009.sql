-- =============================================================================
-- SIRAJ v6.0 — UNIFIED SERVER MIGRATION BUNDLE (0004 -> 0009)
-- Project: ujrstuexttuanfrjhrkw (siraj-messenger)
-- Safe & 100% Idempotent: paste the entire file into Supabase SQL Editor & Run.
-- =============================================================================

-- 0. Compatibility upgrades on v1 schema (moderator role + larger E2EE/media payload)
do $$
declare
  c record;
begin
  for c in
    select conname from pg_constraint
    where conrelid = 'public.conversation_members'::regclass
      and contype = 'c'
      and pg_get_constraintdef(oid) ilike '%role%'
  loop
    execute format('alter table public.conversation_members drop constraint %I', c.conname);
  end loop;
  alter table public.conversation_members
    add constraint conversation_members_role_check
    check (role in ('owner', 'admin', 'moderator', 'member'));

  for c in
    select conname from pg_constraint
    where conrelid = 'public.messages'::regclass
      and contype = 'c'
      and pg_get_constraintdef(oid) ilike '%body%'
  loop
    execute format('alter table public.messages drop constraint %I', c.conname);
  end loop;
  alter table public.messages
    add constraint messages_body_length_check
    check (body is null or char_length(body) <= 16000);
end $$;

-- =============================================================================
-- 0004: Harden RLS Policies & Outbox Idempotency
-- =============================================================================

alter table public.messages
  add column if not exists client_msg_id text;

create unique index if not exists idx_messages_sender_client_msg_id
  on public.messages (sender_id, client_msg_id)
  where client_msg_id is not null;

drop policy if exists "reactions_manage_own" on public.message_reactions;
create policy "reactions_manage_own"
  on public.message_reactions for all
  to authenticated
  using (
    user_id = auth.uid()
    and exists (
      select 1 from public.messages m
      where m.id = message_id
        and public.is_conversation_member(m.conversation_id)
    )
  )
  with check (
    user_id = auth.uid()
    and exists (
      select 1 from public.messages m
      where m.id = message_id
        and public.is_conversation_member(m.conversation_id)
    )
  );

drop policy if exists "messages_insert_member_as_self" on public.messages;
create policy "messages_insert_member_as_self"
  on public.messages for insert
  to authenticated
  with check (
    sender_id = auth.uid()
    and public.is_conversation_member(conversation_id)
    and not exists (
      select 1
      from public.conversations c
      join public.conversation_members peer
        on peer.conversation_id = c.id and peer.user_id <> auth.uid()
      join public.user_blocks b
        on (b.blocker_id = peer.user_id and b.blocked_id = auth.uid())
        or (b.blocker_id = auth.uid() and b.blocked_id = peer.user_id)
      where c.id = conversation_id
        and c.kind = 'direct'
    )
  );

-- =============================================================================
-- 0005: Multi-Device Registry, Message Edits, Read Receipts & Account Data Purge
-- =============================================================================

create table if not exists public.user_devices (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id) on delete cascade,
  device_id text not null check (char_length(device_id) between 8 and 128),
  device_name text not null check (char_length(trim(device_name)) between 1 and 80),
  platform text not null default 'android' check (platform in ('android', 'ios', 'web', 'desktop')),
  app_version text not null default '6.0.0',
  last_seen_at timestamptz not null default now(),
  revoked_at timestamptz,
  created_at timestamptz not null default now(),
  unique (user_id, device_id)
);

create index if not exists idx_user_devices_user_active
  on public.user_devices (user_id, last_seen_at desc)
  where revoked_at is null;

alter table public.user_devices enable row level security;

drop policy if exists "devices_manage_own" on public.user_devices;
create policy "devices_manage_own"
  on public.user_devices for all
  to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

alter table public.messages
  add column if not exists edited_at timestamptz,
  add column if not exists deleted_for_everyone boolean not null default false;

drop policy if exists "messages_update_own" on public.messages;
create policy "messages_update_own"
  on public.messages for update
  to authenticated
  using (sender_id = auth.uid() and public.is_conversation_member(conversation_id))
  with check (sender_id = auth.uid() and public.is_conversation_member(conversation_id));

create or replace function public.register_my_device(
  p_device_id text,
  p_device_name text,
  p_platform text default 'android',
  p_app_version text default '6.0.0'
)
returns public.user_devices
language plpgsql
security definer
set search_path = public
as $$
declare
  uid uuid := auth.uid();
  result_row public.user_devices;
begin
  if uid is null then
    raise exception 'Authentication required';
  end if;
  insert into public.user_devices (user_id, device_id, device_name, platform, app_version, last_seen_at, revoked_at)
  values (uid, trim(p_device_id), left(trim(p_device_name), 80), coalesce(nullif(trim(p_platform), ''), 'android'), left(trim(p_app_version), 32), now(), null)
  on conflict (user_id, device_id) do update
    set device_name = excluded.device_name,
        app_version = excluded.app_version,
        last_seen_at = now(),
        revoked_at = null
  returning * into result_row;
  return result_row;
end;
$$;

create or replace function public.revoke_my_device(p_device_id text)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if auth.uid() is null then
    raise exception 'Authentication required';
  end if;
  update public.user_devices
    set revoked_at = now()
  where user_id = auth.uid()
    and device_id = trim(p_device_id);
end;
$$;

create or replace function public.mark_conversation_read(p_conversation_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if auth.uid() is null then
    raise exception 'Authentication required';
  end if;
  update public.conversation_members
    set last_read_at = now()
  where conversation_id = p_conversation_id
    and user_id = auth.uid();
end;
$$;

create or replace function public.delete_my_account_data()
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if auth.uid() is null then
    raise exception 'Authentication required';
  end if;
  delete from public.profiles where id = auth.uid();
end;
$$;

revoke all on function public.register_my_device(text, text, text, text) from public, anon;
revoke all on function public.revoke_my_device(text) from public, anon;
revoke all on function public.mark_conversation_read(uuid) from public, anon;
revoke all on function public.delete_my_account_data() from public, anon;

grant execute on function public.register_my_device(text, text, text, text) to authenticated;
grant execute on function public.revoke_my_device(text) to authenticated;
grant execute on function public.mark_conversation_read(uuid) to authenticated;
grant execute on function public.delete_my_account_data() to authenticated;

-- =============================================================================
-- 0006: E2EE Public Key Bundles & One-Time PreKeys (X25519 + Ed25519)
-- =============================================================================

create table if not exists public.user_e2ee_bundles (
  user_id uuid not null references auth.users(id) on delete cascade,
  device_id text not null,
  identity_dh_pub text not null,
  identity_sign_pub text not null,
  signed_prekey_id integer not null default 1,
  signed_prekey_pub text not null,
  signed_prekey_sig text not null,
  updated_at timestamptz not null default now(),
  primary key (user_id, device_id)
);

create table if not exists public.user_e2ee_prekeys (
  user_id uuid not null references auth.users(id) on delete cascade,
  device_id text not null,
  prekey_id integer not null,
  prekey_pub text not null,
  claimed_at timestamptz null,
  primary key (user_id, device_id, prekey_id),
  foreign key (user_id, device_id)
    references public.user_e2ee_bundles(user_id, device_id)
    on delete cascade
);

create index if not exists idx_e2ee_prekeys_unclaimed
  on public.user_e2ee_prekeys (user_id, device_id, prekey_id)
  where claimed_at is null;

alter table public.user_e2ee_bundles enable row level security;
alter table public.user_e2ee_prekeys enable row level security;

drop policy if exists "e2ee_bundles_select_authenticated" on public.user_e2ee_bundles;
create policy "e2ee_bundles_select_authenticated"
  on public.user_e2ee_bundles for select
  to authenticated
  using (true);

drop policy if exists "e2ee_bundles_manage_own" on public.user_e2ee_bundles;
create policy "e2ee_bundles_manage_own"
  on public.user_e2ee_bundles for all
  to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

drop policy if exists "e2ee_prekeys_manage_own" on public.user_e2ee_prekeys;
create policy "e2ee_prekeys_manage_own"
  on public.user_e2ee_prekeys for all
  to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

create or replace function public.publish_e2ee_bundle(
  p_device_id text,
  p_identity_dh_pub text,
  p_identity_sign_pub text,
  p_signed_prekey_id integer,
  p_signed_prekey_pub text,
  p_signed_prekey_sig text,
  p_one_time_prekeys jsonb default '[]'::jsonb
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_item jsonb;
begin
  if v_uid is null then
    raise exception 'Not authenticated';
  end if;

  insert into public.user_e2ee_bundles (
    user_id, device_id, identity_dh_pub, identity_sign_pub,
    signed_prekey_id, signed_prekey_pub, signed_prekey_sig, updated_at
  ) values (
    v_uid, p_device_id, p_identity_dh_pub, p_identity_sign_pub,
    p_signed_prekey_id, p_signed_prekey_pub, p_signed_prekey_sig, now()
  )
  on conflict (user_id, device_id) do update set
    identity_dh_pub = excluded.identity_dh_pub,
    identity_sign_pub = excluded.identity_sign_pub,
    signed_prekey_id = excluded.signed_prekey_id,
    signed_prekey_pub = excluded.signed_prekey_pub,
    signed_prekey_sig = excluded.signed_prekey_sig,
    updated_at = now();

  for v_item in select * from jsonb_array_elements(coalesce(p_one_time_prekeys, '[]'::jsonb)) loop
    insert into public.user_e2ee_prekeys (user_id, device_id, prekey_id, prekey_pub, claimed_at)
    values (
      v_uid,
      p_device_id,
      (v_item->>'id')::integer,
      v_item->>'publicKeyB64',
      null
    )
    on conflict (user_id, device_id, prekey_id) do nothing;
  end loop;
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

revoke all on function public.publish_e2ee_bundle(text, text, text, integer, text, text, jsonb) from anon, public;
grant execute on function public.publish_e2ee_bundle(text, text, text, integer, text, text, jsonb) to authenticated;

revoke all on function public.claim_peer_e2ee_bundle(text) from anon, public;
grant execute on function public.claim_peer_e2ee_bundle(text) to authenticated;

-- =============================================================================
-- 0007: Supabase Storage Bucket & Policies (siraj-media)
-- =============================================================================

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'siraj-media',
  'siraj-media',
  false,
  15728640,
  array[
    'image/jpeg', 'image/png', 'image/webp', 'image/gif',
    'audio/mp4', 'audio/aac', 'audio/mpeg', 'audio/ogg', 'audio/wav',
    'video/mp4', 'application/pdf', 'text/plain', 'application/zip',
    'application/octet-stream'
  ]
)
on conflict (id) do nothing;

drop policy if exists "siraj_media_insert_own" on storage.objects;
create policy "siraj_media_insert_own"
  on storage.objects for insert
  to authenticated
  with check (
    bucket_id = 'siraj-media'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

drop policy if exists "siraj_media_select_authenticated" on storage.objects;
create policy "siraj_media_select_authenticated"
  on storage.objects for select
  to authenticated
  using (bucket_id = 'siraj-media');

drop policy if exists "siraj_media_delete_own" on storage.objects;
create policy "siraj_media_delete_own"
  on storage.objects for delete
  to authenticated
  using (
    bucket_id = 'siraj-media'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

-- =============================================================================
-- 0008: Groups RBAC + Independent Cloud Social Feed, Comments, Follows & Stories
-- =============================================================================

create table if not exists public.group_metadata (
  conversation_id uuid primary key references public.conversations(id) on delete cascade,
  title text not null,
  description text not null default '',
  invite_code text not null unique,
  is_public boolean not null default false,
  pinned_announcement text not null default '',
  created_by uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now()
);

alter table public.group_metadata enable row level security;

drop policy if exists "group_meta_select_member_or_public" on public.group_metadata;
create policy "group_meta_select_member_or_public"
  on public.group_metadata for select
  to authenticated
  using (
    is_public = true
    or exists (
      select 1 from public.conversation_members cm
      where cm.conversation_id = group_metadata.conversation_id
        and cm.user_id = auth.uid()
    )
  );

drop policy if exists "group_meta_update_admins" on public.group_metadata;
create policy "group_meta_update_admins"
  on public.group_metadata for update
  to authenticated
  using (
    exists (
      select 1 from public.conversation_members cm
      where cm.conversation_id = group_metadata.conversation_id
        and cm.user_id = auth.uid()
        and cm.role in ('owner', 'admin', 'moderator')
    )
  );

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

revoke all on function public.create_siraj_group(text, text, boolean, text) from anon, public;
grant execute on function public.create_siraj_group(text, text, boolean, text) to authenticated;

revoke all on function public.join_group_by_invite(text) from anon, public;
grant execute on function public.join_group_by_invite(text) to authenticated;

create table if not exists public.social_posts (
  id uuid primary key default gen_random_uuid(),
  author_id uuid not null references auth.users(id) on delete cascade,
  author_name text not null,
  author_handle text not null,
  body text not null check (length(trim(body)) >= 2 and length(body) <= 2000),
  audience text not null default 'PUBLIC' check (audience in ('PUBLIC', 'FOLLOWERS')),
  likes_count integer not null default 0,
  created_at timestamptz not null default now()
);

create table if not exists public.social_comments (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.social_posts(id) on delete cascade,
  author_id uuid not null references auth.users(id) on delete cascade,
  author_name text not null,
  author_handle text not null,
  body text not null check (length(trim(body)) >= 1 and length(body) <= 1000),
  created_at timestamptz not null default now()
);

create table if not exists public.user_follows (
  follower_id uuid not null references auth.users(id) on delete cascade,
  following_handle text not null,
  created_at timestamptz not null default now(),
  primary key (follower_id, following_handle)
);

create table if not exists public.social_stories (
  id uuid primary key default gen_random_uuid(),
  author_id uuid not null references auth.users(id) on delete cascade,
  author_name text not null,
  author_handle text not null,
  text text not null check (length(trim(text)) >= 1 and length(text) <= 400),
  bg_color_hex bigint not null default 4280171146,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '24 hours')
);

create index if not exists idx_social_posts_created on public.social_posts (created_at desc);
create index if not exists idx_social_comments_post on public.social_comments (post_id, created_at asc);
create index if not exists idx_social_stories_expires on public.social_stories (expires_at desc);

alter table public.social_posts enable row level security;
alter table public.social_comments enable row level security;
alter table public.user_follows enable row level security;
alter table public.social_stories enable row level security;

drop policy if exists "social_posts_select_visible" on public.social_posts;
create policy "social_posts_select_visible"
  on public.social_posts for select
  to authenticated
  using (
    audience = 'PUBLIC'
    or author_id = auth.uid()
    or exists (
      select 1 from public.user_follows uf
      where uf.follower_id = auth.uid()
        and lower(uf.following_handle) = lower(social_posts.author_handle)
    )
  );

drop policy if exists "social_posts_insert_own" on public.social_posts;
create policy "social_posts_insert_own"
  on public.social_posts for insert
  to authenticated
  with check (auth.uid() = author_id);

drop policy if exists "social_posts_delete_own" on public.social_posts;
create policy "social_posts_delete_own"
  on public.social_posts for delete
  to authenticated
  using (auth.uid() = author_id);

drop policy if exists "social_comments_select_auth" on public.social_comments;
create policy "social_comments_select_auth"
  on public.social_comments for select
  to authenticated
  using (true);

drop policy if exists "social_comments_insert_own" on public.social_comments;
create policy "social_comments_insert_own"
  on public.social_comments for insert
  to authenticated
  with check (auth.uid() = author_id);

drop policy if exists "user_follows_manage_own" on public.user_follows;
create policy "user_follows_manage_own"
  on public.user_follows for all
  to authenticated
  using (auth.uid() = follower_id)
  with check (auth.uid() = follower_id);

drop policy if exists "social_stories_select_active" on public.social_stories;
create policy "social_stories_select_active"
  on public.social_stories for select
  to authenticated
  using (expires_at > now());

drop policy if exists "social_stories_insert_own" on public.social_stories;
create policy "social_stories_insert_own"
  on public.social_stories for insert
  to authenticated
  with check (auth.uid() = author_id);

-- =============================================================================
-- 0009: Call Logs & WebRTC Signaling Support
-- =============================================================================

create table if not exists public.call_logs (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  caller_id uuid not null references auth.users(id) on delete cascade,
  call_type text not null default 'AUDIO' check (call_type in ('AUDIO', 'VIDEO')),
  status text not null default 'COMPLETED' check (status in ('COMPLETED', 'MISSED', 'DECLINED', 'FAILED')),
  duration_sec integer not null default 0 check (duration_sec >= 0),
  started_at timestamptz not null default now()
);

create index if not exists idx_call_logs_conv on public.call_logs (conversation_id, started_at desc);

alter table public.call_logs enable row level security;

drop policy if exists "call_logs_select_members" on public.call_logs;
create policy "call_logs_select_members"
  on public.call_logs for select
  to authenticated
  using (
    exists (
      select 1 from public.conversation_members cm
      where cm.conversation_id = call_logs.conversation_id
        and cm.user_id = auth.uid()
    )
  );

drop policy if exists "call_logs_insert_own" on public.call_logs;
create policy "call_logs_insert_own"
  on public.call_logs for insert
  to authenticated
  with check (
    auth.uid() = caller_id
    and exists (
      select 1 from public.conversation_members cm
      where cm.conversation_id = call_logs.conversation_id
        and cm.user_id = auth.uid()
    )
  );

-- Reload PostgREST schema cache immediately so all new tables & RPCs are live!
notify pgrst, 'reload schema';
