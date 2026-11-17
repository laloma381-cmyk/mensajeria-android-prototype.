-- CAJUMA family features: consent audit, media metadata and call signalling.
-- Apply in Supabase SQL Editor after backend/supabase/schema.sql.
create extension if not exists pgcrypto;

create table if not exists public.user_consents (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  terms_version text not null,
  privacy_version text not null,
  accepted_at timestamptz not null default now(),
  app_version text,
  unique(user_id, terms_version, privacy_version)
);
alter table public.user_consents enable row level security;
drop policy if exists "users record own consent" on public.user_consents;
create policy "users record own consent" on public.user_consents
  for insert to authenticated with check (user_id = auth.uid());
drop policy if exists "users read own consent" on public.user_consents;
create policy "users read own consent" on public.user_consents
  for select to authenticated using (user_id = auth.uid());
grant select, insert on public.user_consents to authenticated;

create table if not exists public.conversation_media (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  uploaded_by uuid not null references auth.users(id) on delete cascade,
  storage_path text not null,
  media_type text not null check (media_type in ('image','video','audio','document')),
  file_name text not null,
  mime_type text not null,
  size_bytes bigint not null check (size_bytes > 0 and size_bytes <= 52428800),
  created_at timestamptz not null default now()
);
create index if not exists conversation_media_conversation_idx
  on public.conversation_media(conversation_id, created_at desc);
alter table public.conversation_media enable row level security;
drop policy if exists "conversation members read media" on public.conversation_media;
create policy "conversation members read media" on public.conversation_media
  for select to authenticated using (public.is_conversation_member(conversation_id));
drop policy if exists "members upload own media" on public.conversation_media;
create policy "members upload own media" on public.conversation_media
  for insert to authenticated with check (
    uploaded_by = auth.uid() and public.is_conversation_member(conversation_id)
  );
drop policy if exists "owners delete own media" on public.conversation_media;
create policy "owners delete own media" on public.conversation_media
  for delete to authenticated using (
    uploaded_by = auth.uid() and public.is_conversation_member(conversation_id)
  );
grant select, insert, delete on public.conversation_media to authenticated;

create table if not exists public.calls (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  provider text not null default 'livekit',
  room_name text not null unique,
  call_type text not null check (call_type in ('audio','video')),
  call_status text not null default 'ringing'
    check (call_status in ('ringing','active','ended','missed','cancelled')),
  created_at timestamptz not null default now(),
  ended_at timestamptz
);
create index if not exists calls_conversation_created_idx on public.calls(conversation_id, created_at desc);
alter table public.calls enable row level security;
drop policy if exists "members read calls" on public.calls;
create policy "members read calls" on public.calls for select to authenticated
  using (public.is_conversation_member(conversation_id));
drop policy if exists "members start calls" on public.calls;
create policy "members start calls" on public.calls for insert to authenticated
  with check (created_by = auth.uid() and public.is_conversation_member(conversation_id));
drop policy if exists "call creator updates call" on public.calls;
create policy "call creator updates call" on public.calls for update to authenticated
  using (created_by = auth.uid() and public.is_conversation_member(conversation_id))
  with check (created_by = auth.uid() and public.is_conversation_member(conversation_id));
grant select, insert, update on public.calls to authenticated;

create table if not exists public.call_participants (
  call_id uuid not null references public.calls(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  participant_status text not null default 'invited'
    check (participant_status in ('invited','joined','declined','left')),
  joined_at timestamptz,
  left_at timestamptz,
  primary key(call_id,user_id)
);
alter table public.call_participants enable row level security;
drop policy if exists "call participants visible to conversation members" on public.call_participants;
create policy "call participants visible to conversation members" on public.call_participants
  for select to authenticated using (
    exists(select 1 from public.calls c where c.id=call_id and public.is_conversation_member(c.conversation_id))
  );
drop policy if exists "members invite call participants" on public.call_participants;
create policy "members invite call participants" on public.call_participants
  for insert to authenticated with check (
    user_id = auth.uid() and exists(
      select 1 from public.calls c where c.id=call_id and public.is_conversation_member(c.conversation_id)
    )
  );
drop policy if exists "participants update own call status" on public.call_participants;
create policy "participants update own call status" on public.call_participants
  for update to authenticated using (user_id=auth.uid()) with check (user_id=auth.uid());
grant select, insert, update on public.call_participants to authenticated;

-- Do not store LiveKit/API secrets in these tables or in the Android APK.
-- Issue short-lived room tokens only from a trusted Edge Function after checking membership.
-- Configure private Supabase Storage bucket "cajuma-media" and its object policies separately.
-- Enable Realtime for calls and call_participants only after validating the policies above.


-- Private family media bucket and conversation-scoped object access.
insert into storage.buckets (id,name,public,file_size_limit,allowed_mime_types)
values ('cajuma-media','cajuma-media',false,52428800,array['image/jpeg','image/png','image/webp','video/mp4','audio/mp4','audio/mpeg','audio/ogg','application/pdf'])
on conflict (id) do update set public=false,file_size_limit=excluded.file_size_limit,allowed_mime_types=excluded.allowed_mime_types;

drop policy if exists "CAJUMA family members read media" on storage.objects;
create policy "CAJUMA family members read media" on storage.objects
for select to authenticated using (
 bucket_id='cajuma-media' and exists (
  select 1 from public.conversation_members cm
  where cm.conversation_id=((storage.foldername(name))[1])::uuid and cm.user_id=auth.uid()
 )
);
drop policy if exists "CAJUMA family members upload media" on storage.objects;
create policy "CAJUMA family members upload media" on storage.objects
for insert to authenticated with check (
 bucket_id='cajuma-media' and owner_id=(select auth.uid()::text) and exists (
  select 1 from public.conversation_members cm
  where cm.conversation_id=((storage.foldername(name))[1])::uuid and cm.user_id=auth.uid()
 )
);
drop policy if exists "CAJUMA owners delete own media" on storage.objects;
create policy "CAJUMA owners delete own media" on storage.objects
for delete to authenticated using (
 bucket_id='cajuma-media' and owner_id=(select auth.uid()::text) and exists (
  select 1 from public.conversation_members cm
  where cm.conversation_id=((storage.foldername(name))[1])::uuid and cm.user_id=auth.uid()
 )
);

-- Only the call creator may invite people who are members of the same conversation.
drop policy if exists "members invite call participants" on public.call_participants;
create policy "members invite call participants" on public.call_participants
for insert to authenticated with check (
 exists (
  select 1 from public.calls c
  join public.conversation_members cm on cm.conversation_id=c.conversation_id
  where c.id=call_id and c.created_by=auth.uid() and cm.user_id=call_participants.user_id
 )
);

-- Indexes for foreign-key lookups used by membership and media policies.
create index if not exists call_participants_user_id_idx on public.call_participants(user_id);
create index if not exists calls_created_by_idx on public.calls(created_by);
create index if not exists conversation_media_uploaded_by_idx on public.conversation_media(uploaded_by);

-- Keep auth.uid() evaluated once per statement for the RLS planner.
drop policy if exists "users record own consent" on public.user_consents;
create policy "users record own consent" on public.user_consents for insert to authenticated with check (user_id=(select auth.uid()));
drop policy if exists "users read own consent" on public.user_consents;
create policy "users read own consent" on public.user_consents for select to authenticated using (user_id=(select auth.uid()));
drop policy if exists "members upload own media" on public.conversation_media;
create policy "members upload own media" on public.conversation_media for insert to authenticated with check (uploaded_by=(select auth.uid()) and public.is_conversation_member(conversation_id));
drop policy if exists "owners delete own media" on public.conversation_media;
create policy "owners delete own media" on public.conversation_media for delete to authenticated using (uploaded_by=(select auth.uid()) and public.is_conversation_member(conversation_id));
drop policy if exists "members start calls" on public.calls;
create policy "members start calls" on public.calls for insert to authenticated with check (created_by=(select auth.uid()) and public.is_conversation_member(conversation_id));
drop policy if exists "call creator updates call" on public.calls;
create policy "call creator updates call" on public.calls for update to authenticated using (created_by=(select auth.uid()) and public.is_conversation_member(conversation_id)) with check (created_by=(select auth.uid()) and public.is_conversation_member(conversation_id));
drop policy if exists "participants update own call status" on public.call_participants;
create policy "participants update own call status" on public.call_participants for update to authenticated using (user_id=(select auth.uid())) with check (user_id=(select auth.uid()));
drop policy if exists "CAJUMA family members upload media" on storage.objects;
create policy "CAJUMA family members upload media" on storage.objects for insert to authenticated with check (bucket_id='cajuma-media' and owner_id=(select auth.uid()::text) and exists (select 1 from public.conversation_members cm where cm.conversation_id=((storage.foldername(name))[1])::uuid and cm.user_id=(select auth.uid())));
drop policy if exists "CAJUMA owners delete own media" on storage.objects;
create policy "CAJUMA owners delete own media" on storage.objects for delete to authenticated using (bucket_id='cajuma-media' and owner_id=(select auth.uid()::text) and exists (select 1 from public.conversation_members cm where cm.conversation_id=((storage.foldername(name))[1])::uuid and cm.user_id=(select auth.uid())));
