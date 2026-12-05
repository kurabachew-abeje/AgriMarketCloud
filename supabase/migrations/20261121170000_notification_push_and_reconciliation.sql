-- Durable per-device push queue plus scheduled server-side payment recovery.
-- Secrets are read from Supabase Vault at execution time and are never stored
-- in this migration or source control.

BEGIN;

CREATE EXTENSION IF NOT EXISTS pg_net WITH SCHEMA extensions;
CREATE EXTENSION IF NOT EXISTS pg_cron WITH SCHEMA pg_catalog;
CREATE EXTENSION IF NOT EXISTS supabase_vault WITH SCHEMA vault;

CREATE TABLE IF NOT EXISTS public.notification_push_outbox (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id UUID NOT NULL REFERENCES public.notifications(id) ON DELETE CASCADE,
    fcm_token_id UUID NOT NULL REFERENCES public.fcm_tokens(id) ON DELETE CASCADE,
    status TEXT NOT NULL DEFAULT 'pending'
        CHECK (status IN ('pending', 'sending', 'sent', 'failed')),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts BETWEEN 0 AND 8),
    available_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    locked_at TIMESTAMPTZ,
    sent_at TIMESTAMPTZ,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_notification_push_device UNIQUE (notification_id, fcm_token_id)
);

CREATE INDEX IF NOT EXISTS idx_notification_push_outbox_ready
    ON public.notification_push_outbox (available_at, created_at)
    WHERE status IN ('pending', 'sending');

ALTER TABLE public.notification_push_outbox ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.notification_push_outbox FROM PUBLIC, anon, authenticated, service_role;

CREATE OR REPLACE FUNCTION public.enqueue_notification_push()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    INSERT INTO public.notification_push_outbox (notification_id, fcm_token_id)
    SELECT NEW.id, t.id
      FROM public.fcm_tokens AS t
     WHERE t.user_id = NEW.user_id
    ON CONFLICT (notification_id, fcm_token_id) DO NOTHING;
    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.enqueue_notification_push()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_enqueue_notification_push ON public.notifications;
CREATE TRIGGER trg_enqueue_notification_push
AFTER INSERT ON public.notifications
FOR EACH ROW EXECUTE FUNCTION public.enqueue_notification_push();

CREATE OR REPLACE FUNCTION public.claim_notification_push_batch(p_limit INTEGER DEFAULT 50)
RETURNS TABLE (
    delivery_id UUID,
    notification_id UUID,
    token_id UUID,
    token TEXT,
    title TEXT,
    body TEXT,
    notification_type TEXT,
    reference_id TEXT,
    attempts INTEGER
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    UPDATE public.notification_push_outbox AS o
       SET status = 'failed',
           locked_at = NULL,
           last_error = 'Retry limit exceeded after worker interruption.'
     WHERE o.status = 'sending'
       AND o.locked_at < NOW() - INTERVAL '10 minutes'
       AND o.attempts >= 8;

    RETURN QUERY
    WITH picked AS (
        SELECT o.id
          FROM public.notification_push_outbox AS o
         WHERE (
                 (o.status = 'pending' AND o.available_at <= NOW())
                 OR (o.status = 'sending' AND o.locked_at < NOW() - INTERVAL '10 minutes' AND o.attempts < 8)
               )
         ORDER BY o.available_at, o.created_at
         FOR UPDATE OF o SKIP LOCKED
         LIMIT LEAST(GREATEST(COALESCE(p_limit, 50), 1), 100)
    ), claimed AS (
        UPDATE public.notification_push_outbox AS o
           SET status = 'sending',
               attempts = o.attempts + 1,
               locked_at = NOW()
          FROM picked
         WHERE o.id = picked.id
        RETURNING o.id, o.notification_id, o.fcm_token_id, o.attempts, o.created_at
    )
    SELECT c.id,
           n.id,
           t.id,
           t.token,
           n.title,
           n.body,
           n.notification_type,
           n.reference_id,
           c.attempts
      FROM claimed AS c
      JOIN public.notifications AS n ON n.id = c.notification_id
      JOIN public.fcm_tokens AS t ON t.id = c.fcm_token_id
     ORDER BY c.created_at, c.id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.finish_notification_push_delivery(
    p_delivery_id UUID,
    p_success BOOLEAN,
    p_retryable BOOLEAN,
    p_error TEXT DEFAULT NULL
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    UPDATE public.notification_push_outbox AS o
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
           sent_at = CASE WHEN p_success IS TRUE THEN NOW() ELSE NULL END,
           last_error = CASE
               WHEN p_success IS TRUE THEN NULL
               ELSE LEFT(COALESCE(p_error, 'Push delivery failed.'), 300)
           END
     WHERE o.id = p_delivery_id
       AND o.status = 'sending';
    RETURN FOUND;
END;
$function$;

REVOKE ALL ON FUNCTION public.claim_notification_push_batch(INTEGER)
FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.finish_notification_push_delivery(UUID, BOOLEAN, BOOLEAN, TEXT)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.claim_notification_push_batch(INTEGER) TO service_role;
GRANT EXECUTE ON FUNCTION public.finish_notification_push_delivery(UUID, BOOLEAN, BOOLEAN, TEXT) TO service_role;

-- The two jobs do nothing until the matching values are placed in Vault and
-- the matching Edge Function secrets are configured. The job definitions
-- remain versioned and start working automatically after that setup.
DO $jobs$
DECLARE
    v_job_id BIGINT;
BEGIN
    SELECT jobid INTO v_job_id FROM cron.job WHERE jobname = 'agrimarket-fcm-dispatch';
    IF v_job_id IS NOT NULL THEN
        PERFORM cron.unschedule(v_job_id);
    END IF;
    PERFORM cron.schedule(
        'agrimarket-fcm-dispatch',
        '* * * * *',
        $fcm$
            SELECT CASE
                WHEN url.secret_url IS NOT NULL AND secret.dispatch_secret IS NOT NULL
                THEN net.http_post(
                    url := url.secret_url || '/functions/v1/fcm-dispatch',
                    headers := jsonb_build_object(
                        'Content-Type', 'application/json',
                        'x-dispatch-secret', secret.dispatch_secret
                    ),
                    body := '{}'::jsonb,
                    timeout_milliseconds := 10000
                )
                ELSE NULL
            END
              FROM (SELECT decrypted_secret AS secret_url FROM vault.decrypted_secrets WHERE name = 'supabase_project_url') AS url
              CROSS JOIN (SELECT decrypted_secret AS dispatch_secret FROM vault.decrypted_secrets WHERE name = 'fcm_dispatch_secret') AS secret;
        $fcm$
    );

    SELECT jobid INTO v_job_id FROM cron.job WHERE jobname = 'agrimarket-chapa-reconciliation';
    IF v_job_id IS NOT NULL THEN
        PERFORM cron.unschedule(v_job_id);
    END IF;
    PERFORM cron.schedule(
        'agrimarket-chapa-reconciliation',
        '*/15 * * * *',
        $payment$
            SELECT CASE
                WHEN url.secret_url IS NOT NULL AND secret.reconciliation_secret IS NOT NULL
                THEN net.http_post(
                    url := url.secret_url || '/functions/v1/chapa-reconciliation',
                    headers := jsonb_build_object(
                        'Content-Type', 'application/json',
                        'x-reconciliation-secret', secret.reconciliation_secret
                    ),
                    body := '{}'::jsonb,
                    timeout_milliseconds := 20000
                )
                ELSE NULL
            END
              FROM (SELECT decrypted_secret AS secret_url FROM vault.decrypted_secrets WHERE name = 'supabase_project_url') AS url
              CROSS JOIN (SELECT decrypted_secret AS reconciliation_secret FROM vault.decrypted_secrets WHERE name = 'chapa_reconciliation_secret') AS secret;
        $payment$
    );
END;
$jobs$;

COMMIT;
