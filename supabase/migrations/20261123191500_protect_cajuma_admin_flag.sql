-- Prevent normal users from promoting themselves by editing profiles.is_admin.
drop policy if exists "users update own profile" on public.profiles;
create policy "users update own non-admin profile" on public.profiles
for update to authenticated
using (id = (select auth.uid()) and is_admin = false)
with check (id = (select auth.uid()) and role = 'user' and is_suspended = false and is_admin = false);

create policy "owner update own admin profile" on public.profiles
for update to authenticated
using (id = (select auth.uid()) and is_admin = true)
with check (id = (select auth.uid()) and is_admin = true and role = 'user' and is_suspended = false);
