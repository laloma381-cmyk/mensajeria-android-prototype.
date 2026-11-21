create table if not exists public.family_memory_likes (
  target_type text not null check (target_type in ('story', 'media')),
  target_id uuid not null,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (target_type, target_id, user_id)
);
create index if not exists family_memory_likes_target_idx on public.family_memory_likes (target_type, target_id);
alter table public.family_memory_likes enable row level security;
drop policy if exists "family can read visible memory likes" on public.family_memory_likes;
create policy "family can read visible memory likes" on public.family_memory_likes for select to authenticated
using (
 (target_type='story' and exists (select 1 from public.cajuma_stories s where s.id=target_id and s.expires_at>now()))
 or
 (target_type='media' and exists (select 1 from public.conversation_media m where m.id=target_id and public.is_conversation_member(m.conversation_id)))
);
drop policy if exists "users add own memory likes" on public.family_memory_likes;
create policy "users add own memory likes" on public.family_memory_likes for insert to authenticated
with check (user_id=auth.uid() and (
 (target_type='story' and exists (select 1 from public.cajuma_stories s where s.id=target_id and s.expires_at>now()))
 or
 (target_type='media' and exists (select 1 from public.conversation_media m where m.id=target_id and public.is_conversation_member(m.conversation_id)))
));
drop policy if exists "users remove own memory likes" on public.family_memory_likes;
create policy "users remove own memory likes" on public.family_memory_likes for delete to authenticated using (user_id=auth.uid());
grant select, insert, delete on public.family_memory_likes to authenticated;
