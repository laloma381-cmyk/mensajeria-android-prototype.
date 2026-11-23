-- CAJUMA owner-only administration. Safe to apply more than once; existing user data is preserved.
alter table public.profiles add column if not exists is_admin boolean not null default false;
update public.profiles p set is_admin = (lower(coalesce(p.email, u.email, '')) = 'laloma381@gmail.com')
from auth.users u where u.id = p.id;

create or replace function public.admin_list_users()
returns table(user_id uuid,email text,username text,display_name text,avatar_url text,phone text,created_at timestamptz,last_sign_in_at timestamptz,is_suspended boolean)
language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null or not exists (select 1 from public.profiles p where p.id=(select auth.uid()) and p.is_admin=true) then
    raise exception 'Acceso exclusivo para el dueño de CAJUMA.' using errcode='42501';
  end if;
  return query select u.id,coalesce(nullif(p.email,''),u.email,''),coalesce(p.username,''),coalesce(nullif(p.display_name,''),nullif(p.full_name,''),''),coalesce(p.avatar_url,''),coalesce(p.phone,''),u.created_at,u.last_sign_in_at,coalesce(p.is_suspended,false)
  from auth.users u left join public.profiles p on p.id=u.id order by u.created_at desc;
end; $$;

create or replace function public.admin_toggle_user_status(p_user_id uuid,p_is_suspended boolean)
returns boolean language plpgsql security definer set search_path = '' as $$
declare v_updated integer;
begin
  if auth.uid() is null or not exists (select 1 from public.profiles p where p.id=(select auth.uid()) and p.is_admin=true) then
    raise exception 'Acceso exclusivo para el dueño de CAJUMA.' using errcode='42501';
  end if;
  if p_user_id=(select auth.uid()) or exists(select 1 from public.profiles p where p.id=p_user_id and p.is_admin=true) then
    raise exception 'No puedes modificar una cuenta administradora.' using errcode='42501';
  end if;
  update public.profiles set is_suspended=p_is_suspended,updated_at=now() where id=p_user_id;
  get diagnostics v_updated=row_count;
  if v_updated=0 then raise exception 'No se encontró el perfil del usuario.' using errcode='P0002'; end if;
  return true;
end; $$;

create or replace function public.admin_send_password_reset(p_user_id uuid)
returns text language plpgsql security definer set search_path = '' as $$
declare v_email text;
begin
  if auth.uid() is null or not exists (select 1 from public.profiles p where p.id=(select auth.uid()) and p.is_admin=true) then
    raise exception 'Acceso exclusivo para el dueño de CAJUMA.' using errcode='42501';
  end if;
  select u.email into v_email from auth.users u where u.id=p_user_id;
  if v_email is null then raise exception 'No se encontró el usuario.' using errcode='P0002'; end if;
  return v_email;
end; $$;

create or replace function public.admin_get_reports()
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_reports jsonb; v_users bigint; v_active bigint; v_suspended bigint; v_messages bigint; v_open_reports bigint;
begin
  if auth.uid() is null or not exists (select 1 from public.profiles p where p.id=(select auth.uid()) and p.is_admin=true) then
    raise exception 'Acceso exclusivo para el dueño de CAJUMA.' using errcode='42501';
  end if;
  select count(*) into v_users from auth.users;
  select count(*) filter(where coalesce(p.is_suspended,false)=false),count(*) filter(where coalesce(p.is_suspended,false)=true)
    into v_active,v_suspended from auth.users u left join public.profiles p on p.id=u.id;
  select count(*) into v_messages from public.messages;
  select count(*) into v_open_reports from public.reports where coalesce(status,'pending') not in ('resolved','dismissed','closed');
  select coalesce(jsonb_agg(jsonb_build_object('id',r.id,'reporter_id',r.reporter_id,'reporter_name',coalesce(nullif(rp.display_name,''),rp.username,'Usuario'),'reported_user_id',r.reported_user_id,'reported_name',coalesce(nullif(tp.display_name,''),tp.username,'Usuario'),'reason',r.reason,'status',r.status,'created_at',r.created_at,'message_id',r.message_id,'admin_note',r.admin_note) order by r.created_at desc),'[]'::jsonb)
    into v_reports from public.reports r left join public.profiles rp on rp.id=r.reporter_id left join public.profiles tp on tp.id=r.reported_user_id;
  return jsonb_build_object('reports',v_reports,'total_users',v_users,'active_users',v_active,'suspended_users',v_suspended,'total_messages',v_messages,'open_reports',v_open_reports);
end; $$;

create or replace function public.admin_delete_user(p_user_id uuid)
returns boolean language plpgsql security definer set search_path = '' as $$
declare v_deleted integer;
begin
  if auth.uid() is null or not exists (select 1 from public.profiles p where p.id=(select auth.uid()) and p.is_admin=true) then
    raise exception 'Acceso exclusivo para el dueño de CAJUMA.' using errcode='42501';
  end if;
  if p_user_id=(select auth.uid()) or exists(select 1 from public.profiles p where p.id=p_user_id and p.is_admin=true) then
    raise exception 'No se puede eliminar una cuenta administradora.' using errcode='42501';
  end if;
  delete from auth.users where id=p_user_id;
  get diagnostics v_deleted=row_count;
  if v_deleted=0 then raise exception 'No se encontró el usuario.' using errcode='P0002'; end if;
  return true;
end; $$;

revoke all on function public.admin_list_users() from public,anon;
revoke all on function public.admin_toggle_user_status(uuid,boolean) from public,anon;
revoke all on function public.admin_send_password_reset(uuid) from public,anon;
revoke all on function public.admin_get_reports() from public,anon;
revoke all on function public.admin_delete_user(uuid) from public,anon;
grant execute on function public.admin_list_users() to authenticated;
grant execute on function public.admin_toggle_user_status(uuid,boolean) to authenticated;
grant execute on function public.admin_send_password_reset(uuid) to authenticated;
grant execute on function public.admin_get_reports() to authenticated;
grant execute on function public.admin_delete_user(uuid) to authenticated;
