-- CAJUMA one-time VIP pass backed by verified Google Play purchases.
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
