-- Siraj v5.5 / Milestone 11: Call Logs & WebRTC Signaling Support
-- Safe, idempotent migration with strict Row Level Security.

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
