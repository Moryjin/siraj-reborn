-- Siraj v5.0 Milestone 2 — Harden RLS Policies & Outbox Idempotency
-- Fixes audit findings:
-- 1) reactions_manage_own must verify conversation membership on write
-- 2) messages_insert_member_as_self must reject blocked direct peers
-- 3) Optional client_msg_id column for offline outbox deduplication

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
