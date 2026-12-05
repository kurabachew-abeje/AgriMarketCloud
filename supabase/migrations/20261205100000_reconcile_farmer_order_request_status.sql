BEGIN;

-- Let the buyer app distinguish a locally persisted retry from a request
-- that already committed on the server. This function returns no payment,
-- contact, or product details and never changes orders or inventory.
CREATE OR REPLACE FUNCTION public.get_farmer_order_request_status(
    p_request_id UUID
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_buyer UUID := auth.uid();
    v_role TEXT;
    v_found BOOLEAN := FALSE;
    v_committed BOOLEAN := FALSE;
BEGIN
    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_buyer AND p.is_active IS TRUE;
    IF v_buyer IS NULL OR NOT FOUND OR v_role <> 'BUYER' THEN
        RAISE EXCEPTION 'An active buyer account is required.';
    END IF;
    IF p_request_id IS NULL THEN
        RAISE EXCEPTION 'A request ID is required.';
    END IF;

    SELECT TRUE,
           r.order_id IS NOT NULL
           AND r.farmer_id IS NOT NULL
           AND r.conversation_id IS NOT NULL
      INTO v_found, v_committed
      FROM public.farmer_order_request_keys AS r
     WHERE r.buyer_id = v_buyer AND r.request_id = p_request_id;

    IF NOT FOUND THEN
        RETURN pg_catalog.jsonb_build_object('found', FALSE, 'committed', FALSE);
    END IF;
    RETURN pg_catalog.jsonb_build_object(
        'found', v_found,
        'committed', v_committed
    );
END;
$function$;

REVOKE ALL ON FUNCTION public.get_farmer_order_request_status(UUID) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_farmer_order_request_status(UUID) TO authenticated;

COMMIT;
