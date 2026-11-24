-- CAJUMA Phase 1: strict contact privacy, least-privilege RPCs and private media.
-- Additive migration: preserves existing tables and conversation_members relationships.

begin;

-- The account-deletion RPC already schema-qualifies every object; pin its path too.
alter function public.delete_my_account() set search_path = '';

-- Contact requests are created only through an exact-identifier RPC. Never return
-- the target profile, UUID, or whether an account exists before acceptance.
create or replace function public.create_contact_request_by_identifier(p_identifier text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := (select auth.uid());
  v_identifier text := trim(coalesce(p_identifier, ''));
  v_target uuid;
  v_email boolean;
  v_phone text;
begin
  if v_me is null then
    raise exception 'authentication_required' using errcode = '28000';
  end if;
  if v_identifier = '' or length(v_identifier) > 320 then
    raise exception 'invalid_identifier' using errcode = '22023';
  end if;

  v_email := position('@' in v_identifier) > 1;
  if v_email then
    select p.id into v_target
    from public.profiles p
    where lower(coalesce(p.email, '')) = lower(v_identifier)
      and p.is_suspended = false
      and p.id <> v_me
    limit 1;
  elsif v_identifier ~ '^[+0-9(). -]{7,24}$' then
    v_phone := private.normalize_cajuma_phone(v_identifier);
    select p.id into v_target
    from public.profiles p
    where private.normalize_cajuma_phone(p.phone) = v_phone
      and p.is_suspended = false
      and p.id <> v_me
    limit 1;
  else
    select p.id into v_target
    from public.profiles p
    where lower(p.username) = lower(trim(both '@' from v_identifier))
      and p.is_suspended = false
      and p.id <> v_me
    limit 1;
  end if;

  if v_target is not null
     and not public.is_accepted_contact(v_target)
     and not exists (
       select 1 from public.contact_requests cr
       where cr.requester_id = v_me and cr.recipient_id = v_target
         and cr.status = 'pending'
     ) then
    insert into public.contact_requests(requester_id, recipient_id, status)
    values (v_me, v_target, 'pending')
    on conflict (requester_id, recipient_id)
    do update set status = 'pending', responded_at = null
      where public.contact_requests.status <> 'pending';
  end if;

  -- Same response for existing, missing, self, suspended and already-linked users.
  return true;
end;
$$;

-- Retain the UUID endpoint only for trusted app flows; remove its mutable
-- search_path and fully qualify all database objects.
create or replace function public.create_contact_request(p_recipient_id uuid)
returns uuid
language plpgsql
security definer
set search_path = ''
as $
declare
  v_requester uuid := (select auth.uid());
  v_id uuid;
begin
  if v_requester is null then
    raise exception 'authentication_required' using errcode = '28000';
  end if;
  if p_recipient_id is null or p_recipient_id = v_requester then
    raise exception 'invalid_recipient' using errcode = '22023';
  end if;
  if not exists (select 1 from auth.users where id = p_recipient_id) then
    raise exception 'recipient_not_found' using errcode = 'P0002';
  end if;
  if public.is_accepted_contact(p_recipient_id) then
    return null;
  end if;
  insert into public.contact_requests(requester_id, recipient_id, status)
  values (v_requester, p_recipient_id, 'pending')
  on conflict (requester_id, recipient_id)
  do update set status = 'pending', responded_at = null
    where public.contact_requests.status <> 'pending'
  returning id into v_id;
  if v_id is null then
    select id into v_id from public.contact_requests
    where requester_id = v_requester and recipient_id = p_recipient_id;
  end if;
  return v_id;
end;
$;

-- Profile lookup is now relationship-scoped. Exact unlinked identifiers are never
-- exposed as profile rows; the request RPC above performs the private resolution.
create or replace function public.search_profiles(search_text text)
returns table(id uuid, username text, display_name text, avatar_url text)
language sql
stable
security definer
set search_path = ''
as $$
  select p.id, p.username, p.display_name, p.avatar_url
  from public.profiles p
  where (select auth.uid()) is not null
    and length(trim(coalesce(search_text, ''))) >= 3
    and p.is_suspended = false
    and p.id <> (select auth.uid())
    and lower(coalesce(p.username, '')) = lower(trim(both '@' from trim(search_text)))
    and public.is_accepted_contact(p.id)
  limit 1;
$$;

create or replace function public.find_user_by_phone_or_email(p_identifier text)
returns table(id uuid, username text, display_name text, avatar_url text)
language sql
stable
security definer
set search_path = ''
as $$
  with needle as (
    select case when position('@' in trim(coalesce(p_identifier, ''))) > 0
      then lower(trim(p_identifier))
      else private.normalize_cajuma_phone(p_identifier) end as value,
      position('@' in trim(coalesce(p_identifier, ''))) > 0 as is_email
  )
  select p.id, p.username, p.display_name, p.avatar_url
  from public.profiles p cross join needle n
  where (select auth.uid()) is not null
    and p.is_suspended = false and p.id <> (select auth.uid())
    and public.is_accepted_contact(p.id)
    and ((n.is_email and lower(coalesce(p.email, '')) = n.value)
      or (not n.is_email and private.normalize_cajuma_phone(p.phone) = n.value))
  limit 1;
$$;

create or replace function public.find_user_by_phone_or_email(p_identifiers text[])
returns table(id uuid, username text, display_name text, avatar_url text, matched_identifier text)
language sql
stable
security definer
set search_path = ''
as $$
  with needles as (
    select distinct
      case when position('@' in trim(coalesce(v, ''))) > 0 then lower(trim(v))
        else private.normalize_cajuma_phone(v) end as value,
      position('@' in trim(coalesce(v, ''))) > 0 as is_email
    from unnest(coalesce(p_identifiers, array[]::text[])) as values(v)
    where nullif(trim(v), '') is not null
  )
  select p.id, p.username, p.display_name, p.avatar_url, n.value
  from needles n join public.profiles p
    on ((n.is_email and lower(coalesce(p.email, '')) = n.value)
      or (not n.is_email and private.normalize_cajuma_phone(p.phone) = n.value))
  where (select auth.uid()) is not null
    and p.is_suspended = false and p.id <> (select auth.uid())
    and public.is_accepted_contact(p.id)
  order by p.display_name limit 500;
$$;

-- Direct row updates cannot change roles or conversation ownership. The client
-- only needs to update its own read marker; conversation creation stays on RPC.
drop policy if exists "users update own membership read marker" on public.conversation_members;
revoke update on table public.conversation_members from public, anon, authenticated;
grant update (last_read_at) on table public.conversation_members to authenticated;
create policy "users update own membership read marker"
on public.conversation_members for update to authenticated
using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid()));

drop policy if exists "members update conversations" on public.conversations;
revoke update on table public.conversations from public, anon, authenticated;

-- Contact-request state transitions are exclusively handled by the recipient-only RPC.
drop policy if exists "recipient responds to contact requests" on public.contact_requests;
revoke insert, update, delete on table public.contact_requests from public, anon, authenticated;

-- Private avatars: migrate existing public URLs to stable object paths before
-- disabling public reads. Existing objects remain in the same bucket and path.
update public.profiles
set avatar_url = regexp_replace(
  avatar_url,
  '^.*?/storage/v1/object/public/cajuma-avatars/',
  ''
)
where avatar_url like '%/storage/v1/object/public/cajuma-avatars/%';

update storage.buckets set public = false where id = 'cajuma-avatars';

-- Remove duplicate/overlapping CAJUMA media policies and replace them with one
-- policy per operation, explicitly distinguishing conversation media and stories.
drop policy if exists "CAJUMA accepted contacts read story media" on storage.objects;
drop policy if exists "CAJUMA family members read media" on storage.objects;
drop policy if exists "CAJUMA family members upload media" on storage.objects;
drop policy if exists "CAJUMA owners delete own media" on storage.objects;
drop policy if exists "CAJUMA users upload own story media" on storage.objects;
drop policy if exists "members delete cajuma media objects" on storage.objects;
drop policy if exists "members read cajuma media objects" on storage.objects;
drop policy if exists "members update cajuma media objects" on storage.objects;
drop policy if exists "members upload cajuma media objects" on storage.objects;

create policy "cajuma_media_read_authorized"
on storage.objects for select to authenticated
using (
  bucket_id = 'cajuma-media'
  and (
    (
      (storage.foldername(name))[2] = 'stories'
      and exists (
        select 1 from public.cajuma_stories s
        where s.media_path = objects.name and s.expires_at > now()
          and (s.user_id = (select auth.uid()) or public.is_accepted_contact(s.user_id))
      )
    )
    or
    (
      (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
      and exists (
        select 1 from public.conversation_members cm
        where cm.conversation_id =
          case when (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
            then ((storage.foldername(name))[1])::uuid else null end
          and cm.user_id = (select auth.uid())
      )
    )
  )
);

create policy "cajuma_media_insert_authorized"
on storage.objects for insert to authenticated
with check (
  bucket_id = 'cajuma-media'
  and owner_id = (select (auth.uid())::text)
  and (
    (
      (storage.foldername(name))[2] = 'stories'
      and (storage.foldername(name))[1] = (select (auth.uid())::text)
      and (storage.foldername(name))[2] = 'stories'
    )
    or
    (
      (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
      and exists (
        select 1 from public.conversation_members cm
        where cm.conversation_id =
          case when (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
            then ((storage.foldername(name))[1])::uuid else null end
          and cm.user_id = (select auth.uid())
      )
    )
  )
);

create policy "cajuma_media_delete_own_authorized"
on storage.objects for delete to authenticated
using (
  bucket_id = 'cajuma-media'
  and owner_id = (select (auth.uid())::text)
  and (
    ((storage.foldername(name))[2] = 'stories'
      and (storage.foldername(name))[1] = (select (auth.uid())::text))
    or
    ((storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
      and exists (
        select 1 from public.conversation_members cm
        where cm.conversation_id =
          case when (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
            then ((storage.foldername(name))[1])::uuid else null end
          and cm.user_id = (select auth.uid())
      ))
  )
);

-- Avatar access is private and limited to the owner or an accepted contact.
drop policy if exists "public read cajuma avatars" on storage.objects;
drop policy if exists "users delete own cajuma avatar" on storage.objects;
drop policy if exists "users update own cajuma avatar" on storage.objects;
drop policy if exists "users upload own cajuma avatar" on storage.objects;

create policy "cajuma_avatars_read_owner_or_contact"
on storage.objects for select to authenticated
using (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
  and (
    (storage.foldername(name))[1] = (select (auth.uid())::text)
    or public.is_admin()
    or public.is_accepted_contact(
      case when (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}

create policy "cajuma_avatars_insert_owner"
on storage.objects for insert to authenticated
with check (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
  and owner_id = (select (auth.uid())::text)
);

create policy "cajuma_avatars_update_owner"
on storage.objects for update to authenticated
using (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
)
with check (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
  and owner_id = (select (auth.uid())::text)
);

create policy "cajuma_avatars_delete_owner"
on storage.objects for delete to authenticated
using (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
);

-- Harden every SECURITY DEFINER function in public: remove inherited PUBLIC/anon
-- execution, then explicitly restore only the authenticated RPCs/helpers used by
-- CAJUMA's RLS and application. Trigger-only functions remain non-callable.
do $$
declare r record;
begin
  for r in
    select p.proname, oidvectortypes(p.proargtypes) as args
    from pg_proc p join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public' and p.prosecdef
  loop
    execute format('revoke all on function public.%I(%s) from public, anon, authenticated', r.proname, r.args);
  end loop;
end;
$$;

grant execute on function public.create_contact_request_by_identifier(text) to authenticated;
-- Legacy UUID-based endpoint remains safe for already-authorized app flows: it
-- accepts only a caller-supplied UUID and returns a request id, never a profile.
grant execute on function public.create_contact_request(uuid) to authenticated;
grant execute on function public.respond_contact_request(uuid, boolean) to authenticated;
grant execute on function public.list_incoming_contact_requests() to authenticated;
grant execute on function public.search_profiles(text) to authenticated;
grant execute on function public.find_user_by_phone_or_email(text) to authenticated;
grant execute on function public.find_user_by_phone_or_email(text[]) to authenticated;
grant execute on function public.is_accepted_contact(uuid) to authenticated;
grant execute on function public.is_conversation_creator(uuid) to authenticated;
grant execute on function public.is_conversation_member(uuid) to authenticated;
grant execute on function public.is_admin() to authenticated;
grant execute on function public.cajuma_create_direct_conversation(text) to authenticated;
grant execute on function public.delete_my_account() to authenticated;
grant execute on function public.admin_delete_user(uuid) to authenticated;
grant execute on function public.admin_get_reports() to authenticated;
grant execute on function public.admin_list_users() to authenticated;
grant execute on function public.admin_send_password_reset(uuid) to authenticated;
grant execute on function public.admin_toggle_user_status(uuid, boolean) to authenticated;

revoke all on function public.create_contact_request_by_identifier(text) from public, anon;
revoke all on function public.search_profiles(text) from public, anon;
revoke all on function public.find_user_by_phone_or_email(text) from public, anon;
revoke all on function public.find_user_by_phone_or_email(text[]) from public, anon;

commit;

        then ((storage.foldername(name))[1])::uuid else null end
    )
    or exists (
      select 1 from public.contact_requests cr
      where cr.requester_id = case
        when (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}

create policy "cajuma_avatars_insert_owner"
on storage.objects for insert to authenticated
with check (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
  and owner_id = (select (auth.uid())::text)
);

create policy "cajuma_avatars_update_owner"
on storage.objects for update to authenticated
using (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
)
with check (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
  and owner_id = (select (auth.uid())::text)
);

create policy "cajuma_avatars_delete_owner"
on storage.objects for delete to authenticated
using (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
);

-- Harden every SECURITY DEFINER function in public: remove inherited PUBLIC/anon
-- execution, then explicitly restore only the authenticated RPCs/helpers used by
-- CAJUMA's RLS and application. Trigger-only functions remain non-callable.
do $$
declare r record;
begin
  for r in
    select p.proname, pg_get_function_identity_arguments(p.oid) as args
    from pg_proc p join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public' and p.prosecdef
  loop
    execute format('revoke all on function public.%I(%s) from public, anon, authenticated', r.proname, r.args);
  end loop;
end;
$$;

grant execute on function public.create_contact_request_by_identifier(text) to authenticated;
-- Legacy UUID-based endpoint remains safe for already-authorized app flows: it
-- accepts only a caller-supplied UUID and returns a request id, never a profile.
grant execute on function public.create_contact_request(uuid) to authenticated;
grant execute on function public.respond_contact_request(uuid, boolean) to authenticated;
grant execute on function public.list_incoming_contact_requests() to authenticated;
grant execute on function public.search_profiles(text) to authenticated;
grant execute on function public.find_user_by_phone_or_email(text) to authenticated;
grant execute on function public.find_user_by_phone_or_email(text[]) to authenticated;
grant execute on function public.is_accepted_contact(uuid) to authenticated;
grant execute on function public.is_conversation_creator(uuid) to authenticated;
grant execute on function public.is_conversation_member(uuid) to authenticated;
grant execute on function public.is_admin() to authenticated;
grant execute on function public.cajuma_create_direct_conversation(text) to authenticated;
grant execute on function public.delete_my_account() to authenticated;
grant execute on function public.admin_delete_user(uuid) to authenticated;
grant execute on function public.admin_get_reports() to authenticated;
grant execute on function public.admin_list_users() to authenticated;
grant execute on function public.admin_send_password_reset(uuid) to authenticated;
grant execute on function public.admin_toggle_user_status(uuid, boolean) to authenticated;

revoke all on function public.create_contact_request_by_identifier(text) from public, anon;
revoke all on function public.search_profiles(text) from public, anon;
revoke all on function public.find_user_by_phone_or_email(text) from public, anon;
revoke all on function public.find_user_by_phone_or_email(text[]) from public, anon;

commit;

          then ((storage.foldername(name))[1])::uuid else null end
        and cr.recipient_id = (select auth.uid())
        and cr.status = 'pending'
    )
  )
);

create policy "cajuma_avatars_insert_owner"
on storage.objects for insert to authenticated
with check (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
  and owner_id = (select (auth.uid())::text)
);

create policy "cajuma_avatars_update_owner"
on storage.objects for update to authenticated
using (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
)
with check (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
  and owner_id = (select (auth.uid())::text)
);

create policy "cajuma_avatars_delete_owner"
on storage.objects for delete to authenticated
using (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] = (select (auth.uid())::text)
);

-- Harden every SECURITY DEFINER function in public: remove inherited PUBLIC/anon
-- execution, then explicitly restore only the authenticated RPCs/helpers used by
-- CAJUMA's RLS and application. Trigger-only functions remain non-callable.
do $$
declare r record;
begin
  for r in
    select p.proname, pg_get_function_identity_arguments(p.oid) as args
    from pg_proc p join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public' and p.prosecdef
  loop
    execute format('revoke all on function public.%I(%s) from public, anon, authenticated', r.proname, r.args);
  end loop;
end;
$$;

grant execute on function public.create_contact_request_by_identifier(text) to authenticated;
-- Legacy UUID-based endpoint remains safe for already-authorized app flows: it
-- accepts only a caller-supplied UUID and returns a request id, never a profile.
grant execute on function public.create_contact_request(uuid) to authenticated;
grant execute on function public.respond_contact_request(uuid, boolean) to authenticated;
grant execute on function public.list_incoming_contact_requests() to authenticated;
grant execute on function public.search_profiles(text) to authenticated;
grant execute on function public.find_user_by_phone_or_email(text) to authenticated;
grant execute on function public.find_user_by_phone_or_email(text[]) to authenticated;
grant execute on function public.is_accepted_contact(uuid) to authenticated;
grant execute on function public.is_conversation_creator(uuid) to authenticated;
grant execute on function public.is_conversation_member(uuid) to authenticated;
grant execute on function public.is_admin() to authenticated;
grant execute on function public.cajuma_create_direct_conversation(text) to authenticated;
grant execute on function public.delete_my_account() to authenticated;
grant execute on function public.admin_delete_user(uuid) to authenticated;
grant execute on function public.admin_get_reports() to authenticated;
grant execute on function public.admin_list_users() to authenticated;
grant execute on function public.admin_send_password_reset(uuid) to authenticated;
grant execute on function public.admin_toggle_user_status(uuid, boolean) to authenticated;

revoke all on function public.create_contact_request_by_identifier(text) from public, anon;
revoke all on function public.search_profiles(text) from public, anon;
revoke all on function public.find_user_by_phone_or_email(text) from public, anon;
revoke all on function public.find_user_by_phone_or_email(text[]) from public, anon;

commit;
