-- Remove the now-unused reconciliation credential after the Chapa cron job
-- and Edge Functions have been retired. No orders or payment records change.
BEGIN;

DELETE FROM vault.secrets
WHERE name = 'chapa_reconciliation_secret';

COMMIT;
