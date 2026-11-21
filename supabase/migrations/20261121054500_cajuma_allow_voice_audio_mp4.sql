-- CAJUMA voice notes: permit AAC audio in MPEG-4 containers in the private media bucket.
-- Non-destructive: preserve the bucket and all existing objects.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('cajuma-media', 'cajuma-media', false, 15728640,
        array['image/jpeg','image/png','image/webp','audio/mp4'])
on conflict (id) do update
set public = false,
    file_size_limit = greatest(storage.buckets.file_size_limit, 15728640),
    allowed_mime_types = array(
      select distinct mime
      from unnest(coalesce(storage.buckets.allowed_mime_types, array[]::text[]) || array['image/jpeg','image/png','image/webp','audio/mp4']) as mime
    );
