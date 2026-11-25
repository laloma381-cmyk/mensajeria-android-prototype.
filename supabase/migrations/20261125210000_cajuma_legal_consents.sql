-- CAJUMA: durable, user-scoped record of the first-run legal acceptance.
create table if not exists public.cajuma_legal_consents (
    user_id uuid primary key references auth.users(id) on delete cascade,
    terms_version text not null,
    privacy_version text not null,
    age_confirmed boolean not null default false check (age_confirmed = true),
    accepted_at timestamptz not null,
    app_version text not null,
    updated_at timestamptz not null default now()
);

alter table public.cajuma_legal_consents enable row level security;

drop policy if exists "Users can insert their own legal consent" on public.cajuma_legal_consents;
create policy "Users can insert their own legal consent"
on public.cajuma_legal_consents for insert
to authenticated
with check (auth.uid() = user_id);

drop policy if exists "Users can update their own legal consent" on public.cajuma_legal_consents;
create policy "Users can update their own legal consent"
on public.cajuma_legal_consents for update
to authenticated
using (auth.uid() = user_id)
with check (auth.uid() = user_id);

drop policy if exists "Users can read their own legal consent" on public.cajuma_legal_consents;
create policy "Users can read their own legal consent"
on public.cajuma_legal_consents for select
to authenticated
using (auth.uid() = user_id);

grant select, insert, update on public.cajuma_legal_consents to authenticated;
