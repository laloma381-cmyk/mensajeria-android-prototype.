-- CAJUMA: public profile avatars, isolated from private conversation media.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('cajuma-avatars', 'cajuma-avatars', true, 15728640, array['image/jpeg','image/png','image/webp'])
on conflict (id) do update
set public = true, file_size_limit = 15728640,
    allowed_mime_types = array['image/jpeg','image/png','image/webp'];

drop policy if exists "public read cajuma avatars" on storage.objects;
create policy "public read cajuma avatars"
on storage.objects for select to anon, authenticated
using (bucket_id = 'cajuma-avatars');

drop policy if exists "users upload own cajuma avatar" on storage.objects;
create policy "users upload own cajuma avatar"
on storage.objects for insert to authenticated
with check (bucket_id = 'cajuma-avatars' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists "users update own cajuma avatar" on storage.objects;
create policy "users update own cajuma avatar"
on storage.objects for update to authenticated
using (bucket_id = 'cajuma-avatars' and (storage.foldername(name))[1] = auth.uid()::text)
with check (bucket_id = 'cajuma-avatars' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists "users delete own cajuma avatar" on storage.objects;
create policy "users delete own cajuma avatar"
on storage.objects for delete to authenticated
using (bucket_id = 'cajuma-avatars' and (storage.foldername(name))[1] = auth.uid()::text);
