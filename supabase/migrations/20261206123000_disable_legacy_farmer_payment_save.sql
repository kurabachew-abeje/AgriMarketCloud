BEGIN;

-- The four-argument RPC predates the required farm address fields. Prevent
-- older clients from bypassing the complete-details validation in the new API.
REVOKE ALL ON FUNCTION public.save_my_farmer_payment_details(TEXT, TEXT, TEXT, TEXT)
    FROM PUBLIC, anon, authenticated;

COMMIT;
