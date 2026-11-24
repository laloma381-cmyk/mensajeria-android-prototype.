-- CAJUMA Phase 1: strict contact privacy and private avatar storage.
-- Schema-verified against the live CAJUMA project. Existing chat/media policies,
-- conversation creation RPCs, admin RPCs and Android signing configuration are preserved.

begin;

create or replace function public.create_contact_request_by_identifier(p_identifier text)
returns boolean language plpgsql security definer set search_path = ''
as $function$
declare
  v_me uuid := (select auth.uid());
  v_identifier text := trim(coalesce(p_identifier, ''));
  v_target uuid;
  v_phone text;
begin
  if v_me is null then raise exception 'authentication_required' using errcode = '28000'; end if;
  if v_identifier = '' or length(v_identifier) > 320 then
    raise exception 'invalid_identifier' using errcode = '22023';
  end if;
  if position('@' in v_identifier) > 1 then
    select p.id into v_target from public.profiles p
    where lower(coalesce(p.email, '')) = lower(v_identifier)
      and p.is_suspended = false and p.id <> v_me limit 1;
  elsif v_identifier ~ '^[+0-9(). -]{7,24}$' then
    v_phone := private.normalize_cajuma_phone(v_identifier);
    select p.id into v_target from public.profiles p
    where private.normalize_cajuma_phone(p.phone) = v_phone
      and p.is_suspended = false and p.id <> v_me limit 1;
  else
    select p.id into v_target from public.profiles p
    where lower(coalesce(p.username, '')) = lower(trim(both '@' from v_identifier))
      and p.is_suspended = false and p.id <> v_me limit 1;
  end if;
  if v_target is not null and not public.is_accepted_contact(v_target)
     and not exists (select 1 from public.contact_requests cr
       where cr.requester_id = v_me and cr.recipient_id = v_target and cr.status = 'pending') then
    insert into public.contact_requests(requester_id, recipient_id, status)
    values (v_me, v_target, 'pending')
    on conflict (requester_id, recipient_id)
    do update set status = 'pending', responded_at = null
    where public.contact_requests.status <> 'pending';
  end if;
  return true;
end;
$function$;

create or replace function public.create_contact_request(p_recipient_id uuid)
returns uuid language plpgsql security definer set search_path = ''
as $function$
declare
  v_requester uuid := (select auth.uid());
  v_id uuid;
begin
  if v_requester is null then raise exception 'authentication_required' using errcode = '28000'; end if;
  if p_recipient_id is null or p_recipient_id = v_requester then
    raise exception 'invalid_recipient' using errcode = '22023';
  end if;
  if not exists (select 1 from auth.users u where u.id = p_recipient_id) then
    raise exception 'recipient_not_found' using errcode = 'P0002';
  end if;
  if public.is_accepted_contact(p_recipient_id) then return null; end if;
  insert into public.contact_requests(requester_id, recipient_id, status)
  values (v_requester, p_recipient_id, 'pending')
  on conflict (requester_id, recipient_id)
  do update set status = 'pending', responded_at = null
  where public.contact_requests.status <> 'pending'
  returning id into v_id;
  if v_id is null then
    select cr.id into v_id from public.contact_requests cr
    where cr.requester_id = v_requester and cr.recipient_id = p_recipient_id;
  end if;
  return v_id;
end;
$function$;

create or replace function public.search_profiles(search_text text)
returns table(id uuid, username text, display_name text, avatar_url text)
language sql stable security definer set search_path = ''
as $function$
  select p.id, p.username, p.display_name, p.avatar_url
  from public.profiles p
  where (select auth.uid()) is not null
    and length(trim(coalesce(search_text, ''))) >= 3
    and p.is_suspended = false and p.id <> (select auth.uid())
    and lower(coalesce(p.username, '')) = lower(trim(both '@' from trim(search_text)))
    and public.is_accepted_contact(p.id)
  limit 1;
$function$;

create or replace function public.find_user_by_phone_or_email(p_identifier text)
returns table(id uuid, username text, display_name text, avatar_url text)
language sql stable security definer set search_path = ''
as $function$
  with needle as (
    select case when position('@' in trim(coalesce(p_identifier, ''))) > 0
      then lower(trim(p_identifier)) else private.normalize_cajuma_phone(p_identifier) end as value,
      position('@' in trim(coalesce(p_identifier, ''))) > 0 as is_email
  )
  select p.id, p.username, p.display_name, p.avatar_url
  from public.profiles p cross join needle n
  where (select auth.uid()) is not null and n.value is not null
    and p.is_suspended = false and p.id <> (select auth.uid())
    and public.is_accepted_contact(p.id)
    and ((n.is_email and lower(coalesce(p.email, '')) = n.value)
      or (not n.is_email and private.normalize_cajuma_phone(p.phone) = n.value))
  limit 1;
$function$;

create or replace function public.find_user_by_phone_or_email(p_identifiers text[])
returns table(id uuid, username text, display_name text, avatar_url text, matched_identifier text)
language sql stable security definer set search_path = ''
as $function$
  with needles as (
    select distinct
      case when position('@' in trim(coalesce(v, ''))) > 0 then lower(trim(v))
        else private.normalize_cajuma_phone(v) end as value,
      position('@' in trim(coalesce(v, ''))) > 0 as is_email
    from unnest(coalesce(p_identifiers, array[]::text[])) as input_values(v)
    where nullif(trim(v), '') is not null
  )
  select p.id, p.username, p.display_name, p.avatar_url, n.value
  from needles n join public.profiles p
    on ((n.is_email and lower(coalesce(p.email, '')) = n.value)
      or (not n.is_email and private.normalize_cajuma_phone(p.phone) = n.value))
  where (select auth.uid()) is not null and p.is_suspended = false
    and p.id <> (select auth.uid()) and public.is_accepted_contact(p.id)
  order by p.display_name limit 500;
$function$;

-- The Android client only PATCHes last_read_at on its own membership row.
revoke update on table public.conversation_members from public, anon, authenticated;
grant update (last_read_at) on table public.conversation_members to authenticated;

-- Preserve existing conversations UPDATE and contact-request policies/grants.
-- Preserve every cajuma-media policy for chat media, stories and their lifecycle.
update public.profiles
set avatar_url = regexp_replace(avatar_url,
  '^.*?/storage/v1/object/public/cajuma-avatars/', '')
where avatar_url like '%/storage/v1/object/public/cajuma-avatars/%';
update storage.buckets set public = false where id = 'cajuma-avatars';

drop policy if exists "public read cajuma avatars" on storage.objects;
drop policy if exists "cajuma_avatars_read_owner_or_contact" on storage.objects;
create policy "cajuma_avatars_read_owner_or_contact"
on storage.objects for select to authenticated
using (
  bucket_id = 'cajuma-avatars'
  and (storage.foldername(name))[1] ~*
    '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
  and (
    (storage.foldername(name))[1] = (select (auth.uid())::text)
    or public.is_admin()
    or public.is_accepted_contact(((storage.foldername(name))[1])::uuid)
    or exists (select 1 from public.contact_requests cr
      where cr.requester_id = ((storage.foldername(name))[1])::uuid
        and cr.recipient_id = (select auth.uid()) and cr.status = 'pending')
  )
);

-- Existing owner-only avatar INSERT/UPDATE/DELETE policies remain unchanged.
grant execute on function public.create_contact_request_by_identifier(text) to authenticated;
revoke all on function public.create_contact_request_by_identifier(text) from public, anon;

commit;
