-- Rollback for Migration 1001 (1001_reborn_bubble_notes_rls.sql) — Siraj Reborn only
-- Restores the original 0010 policy ("reborn_notes_read_authenticated") without dropping data.
-- Transaction handling: NO BEGIN/COMMIT inside this file; wrap manually in BEGIN; ... COMMIT;
--   if executing via Supabase SQL Editor, or run with psql -1 -v ON_ERROR_STOP=1 -f.
-- WARNING: Applying this rollback re-opens reborn_bubble_notes SELECT to all authenticated users.

do $$
begin
  if to_regclass('public.reborn_bubble_notes') is null then
    raise exception 'Rollback 1001 requires public.reborn_bubble_notes (from 0010_siraj_reborn_messenger.sql)';
  end if;
end;
$$;

drop policy if exists "reborn_notes_read_non_blocked_contacts" on public.reborn_bubble_notes;
drop policy if exists "reborn_notes_read_authenticated" on public.reborn_bubble_notes;

create policy "reborn_notes_read_authenticated"
  on public.reborn_bubble_notes for select
  to authenticated
  using (expires_at > now());
