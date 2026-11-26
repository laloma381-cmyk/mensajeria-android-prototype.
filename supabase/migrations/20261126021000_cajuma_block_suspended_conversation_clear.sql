-- A suspended account must not be able to invoke destructive conversation RPCs.
-- The message INSERT policy already blocks suspended users; apply the same rule
-- to the SECURITY DEFINER function that deletes messages for every participant.
create or replace function public.cajuma_clear_conversation(p_conversation_id uuid)
returns integer
language plpgsql
security definer
set search_path = ''
as $function$
declare
  deleted_count integer;
  current_user_id uuid := (select auth.uid());
begin
  if current_user_id is null then
    raise exception 'not_authenticated' using errcode = '28000';
  end if;

  if not exists (
    select 1
    from public.profiles p
    where p.id = current_user_id
      and coalesce(p.is_suspended, false) = false
  ) then
    raise exception 'account_suspended_or_unavailable' using errcode = '42501';
  end if;

  if not exists (
    select 1
    from public.conversation_members cm
    where cm.conversation_id = p_conversation_id
      and cm.user_id = current_user_id
  ) then
    raise exception 'not_conversation_member' using errcode = '42501';
  end if;

  delete from public.messages
  where conversation_id = p_conversation_id;

  get diagnostics deleted_count = row_count;
  return deleted_count;
end;
$function$;

revoke all on function public.cajuma_clear_conversation(uuid) from public, anon;
grant execute on function public.cajuma_clear_conversation(uuid) to authenticated;

-- Prevent suspended accounts from creating conversations or adding members
-- through either RPCs or direct PostgREST table writes.
drop policy if exists "authenticated create conversations" on public.conversations;
create policy "active users create conversations" on public.conversations
for insert to authenticated
with check (
  created_by = (select auth.uid())
  and exists (
    select 1 from public.profiles p
    where p.id = (select auth.uid())
      and coalesce(p.is_suspended, false) = false
  )
);

drop policy if exists "creator adds self and accepted contacts" on public.conversation_members;
create policy "active creator adds self and accepted contacts" on public.conversation_members
for insert to authenticated
with check (
  public.is_conversation_creator(conversation_id)
  and exists (
    select 1 from public.profiles p
    where p.id = (select auth.uid())
      and coalesce(p.is_suspended, false) = false
  )
  and (
    user_id = (select auth.uid())
    or public.is_accepted_contact(user_id)
  )
);

create or replace function public.cajuma_create_group_conversation(p_title text, p_usernames text[])
returns table(id uuid, title text, is_group boolean)
language plpgsql
set search_path = ''
as $function$
declare
  v_me uuid := (select auth.uid());
  v_conversation uuid;
  v_member_count integer := 0;
begin
  if v_me is null then
    raise exception 'Inicia sesión de nuevo.' using errcode = '28000';
  end if;
  if not exists (
    select 1 from public.profiles p
    where p.id = v_me and coalesce(p.is_suspended, false) = false
  ) then
    raise exception 'La cuenta no está disponible para crear conversaciones.' using errcode = '42501';
  end if;
  if length(trim(coalesce(p_title, ''))) < 2 then
    raise exception 'Escribe un nombre para el grupo.' using errcode = '22023';
  end if;
  if coalesce(array_length(p_usernames, 1), 0) < 2 then
    raise exception 'Añade al menos dos contactos aceptados, además de tu cuenta.' using errcode = '22023';
  end if;
  if exists (
    select 1 from unnest(p_usernames) n
    group by lower(trim(both '@' from trim(n)))
    having count(*) > 1
  ) then
    raise exception 'Has repetido un usuario del grupo.' using errcode = '22023';
  end if;
  if exists (
    select 1 from unnest(p_usernames) n
    where lower(trim(both '@' from trim(n))) = (
      select lower(p.username) from public.profiles p where p.id = v_me
    )
  ) then
    raise exception 'No añadas tu propio usuario al grupo.' using errcode = '22023';
  end if;
  if exists (
    select 1 from unnest(p_usernames) n
    where not exists (
      select 1 from public.profiles p
      where lower(p.username) = lower(trim(both '@' from trim(n)))
        and p.is_suspended = false
    )
  ) then
    raise exception 'Uno o varios usuarios no existen o no pueden participar.' using errcode = '22023';
  end if;
  if exists (
    select 1
    from public.profiles p
    join unnest(p_usernames) n
      on lower(p.username) = lower(trim(both '@' from trim(n)))
    where not public.is_accepted_contact(p.id)
  ) then
    raise exception 'Solo puedes añadir al grupo contactos que hayan aceptado tu solicitud.' using errcode = '42501';
  end if;

  insert into public.conversations(title, is_group, created_by)
  values (trim(p_title), true, v_me)
  returning conversations.id into v_conversation;

  insert into public.conversation_members(conversation_id, user_id, member_role)
  values (v_conversation, v_me, 'owner');

  insert into public.conversation_members(conversation_id, user_id, member_role)
  select v_conversation, p.id, 'member'
  from public.profiles p
  join unnest(p_usernames) n
    on lower(p.username) = lower(trim(both '@' from trim(n)))
  where p.is_suspended = false;

  get diagnostics v_member_count = row_count;
  if v_member_count <> cardinality(p_usernames) then
    raise exception 'No se pudieron añadir todos los miembros del grupo.' using errcode = '23514';
  end if;

  return query select v_conversation, trim(p_title), true;
end;
$function$;

