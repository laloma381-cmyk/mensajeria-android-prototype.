create or replace function public.is_accepted_contact(other_user uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
  select exists (
    select 1 from public.contact_requests cr
    where cr.status = 'accepted'
      and ((cr.requester_id = (select auth.uid()) and cr.recipient_id = other_user)
        or (cr.recipient_id = (select auth.uid()) and cr.requester_id = other_user))
  ) or exists (
    select 1 from public.conversation_members mine
    join public.conversation_members theirs on theirs.conversation_id = mine.conversation_id
    where mine.user_id = (select auth.uid()) and theirs.user_id = other_user
      and other_user <> (select auth.uid())
  );
$$;
revoke all on function public.is_accepted_contact(uuid) from public, anon;
grant execute on function public.is_accepted_contact(uuid) to authenticated;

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
