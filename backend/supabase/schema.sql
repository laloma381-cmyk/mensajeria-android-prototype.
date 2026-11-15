-- CAJUMA backend schema for Supabase (PostgreSQL)
-- Run this file in Supabase SQL Editor.
-- Never put the service_role key in the Android app.

create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  email text not null,
  display_name text not null default '',
  username text unique,
  role text not null default 'user' check (role in ('user','admin')),
  account_status text not null default 'active' check (account_status in ('active','suspended')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.conversations (
  id uuid primary key default gen_random_uuid(),
  title text,
  is_group boolean not null default false,
  created_by uuid not null references auth.users(id),
  created_at timestamptz not null default now()
);

create table if not exists public.conversation_members (
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  joined_at timestamptz not null default now(),
  primary key (conversation_id, user_id)
);

create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  sender_id uuid not null references auth.users(id),
  body text not null check (char_length(body) between 1 and 10000),
  created_at timestamptz not null default now(),
  edited_at timestamptz,
  deleted_at timestamptz
);

create table if not exists public.reports (
  id uuid primary key default gen_random_uuid(),
  reporter_id uuid not null references auth.users(id),
  reported_user_id uuid references auth.users(id),
  message_id uuid references public.messages(id) on delete set null,
  reason text not null check (char_length(reason) between 3 and 1000),
  status text not null default 'open' check (status in ('open','reviewing','resolved','dismissed')),
  created_at timestamptz not null default now(),
  reviewed_at timestamptz,
  reviewed_by uuid references auth.users(id)
);

create table if not exists public.admin_audit (
  id bigint generated always as identity primary key,
  admin_id uuid not null references auth.users(id),
  action text not null,
  target_user_id uuid references auth.users(id),
  details jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create index if not exists messages_conversation_created_idx on public.messages(conversation_id, created_at desc);
create index if not exists reports_status_created_idx on public.reports(status, created_at desc);
create index if not exists conversation_members_user_idx on public.conversation_members(user_id);

-- Security-definer helpers prevent recursive RLS checks on membership tables.
create or replace function public.is_cajuma_admin()
returns boolean language sql stable security definer
set search_path = public, auth
as $$
  select exists (
    select 1 from public.profiles
    where id = auth.uid() and role = 'admin' and account_status = 'active'
  );
$$;

create or replace function public.is_conversation_member(p_conversation_id uuid, p_user_id uuid default auth.uid())
returns boolean language sql stable security definer
set search_path = public
as $$
  select exists (
    select 1 from public.conversation_members
    where conversation_id = p_conversation_id and user_id = p_user_id
  );
$$;

create or replace function public.is_conversation_creator(p_conversation_id uuid, p_user_id uuid default auth.uid())
returns boolean language sql stable security definer
set search_path = public
as $$
  select exists (
    select 1 from public.conversations
    where id = p_conversation_id and created_by = p_user_id
  );
$$;

create or replace function public.handle_new_user()
returns trigger language plpgsql security definer
set search_path = public
as $$
begin
  insert into public.profiles (id, email, display_name)
  values (new.id, coalesce(new.email, ''), coalesce(new.raw_user_meta_data->>'display_name', ''));
  return new;
end;
$$;

drop trigger if exists on_auth_user_created_cajuma on auth.users;
create trigger on_auth_user_created_cajuma
after insert on auth.users
for each row execute procedure public.handle_new_user();

-- Automatically add the creator as the first conversation member.
create or replace function public.add_cajuma_conversation_creator()
returns trigger language plpgsql security definer
set search_path = public
as $$
begin
  insert into public.conversation_members (conversation_id, user_id)
  values (new.id, new.created_by)
  on conflict do nothing;
  return new;
end;
$$;

drop trigger if exists cajuma_add_creator_to_conversation on public.conversations;
create trigger cajuma_add_creator_to_conversation
after insert on public.conversations
for each row execute procedure public.add_cajuma_conversation_creator();

alter table public.profiles enable row level security;
alter table public.conversations enable row level security;
alter table public.conversation_members enable row level security;
alter table public.messages enable row level security;
alter table public.reports enable row level security;
alter table public.admin_audit enable row level security;

-- Profiles
drop policy if exists "profile read self or admin" on public.profiles;
create policy "profile read self or admin" on public.profiles
for select using (auth.uid() = id or public.is_cajuma_admin());

drop policy if exists "profile update self" on public.profiles;
create policy "profile update self" on public.profiles
for update using (auth.uid() = id)
with check (auth.uid() = id and role = 'user' and account_status = 'active');

drop policy if exists "admin update profile status" on public.profiles;
create policy "admin update profile status" on public.profiles
for update using (public.is_cajuma_admin())
with check (public.is_cajuma_admin());

-- Conversations
drop policy if exists "members read conversations" on public.conversations;
create policy "members read conversations" on public.conversations
for select using (public.is_conversation_member(id));

drop policy if exists "authenticated create conversations" on public.conversations;
create policy "authenticated create conversations" on public.conversations
for insert with check (auth.uid() = created_by);

-- Memberships
drop policy if exists "members read member list" on public.conversation_members;
create policy "members read member list" on public.conversation_members
for select using (public.is_conversation_member(conversation_id));

drop policy if exists "creator add members" on public.conversation_members;
create policy "creator add members" on public.conversation_members
for insert with check (public.is_conversation_creator(conversation_id));

-- Messages
drop policy if exists "members read messages" on public.messages;
create policy "members read messages" on public.messages
for select using (public.is_conversation_member(conversation_id));

drop policy if exists "members send own messages" on public.messages;
create policy "members send own messages" on public.messages
for insert with check (
  sender_id = auth.uid() and public.is_conversation_member(conversation_id)
);

drop policy if exists "sender edits own messages" on public.messages;
create policy "sender edits own messages" on public.messages
for update using (sender_id = auth.uid() and public.is_conversation_member(conversation_id))
with check (sender_id = auth.uid() and public.is_conversation_member(conversation_id));

-- Reports
drop policy if exists "submit own reports" on public.reports;
create policy "submit own reports" on public.reports
for insert with check (reporter_id = auth.uid());

drop policy if exists "read own reports" on public.reports;
create policy "read own reports" on public.reports
for select using (reporter_id = auth.uid() or public.is_cajuma_admin());

drop policy if exists "admin review reports" on public.reports;
create policy "admin review reports" on public.reports
for update using (public.is_cajuma_admin())
with check (public.is_cajuma_admin());

-- Admin audit
drop policy if exists "admin read audit" on public.admin_audit;
create policy "admin read audit" on public.admin_audit
for select using (public.is_cajuma_admin());

drop policy if exists "admin write audit" on public.admin_audit;
create policy "admin write audit" on public.admin_audit
for insert with check (public.is_cajuma_admin());

-- After registering your own account, promote ONLY your verified account:
-- update public.profiles set role = 'admin' where email = 'YOUR_ADMIN_EMAIL';
