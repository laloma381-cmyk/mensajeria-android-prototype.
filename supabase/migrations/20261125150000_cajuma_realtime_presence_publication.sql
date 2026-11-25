-- Publish presence updates so the Android chat header reacts immediately.
do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
     and not exists (
       select 1 from pg_publication_tables
       where pubname = 'supabase_realtime'
         and schemaname = 'public'
         and tablename = 'cajuma_presence'
     ) then
    alter publication supabase_realtime add table public.cajuma_presence;
  end if;
end;
$$;
