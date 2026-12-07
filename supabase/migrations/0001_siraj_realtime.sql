-- Siraj v2.0 — Supabase Realtime Messaging Schema & Strict Row-Level Security (RLS)
-- Run this migration once in your Supabase SQL Editor to enable live multi-user sync.

create extension if not exists pgcrypto;

-- 1. User profiles linked 1:1 with Supabase Auth users
create table if not exists public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  siraj_id text not null unique check (siraj_id ~ '^[a-z0-9][a-z0-9._-]{1,31}$'),
  display_name text not null check (char_length(trim(display_name)) between 2 and 80),
  avatar_url text,
  verified boolean not null default false,
  name_changed_at timestamptz,
  id_changed_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 2. Conversations (direct 1:1 or group)
create table if not exists public.conversations (
  id uuid primary key default gen_random_uuid(),
  kind text not null default 'direct' check (kind in ('direct', 'group')),
  title text,
  disappearing_seconds integer check (disappearing_seconds is null or disappearing_seconds >= 60),
  created_by uuid not null references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 3. Conversation membership (gates all conversation & message access)
create table if not exists public.conversation_members (
  conversation_id uuid not null references public.conversations (id) on delete cascade,
  user_id uuid not null references public.profiles (id) on delete cascade,
  role text not null default 'member' check (role in ('owner', 'admin', 'member')),
  muted boolean not null default false,
  last_read_at timestamptz,
  joined_at timestamptz not null default now(),
  primary key (conversation_id, user_id)
);

-- 4. Messages with optional Siraj Core envelope binding
create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations (id) on delete cascade,
  sender_id uuid not null references public.profiles (id) on delete cascade,
  body text check (body is null or char_length(body) <= 4000),
  media_url text,
  media_type text check (media_type is null or media_type in ('image', 'video', 'audio')),
  reply_to_id uuid references public.messages (id) on delete set null,
  core_envelope_id text,
  expires_at timestamptz,
  created_at timestamptz not null default now()
);

create index if not exists idx_messages_conversation_created
  on public.messages (conversation_id, created_at desc);

create index if not exists idx_conversation_members_user
  on public.conversation_members (user_id);

-- 5. Message reactions
create table if not exists public.message_reactions (
  message_id uuid not null references public.messages (id) on delete cascade,
  user_id uuid not null references public.profiles (id) on delete cascade,
  emoji text not null check (char_length(emoji) between 1 and 16),
  created_at timestamptz not null default now(),
  primary key (message_id, user_id, emoji)
);

-- 6. Safety: blocks and abuse reports
create table if not exists public.user_blocks (
  blocker_id uuid not null references public.profiles (id) on delete cascade,
  blocked_id uuid not null references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker_id, blocked_id),
  check (blocker_id <> blocked_id)
);

create table if not exists public.content_reports (
  id uuid primary key default gen_random_uuid(),
  reporter_id uuid not null references public.profiles (id) on delete cascade,
  target_user_id uuid references public.profiles (id) on delete set null,
  target_message_id uuid references public.messages (id) on delete set null,
  reason text not null check (char_length(trim(reason)) between 3 and 500),
  created_at timestamptz not null default now()
);

-- Enable Row-Level Security on every table
alter table public.profiles enable row level security;
alter table public.conversations enable row level security;
alter table public.conversation_members enable row level security;
alter table public.messages enable row level security;
alter table public.message_reactions enable row level security;
alter table public.user_blocks enable row level security;
alter table public.content_reports enable row level security;

-- Helper: check conversation membership cleanly
create or replace function public.is_conversation_member(conv_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1
    from public.conversation_members
    where conversation_id = conv_id
      and user_id = auth.uid()
  );
$$;

-- RLS Policies: profiles
create policy "profiles_select_authenticated"
  on public.profiles for select
  to authenticated
  using (true);

create policy "profiles_insert_own"
  on public.profiles for insert
  to authenticated
  with check (id = auth.uid());

create policy "profiles_update_own"
  on public.profiles for update
  to authenticated
  using (id = auth.uid())
  with check (id = auth.uid());

-- RLS Policies: conversations
create policy "conversations_select_members"
  on public.conversations for select
  to authenticated
  using (public.is_conversation_member(id));

create policy "conversations_insert_creator"
  on public.conversations for insert
  to authenticated
  with check (created_by = auth.uid());

-- RLS Policies: conversation_members
create policy "members_select_same_conversation"
  on public.conversation_members for select
  to authenticated
  using (public.is_conversation_member(conversation_id));

create policy "members_update_own_prefs"
  on public.conversation_members for update
  to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

-- RLS Policies: messages
create policy "messages_select_members"
  on public.messages for select
  to authenticated
  using (
    public.is_conversation_member(conversation_id)
    and (expires_at is null or expires_at > now())
  );

create policy "messages_insert_member_as_self"
  on public.messages for insert
  to authenticated
  with check (
    sender_id = auth.uid()
    and public.is_conversation_member(conversation_id)
  );

create policy "messages_delete_own"
  on public.messages for delete
  to authenticated
  using (sender_id = auth.uid());

-- RLS Policies: reactions
create policy "reactions_select_members"
  on public.message_reactions for select
  to authenticated
  using (
    exists (
      select 1 from public.messages m
      where m.id = message_id and public.is_conversation_member(m.conversation_id)
    )
  );

create policy "reactions_manage_own"
  on public.message_reactions for all
  to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

-- RLS Policies: blocks & reports
create policy "blocks_manage_own"
  on public.user_blocks for all
  to authenticated
  using (blocker_id = auth.uid())
  with check (blocker_id = auth.uid());

create policy "reports_insert_own"
  on public.content_reports for insert
  to authenticated
  with check (reporter_id = auth.uid());

-- Safe RPC: find or create a direct 1:1 conversation by @siraj_id without exposing emails
create or replace function public.find_or_create_direct_conversation(target_siraj_id text)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
  caller_id uuid := auth.uid();
  target_id uuid;
  existing_conv uuid;
  clean_handle text := lower(regexp_replace(trim(target_siraj_id), '^@+', ''));
begin
  if caller_id is null then
    raise exception 'Authentication required';
  end if;

  select id into target_id
  from public.profiles
  where siraj_id = clean_handle;

  if target_id is null then
    raise exception 'User not found';
  end if;

  if target_id = caller_id then
    raise exception 'Cannot start a direct chat with yourself';
  end if;

  if exists (
    select 1 from public.user_blocks
    where (blocker_id = target_id and blocked_id = caller_id)
       or (blocker_id = caller_id and blocked_id = target_id)
  ) then
    raise exception 'Direct conversation unavailable';
  end if;

  select c.id into existing_conv
  from public.conversations c
  join public.conversation_members m1 on m1.conversation_id = c.id and m1.user_id = caller_id
  join public.conversation_members m2 on m2.conversation_id = c.id and m2.user_id = target_id
  where c.kind = 'direct'
  limit 1;

  if existing_conv is not null then
    return existing_conv;
  end if;

  insert into public.conversations (kind, created_by)
  values ('direct', caller_id)
  returning id into existing_conv;

  insert into public.conversation_members (conversation_id, user_id, role)
  values
    (existing_conv, caller_id, 'owner'),
    (existing_conv, target_id, 'member');

  return existing_conv;
end;
$$;

-- Enable Supabase Realtime broadcasts for live messaging
alter publication supabase_realtime add table public.messages;
alter publication supabase_realtime add table public.message_reactions;
alter publication supabase_realtime add table public.conversation_members;
