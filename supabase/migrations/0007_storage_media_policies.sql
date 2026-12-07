-- Siraj v5.3 / Milestone 7: Supabase Storage Bucket & Policies for Media / Voice Notes / Files
-- Safe, idempotent migration.

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'siraj-media',
    'siraj-media',
    false,
    15728640, -- 15 MB per object
    array[
        'image/jpeg', 'image/png', 'image/webp', 'image/gif',
        'audio/mp4', 'audio/aac', 'audio/mpeg', 'audio/ogg', 'audio/wav',
        'video/mp4', 'application/pdf', 'text/plain', 'application/zip',
        'application/octet-stream'
    ]
)
on conflict (id) do nothing;

-- Authenticated users can upload into their own folder: <auth.uid()>/<conversation_id>/<filename>
drop policy if exists "siraj_media_insert_own" on storage.objects;
create policy "siraj_media_insert_own"
    on storage.objects for insert
    to authenticated
    with check (
        bucket_id = 'siraj-media'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

-- Authenticated users can read objects in siraj-media (signed URLs or authenticated downloads)
drop policy if exists "siraj_media_select_authenticated" on storage.objects;
create policy "siraj_media_select_authenticated"
    on storage.objects for select
    to authenticated
    using (bucket_id = 'siraj-media');

-- Owners can delete their uploaded files
drop policy if exists "siraj_media_delete_own" on storage.objects;
create policy "siraj_media_delete_own"
    on storage.objects for delete
    to authenticated
    using (
        bucket_id = 'siraj-media'
        and (storage.foldername(name))[1] = auth.uid()::text
    );
