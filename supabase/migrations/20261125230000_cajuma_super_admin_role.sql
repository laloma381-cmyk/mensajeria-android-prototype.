-- CAJUMA: server-verified super_admin role. Existing data and signing configuration are untouched.
alter table public.profiles
  add column if not exists role text not null default 'user';

-- The initial schema constrains role to ('user','admin'). Extend that constraint
-- before promoting the owner, otherwise setting 'super_admin' aborts this migration.
alter table public.profiles
  drop constraint if exists profiles_role_check;
alter table public.profiles
  add constraint profiles_role_check check (role in ('user', 'admin', 'super_admin'));

-- Promote the already-established owner record on the server, never in the Android client.
update public.profiles p
set role = 'super_admin', is_admin = true
from auth.users u
where u.id = p.id
  and lower(trim(coalesce(u.email, ''))) = 'laloma381@gmail.com';

-- Prevent authenticated clients from assigning or changing privileged roles.
create or replace function public.prevent_profile_role_escalation()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is not null and new.role is distinct from old.role then
    raise exception 'El rol solo puede cambiarse desde el servidor.' using errcode = '42501';
  end if;
  return new;
end;
$$;

drop trigger if exists protect_profile_role on public.profiles;
create trigger protect_profile_role
before update of role on public.profiles
for each row execute function public.prevent_profile_role_escalation();

-- The owner policy created earlier required role='user', which would block
-- every later profile edit after this account is promoted to super_admin.
drop policy if exists "owner update own admin profile" on public.profiles;
create policy "owner update own admin profile" on public.profiles
for update to authenticated
using (id = (select auth.uid()) and is_admin is true)
with check (
  id = (select auth.uid())
  and is_admin is true
  and role = 'super_admin'
  and is_suspended = false
);

create or replace function public.is_super_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.profiles p
    where p.id = (select auth.uid())
      and p.role = 'super_admin'
      and p.is_admin is true
  );
$$;

revoke all on function public.is_super_admin() from public, anon;
grant execute on function public.is_super_admin() to authenticated;
