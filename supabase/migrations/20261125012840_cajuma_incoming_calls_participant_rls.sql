-- Incoming calls: explicit terminal states and participant-scoped access.
-- Idempotent: safe to re-run against the existing CAJUMA schema.
alter table public.calls drop constraint if exists calls_call_status_check;
alter table public.calls add constraint calls_call_status_check
  check (call_status in ('ringing','accepted','rejected','active','ended','missed','cancelled'));
alter table public.calls enable row level security;
alter table public.call_participants enable row level security;

drop policy if exists "members read calls" on public.calls;
drop policy if exists "call creator updates call" on public.calls;
drop policy if exists "members start calls" on public.calls;

create policy "participants read calls"
on public.calls for select to authenticated
using (
  created_by = (select auth.uid())
  or exists (select 1 from public.call_participants cp
             where cp.call_id = calls.id and cp.user_id = (select auth.uid()))
);
create policy "conversation members start calls"
on public.calls for insert to authenticated
with check (created_by = (select auth.uid())
            and public.is_conversation_member(conversation_id));
create policy "participants update call lifecycle"
on public.calls for update to authenticated
using (created_by = (select auth.uid())
       or exists (select 1 from public.call_participants cp
                  where cp.call_id = calls.id and cp.user_id = (select auth.uid())))
with check (created_by = (select auth.uid())
            or exists (select 1 from public.call_participants cp
                       where cp.call_id = calls.id and cp.user_id = (select auth.uid())));

drop policy if exists "call participants visible to conversation members" on public.call_participants;
drop policy if exists "members invite call participants" on public.call_participants;
drop policy if exists "participants update own call status" on public.call_participants;

create policy "users read own call participant row"
on public.call_participants for select to authenticated
using (user_id = (select auth.uid()));
create policy "caller invites conversation participants"
on public.call_participants for insert to authenticated
with check (
  exists (select 1
          from public.calls c
          join public.conversation_members cm on cm.conversation_id = c.conversation_id
          where c.id = call_participants.call_id
            and c.created_by = (select auth.uid())
            and cm.user_id = call_participants.user_id)
);
create policy "invited user updates own participant state"
on public.call_participants for update to authenticated
using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid()));
