-- CAJUMA: initial production-oriented schema for Supabase.
-- Run this whole file in Supabase SQL Editor. It is safe to re-run.
create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  username text unique, display_name text not null default '', avatar_url text,
  bio text not null default '', role text not null default 'user' check (role in ('user','admin')),
  is_suspended boolean not null default false, created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create table if not exists public.conversations (
  id uuid primary key default gen_random_uuid(), title text, is_group boolean not null default false,
  created_by uuid not null references auth.users(id) on delete restrict,
  created_at timestamptz not null default now(), updated_at timestamptz not null default now()
);
create table if not exists public.conversation_members (
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  member_role text not null default 'member' check (member_role in ('owner','admin','member')),
  joined_at timestamptz not null default now(), last_read_at timestamptz,
  primary key (conversation_id,user_id)
);
create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete restrict,
  body text not null check (char_length(body) between 1 and 10000),
  message_type text not null default 'text' check (message_type in ('text','system','audio','sos')),
  created_at timestamptz not null default now(), edited_at timestamptz, deleted_at timestamptz, media_path text
);
create index if not exists messages_conversation_created_idx on public.messages(conversation_id,created_at desc);

create table if not exists public.cajuma_stories (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  story_type text not null check (story_type in ('text','image')),
  body text not null default '',
  background_index integer not null default 0,
  media_path text,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default now() + interval '24 hours'
);
create index if not exists cajuma_stories_created_idx on public.cajuma_stories(created_at desc);

create index if not exists conversation_members_user_idx on public.conversation_members(user_id,joined_at desc);
create table if not exists public.reports (
  id uuid primary key default gen_random_uuid(), reporter_id uuid not null references auth.users(id) on delete cascade,
  reported_user_id uuid references auth.users(id) on delete set null,
  message_id uuid references public.messages(id) on delete set null,
  reason text not null check (char_length(reason) between 3 and 2000),
  status text not null default 'open' check (status in ('open','reviewing','resolved','dismissed')),
  admin_note text, created_at timestamptz not null default now(), reviewed_at timestamptz
);
create index if not exists reports_status_created_idx on public.reports(status,created_at desc);

create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = ''
as $$
begin
  insert into public.profiles(id,username,display_name)
  values (new.id,
    nullif(lower(regexp_replace(coalesce(new.raw_user_meta_data->>'username',''), '[^a-zA-Z0-9_]', '', 'g')),''),
    coalesce(nullif(new.raw_user_meta_data->>'display_name',''), split_part(coalesce(new.email,''),'@',1)))
  on conflict (id) do nothing;
  return new;
end; $$;
drop trigger if exists on_auth_user_created_cajuma on auth.users;
create trigger on_auth_user_created_cajuma after insert on auth.users
for each row execute procedure public.handle_new_user();

create or replace function public.is_conversation_member(target_conversation uuid)
returns boolean language sql stable security definer set search_path = ''
as $$ select exists (select 1 from public.conversation_members cm
  where cm.conversation_id=target_conversation and cm.user_id=auth.uid()); $$;
create or replace function public.is_admin()
returns boolean language sql stable security definer set search_path = ''
as $$ select exists (select 1 from public.profiles p where p.id=auth.uid() and p.role='admin'); $$;
create or replace function public.is_conversation_creator(target_conversation uuid)
returns boolean language sql stable security definer set search_path = ''
as $$ select exists (select 1 from public.conversations c where c.id=target_conversation and c.created_by=auth.uid()); $$;

alter table public.profiles enable row level security;
alter table public.conversations enable row level security;
alter table public.conversation_members enable row level security;
alter table public.messages enable row level security;
alter table public.cajuma_stories enable row level security;
alter table public.reports enable row level security;

drop policy if exists "profiles readable by authenticated users" on public.profiles;
create policy "profiles readable by authenticated users" on public.profiles for select to authenticated using (true);
drop policy if exists "users update own profile" on public.profiles;
create policy "users update own profile" on public.profiles for update to authenticated
using (id=auth.uid()) with check (id=auth.uid() and role='user' and is_suspended=false);

drop policy if exists "members read conversations" on public.conversations;
create policy "members read conversations" on public.conversations for select to authenticated using (public.is_conversation_member(id));
drop policy if exists "authenticated create conversations" on public.conversations;
create policy "authenticated create conversations" on public.conversations for insert to authenticated with check (created_by=auth.uid());
drop policy if exists "members update conversations" on public.conversations;
create policy "members update conversations" on public.conversations for update to authenticated
using (public.is_conversation_member(id)) with check (public.is_conversation_member(id));

drop policy if exists "members read memberships" on public.conversation_members;
create policy "members read memberships" on public.conversation_members for select to authenticated using (public.is_conversation_member(conversation_id));
drop policy if exists "creator adds conversation members" on public.conversation_members;
create policy "creator adds conversation members" on public.conversation_members for insert to authenticated
with check (public.is_conversation_creator(conversation_id));
drop policy if exists "users update own membership read marker" on public.conversation_members;
create policy "users update own membership read marker" on public.conversation_members for update to authenticated
using (user_id=auth.uid()) with check (user_id=auth.uid());
drop policy if exists "users remove own conversation membership" on public.conversation_members;
create policy "users remove own conversation membership" on public.conversation_members for delete to authenticated
using (user_id=auth.uid());

drop policy if exists "members read messages" on public.messages;
create policy "members read messages" on public.messages for select to authenticated using (public.is_conversation_member(conversation_id));
drop policy if exists "members send own messages" on public.messages;
create policy "members send own messages" on public.messages for insert to authenticated with check (
  sender_id=auth.uid() and public.is_conversation_member(conversation_id)
  and exists (select 1 from public.profiles p where p.id=auth.uid() and not p.is_suspended));
drop policy if exists "sender edits own messages" on public.messages;
create policy "sender edits own messages" on public.messages for update to authenticated
using (sender_id=auth.uid()) with check (sender_id=auth.uid() and public.is_conversation_member(conversation_id));

drop policy if exists "authenticated users read active stories" on public.cajuma_stories;
create policy "authenticated users read active stories" on public.cajuma_stories for select to authenticated using (expires_at > now());
drop policy if exists "users create own stories" on public.cajuma_stories;
create policy "users create own stories" on public.cajuma_stories for insert to authenticated with check (user_id=auth.uid());
drop policy if exists "users delete own stories" on public.cajuma_stories;
create policy "users delete own stories" on public.cajuma_stories for delete to authenticated using (user_id=auth.uid());

drop policy if exists "users create reports" on public.reports;
create policy "users create reports" on public.reports for insert to authenticated with check (reporter_id=auth.uid());
drop policy if exists "users read own reports" on public.reports;
create policy "users read own reports" on public.reports for select to authenticated using (reporter_id=auth.uid() or public.is_admin());
drop policy if exists "admins update reports" on public.reports;
create policy "admins update reports" on public.reports for update to authenticated using (public.is_admin()) with check (public.is_admin());

grant usage on schema public to authenticated;
grant select,update on public.profiles to authenticated;
grant select,insert,update on public.conversations to authenticated;
grant select,insert,update,delete on public.conversation_members to authenticated;
grant select,insert,update on public.messages to authenticated;
grant select,insert,delete on public.cajuma_stories to authenticated;
grant select,insert,update on public.reports to authenticated;
grant execute on function public.is_conversation_member(uuid) to authenticated;
grant execute on function public.is_admin() to authenticated;
grant execute on function public.is_conversation_creator(uuid) to authenticated;

do $$
begin
  alter publication supabase_realtime add table public.messages;
exception when duplicate_object then null;
when undefined_object then raise notice 'Enable Realtime for public.messages in Supabase dashboard.';
end $$;

-- Promote the owner's account manually only after registering and verifying it:
-- update public.profiles set role='admin' where id=(select id from auth.users where email='YOUR_EMAIL');
