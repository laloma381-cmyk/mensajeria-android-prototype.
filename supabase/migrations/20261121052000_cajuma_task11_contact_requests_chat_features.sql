-- Mirrors the production Supabase migration applied for CAJUMA task #11.
-- Idempotent and non-destructive: no existing rows are removed.
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS reply_to_id uuid NULL;
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='messages_reply_to_id_fkey' AND conrelid='public.messages'::regclass) THEN
    ALTER TABLE public.messages ADD CONSTRAINT messages_reply_to_id_fkey FOREIGN KEY (reply_to_id) REFERENCES public.messages(id) ON DELETE SET NULL;
  END IF;
END $$;
ALTER TABLE public.messages DROP CONSTRAINT IF EXISTS messages_message_type_check;
ALTER TABLE public.messages ADD CONSTRAINT messages_message_type_check CHECK (message_type = ANY (ARRAY['text'::text,'system'::text,'audio'::text]));
CREATE INDEX IF NOT EXISTS messages_reply_to_id_idx ON public.messages(reply_to_id);
DROP POLICY IF EXISTS "users create own contact requests" ON public.contact_requests;
DROP POLICY IF EXISTS "participants read contact requests" ON public.contact_requests;
CREATE POLICY "participants read contact requests" ON public.contact_requests FOR SELECT TO authenticated USING (requester_id=(SELECT auth.uid()) OR recipient_id=(SELECT auth.uid()));
CREATE OR REPLACE FUNCTION public.create_contact_request(p_recipient_id uuid) RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER SET search_path=public,auth AS $$
DECLARE v_requester uuid:=auth.uid(); v_id uuid;
BEGIN
 IF v_requester IS NULL THEN RAISE EXCEPTION 'authentication_required' USING ERRCODE='28000'; END IF;
 IF p_recipient_id IS NULL OR p_recipient_id=v_requester THEN RAISE EXCEPTION 'invalid_recipient' USING ERRCODE='22023'; END IF;
 IF NOT EXISTS(SELECT 1 FROM auth.users WHERE id=p_recipient_id) THEN RAISE EXCEPTION 'recipient_not_found' USING ERRCODE='P0002'; END IF;
 INSERT INTO public.contact_requests(requester_id,recipient_id,status) VALUES(v_requester,p_recipient_id,'pending')
 ON CONFLICT(requester_id,recipient_id) DO UPDATE SET status='pending',responded_at=NULL
 WHERE public.contact_requests.status<>'pending' RETURNING id INTO v_id;
 IF v_id IS NULL THEN SELECT id INTO v_id FROM public.contact_requests WHERE requester_id=v_requester AND recipient_id=p_recipient_id; END IF;
 RETURN v_id;
END $$;
REVOKE ALL ON FUNCTION public.create_contact_request(uuid) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.create_contact_request(uuid) TO authenticated;
GRANT SELECT ON public.contact_requests TO authenticated;
DROP POLICY IF EXISTS "recipient responds to contact requests" ON public.contact_requests;
CREATE POLICY "recipient responds to contact requests" ON public.contact_requests FOR UPDATE TO authenticated
USING(recipient_id=(SELECT auth.uid()) AND status='pending')
WITH CHECK(recipient_id=(SELECT auth.uid()) AND status IN ('accepted','declined'));
