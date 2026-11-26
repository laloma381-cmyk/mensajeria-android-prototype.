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
