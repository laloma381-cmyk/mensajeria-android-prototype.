drop policy if exists "Permitir crear conversaciones" on public.conversations;
drop policy if exists "creator adds conversation members" on public.conversation_members;
create policy "creator adds self and accepted contacts" on public.conversation_members
for insert to authenticated
with check (
  public.is_conversation_creator(conversation_id)
  and (user_id = (select auth.uid()) or public.is_accepted_contact(user_id))
);

create or replace function public.cajuma_create_group_conversation(p_title text, p_usernames text[])
returns table(id uuid, title text, is_group boolean)
language plpgsql set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_conversation uuid;
  v_member_count integer := 0;
begin
  if v_me is null then raise exception 'Inicia sesión de nuevo.'; end if;
  if length(trim(coalesce(p_title,''))) < 2 then raise exception 'Escribe un nombre para el grupo.'; end if;
  if coalesce(array_length(p_usernames,1),0) < 2 then
    raise exception 'Añade al menos dos contactos aceptados, además de tu cuenta.';
  end if;
  if exists (select 1 from unnest(p_usernames) n group by lower(trim(both '@' from trim(n))) having count(*) > 1)
    then raise exception 'Has repetido un usuario del grupo.'; end if;
  if exists (select 1 from unnest(p_usernames) n where lower(trim(both '@' from trim(n))) =
    (select lower(p.username) from public.profiles p where p.id = v_me))
    then raise exception 'No añadas tu propio usuario al grupo.'; end if;
  if exists (select 1 from unnest(p_usernames) n where not exists (
    select 1 from public.profiles p where lower(p.username)=lower(trim(both '@' from trim(n))) and p.is_suspended=false))
    then raise exception 'Uno o varios usuarios no existen o no pueden participar.'; end if;
  if exists (
    select 1 from public.profiles p join unnest(p_usernames) n
      on lower(p.username)=lower(trim(both '@' from trim(n)))
    where not public.is_accepted_contact(p.id)
  ) then raise exception 'Solo puedes añadir al grupo contactos que hayan aceptado tu solicitud.'; end if;
  insert into public.conversations(title,is_group,created_by) values (trim(p_title),true,v_me)
    returning conversations.id into v_conversation;
  insert into public.conversation_members(conversation_id,user_id,member_role) values (v_conversation,v_me,'owner');
  insert into public.conversation_members(conversation_id,user_id,member_role)
    select v_conversation,p.id,'member' from public.profiles p
    join unnest(p_usernames) n on lower(p.username)=lower(trim(both '@' from trim(n)))
    where p.is_suspended=false;
  get diagnostics v_member_count = row_count;
  if v_member_count <> cardinality(p_usernames) then raise exception 'No se pudieron añadir todos los miembros del grupo.'; end if;
  return query select v_conversation,trim(p_title),true;
end;
$$;
