-- Siraj v3.1 — Auto-Profile Trigger, Live Inbox RPC & Keep-Alive Health Ping

create or replace function public.handle_new_auth_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  raw_name text := coalesce(nullif(trim(new.raw_user_meta_data ->> 'display_name'), ''), split_part(coalesce(new.email, 'siraj'), '@', 1));
  raw_handle text := lower(regexp_replace(coalesce(nullif(trim(new.raw_user_meta_data ->> 'siraj_id'), ''), split_part(coalesce(new.email, 'user'), '@', 1)), '[^a-z0-9._-]', '', 'g'));
  candidate text;
  suffix text := substr(replace(new.id::text, '-', ''), 1, 5);
begin
  if char_length(raw_name) < 2 then
    raw_name := 'مستخدم سراج';
  end if;
  raw_name := left(raw_name, 80);

  raw_handle := regexp_replace(raw_handle, '^[^a-z0-9]+', '');
  if char_length(raw_handle) < 2 then
    raw_handle := 'u' || suffix;
  end if;
  candidate := left(raw_handle, 26);

  if exists (select 1 from public.profiles where siraj_id = candidate) then
    candidate := left(raw_handle, 24) || '_' || suffix;
  end if;

  insert into public.profiles (id, siraj_id, display_name)
  values (new.id, candidate, raw_name)
  on conflict (id) do nothing;

  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_auth_user();

create or replace function public.upsert_my_profile(p_siraj_id text, p_display_name text)
returns public.profiles
language plpgsql
security definer
set search_path = public
as $$
declare
  uid uuid := auth.uid();
  clean_handle text := lower(regexp_replace(trim(coalesce(p_siraj_id, '')), '^@+', ''));
  clean_name text := left(trim(coalesce(p_display_name, '')), 80);
  result_row public.profiles;
begin
  if uid is null then
    raise exception 'Authentication required';
  end if;
  if char_length(clean_name) < 2 then
    raise exception 'Display name too short';
  end if;
  if clean_handle !~ '^[a-z0-9][a-z0-9._-]{1,31}$' then
    raise exception 'Invalid siraj_id';
  end if;

  insert into public.profiles (id, siraj_id, display_name, updated_at)
  values (uid, clean_handle, clean_name, now())
  on conflict (id) do update
    set siraj_id = excluded.siraj_id,
        display_name = excluded.display_name,
        updated_at = now()
  returning * into result_row;

  return result_row;
end;
$$;

create or replace function public.list_my_conversations()
returns table (
  conversation_id uuid,
  kind text,
  peer_id uuid,
  peer_siraj_id text,
  peer_display_name text,
  peer_verified boolean,
  last_message_body text,
  last_message_at timestamptz
)
language sql
stable
security definer
set search_path = public
as $$
  select
    c.id as conversation_id,
    c.kind,
    peer.id as peer_id,
    peer.siraj_id as peer_siraj_id,
    peer.display_name as peer_display_name,
    coalesce(peer.verified, false) as peer_verified,
    last_msg.body as last_message_body,
    coalesce(last_msg.created_at, c.updated_at) as last_message_at
  from public.conversation_members me
  join public.conversations c on c.id = me.conversation_id
  left join lateral (
    select p.id, p.siraj_id, p.display_name, p.verified
    from public.conversation_members om
    join public.profiles p on p.id = om.user_id
    where om.conversation_id = c.id
      and om.user_id <> auth.uid()
    limit 1
  ) peer on true
  left join lateral (
    select m.body, m.created_at
    from public.messages m
    where m.conversation_id = c.id
      and (m.expires_at is null or m.expires_at > now())
    order by m.created_at desc
    limit 1
  ) last_msg on true
  where me.user_id = auth.uid()
  order by coalesce(last_msg.created_at, c.updated_at) desc;
$$;

create or replace function public.start_direct_chat_with_handle(target_siraj_id text)
returns table (
  conversation_id uuid,
  peer_siraj_id text,
  peer_display_name text,
  peer_verified boolean
)
language plpgsql
security definer
set search_path = public
as $$
declare
  conv_id uuid;
  clean_handle text := lower(regexp_replace(trim(target_siraj_id), '^@+', ''));
begin
  conv_id := public.find_or_create_direct_conversation(clean_handle);
  return query
  select
    conv_id as conversation_id,
    p.siraj_id as peer_siraj_id,
    p.display_name as peer_display_name,
    p.verified as peer_verified
  from public.profiles p
  where p.siraj_id = clean_handle
  limit 1;
end;
$$;

create or replace function public.siraj_health_ping()
returns text
language sql
stable
security invoker
set search_path = public
as $$
  select 'ok'::text;
$$;

grant execute on function public.siraj_health_ping() to anon, authenticated;
grant execute on function public.upsert_my_profile(text, text) to authenticated;
grant execute on function public.list_my_conversations() to authenticated;
grant execute on function public.start_direct_chat_with_handle(text) to authenticated;
grant execute on function public.find_or_create_direct_conversation(text) to authenticated;
