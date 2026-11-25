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
create policy cajuma_announcements_read_active
  on public.cajuma_global_announcements for select to authenticated
  using (is_active = true or (select public.is_super_admin()));

drop policy if exists cajuma_announcements_super_admin_insert on public.cajuma_global_announcements;
create policy cajuma_announcements_super_admin_insert
  on public.cajuma_global_announcements for insert to authenticated
  with check ((select public.is_super_admin()) and created_by=(select auth.uid()));

drop policy if exists cajuma_announcements_super_admin_update on public.cajuma_global_announcements;
create policy cajuma_announcements_super_admin_update
  on public.cajuma_global_announcements for update to authenticated
  using ((select public.is_super_admin()))
  with check ((select public.is_super_admin()) and created_by=(select auth.uid()));

drop policy if exists cajuma_announcements_super_admin_delete on public.cajuma_global_announcements;
create policy cajuma_announcements_super_admin_delete
  on public.cajuma_global_announcements for delete to authenticated
  using ((select public.is_super_admin()));
