-- CAJUMA VIP entitlements managed exclusively by the owner.
alter table public.profiles
  add column if not exists is_vip boolean not null default false;

drop function if exists public.admin_list_users();

create function public.admin_list_users()
returns table(
  user_id uuid,
  email text,
  username text,
  display_name text,
  avatar_url text,
  phone text,
  created_at timestamptz,
  last_sign_in_at timestamptz,
  is_suspended boolean,
  is_vip boolean
)
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null or not exists (
    select 1 from public.profiles p
    where p.id = (select auth.uid()) and p.is_admin = true
  ) then
    raise exception 'Acceso exclusivo para el dueño de CAJUMA.' using errcode = '42501';
  end if;

  return query
    select
      u.id,
      coalesce(nullif(p.email, ''), u.email, ''),
      coalesce(p.username, ''),
      coalesce(nullif(p.display_name, ''), nullif(p.full_name, ''), ''),
      coalesce(p.avatar_url, ''),
      coalesce(p.phone, ''),
      u.created_at,
      u.last_sign_in_at,
      coalesce(p.is_suspended, false),
      coalesce(p.is_vip, false)
    from auth.users u
    left join public.profiles p on p.id = u.id
    order by u.created_at desc;
end;
$$;

create or replace function public.admin_set_user_vip(p_user_id uuid, p_is_vip boolean)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_updated integer;
begin
  if auth.uid() is null or not exists (
    select 1 from public.profiles p
    where p.id = (select auth.uid()) and p.is_admin = true
  ) then
    raise exception 'Acceso exclusivo para el dueño de CAJUMA.' using errcode = '42501';
  end if;

  if p_user_id = (select auth.uid()) or exists (
    select 1 from public.profiles p where p.id = p_user_id and p.is_admin = true
  ) then
    raise exception 'No puedes modificar la cuenta del propietario.' using errcode = '42501';
  end if;

  update public.profiles
    set is_vip = p_is_vip, updated_at = now()
    where id = p_user_id;
  get diagnostics v_updated = row_count;

  if v_updated = 0 then
    raise exception 'No se encontró el perfil del usuario.' using errcode = 'P0002';
  end if;

  return true;
end;
$$;

revoke all on function public.admin_list_users() from public, anon;
revoke all on function public.admin_set_user_vip(uuid, boolean) from public, anon;
grant execute on function public.admin_list_users() to authenticated;
grant execute on function public.admin_set_user_vip(uuid, boolean) to authenticated;
