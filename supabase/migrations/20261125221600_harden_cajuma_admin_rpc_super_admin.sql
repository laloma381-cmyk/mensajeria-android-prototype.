
create or replace function public.admin_list_users()
returns table(user_id uuid,email text,username text,display_name text,avatar_url text,phone text,created_at timestamptz,last_sign_in_at timestamptz,is_suspended boolean,is_vip boolean)
language plpgsql security definer set search_path=''
as $function$
begin
  if not (select public.is_super_admin()) then raise exception 'Acceso exclusivo para SUPER_ADMIN.' using errcode='42501'; end if;
  return query select u.id,coalesce(nullif(p.email,''),u.email,''),coalesce(p.username,''),
    coalesce(nullif(p.display_name,''),nullif(u.raw_user_meta_data->>'full_name',''),nullif(u.raw_user_meta_data->>'name',''),''),coalesce(p.avatar_url,''),coalesce(p.phone,''),
    u.created_at,u.last_sign_in_at,coalesce(p.is_suspended,false),coalesce(p.is_vip,false)
  from auth.users u left join public.profiles p on p.id=u.id order by u.created_at desc;
end; $function$;

create or replace function public.admin_set_user_vip(p_user_id uuid,p_is_vip boolean)
returns boolean language plpgsql security definer set search_path=''
as $function$
declare v_updated integer;
begin
  if not (select public.is_super_admin()) then raise exception 'Acceso exclusivo para SUPER_ADMIN.' using errcode='42501'; end if;
  if p_user_id=(select auth.uid()) or exists(select 1 from public.profiles p where p.id=p_user_id and p.role='super_admin') then
    raise exception 'No puedes modificar el Pase VIP de una cuenta SUPER_ADMIN.' using errcode='42501';
  end if;
  update public.profiles set is_vip=p_is_vip,updated_at=now() where id=p_user_id;
  get diagnostics v_updated=row_count;
  if v_updated=0 then raise exception 'No se encontró el perfil del usuario.' using errcode='P0002'; end if;
  return true;
end; $function$;

create or replace function public.admin_get_reports()
returns jsonb language plpgsql security definer set search_path=''
as $function$
declare v_reports jsonb; v_users bigint; v_active bigint; v_suspended bigint; v_messages bigint; v_open_reports bigint;
begin
  if not (select public.is_super_admin()) then raise exception 'Acceso exclusivo para SUPER_ADMIN.' using errcode='42501'; end if;
  select count(*) into v_users from auth.users;
  select count(*) filter(where coalesce(p.is_suspended,false)=false),count(*) filter(where coalesce(p.is_suspended,false)=true)
    into v_active,v_suspended from auth.users u left join public.profiles p on p.id=u.id;
  select count(*) into v_messages from public.messages;
  select count(*) into v_open_reports from public.reports where coalesce(status,'pending') not in('resolved','dismissed','closed');
  select coalesce(jsonb_agg(jsonb_build_object('id',r.id,'reporter_id',r.reporter_id,
    'reporter_name',coalesce(nullif(rp.display_name,''),rp.username,'Usuario'),'reported_user_id',r.reported_user_id,
    'reported_name',coalesce(nullif(tp.display_name,''),tp.username,'Usuario'),'reason',r.reason,'status',r.status,
    'created_at',r.created_at,'message_id',r.message_id,'admin_note',r.admin_note) order by r.created_at desc),'[]'::jsonb)
    into v_reports from public.reports r left join public.profiles rp on rp.id=r.reporter_id left join public.profiles tp on tp.id=r.reported_user_id;
  return jsonb_build_object('reports',v_reports,'total_users',v_users,'active_users',v_active,'suspended_users',v_suspended,'total_messages',v_messages,'open_reports',v_open_reports);
end; $function$;

revoke all on function public.admin_list_users() from public,anon;
revoke all on function public.admin_set_user_vip(uuid,boolean) from public,anon;
revoke all on function public.admin_get_reports() from public,anon;
grant execute on function public.admin_list_users() to authenticated;
grant execute on function public.admin_set_user_vip(uuid,boolean) to authenticated;
grant execute on function public.admin_get_reports() to authenticated;
