-- Restrict automatic VIP activation to the single CAJUMA VIP product.
create or replace function public.apply_cajuma_vip_purchase()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if new.otorgado_por_admin = false
     and exists (
       select 1
         from public.store_products sp
        where sp.id = new.product_id
          and sp.google_play_product_id = 'cajuma_vip_pass'
          and sp.activo = true
     ) then
    update public.profiles
       set is_vip = true, updated_at = now()
     where id = new.user_id;
  end if;
  return new;
end;
$$;

revoke all on function public.apply_cajuma_vip_purchase() from public, anon, authenticated;
