-- Siraj Reborn v1.0.0 — 100% Additive Messenger Extensions Migration
-- Fully backward-compatible with Siraj v6.1.0 (zero changes to existing Siraj tables!)

-- 1. 24-hour Messenger Thought Bubbles (Active Now Notes)
create table if not exists public.reborn_bubble_notes (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id) on delete cascade,
  mood_emoji text not null default '⚡' check (char_length(mood_emoji) between 1 and 8),
  note_text text not null check (char_length(trim(note_text)) between 1 and 90),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '24 hours')
);

create index if not exists idx_reborn_bubble_notes_active
  on public.reborn_bubble_notes (expires_at desc);

alter table public.reborn_bubble_notes enable row level security;

drop policy if exists "reborn_notes_read_authenticated" on public.reborn_bubble_notes;
create policy "reborn_notes_read_authenticated"
  on public.reborn_bubble_notes for select
  to authenticated
  using (expires_at > now());

drop policy if exists "reborn_notes_manage_own" on public.reborn_bubble_notes;
create policy "reborn_notes_manage_own"
  on public.reborn_bubble_notes for all
  to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

-- 2. Per-Conversation Messenger Customizations (Themes, Nicknames, Quick Emoji, Vanish Mode)
create table if not exists public.reborn_chat_customizations (
  conversation_id uuid not null references public.conversations (id) on delete cascade,
  user_id uuid not null references public.profiles (id) on delete cascade,
  theme_id text not null default 'cobalt' check (char_length(theme_id) between 1 and 32),
  peer_nickname text not null default '' check (char_length(peer_nickname) <= 60),
  quick_emoji text not null default '👍' check (char_length(quick_emoji) between 1 and 8),
  vanish_mode boolean not null default false,
  updated_at timestamptz not null default now(),
  primary key (conversation_id, user_id)
);

alter table public.reborn_chat_customizations enable row level security;

drop policy if exists "reborn_custom_manage_member" on public.reborn_chat_customizations;
create policy "reborn_custom_manage_member"
  on public.reborn_chat_customizations for all
  to authenticated
  using (user_id = auth.uid() and public.is_conversation_member(conversation_id))
  with check (user_id = auth.uid() and public.is_conversation_member(conversation_id));
