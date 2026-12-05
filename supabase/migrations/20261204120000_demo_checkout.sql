-- Replace the retired external checkout integration with a server-controlled
-- simulation for the university project. No payment provider or money is used.
-- Existing orders and checkout history are intentionally left unchanged.

BEGIN;

ALTER TABLE public.orders
    DROP CONSTRAINT IF EXISTS orders_payment_status_check;
ALTER TABLE public.orders
    ADD CONSTRAINT orders_payment_status_check
    CHECK (payment_status IN (
        'legacy_unverified', 'initializing', 'pending', 'success',
        'failed', 'cancelled', 'incomplete', 'simulated'
    ));

CREATE TABLE IF NOT EXISTS public.demo_checkout_requests (
    buyer_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    request_id UUID NOT NULL,
    request_items JSONB NOT NULL CHECK (jsonb_typeof(request_items) = 'array'),
    outcome TEXT NOT NULL CHECK (outcome IN ('success', 'failed', 'cancelled')),
    result JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (buyer_id, request_id)
);

ALTER TABLE public.demo_checkout_requests ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.demo_checkout_requests FROM PUBLIC, anon, authenticated;

-- Idempotently records each demo attempt. Only the successful simulation
-- calls the established atomic cart/order/stock RPC; failures leave data alone.
CREATE OR REPLACE FUNCTION public.complete_demo_checkout(
    p_request_id UUID,
    p_items JSONB,
    p_outcome TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_buyer_id UUID := auth.uid();
    v_role TEXT;
    v_request public.demo_checkout_requests%ROWTYPE;
    v_created_orders JSONB;
    v_order_ids UUID[];
    v_updated_count INTEGER;
    v_result JSONB;
BEGIN
    IF v_buyer_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required.';
    END IF;

    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_buyer_id AND p.is_active IS TRUE
     FOR SHARE;
    IF NOT FOUND OR v_role <> 'BUYER' THEN
        RAISE EXCEPTION 'An active buyer account is required.';
    END IF;

    IF p_request_id IS NULL
       OR p_items IS NULL
       OR pg_catalog.jsonb_typeof(p_items) IS DISTINCT FROM 'array'
       OR pg_catalog.jsonb_array_length(p_items) = 0
       OR p_outcome IS NULL
       OR p_outcome NOT IN ('success', 'failed', 'cancelled') THEN
        RAISE EXCEPTION 'Invalid demo checkout request.';
    END IF;

    INSERT INTO public.demo_checkout_requests (
        buyer_id, request_id, request_items, outcome, result
    ) VALUES (
        v_buyer_id,
        p_request_id,
        p_items,
        p_outcome,
        pg_catalog.jsonb_build_object('status', p_outcome, 'order_count', 0)
    )
    ON CONFLICT (buyer_id, request_id) DO NOTHING;

    SELECT r.* INTO v_request
      FROM public.demo_checkout_requests AS r
     WHERE r.buyer_id = v_buyer_id AND r.request_id = p_request_id
     FOR UPDATE;

    -- Reusing an idempotency key with different cart contents is rejected.
    -- A retry with the same cart returns the first result even if the client
    -- did not receive the response before losing its connection.
    IF v_request.request_items IS DISTINCT FROM p_items THEN
        RAISE EXCEPTION 'This demo checkout request ID is already bound to a different cart.';
    END IF;
    IF v_request.result IS DISTINCT FROM pg_catalog.jsonb_build_object(
        'status', v_request.outcome, 'order_count', 0
    ) OR v_request.outcome <> p_outcome THEN
        RETURN v_request.result;
    END IF;

    IF p_outcome = 'success' THEN
        -- The existing RPC revalidates the server cart, locks products, uses
        -- database prices, creates per-farmer orders, reserves stock, and
        -- clears only the purchased cart lines. The whole call is atomic.
        v_created_orders := public.create_checkout_orders(p_items);

        SELECT pg_catalog.array_agg((entry->>'order_id')::UUID)
          INTO v_order_ids
          FROM pg_catalog.jsonb_array_elements(v_created_orders) AS x(entry);

        UPDATE public.orders
           SET payment_status = 'simulated'
         WHERE id = ANY(v_order_ids)
           AND buyer_id = v_buyer_id
           AND payment_status = 'legacy_unverified';
        GET DIAGNOSTICS v_updated_count = ROW_COUNT;

        IF v_updated_count <> pg_catalog.jsonb_array_length(v_created_orders) THEN
            RAISE EXCEPTION 'Could not mark every newly created order as simulated.';
        END IF;

        v_result := pg_catalog.jsonb_build_object(
            'status', 'success',
            'order_count', v_updated_count
        );
    ELSE
        v_result := pg_catalog.jsonb_build_object(
            'status', p_outcome,
            'order_count', 0
        );
    END IF;

    UPDATE public.demo_checkout_requests
       SET outcome = p_outcome, result = v_result
     WHERE buyer_id = v_buyer_id AND request_id = p_request_id;

    RETURN v_result;
END;
$function$;

REVOKE ALL ON FUNCTION public.complete_demo_checkout(UUID, JSONB, TEXT)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.complete_demo_checkout(UUID, JSONB, TEXT)
TO authenticated;

-- Only the real order participants can progress demo orders. Rejection and
-- cancellation trigger the existing atomic inventory-restoration trigger.
CREATE OR REPLACE FUNCTION public.resolve_demo_order(
    p_order_id UUID,
    p_action TEXT
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user_id UUID := auth.uid();
    v_role TEXT;
    v_order public.orders%ROWTYPE;
    v_next_status TEXT;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required.';
    END IF;

    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_user_id AND p.is_active IS TRUE
     FOR SHARE;
    IF NOT FOUND OR v_role NOT IN ('BUYER', 'FARMER') THEN
        RAISE EXCEPTION 'An active buyer or farmer account is required.';
    END IF;

    SELECT o.* INTO v_order
      FROM public.orders AS o
     WHERE o.id = p_order_id
     FOR UPDATE;
    IF NOT FOUND OR v_order.payment_status <> 'simulated' THEN
        RAISE EXCEPTION 'Only demo orders can be changed through this operation.';
    END IF;

    IF v_role = 'BUYER'
       AND v_order.buyer_id = v_user_id
       AND v_order.status = 'pending'
       AND p_action = 'cancel' THEN
        v_next_status := 'cancelled';
    ELSIF v_role = 'FARMER'
       AND v_order.farmer_id = v_user_id
       AND v_order.status = 'pending'
       AND p_action = 'accept' THEN
        v_next_status := 'accepted';
    ELSIF v_role = 'FARMER'
       AND v_order.farmer_id = v_user_id
       AND v_order.status = 'pending'
       AND p_action = 'reject' THEN
        v_next_status := 'rejected';
    ELSIF v_role = 'FARMER'
       AND v_order.farmer_id = v_user_id
       AND v_order.status = 'accepted'
       AND p_action = 'complete' THEN
        v_next_status := 'completed';
    ELSE
        RAISE EXCEPTION 'You cannot perform that action on this order.';
    END IF;

    UPDATE public.orders
       SET status = v_next_status, updated_at = pg_catalog.now()
     WHERE id = p_order_id;
    RETURN TRUE;
END;
$function$;

REVOKE ALL ON FUNCTION public.resolve_demo_order(UUID, TEXT)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.resolve_demo_order(UUID, TEXT)
TO authenticated;

-- Expand the transition guard only for explicitly simulated orders.
CREATE OR REPLACE FUNCTION public.enforce_order_status_transition()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = ''
AS $function$
BEGIN
    IF OLD.status IS NOT DISTINCT FROM NEW.status THEN
        RETURN NEW;
    END IF;

    IF OLD.status = 'pending'
       AND NEW.status = 'accepted'
       AND NEW.payment_status IN ('success', 'simulated')
       AND NEW.refund_status IN ('', 'failed') THEN
        RETURN NEW;
    END IF;

    IF OLD.status = 'accepted'
       AND NEW.status = 'completed'
       AND NEW.payment_status IN ('success', 'simulated')
       AND NEW.refund_status IN ('', 'failed') THEN
        RETURN NEW;
    END IF;

    IF OLD.status = 'pending'
       AND NEW.status = 'cancelled'
       AND (
           NEW.payment_status IN ('failed', 'cancelled', 'incomplete', 'simulated')
           OR (NEW.payment_status = 'success' AND NEW.refund_status = 'success')
       ) THEN
        RETURN NEW;
    END IF;

    IF OLD.status = 'pending'
       AND NEW.status = 'rejected'
       AND (
           NEW.payment_status = 'simulated'
           OR (NEW.payment_status = 'success' AND NEW.refund_status = 'success')
       ) THEN
        RETURN NEW;
    END IF;

    RAISE EXCEPTION 'This order status transition is not allowed.';
END;
$function$;

REVOKE ALL ON FUNCTION public.enforce_order_status_transition()
FROM PUBLIC, anon, authenticated;

-- Buyers and the assigned farmer can see demo orders; payment status never
-- becomes a client-writable field. Farmer updates still require the RPC above.
DROP POLICY IF EXISTS "orders_participant_or_admin_read" ON public.orders;
CREATE POLICY "orders_participant_or_admin_read"
ON public.orders FOR SELECT TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        buyer_id = auth.uid()
        OR (
            farmer_id = auth.uid()
            AND public.get_my_role() = 'FARMER'
            AND payment_status IN ('success', 'legacy_unverified', 'simulated')
        )
        OR public.get_my_role() = 'ADMIN'
    )
);

DROP POLICY IF EXISTS "order_items_participant_read" ON public.order_items;
CREATE POLICY "order_items_participant_read"
ON public.order_items FOR SELECT TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1 FROM public.orders AS o
         WHERE o.id = order_id
           AND (
               o.buyer_id = auth.uid()
               OR (
                   o.farmer_id = auth.uid()
                   AND public.get_my_role() = 'FARMER'
                   AND o.payment_status IN ('success', 'legacy_unverified', 'simulated')
               )
               OR public.get_my_role() = 'ADMIN'
           )
    )
);

-- Preserve existing payment notifications and add clear demo-order events.
CREATE OR REPLACE FUNCTION public.notify_order_event()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_recipient_id UUID;
    v_title TEXT;
    v_body TEXT;
    v_type TEXT;
    v_refund_action TEXT;
BEGIN
    IF OLD.payment_status IS DISTINCT FROM NEW.payment_status THEN
        IF NEW.payment_status = 'success' THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (NEW.farmer_id, 'New paid order', 'A buyer placed a paid order. Review it in your orders.', 'order', NEW.id::TEXT);
        ELSIF NEW.payment_status = 'simulated' THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (NEW.farmer_id, 'New demo order', 'A buyer placed a demo order. No money was charged.', 'order', NEW.id::TEXT);
        ELSIF NEW.payment_status IN ('failed', 'cancelled', 'incomplete') THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (NEW.buyer_id, 'Checkout ended', 'The payment did not complete. Reserved items were returned to your cart.', 'payment', NEW.id::TEXT);
        END IF;
    END IF;

    IF OLD.refund_status IS DISTINCT FROM NEW.refund_status THEN
        SELECT cr.order_action INTO v_refund_action
          FROM public.checkout_refunds AS cr WHERE cr.order_id = NEW.id;
        IF NEW.refund_status = 'pending' THEN
            IF v_refund_action = 'rejected' THEN
                v_recipient_id := NEW.buyer_id; v_title := 'Refund started'; v_body := 'The farmer requested a refund for this order.';
            ELSIF v_refund_action = 'cancelled' THEN
                v_recipient_id := NEW.farmer_id; v_title := 'Cancellation requested'; v_body := 'The buyer requested to cancel this order.';
            END IF;
        ELSIF NEW.refund_status = 'failed' THEN
            IF v_refund_action = 'rejected' THEN v_recipient_id := NEW.farmer_id;
            ELSIF v_refund_action = 'cancelled' THEN v_recipient_id := NEW.buyer_id;
            END IF;
            v_title := 'Refund needs review'; v_body := 'The payment provider could not confirm the refund.';
        END IF;
        IF v_recipient_id IS NOT NULL THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (v_recipient_id, v_title, v_body, 'refund', NEW.id::TEXT);
        END IF;
    END IF;

    IF OLD.status IS DISTINCT FROM NEW.status THEN
        v_recipient_id := NULL; v_title := NULL; v_body := NULL; v_type := 'order';
        IF NEW.status = 'accepted' THEN
            v_recipient_id := NEW.buyer_id; v_title := 'Order accepted'; v_body := 'The farmer accepted your order.';
        ELSIF NEW.status = 'completed' THEN
            v_recipient_id := NEW.buyer_id; v_title := 'Order completed'; v_body := 'The farmer marked your order as completed.';
        ELSIF NEW.status = 'rejected' THEN
            v_recipient_id := NEW.buyer_id;
            IF NEW.payment_status = 'simulated' THEN
                v_title := 'Demo order rejected'; v_body := 'The farmer rejected the demo order. Reserved stock was restored.';
            ELSE
                v_title := 'Order rejected'; v_body := 'The farmer rejected this order and its refund was confirmed.';
            END IF;
            v_type := 'order';
        ELSIF NEW.status = 'cancelled'
              AND (NEW.payment_status = 'simulated' OR (NEW.payment_status = 'success' AND NEW.refund_status = 'success')) THEN
            v_recipient_id := NEW.farmer_id;
            IF NEW.payment_status = 'simulated' THEN
                v_title := 'Demo order cancelled'; v_body := 'The buyer cancelled the demo order. Reserved stock was restored.';
            ELSE
                v_title := 'Order cancelled'; v_body := 'The buyer cancelled this order and the refund was confirmed.';
            END IF;
            v_type := 'order';
        END IF;
        IF v_recipient_id IS NOT NULL THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (v_recipient_id, v_title, v_body, v_type, NEW.id::TEXT);
        END IF;
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.notify_order_event()
FROM PUBLIC, anon, authenticated;

-- Retire the scheduled Chapa reconciliation task only; keep FCM dispatch.
DO $retire_chapa_job$
DECLARE
    v_job_id BIGINT;
BEGIN
    IF pg_catalog.to_regclass('cron.job') IS NOT NULL THEN
        FOR v_job_id IN EXECUTE 'SELECT jobid FROM cron.job WHERE jobname = $1'
            USING 'agrimarket-chapa-reconciliation'
        LOOP
            PERFORM cron.unschedule(v_job_id);
        END LOOP;
    END IF;
END;
$retire_chapa_job$;

COMMENT ON TABLE public.demo_checkout_requests IS
'Idempotency records for non-monetary university demo checkout. No payment is collected.';

COMMIT;
