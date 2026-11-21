do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
     and not exists (select 1 from pg_publication_tables where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'messages') then
    alter publication supabase_realtime add table public.messages;
  end if;
end $$;

create table if not exists public.device_push_tokens (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  token text not null unique,
  device_label text not null default '',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists device_push_tokens_user_id_idx on public.device_push_tokens(user_id);
alter table public.device_push_tokens enable row level security;
create policy "users read own push tokens" on public.device_push_tokens
for select to authenticated using (user_id = (select auth.uid()));
create policy "users add own push tokens" on public.device_push_tokens
for insert to authenticated with check (user_id = (select auth.uid()));
create policy "users update own push tokens" on public.device_push_tokens
for update to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "users delete own push tokens" on public.device_push_tokens
for delete to authenticated using (user_id = (select auth.uid()));
