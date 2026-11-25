-- Restore the CAJUMA owner flag using the canonical authenticated account email.
-- This is a privileged migration, not a client-side role assignment.
-- It only promotes the single owner account and never demotes or alters other administrators.
update public.profiles as p
set is_admin = true
from auth.users as u
where u.id = p.id
  and lower(trim(coalesce(u.email, ''))) = 'laloma381@gmail.com';

-- Fail visibly if the owner has no profile row: do not silently claim restoration succeeded.
do $$
begin
  if not exists (
    select 1
    from public.profiles p
    join auth.users u on u.id = p.id
    where lower(trim(coalesce(u.email, ''))) = 'laloma381@gmail.com'
      and p.is_admin = true
  ) then
    raise exception 'CAJUMA owner profile not found or owner flag could not be restored for laloma381@gmail.com';
  end if;
end;
$$;
