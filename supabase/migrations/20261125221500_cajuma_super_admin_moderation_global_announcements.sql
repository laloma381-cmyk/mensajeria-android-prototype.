create table if not exists public.cajuma_global_announcements (
  id uuid primary key default gen_random_uuid(),
  title text not null check (char_length(btrim(title)) between 1 and 120),
  message text not null check (char_length(btrim(message)) between 1 and 2000),
  created_by uuid not null references auth.users(id) on delete restrict,
  created_at timestamptz not null default now(),
  is_active boolean not null default true
);
alter table public.cajuma_global_announcements enable row level security;
grant select, insert, update, delete on public.cajuma_global_announcements to authenticated;
drop policy if exists cajuma_announcements_read_active on public.cajuma_global_announcements;
create policy cajuma_announcements_read_active on public.cajuma_global_announcements for select to authenticated
  using (is_active = true or (select public.is_super_admin()));
drop policy if exists cajuma_announcements_super_admin_manage on public.cajuma_global_announcements;
create policy cajuma_announcements_super_admin_manage on public.cajuma_global_announcements for all to authenticated
  using ((select public.is_super_admin()))
  with check ((select public.is_super_admin()) and created_by = (select auth.uid()));
drop policy if exists cajuma_messages_super_admin_moderate on public.messages;
create policy cajuma_messages_super_admin_moderate on public.messages for update to authenticated
  using ((select public.is_super_admin())) with check ((select public.is_super_admin()));
drop policy if exists cajuma_stories_super_admin_delete on public.cajuma_stories;
create policy cajuma_stories_super_admin_delete on public.cajuma_stories for delete to authenticated
  using ((select public.is_super_admin()));
drop policy if exists cajuma_group_conversations_super_admin_delete on public.conversations;
create policy cajuma_group_conversations_super_admin_delete on public.conversations for delete to authenticated
  using ((select public.is_super_admin()) and coalesce(is_group, false) = true);
grant execute on function public.is_super_admin() to authenticated;

drop policy if exists cajuma_messages_super_admin_read on public.messages;
create policy cajuma_messages_super_admin_read on public.messages for select to authenticated
  using ((select public.is_super_admin()));
drop policy if exists cajuma_stories_super_admin_read on public.cajuma_stories;
create policy cajuma_stories_super_admin_read on public.cajuma_stories for select to authenticated
  using ((select public.is_super_admin()));
drop policy if exists cajuma_conversations_super_admin_read on public.conversations;
create policy cajuma_conversations_super_admin_read on public.conversations for select to authenticated
  using ((select public.is_super_admin()));
