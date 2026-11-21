create or replace function public.cajuma_create_direct_conversation(p_username text)
returns table(id uuid, title text, is_group boolean)
language plpgsql security definer set search_path = ''
as $$
declare
  v_me uuid := auth.uid(); v_other uuid; v_title text; v_conversation uuid;
begin
  if v_me is null then raise exception 'Inicia sesión de nuevo.'; end if;
  if not exists (select 1 from public.profiles p where p.id = v_me and p.is_suspended = false) then
    raise exception 'La cuenta no está disponible para crear conversaciones.';
  end if;
  select p.id, coalesce(nullif(p.display_name,''), p.username) into v_other, v_title
  from public.profiles p where lower(p.username) = lower(trim(both '@' from trim(p_username)))
    and p.is_suspended = false limit 1;
  if v_other is null then raise exception 'No existe ese usuario de FamiLink.'; end if;
  if v_other = v_me then raise exception 'No puedes abrir un chat contigo mismo.'; end if;
  if not public.is_accepted_contact(v_other) then
    raise exception 'Primero debes enviar y conseguir que acepten la solicitud de contacto.';
  end if;
  select c.id into v_conversation from public.conversations c
  where c.is_group = false
    and exists (select 1 from public.conversation_members cm where cm.conversation_id=c.id and cm.user_id=v_me)
    and exists (select 1 from public.conversation_members cm where cm.conversation_id=c.id and cm.user_id=v_other)
  order by c.created_at desc limit 1;
  if v_conversation is null then
    insert into public.conversations(title,is_group,created_by) values (v_title,false,v_me)
    returning conversations.id into v_conversation;
    insert into public.conversation_members(conversation_id,user_id,member_role)
    values (v_conversation,v_me,'owner'),(v_conversation,v_other,'member');
  end if;
  return query select v_conversation,v_title,false;
end;
$$;

create or replace function public.list_incoming_contact_requests()
returns table(request_id uuid, requester_id uuid, username text, display_name text, avatar_url text, created_at timestamptz)
language sql stable security definer set search_path = ''
as $$
  select cr.id, p.id, p.username, p.display_name, p.avatar_url, cr.created_at
  from public.contact_requests cr join public.profiles p on p.id = cr.requester_id
  where cr.recipient_id = (select auth.uid()) and cr.status = 'pending'
  order by cr.created_at desc limit 50;
$$;
revoke all on function public.list_incoming_contact_requests() from public, anon;
grant execute on function public.list_incoming_contact_requests() to authenticated;
