create table if not exists public.contact_requests (
  id uuid primary key default gen_random_uuid(),
  requester_id uuid not null references auth.users(id) on delete cascade,
  recipient_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'pending' check (status in ('pending','accepted','declined','cancelled')),
  created_at timestamptz not null default now(),
  responded_at timestamptz,
  constraint contact_requests_not_self check (requester_id <> recipient_id),
  constraint contact_requests_pair_unique unique (requester_id, recipient_id)
);
create index if not exists contact_requests_recipient_status_idx on public.contact_requests(recipient_id,status);
create index if not exists contact_requests_requester_status_idx on public.contact_requests(requester_id,status);
alter table public.contact_requests enable row level security;
create policy "participants read contact requests" on public.contact_requests for select to authenticated
using (requester_id = (select auth.uid()) or recipient_id = (select auth.uid()));
create policy "users create own contact requests" on public.contact_requests for insert to authenticated
with check (requester_id = (select auth.uid()) and status = 'pending');

create or replace function public.is_accepted_contact(other_user uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
  select exists (
    select 1 from public.contact_requests cr
    where cr.status = 'accepted'
      and ((cr.requester_id = (select auth.uid()) and cr.recipient_id = other_user)
        or (cr.recipient_id = (select auth.uid()) and cr.requester_id = other_user))
  );
$$;
revoke all on function public.is_accepted_contact(uuid) from public, anon;
grant execute on function public.is_accepted_contact(uuid) to authenticated;

create or replace function public.search_profiles(search_text text)
returns table(id uuid, username text, display_name text, avatar_url text)
language sql stable security definer set search_path = ''
as $$
  select p.id, p.username, p.display_name, p.avatar_url
  from public.profiles p
  where auth.uid() is not null and length(trim(coalesce(search_text,''))) >= 3
    and p.is_suspended = false and p.id <> (select auth.uid())
    and (lower(coalesce(p.username,'')) = lower(trim(search_text))
      or lower(coalesce(p.display_name,'')) like '%' || lower(trim(search_text)) || '%')
  order by case when lower(coalesce(p.username,'')) = lower(trim(search_text)) then 0 else 1 end
  limit 20;
$$;
revoke all on function public.search_profiles(text) from public, anon;
grant execute on function public.search_profiles(text) to authenticated;

create or replace function public.respond_contact_request(request_id uuid, accept_request boolean)
returns boolean language plpgsql security definer set search_path = ''
as $$
declare changed integer;
begin
  if auth.uid() is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  update public.contact_requests
     set status = case when accept_request then 'accepted' else 'declined' end, responded_at = now()
   where id = request_id and recipient_id = (select auth.uid()) and status = 'pending';
  get diagnostics changed = row_count;
  return changed = 1;
end;
$$;
revoke all on function public.respond_contact_request(uuid, boolean) from public, anon;
grant execute on function public.respond_contact_request(uuid, boolean) to authenticated;

drop policy if exists "Permitir ver conversaciones" on public.conversations;
drop policy if exists "authenticated read conversations" on public.conversations;
drop policy if exists "authenticated users read all conversations" on public.conversations;
drop policy if exists "profiles readable by authenticated users" on public.profiles;
drop policy if exists "authenticated users read active stories" on public.cajuma_stories;
create policy "profiles visible to self and accepted contacts" on public.profiles
for select to authenticated using (id = (select auth.uid()) or public.is_accepted_contact(id));
create policy "stories visible to self and accepted contacts" on public.cajuma_stories
for select to authenticated using (expires_at > now() and (user_id = (select auth.uid()) or public.is_accepted_contact(user_id)));
