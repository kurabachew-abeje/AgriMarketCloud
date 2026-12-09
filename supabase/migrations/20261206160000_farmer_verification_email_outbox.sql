-- Durable, server-side email notifications for Farmer verification decisions.
-- Email failure/retries are independent from the atomic review-and-role RPC.

BEGIN;

CREATE EXTENSION IF NOT EXISTS pg_cron WITH SCHEMA pg_catalog;
CREATE EXTENSION IF NOT EXISTS pg_net WITH SCHEMA extensions;
CREATE EXTENSION IF NOT EXISTS supabase_vault WITH SCHEMA vault;

CREATE TABLE IF NOT EXISTS public.farmer_verification_email_outbox (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    submission_id UUID NOT NULL UNIQUE
        REFERENCES public.farmer_verification_submissions(id) ON DELETE RESTRICT,
    farmer_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    recipient_email TEXT NOT NULL,
    applicant_name TEXT NOT NULL,
    decision TEXT NOT NULL CHECK (decision IN ('approved', 'rejected', 'document_correction_required')),
    review_reason TEXT,
    status TEXT NOT NULL DEFAULT 'pending'
        CHECK (status IN ('pending', 'sending', 'sent', 'failed')),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts BETWEEN 0 AND 8),
    available_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    locked_at TIMESTAMPTZ,
    claim_token UUID,
    accepted_at TIMESTAMPTZ,
    provider_message_id TEXT,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT farmer_verification_email_reason_required CHECK (
        decision = 'approved' OR NULLIF(BTRIM(review_reason), '') IS NOT NULL
    )
);

-- Upgrade an outbox created before claim tokens were introduced. Preserve
-- decision data, retry counts, and active lease timestamps. A sending row
-- without a lease timestamp cannot be safely classified as active or stale,
-- so stop and require an operator to inspect it rather than requeueing it.
ALTER TABLE public.farmer_verification_email_outbox
    ADD COLUMN IF NOT EXISTS claim_token UUID;

DO $claim_state_preflight$
DECLARE
    v_unleased_sending_count BIGINT;
BEGIN
    SELECT COUNT(*)
      INTO v_unleased_sending_count
      FROM public.farmer_verification_email_outbox
     WHERE status = 'sending'
       AND locked_at IS NULL;

    IF v_unleased_sending_count > 0 THEN
        RAISE EXCEPTION
            'Cannot upgrade Farmer verification email outbox: % sending row(s) have no locked_at timestamp; inspect these rows before retrying the migration.',
            v_unleased_sending_count;
    END IF;
END;
$claim_state_preflight$;

-- Existing leased jobs receive a fresh token. An older worker cannot finish
-- them through the new RPC; normal ten-minute lease recovery will reclaim them.
UPDATE public.farmer_verification_email_outbox
   SET claim_token = gen_random_uuid()
 WHERE status = 'sending'
   AND claim_token IS NULL;

-- Non-sending rows must not retain lease metadata. Their decision and retry
-- fields are preserved, so pending email decisions remain queued.
UPDATE public.farmer_verification_email_outbox
   SET locked_at = NULL,
       claim_token = NULL
 WHERE status <> 'sending'
   AND (locked_at IS NOT NULL OR claim_token IS NOT NULL);

ALTER TABLE public.farmer_verification_email_outbox
    DROP CONSTRAINT IF EXISTS farmer_verification_email_claim_state_check;
ALTER TABLE public.farmer_verification_email_outbox
    ADD CONSTRAINT farmer_verification_email_claim_state_check CHECK (
        (status = 'sending' AND locked_at IS NOT NULL AND claim_token IS NOT NULL)
        OR (status <> 'sending' AND locked_at IS NULL AND claim_token IS NULL)
    );

CREATE INDEX IF NOT EXISTS farmer_verification_email_outbox_ready_idx
    ON public.farmer_verification_email_outbox (available_at, created_at)
    WHERE status IN ('pending', 'sending');

ALTER TABLE public.farmer_verification_email_outbox ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.farmer_verification_email_outbox
    FROM PUBLIC, anon, authenticated, service_role;

CREATE OR REPLACE FUNCTION public.enqueue_farmer_verification_decision_email()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF OLD.status IS DISTINCT FROM NEW.status
       AND NEW.status IN ('approved', 'rejected', 'document_correction_required') THEN
        INSERT INTO public.farmer_verification_email_outbox (
            submission_id,
            farmer_id,
            recipient_email,
            applicant_name,
            decision,
            review_reason
        )
        SELECT NEW.id,
               NEW.farmer_id,
               p.email,
               p.display_name,
               NEW.status,
               NEW.review_reason
          FROM public.profiles AS p
         WHERE p.id = NEW.farmer_id
        ON CONFLICT (submission_id) DO NOTHING;
    END IF;
    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.enqueue_farmer_verification_decision_email()
    FROM PUBLIC, anon, authenticated, service_role;

DROP TRIGGER IF EXISTS farmer_verification_decision_email_outbox
    ON public.farmer_verification_submissions;
CREATE TRIGGER farmer_verification_decision_email_outbox
AFTER UPDATE OF status ON public.farmer_verification_submissions
FOR EACH ROW
EXECUTE FUNCTION public.enqueue_farmer_verification_decision_email();

-- Drop the prior same-input-signature function before changing its TABLE
-- return shape. Do not CASCADE: an unexpected database dependency must abort
-- this transaction rather than removing unrelated objects.
DROP FUNCTION IF EXISTS public.claim_farmer_verification_email_batch(INTEGER);

CREATE FUNCTION public.claim_farmer_verification_email_batch(p_limit INTEGER DEFAULT 1)
RETURNS TABLE (
    outbox_id UUID,
    submission_id UUID,
    recipient_email TEXT,
    applicant_name TEXT,
    decision TEXT,
    review_reason TEXT,
    attempts INTEGER,
    claim_token UUID
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    UPDATE public.farmer_verification_email_outbox AS o
       SET status = 'failed',
           locked_at = NULL,
           claim_token = NULL,
           last_error = 'Retry limit exceeded after worker interruption.'
     WHERE o.status = 'sending'
       AND o.locked_at < NOW() - INTERVAL '10 minutes'
       AND o.attempts >= 8;

    RETURN QUERY
    WITH picked AS (
        SELECT o.id
          FROM public.farmer_verification_email_outbox AS o
         WHERE (
                 (o.status = 'pending' AND o.available_at <= NOW())
                 OR (o.status = 'sending' AND o.locked_at < NOW() - INTERVAL '10 minutes' AND o.attempts < 8)
               )
         ORDER BY o.available_at, o.created_at
         FOR UPDATE OF o SKIP LOCKED
         LIMIT LEAST(GREATEST(COALESCE(p_limit, 1), 1), 1)
    ), claimed AS (
        UPDATE public.farmer_verification_email_outbox AS o
           SET status = 'sending',
               attempts = o.attempts + 1,
               locked_at = NOW(),
               claim_token = gen_random_uuid()
          FROM picked
         WHERE o.id = picked.id
        RETURNING o.id, o.submission_id, o.recipient_email, o.applicant_name,
                  o.decision, o.review_reason, o.attempts, o.claim_token
    )
    SELECT c.id, c.submission_id, c.recipient_email, c.applicant_name,
           c.decision, c.review_reason, c.attempts, c.claim_token
      FROM claimed AS c
     ORDER BY c.attempts, c.id;
END;
$function$;

-- Remove the old five-argument overload, which does not require a claim token.
-- No CASCADE is used; unexpected dependencies safely stop the migration.
DROP FUNCTION IF EXISTS public.finish_farmer_verification_email_delivery(UUID, BOOLEAN, BOOLEAN, TEXT, TEXT);

CREATE OR REPLACE FUNCTION public.finish_farmer_verification_email_delivery(
    p_outbox_id UUID,
    p_claim_token UUID,
    p_success BOOLEAN,
    p_retryable BOOLEAN,
    p_provider_message_id TEXT DEFAULT NULL,
    p_error TEXT DEFAULT NULL
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    UPDATE public.farmer_verification_email_outbox AS o
       SET status = CASE
               WHEN p_success IS TRUE THEN 'sent'
               WHEN p_retryable IS TRUE AND o.attempts < 8 THEN 'pending'
               ELSE 'failed'
           END,
           available_at = CASE
               WHEN p_success IS TRUE OR p_retryable IS NOT TRUE OR o.attempts >= 8 THEN o.available_at
               ELSE NOW() + make_interval(mins => LEAST(60, POWER(2, o.attempts)::INTEGER))
           END,
           locked_at = NULL,
           claim_token = NULL,
           accepted_at = CASE WHEN p_success IS TRUE THEN NOW() ELSE NULL END,
           provider_message_id = CASE WHEN p_success IS TRUE THEN LEFT(p_provider_message_id, 200) ELSE NULL END,
           last_error = CASE
               WHEN p_success IS TRUE THEN NULL
               ELSE LEFT(COALESCE(p_error, 'Email provider rejected the request.'), 300)
           END
     WHERE o.id = p_outbox_id
       AND o.status = 'sending'
       AND o.locked_at >= NOW() - INTERVAL '10 minutes'
       AND o.claim_token = p_claim_token;
    RETURN FOUND;
END;
$function$;

REVOKE ALL ON FUNCTION public.claim_farmer_verification_email_batch(INTEGER)
    FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.finish_farmer_verification_email_delivery(UUID, UUID, BOOLEAN, BOOLEAN, TEXT, TEXT)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.claim_farmer_verification_email_batch(INTEGER) TO service_role;
GRANT EXECUTE ON FUNCTION public.finish_farmer_verification_email_delivery(UUID, UUID, BOOLEAN, BOOLEAN, TEXT, TEXT)
    TO service_role;

DO $jobs$
DECLARE
    v_job_id BIGINT;
BEGIN
    SELECT jobid INTO v_job_id
      FROM cron.job
     WHERE jobname = 'agrimarket-farmer-verification-email';
    IF v_job_id IS NOT NULL THEN
        PERFORM cron.unschedule(v_job_id);
    END IF;

    PERFORM cron.schedule(
        'agrimarket-farmer-verification-email',
        '* * * * *',
        $email$
            SELECT CASE
                WHEN url.secret_url IS NOT NULL AND secret.dispatch_secret IS NOT NULL
                THEN net.http_post(
                    url := url.secret_url || '/functions/v1/farmer-verification-email',
                    headers := jsonb_build_object(
                        'Content-Type', 'application/json',
                        'x-dispatch-secret', secret.dispatch_secret
                    ),
                    body := '{}'::jsonb,
                    timeout_milliseconds := 45000
                )
                ELSE NULL
            END
              FROM (SELECT decrypted_secret AS secret_url FROM vault.decrypted_secrets WHERE name = 'supabase_project_url') AS url
              CROSS JOIN (SELECT decrypted_secret AS dispatch_secret FROM vault.decrypted_secrets WHERE name = 'farmer_verification_email_secret') AS secret;
        $email$
    );
END;
$jobs$;

COMMIT;
