BEGIN;

-- Return the saved chat route when an order RPC committed but its HTTP response
-- was lost or could not be decoded. Scope remains to the authenticated buyer's
-- own idempotency key; this is read-only and exposes no payment/contact data.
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
    v_order UUID;
    v_farmer UUID;
    v_conversation UUID;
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
           AND r.conversation_id IS NOT NULL,
           r.order_id,
           r.farmer_id,
           r.conversation_id
      INTO v_found, v_committed, v_order, v_farmer, v_conversation
      FROM public.farmer_order_request_keys AS r
     WHERE r.buyer_id = v_buyer AND r.request_id = p_request_id;

    IF NOT FOUND THEN
        RETURN pg_catalog.jsonb_build_object('found', FALSE, 'committed', FALSE);
    END IF;
    RETURN pg_catalog.jsonb_build_object(
        'found', v_found,
        'committed', v_committed,
        'order_id', v_order,
        'farmer_id', v_farmer,
        'conversation_id', v_conversation
    );
END;
$function$;

REVOKE ALL ON FUNCTION public.get_farmer_order_request_status(UUID) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_farmer_order_request_status(UUID) TO authenticated;

COMMIT;
