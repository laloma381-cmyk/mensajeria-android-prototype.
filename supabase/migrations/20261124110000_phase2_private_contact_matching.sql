create extension if not exists pgcrypto with schema extensions;

create table if not exists private.cajuma_contact_match_secret (
    singleton boolean primary key default true check (singleton),
    secret bytea not null
);
insert into private.cajuma_contact_match_secret(singleton, secret)
values (true, extensions.gen_random_bytes(32))
on conflict (singleton) do nothing;
revoke all on table private.cajuma_contact_match_secret from public, anon, authenticated;

create table if not exists private.cajuma_contact_match_limits (
    user_id uuid primary key references auth.users(id) on delete cascade,
    window_date date not null,
    identifiers_used integer not null default 0
);
revoke all on table private.cajuma_contact_match_limits from public, anon, authenticated;

create or replace function private.cajuma_contact_hmac(p_value text)
returns text language sql stable security definer set search_path = ''
as $function$
    select encode(extensions.hmac(convert_to(lower(trim(p_value)), 'UTF8'), s.secret, 'sha256'), 'hex')
    from private.cajuma_contact_match_secret s where s.singleton = true;
$function$;
revoke all on function private.cajuma_contact_hmac(text) from public, anon, authenticated;

create or replace function public.match_cajuma_contacts_private(p_identifiers text[])
returns table(id uuid, username text, display_name text, avatar_url text, matched_identifier text)
language plpgsql security definer set search_path = ''
as $function$
declare
    v_user uuid := (select auth.uid());
    v_count integer;
    v_size integer := coalesce(cardinality(p_identifiers), 0);
begin
    if v_user is null then raise exception 'authentication_required' using errcode = '28000'; end if;
    if v_size = 0 then return; end if;
    if v_size > 250 then raise exception 'contact_batch_too_large' using errcode = '22023'; end if;
    insert into private.cajuma_contact_match_limits(user_id, window_date, identifiers_used)
    values (v_user, current_date, v_size)
    on conflict (user_id) do update
       set window_date = current_date,
           identifiers_used = case
               when private.cajuma_contact_match_limits.window_date = current_date
               then private.cajuma_contact_match_limits.identifiers_used + excluded.identifiers_used
               else excluded.identifiers_used end
    returning identifiers_used into v_count;
    if v_count > 1000 then raise exception 'contact_match_daily_limit' using errcode = '54000'; end if;
    return query
    with needles as (
        select distinct
            case
                when position('@' in trim(v)) > 1 then lower(trim(v))
                when trim(v) ~ '^[+0-9(). -]{7,24}$' then private.normalize_cajuma_phone(trim(v))
                else null
            end as normalized
        from unnest(coalesce(p_identifiers, array[]::text[])) as values_in(v)
        where nullif(trim(v), '') is not null and length(trim(v)) <= 320
    ),
    hashed_needles as (
        select n.normalized, private.cajuma_contact_hmac(n.normalized) as value_hash
        from needles n where n.normalized is not null
    ),
    profile_identifiers as (
        select p.id, p.username, p.display_name, p.avatar_url,
               private.cajuma_contact_hmac(lower(trim(p.email))) as email_hash,
               private.cajuma_contact_hmac(private.normalize_cajuma_phone(p.phone)) as phone_hash
        from public.profiles p where p.is_suspended = false and p.id <> v_user
    )
    select pi.id, pi.username, pi.display_name, pi.avatar_url, hn.normalized
    from hashed_needles hn join profile_identifiers pi
      on hn.value_hash = pi.email_hash or hn.value_hash = pi.phone_hash
    order by pi.display_name limit 250;
end;
$function$;
revoke all on function public.match_cajuma_contacts_private(text[]) from public, anon;
grant execute on function public.match_cajuma_contacts_private(text[]) to authenticated;
