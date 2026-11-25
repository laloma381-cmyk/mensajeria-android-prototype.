-- Idempotently restore the CAJUMA owner account and unify admin checks.
-- Only the exact authenticated owner email is promoted; no other profile is changed.
UPDATE public.profiles AS p
SET is_admin = TRUE,
    role = 'admin'
FROM auth.users AS u
WHERE u.id = p.id
  AND lower(trim(coalesce(u.email, ''))) = 'laloma381@gmail.com';

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
    FROM public.profiles AS p
    JOIN auth.users AS u ON u.id = p.id
    WHERE lower(trim(coalesce(u.email, ''))) = 'laloma381@gmail.com'
      AND p.is_admin IS TRUE
      AND p.role = 'admin'
  ) THEN
    RAISE EXCEPTION 'Owner profile not found or admin role could not be restored for laloma381@gmail.com';
  END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
  SELECT EXISTS (
    SELECT 1
    FROM public.profiles AS p
    WHERE p.id = auth.uid()
      AND (coalesce(p.is_admin, false) OR p.role = 'admin')
  );
$function$;
