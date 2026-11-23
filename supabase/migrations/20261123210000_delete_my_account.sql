-- Delete the authenticated user's CAJUMA account and owned Storage files.
-- The caller can delete only the account identified by auth.uid().
create or replace function public.delete_my_account()
returns void
language plpgsql
security definer
set search_path = public, auth, storage
as $$
declare
  v_user_id uuid := auth.uid();
begin
  if v_user_id is null then
    raise exception 'Authentication required';
  end if;

  delete from storage.objects
  where owner_id = v_user_id::text
    and bucket_id in ('cajuma-avatars', 'cajuma-media');

  delete from auth.users where id = v_user_id;
end;
$$;

revoke all on function public.delete_my_account() from public;
grant execute on function public.delete_my_account() to authenticated;
