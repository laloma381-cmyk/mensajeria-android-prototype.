create or replace function public.search_profiles(search_text text)
returns table(id uuid, username text, display_name text, avatar_url text)
language sql stable security definer set search_path = ''
as $$
  select p.id, p.username, p.display_name, p.avatar_url
  from public.profiles p join auth.users u on u.id = p.id
  where auth.uid() is not null and length(trim(coalesce(search_text,''))) >= 3
    and p.is_suspended = false and p.id <> (select auth.uid())
    and (lower(coalesce(p.username,'')) = lower(trim(search_text))
      or lower(coalesce(p.display_name,'')) like '%' || lower(trim(search_text)) || '%'
      or lower(coalesce(u.email,'')) = lower(trim(search_text)))
  order by case when lower(coalesce(p.username,'')) = lower(trim(search_text))
      or lower(coalesce(u.email,'')) = lower(trim(search_text)) then 0 else 1 end
  limit 20;
$$;
revoke all on function public.search_profiles(text) from public, anon;
grant execute on function public.search_profiles(text) to authenticated;
