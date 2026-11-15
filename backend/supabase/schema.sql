ALTER TABLE public.reports
ADD COLUMN IF NOT EXISTS status text NOT NULL DEFAULT 'open';

CREATE INDEX IF NOT EXISTS reports_status_created_idx
ON public.reports(status, created_at DESC);
