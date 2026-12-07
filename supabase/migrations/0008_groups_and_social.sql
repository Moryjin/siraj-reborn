-- Siraj v5.4 / Milestones 9 & 10: Groups RBAC + Cloud Social Feed, Comments, Follows & 24h Stories
-- Safe, idempotent PostgreSQL migration with strict Row Level Security.

-- =========================================================================
-- MILESTONE 9: GROUPS & COMMUNITY CHANNELS (RBAC)
-- =========================================================================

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

-- =========================================================================
-- MILESTONE 10: INDEPENDENT CLOUD SOCIAL NETWORKING LAYER
-- =========================================================================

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
