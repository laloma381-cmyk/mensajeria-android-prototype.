-- CAJUMA Issue #11: keep story media private to the owner and accepted contacts.
-- Storage policies are permissive (OR-combined), so this explicitly replaces
-- the older authenticated-wide story-media read policy.
DROP POLICY IF EXISTS "CAJUMA users read story media" ON storage.objects;

CREATE POLICY "CAJUMA accepted contacts read story media"
ON storage.objects
FOR SELECT
TO authenticated
USING (
  bucket_id = 'cajuma-media'
  AND (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
  AND (storage.foldername(name))[2] = 'stories'
  AND EXISTS (
    SELECT 1
    FROM public.cajuma_stories s
    WHERE s.media_path = objects.name
      AND s.expires_at > now()
      AND (
        s.user_id = (SELECT auth.uid())
        OR public.is_accepted_contact(s.user_id)
      )
  )
);
