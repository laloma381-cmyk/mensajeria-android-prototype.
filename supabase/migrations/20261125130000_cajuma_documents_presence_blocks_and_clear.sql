-- CAJUMA PR17: private documents, expiring presence, conversation clearing and contact blocks.
create table if not exists public.cajuma_presence (
  user_id uuid primary key references auth.users(id) on delete cascade,
  status text not null default 'online' check (status in ('online','away','offline')),
  last_seen_at timestamptz not null default now(),
  expires_at timestamptz not null default now() + interval '3 minutes'
);
alter table public.cajuma_presence enable row level security;
drop policy if exists "presence shared conversation members" on public.cajuma_presence;
create policy "presence shared conversation members" on public.cajuma_presence
for select to authenticated using (
  user_id = auth.uid() or exists (
    select 1 from public.conversation_members mine
    join public.conversation_members theirs on theirs.conversation_id=mine.conversation_id
    where mine.user_id=auth.uid() and theirs.user_id=cajuma_presence.user_id
  )
);
drop policy if exists "users write own presence" on public.cajuma_presence;
create policy "users write own presence" on public.cajuma_presence
for all to authenticated using (user_id=auth.uid()) with check (user_id=auth.uid());
grant select,insert,update,delete on public.cajuma_presence to authenticated;

create table if not exists public.cajuma_contact_blocks (
  blocker_id uuid not null references auth.users(id) on delete cascade,
  blocked_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key(blocker_id,blocked_id),
  check(blocker_id <> blocked_id)
);
alter table public.cajuma_contact_blocks enable row level security;
drop policy if exists "users manage own blocks" on public.cajuma_contact_blocks;
create policy "users manage own blocks" on public.cajuma_contact_blocks
for all to authenticated using (blocker_id=auth.uid()) with check (blocker_id=auth.uid());
grant select,insert,delete on public.cajuma_contact_blocks to authenticated;

alter table public.messages drop constraint if exists messages_message_type_check;
alter table public.messages add constraint messages_message_type_check
check (message_type in ('text','system','audio','sos','file'));

create or replace function public.cajuma_clear_conversation(p_conversation_id uuid)
returns integer language plpgsql security definer set search_path = ''
as $$
declare deleted_count integer;
begin
  if auth.uid() is null or not exists (
    select 1 from public.conversation_members
    where conversation_id=p_conversation_id and user_id=auth.uid()
  ) then raise exception 'not_conversation_member'; end if;
  delete from public.messages where conversation_id=p_conversation_id;
  get diagnostics deleted_count = row_count;
  return deleted_count;
end;
$$;
grant execute on function public.cajuma_clear_conversation(uuid) to authenticated;

create or replace function public.cajuma_set_presence(p_status text default 'online')
returns void language plpgsql security definer set search_path = ''
as $$
begin
  if auth.uid() is null then raise exception 'not_authenticated'; end if;
  if p_status not in ('online','away','offline') then raise exception 'invalid_presence'; end if;
  insert into public.cajuma_presence(user_id,status,last_seen_at,expires_at)
  values(auth.uid(),p_status,now(),now()+case when p_status='offline' then interval '0 seconds' else interval '3 minutes' end)
  on conflict(user_id) do update set status=excluded.status,last_seen_at=excluded.last_seen_at,expires_at=excluded.expires_at;
end;
$$;
grant execute on function public.cajuma_set_presence(text) to authenticated;

create or replace function public.cajuma_block_contact(p_user_id uuid)
returns void language plpgsql security definer set search_path = ''
as $$
begin
  if auth.uid() is null or p_user_id=auth.uid() then raise exception 'invalid_contact'; end if;
  insert into public.cajuma_contact_blocks(blocker_id,blocked_id)
  values(auth.uid(),p_user_id) on conflict do nothing;
end;
$$;
create or replace function public.cajuma_unblock_contact(p_user_id uuid)
returns void language sql security definer set search_path = ''
as $$ delete from public.cajuma_contact_blocks where blocker_id=auth.uid() and blocked_id=p_user_id; $$;
grant execute on function public.cajuma_block_contact(uuid) to authenticated;
grant execute on function public.cajuma_unblock_contact(uuid) to authenticated;

-- Prevent sending across a block in either direction.
drop policy if exists "members send own messages" on public.messages;
create policy "members send own messages" on public.messages for insert to authenticated with check (
  sender_id=auth.uid() and public.is_conversation_member(conversation_id)
  and exists (select 1 from public.profiles p where p.id=auth.uid() and not p.is_suspended)
  and not exists (
    select 1 from public.conversation_members peer
    join public.cajuma_contact_blocks b on
      (b.blocker_id=auth.uid() and b.blocked_id=peer.user_id) or
      (b.blocker_id=peer.user_id and b.blocked_id=auth.uid())
    where peer.conversation_id=messages.conversation_id and peer.user_id<>auth.uid()
  )
);

create table if not exists public.conversation_media (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  uploaded_by uuid not null references auth.users(id) on delete cascade,
  storage_path text not null unique,
  media_type text not null check(media_type in ('image','audio','file')),
  file_name text not null,
  mime_type text not null,
  size_bytes bigint not null check(size_bytes > 0 and size_bytes <= 26214400),
  created_at timestamptz not null default now()
);
alter table public.conversation_media enable row level security;
drop policy if exists "members read conversation media" on public.conversation_media;
create policy "members read conversation media" on public.conversation_media for select to authenticated
using (public.is_conversation_member(conversation_id));
drop policy if exists "members upload own conversation media" on public.conversation_media;
create policy "members upload own conversation media" on public.conversation_media for insert to authenticated
with check (uploaded_by=auth.uid() and public.is_conversation_member(conversation_id));
grant select,insert on public.conversation_media to authenticated;

-- Keep media private. Storage object access must be granted only to authenticated conversation members.
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values('cajuma-media','cajuma-media',false,26214400,
 array['image/jpeg','image/png','image/webp','application/pdf','text/plain','application/zip','application/vnd.openxmlformats-officedocument.wordprocessingml.document','application/vnd.openxmlformats-officedocument.spreadsheetml.sheet','application/octet-stream'])
on conflict(id) do update set public=false,file_size_limit=26214400,allowed_mime_types=excluded.allowed_mime_types;
drop policy if exists "cajuma media members read" on storage.objects;
create policy "cajuma media members read" on storage.objects for select to authenticated using (
 bucket_id='cajuma-media' and exists (
  select 1 from public.conversation_members cm
  where cm.user_id=auth.uid() and cm.conversation_id::text=split_part(name,'/',1)
 )
);
drop policy if exists "cajuma media members upload" on storage.objects;
create policy "cajuma media members upload" on storage.objects for insert to authenticated with check (
 bucket_id='cajuma-media' and exists (
  select 1 from public.conversation_members cm
  where cm.user_id=auth.uid() and cm.conversation_id::text=split_part(name,'/',1)
 )
);
