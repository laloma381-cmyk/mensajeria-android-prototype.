-- Realtime typing state is scoped to one conversation and expires automatically.
alter table public.cajuma_presence
  add column if not exists typing_conversation_id uuid,
  add column if not exists typing_until timestamptz;

create index if not exists cajuma_presence_typing_expiry_idx
  on public.cajuma_presence (typing_conversation_id, typing_until)
  where typing_until is not null;

comment on column public.cajuma_presence.typing_conversation_id is
  'Conversation where this user is currently typing; visible only to shared conversation members.';
comment on column public.cajuma_presence.typing_until is
  'Short expiry for the typing indicator; stale indicators disappear automatically.';
