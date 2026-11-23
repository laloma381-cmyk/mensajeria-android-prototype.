create schema if not exists private;

alter table public.profiles
  add column if not exists email text,
  add column if not exists phone text;

create or replace function private.normalize_cajuma_phone(p_phone text)
returns text
language plpgsql
immutable
set search_path = ''
as $$
declare
  v text;
  digits text;
begin
  v := trim(coalesce(p_phone, ''));
  if v = '' then return null; end if;
  digits := regexp_replace(v, '[^0-9]', '', 'g');
  if digits = '' then return null; end if;
  if left(v, 2) = '00' then
    return '+' || substring(digits from 3);
  elsif left(v, 1) = '+' then
    return '+' || digits;
  elsif length(digits) = 9 then
    return '+34' || digits;
  elsif length(digits) = 11 and left(digits, 2) = '34' then
    return '+' || digits;
  else
    return '+' || digits;
  end if;
end;
$$;

revoke all on function private.normalize_cajuma_phone(text) from public, anon, authenticated;

update public.profiles p
set email = lower(nullif(trim(u.email), '')),
    phone = coalesce(
      nullif(trim(p.phone), ''),
      private.normalize_cajuma_phone(u.raw_user_meta_data ->> 'phone')
    ),
    updated_at = now()
from auth.users u
where u.id = p.id
  and (
    p.email is distinct from lower(nullif(trim(u.email), ''))
    or (nullif(trim(p.phone), '') is null and nullif(trim(u.raw_user_meta_data ->> 'phone'), '') is not null)
  );

create index if not exists profiles_email_lower_idx
  on public.profiles (lower(email)) where email is not null;
create index if not exists profiles_phone_normalized_idx
  on public.profiles (private.normalize_cajuma_phone(phone)) where phone is not null;

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.profiles(id, username, display_name, email, phone)
  values (
    new.id,
    nullif(lower(regexp_replace(coalesce(new.raw_user_meta_data->>'username',''), '[^a-zA-Z0-9_]', '', 'g')),''),
    coalesce(nullif(new.raw_user_meta_data->>'display_name',''), split_part(coalesce(new.email,''),'@',1)),
    lower(nullif(trim(new.email), '')),
    private.normalize_cajuma_phone(new.raw_user_meta_data->>'phone')
  )
  on conflict (id) do update
  set display_name = coalesce(nullif(public.profiles.display_name,''), excluded.display_name),
      email = excluded.email,
      phone = coalesce(nullif(public.profiles.phone,''), excluded.phone);
  return new;
end;
$$;

create or replace function private.sync_cajuma_auth_email()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  update public.profiles
     set email = lower(nullif(trim(new.email), '')),
         updated_at = now()
   where id = new.id;
  return new;
end;
$$;

drop trigger if exists cajuma_sync_auth_email on auth.users;
create trigger cajuma_sync_auth_email
after update of email on auth.users
for each row
when (old.email is distinct from new.email)
execute function private.sync_cajuma_auth_email();

create or replace function public.find_user_by_phone_or_email(p_identifier text)
returns table(id uuid, username text, display_name text, avatar_url text)
language sql
stable
security definer
set search_path = ''
as $$
  with needle as (
    select case
      when position('@' in trim(coalesce(p_identifier,''))) > 0
        then lower(trim(p_identifier))
      else private.normalize_cajuma_phone(p_identifier)
    end as value,
    position('@' in trim(coalesce(p_identifier,''))) > 0 as is_email
  )
  select p.id, p.username, p.display_name, p.avatar_url
  from public.profiles p
  cross join needle n
  where (select auth.uid()) is not null
    and p.is_suspended = false
    and p.id <> (select auth.uid())
    and n.value is not null
    and (
      (n.is_email and lower(coalesce(p.email,'')) = n.value)
      or
      (not n.is_email and private.normalize_cajuma_phone(p.phone) = n.value)
    )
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
      case
        when position('@' in trim(coalesce(v,''))) > 0 then lower(trim(v))
        else private.normalize_cajuma_phone(v)
      end as value,
      position('@' in trim(coalesce(v,''))) > 0 as is_email
    from unnest(coalesce(p_identifiers, array[]::text[])) as values(v)
    where nullif(trim(v), '') is not null
  )
  select p.id, p.username, p.display_name, p.avatar_url, n.value
  from needles n
  join public.profiles p
    on (
      (n.is_email and lower(coalesce(p.email,'')) = n.value)
      or
      (not n.is_email and private.normalize_cajuma_phone(p.phone) = n.value)
    )
  where (select auth.uid()) is not null
    and p.is_suspended = false
    and p.id <> (select auth.uid())
  order by p.display_name
  limit 500;
$$;

revoke all on function public.find_user_by_phone_or_email(text) from public, anon;
revoke all on function public.find_user_by_phone_or_email(text[]) from public, anon;
grant execute on function public.find_user_by_phone_or_email(text) to authenticated;
grant execute on function public.find_user_by_phone_or_email(text[]) to authenticated;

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
    and length(trim(coalesce(search_text,''))) >= 3
    and p.is_suspended = false
    and p.id <> (select auth.uid())
    and lower(coalesce(p.username,'')) = lower(trim(both '@' from trim(search_text)))
  limit 1;
$$;

revoke all on function public.search_profiles(text) from public, anon;
grant execute on function public.search_profiles(text) to authenticated;
