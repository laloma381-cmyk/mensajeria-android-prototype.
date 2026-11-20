-- CAJUMA: persistent family gallery and private Storage access.
create table if not exists public.conversation_media (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  uploaded_by uuid not null references auth.users(id) on delete cascade,
  storage_path text not null unique,
  media_type text not null default 'image' check (media_type in ('image')),
  file_name text not null,
  mime_type text not null,
  size_bytes bigint not null default 0 check (size_bytes >= 0),
  created_at timestamptz not null default now()
);
create index if not exists conversation_media_conversation_created_idx on public.conversation_media(conversation_id, created_at desc);
alter table public.conversation_media enable row level security;
drop policy if exists "members read conversation media" on public.conversation_media;
create policy "members read conversation media" on public.conversation_media for select to authenticated using (public.is_conversation_member(conversation_id));
drop policy if exists "members add own conversation media" on public.conversation_media;
create policy "members add own conversation media" on public.conversation_media for insert to authenticated with check (uploaded_by = auth.uid() and public.is_conversation_member(conversation_id));
grant select, insert on public.conversation_media to authenticated;
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('cajuma-media', 'cajuma-media', false, 15728640, array['image/jpeg','image/png','image/webp'])
on conflict (id) do update set public=false, file_size_limit=15728640, allowed_mime_types=array['image/jpeg','image/png','image/webp'];
drop policy if exists "members read cajuma media objects" on storage.objects;
create policy "members read cajuma media objects" on storage.objects for select to authenticated using (bucket_id='cajuma-media' and exists (select 1 from public.conversation_members cm where cm.conversation_id=(storage.foldername(name))[1]::uuid and cm.user_id=auth.uid()));
drop policy if exists "members upload cajuma media objects" on storage.objects;
create policy "members upload cajuma media objects" on storage.objects for insert to authenticated with check (bucket_id='cajuma-media' and exists (select 1 from public.conversation_members cm where cm.conversation_id=(storage.foldername(name))[1]::uuid and cm.user_id=auth.uid()));
drop policy if exists "members update cajuma media objects" on storage.objects;
create policy "members update cajuma media objects" on storage.objects for update to authenticated using (bucket_id='cajuma-media' and exists (select 1 from public.conversation_members cm where cm.conversation_id=(storage.foldername(name))[1]::uuid and cm.user_id=auth.uid())) with check (bucket_id='cajuma-media' and exists (select 1 from public.conversation_members cm where cm.conversation_id=(storage.foldername(name))[1]::uuid and cm.user_id=auth.uid()));
drop policy if exists "members delete cajuma media objects" on storage.objects;
create policy "members delete cajuma media objects" on storage.objects for delete to authenticated using (bucket_id='cajuma-media' and exists (select 1 from public.conversation_members cm where cm.conversation_id=(storage.foldername(name))[1]::uuid and cm.user_id=auth.uid()));
