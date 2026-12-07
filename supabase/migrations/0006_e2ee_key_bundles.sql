-- Siraj v5.2 / Milestone 6: E2EE Public Key Bundles & One-Time PreKeys (X25519 + Ed25519)
-- Safe, idempotent migration with strict Row Level Security.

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

-- Authenticated users can read public key bundles to initiate E2EE sessions
drop policy if exists "e2ee_bundles_select_authenticated" on public.user_e2ee_bundles;
create policy "e2ee_bundles_select_authenticated"
    on public.user_e2ee_bundles for select
    to authenticated
    using (true);

-- Users can only insert/update/delete their own device key bundles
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

-- Atomic RPC to publish current device's public key bundle & one-time prekeys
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

-- Atomic RPC to fetch a peer's latest public key bundle and claim one unused One-Time PreKey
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
