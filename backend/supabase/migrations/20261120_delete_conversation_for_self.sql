-- CAJUMA: allow each member to remove a conversation from their own chat list.
-- This does NOT delete messages or remove other participants.
alter table public.conversation_members enable row level security;
drop policy if exists "users remove own conversation membership" on public.conversation_members;
create policy "users remove own conversation membership"
  on public.conversation_members
  for delete to authenticated
  using (user_id = auth.uid());
grant delete on public.conversation_members to authenticated;
