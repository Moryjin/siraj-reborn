-- Siraj Reborn — Migration 1001: Harden RLS on public.reborn_bubble_notes (Reborn-only 1000+ range)
-- Applies ONLY to siraj-reborn deployments where optional migration 0010_siraj_reborn_messenger.sql
-- has been applied. Kept separate from shared migration 0011_security_rls_hardening.sql so 0011
-- remains byte-for-byte identical between siraj and siraj-reborn.
-- Precondition: public.reborn_bubble_notes (from 0010) MUST already exist.
-- Transaction handling: NO BEGIN/COMMIT here; scripts/apply_migrations.sh executes this file
--   and its tracking insert inside a single psql -1 transaction. If pasting manually into
--   Supabase SQL Editor, wrap in BEGIN; ... COMMIT; (see supabase/migrations/README.md).
-- Companion rollback file: supabase/migrations/rollback/1001_reborn_bubble_notes_rls.rollback.sql

do $$
begin
  if to_regclass('public.reborn_bubble_notes') is null then
    raise exception 'Migration 1001 requires 0010_siraj_reborn_messenger.sql (public.reborn_bubble_notes not found)';
  end if;
end;
$$;

-- Restrict reading 24h Thought Bubbles to the author themselves OR non-blocked contacts
-- (users sharing a conversation or followed via user_follows).
drop policy if exists "reborn_notes_read_authenticated" on public.reborn_bubble_notes;
drop policy if exists "reborn_notes_read_non_blocked_contacts" on public.reborn_bubble_notes;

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
  );
