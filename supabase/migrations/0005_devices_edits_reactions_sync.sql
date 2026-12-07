-- Siraj v5.1 (Milestones 4 & 5) — Multi-Device Registry, Message Edits, Read Receipts & Account Data Purge

-- 1. Multi-device registry table
create table if not exists public.user_devices (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id) on delete cascade,
  device_id text not null check (char_length(device_id) between 8 and 128),
  device_name text not null check (char_length(trim(device_name)) between 1 and 80),
  platform text not null default 'android' check (platform in ('android', 'ios', 'web', 'desktop')),
  app_version text not null default '5.1.0',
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

-- 2. Message editing & tombstone support
alter table public.messages
  add column if not exists edited_at timestamptz,
  add column if not exists deleted_for_everyone boolean not null default false;

drop policy if exists "messages_update_own" on public.messages;
create policy "messages_update_own"
  on public.messages for update
  to authenticated
  using (sender_id = auth.uid() and public.is_conversation_member(conversation_id))
  with check (sender_id = auth.uid() and public.is_conversation_member(conversation_id));

-- 3. Register / heartbeat current device RPC
create or replace function public.register_my_device(
  p_device_id text,
  p_device_name text,
  p_platform text default 'android',
  p_app_version text default '5.1.0'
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

-- 4. Revoke a registered device RPC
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

-- 5. Mark conversation read receipt RPC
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

-- 6. Self-service account data purge (deletes profile & cascades messages/memberships/devices)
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

-- Harden RPC permissions: revoke PUBLIC/anon, grant authenticated only
revoke all on function public.register_my_device(text, text, text, text) from public, anon;
revoke all on function public.revoke_my_device(text) from public, anon;
revoke all on function public.mark_conversation_read(uuid) from public, anon;
revoke all on function public.delete_my_account_data() from public, anon;

grant execute on function public.register_my_device(text, text, text, text) to authenticated;
grant execute on function public.revoke_my_device(text) to authenticated;
grant execute on function public.mark_conversation_read(uuid) to authenticated;
grant execute on function public.delete_my_account_data() to authenticated;
