-- CAJUMA one-time VIP pass backed by verified Google Play purchases.
-- Define the catalog and purchase ledger here so a fresh Supabase project can
-- apply this migration without relying on tables created manually in the dashboard.
create table if not exists public.store_products (
  id uuid primary key default gen_random_uuid(),
  google_play_product_id text not null unique,
  nombre text not null,
  descripcion text not null default '',
  categoria text not null default 'extras',
  precio_texto text not null default '',
  activo boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.user_purchases (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  product_id uuid not null references public.store_products(id) on delete restrict,
  purchase_token text not null unique,
  fecha_compra timestamptz not null default now(),
  otorgado_por_admin boolean not null default false,
  created_at timestamptz not null default now(),
  unique (user_id, product_id)
);

alter table public.store_products enable row level security;
alter table public.user_purchases enable row level security;

-- Only the trusted Edge Function (service_role) reads/writes the purchase
-- ledger. The Android client receives the entitlement through profiles.is_vip.
revoke all on table public.store_products from public, anon, authenticated;
revoke all on table public.user_purchases from public, anon, authenticated;
grant all on table public.store_products to service_role;
grant all on table public.user_purchases to service_role;

-- The Edge Function verifies the token with Google Play before inserting user_purchases.
insert into public.store_products
  (google_play_product_id, nombre, descripcion, categoria, precio_texto, activo)
values
  ('cajuma_vip_pass', 'Pase VIP CAJUMA',
   'Desbloqueo VIP permanente mediante un único pago. Sin suscripción.',
   'extras', '3,00 € · pago único', true)
on conflict (google_play_product_id) do update
set nombre = excluded.nombre,
    descripcion = excluded.descripcion,
    categoria = excluded.categoria,
    precio_texto = excluded.precio_texto,
    activo = true,
    updated_at = now();

create or replace function public.apply_cajuma_vip_purchase()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if new.otorgado_por_admin = false then
    update public.profiles
       set is_vip = true, updated_at = now()
     where id = new.user_id;
  end if;
  return new;
end;
$$;

drop trigger if exists cajuma_vip_purchase_entitlement on public.user_purchases;
create trigger cajuma_vip_purchase_entitlement
after insert on public.user_purchases
for each row execute function public.apply_cajuma_vip_purchase();

revoke all on function public.apply_cajuma_vip_purchase() from public, anon, authenticated;
