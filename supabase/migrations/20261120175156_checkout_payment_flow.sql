-- Server-authoritative Chapa checkout over the Supabase marketplace.
-- This migration is local source only until explicitly applied.

BEGIN;

CREATE TABLE IF NOT EXISTS public.checkout_payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    buyer_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    request_id UUID NOT NULL,
    request_items JSONB NOT NULL,
    amount_minor BIGINT NOT NULL CHECK (amount_minor >= 100),
    currency TEXT NOT NULL DEFAULT 'ETB' CHECK (currency = 'ETB'),
    status TEXT NOT NULL DEFAULT 'initializing'
        CHECK (status IN ('initializing', 'pending', 'success', 'failed', 'cancelled', 'incomplete')),
    merchant_reference TEXT NOT NULL UNIQUE,
    provider_reference TEXT,
    checkout_url TEXT,
    expires_at TIMESTAMPTZ NOT NULL DEFAULT (NOW() + INTERVAL '24 hours'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_checkout_payment_request UNIQUE (buyer_id, request_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_checkout_one_active_payment_per_buyer
    ON public.checkout_payments (buyer_id)
    WHERE status IN ('initializing', 'pending');

CREATE INDEX IF NOT EXISTS idx_checkout_payments_expiry
    ON public.checkout_payments (expires_at)
    WHERE status IN ('initializing', 'pending');

ALTER TABLE public.orders
    ADD COLUMN IF NOT EXISTS checkout_payment_id UUID
        REFERENCES public.checkout_payments(id) ON DELETE RESTRICT,
    ADD COLUMN IF NOT EXISTS payment_status TEXT NOT NULL DEFAULT 'legacy_unverified'
        CHECK (payment_status IN ('legacy_unverified', 'initializing', 'pending', 'success', 'failed', 'cancelled', 'incomplete')),
    ADD COLUMN IF NOT EXISTS refund_status TEXT NOT NULL DEFAULT ''
        CHECK (refund_status IN ('', 'initializing', 'pending', 'success', 'failed'));

CREATE INDEX IF NOT EXISTS idx_orders_checkout_payment
    ON public.orders (checkout_payment_id)
    WHERE checkout_payment_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS public.checkout_refunds (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    checkout_payment_id UUID NOT NULL REFERENCES public.checkout_payments(id) ON DELETE RESTRICT,
    order_id UUID NOT NULL UNIQUE REFERENCES public.orders(id) ON DELETE RESTRICT,
    order_action TEXT NOT NULL CHECK (order_action IN ('rejected', 'cancelled')),
    merchant_reference TEXT NOT NULL UNIQUE,
    provider_reference TEXT,
    amount_minor BIGINT NOT NULL CHECK (amount_minor >= 100),
    currency TEXT NOT NULL DEFAULT 'ETB' CHECK (currency = 'ETB'),
    status TEXT NOT NULL DEFAULT 'initializing'
        CHECK (status IN ('initializing', 'pending', 'success', 'failed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_checkout_refunds_payment
    ON public.checkout_refunds (checkout_payment_id);

-- Persist only provider event metadata and a digest of the raw payload. This
-- provides delivery deduplication without retaining customer data in webhook
-- logs or exposing provider payloads to Android clients.
CREATE TABLE IF NOT EXISTS public.chapa_webhook_events (
    event_hash TEXT PRIMARY KEY CHECK (event_hash ~ '^[0-9a-f]{64}$'),
    webhook_type TEXT NOT NULL CHECK (webhook_type IN ('payment', 'refund')),
    event_name TEXT NOT NULL,
    merchant_reference TEXT NOT NULL,
    provider_reference TEXT NOT NULL DEFAULT '',
    provider_status TEXT NOT NULL DEFAULT '',
    received_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_chapa_webhook_events_received
    ON public.chapa_webhook_events (received_at DESC);

ALTER TABLE public.checkout_payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.checkout_refunds ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.chapa_webhook_events ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.checkout_payments FROM PUBLIC, anon, authenticated;
GRANT SELECT ON TABLE public.checkout_payments TO authenticated;
REVOKE ALL ON TABLE public.checkout_refunds FROM PUBLIC, anon, authenticated;
REVOKE ALL ON TABLE public.chapa_webhook_events FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT ON TABLE public.chapa_webhook_events TO service_role;

DROP POLICY IF EXISTS "checkout_payments_buyer_read" ON public.checkout_payments;
CREATE POLICY "checkout_payments_buyer_read"
ON public.checkout_payments FOR SELECT
TO authenticated
USING (
    buyer_id = auth.uid()
    AND public.get_my_is_active() IS TRUE
);

DROP TRIGGER IF EXISTS trg_checkout_payments_updated_at ON public.checkout_payments;
CREATE TRIGGER trg_checkout_payments_updated_at
BEFORE UPDATE ON public.checkout_payments
FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

DROP TRIGGER IF EXISTS trg_checkout_refunds_updated_at ON public.checkout_refunds;
CREATE TRIGGER trg_checkout_refunds_updated_at
BEFORE UPDATE ON public.checkout_refunds
FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- Mirror payment state to each farmer order. A failed or cancelled payment
-- cancels the reserved orders, allowing the existing inventory trigger to
-- restore stock exactly once, then returns the purchased quantities to cart.
CREATE OR REPLACE FUNCTION public.sync_checkout_payment_orders()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_cart_id UUID;
BEGIN
    IF OLD.status IS NOT DISTINCT FROM NEW.status THEN
        RETURN NEW;
    END IF;

    UPDATE public.orders
       SET payment_status = NEW.status,
           updated_at = NOW()
     WHERE checkout_payment_id = NEW.id;

    IF NEW.status IN ('failed', 'cancelled', 'incomplete') THEN
        UPDATE public.orders
           SET status = 'cancelled',
               updated_at = NOW()
         WHERE checkout_payment_id = NEW.id
           AND status = 'pending';

        INSERT INTO public.carts (user_id)
        VALUES (NEW.buyer_id)
        ON CONFLICT (user_id) DO NOTHING;

        SELECT id INTO v_cart_id
          FROM public.carts
         WHERE user_id = NEW.buyer_id;

        INSERT INTO public.cart_items (cart_id, product_id, quantity)
        SELECT v_cart_id, oi.product_id, SUM(oi.quantity)
          FROM public.orders AS o
          JOIN public.order_items AS oi ON oi.order_id = o.id
         WHERE o.checkout_payment_id = NEW.id
         GROUP BY oi.product_id
        ON CONFLICT (cart_id, product_id)
        DO UPDATE SET quantity = public.cart_items.quantity + EXCLUDED.quantity,
                      updated_at = NOW();
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.sync_checkout_payment_orders()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_sync_checkout_payment_orders ON public.checkout_payments;
CREATE TRIGGER trg_sync_checkout_payment_orders
AFTER UPDATE OF status ON public.checkout_payments
FOR EACH ROW EXECUTE FUNCTION public.sync_checkout_payment_orders();

-- Keep the status state machine valid even if an authenticated caller invokes
-- the table update API directly. Provider-driven cancellation and confirmed
-- refunds are the only paths to cancelled/rejected.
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
       AND NEW.payment_status = 'success'
       AND NEW.refund_status IN ('', 'failed') THEN
        RETURN NEW;
    END IF;

    IF OLD.status = 'accepted'
       AND NEW.status = 'completed'
       AND NEW.payment_status = 'success'
       AND NEW.refund_status IN ('', 'failed') THEN
        RETURN NEW;
    END IF;

    IF OLD.status = 'pending'
       AND NEW.status = 'cancelled'
       AND (
           NEW.payment_status IN ('failed', 'cancelled', 'incomplete')
           OR (NEW.payment_status = 'success' AND NEW.refund_status = 'success')
       ) THEN
        RETURN NEW;
    END IF;

    IF OLD.status = 'pending'
       AND NEW.status = 'rejected'
       AND NEW.payment_status = 'success'
       AND NEW.refund_status = 'success' THEN
        RETURN NEW;
    END IF;

    RAISE EXCEPTION 'This order status transition is not allowed.';
END;
$function$;

REVOKE ALL ON FUNCTION public.enforce_order_status_transition()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_enforce_order_status_transition ON public.orders;
CREATE TRIGGER trg_enforce_order_status_transition
BEFORE UPDATE OF status ON public.orders
FOR EACH ROW EXECUTE FUNCTION public.enforce_order_status_transition();

-- A refund is committed to the order only after Chapa reports it refunded.
CREATE OR REPLACE FUNCTION public.sync_checkout_refund_order()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF TG_OP = 'UPDATE' THEN
        IF OLD.status IS NOT DISTINCT FROM NEW.status THEN
            RETURN NEW;
        END IF;
    END IF;

    UPDATE public.orders
       SET refund_status = NEW.status,
           updated_at = NOW()
     WHERE id = NEW.order_id;

    IF NEW.status = 'success' AND NEW.order_action = 'rejected' THEN
        UPDATE public.orders
           SET status = 'rejected',
               updated_at = NOW()
         WHERE id = NEW.order_id
           AND status = 'pending'
           AND payment_status = 'success';
    ELSIF NEW.status = 'success' AND NEW.order_action = 'cancelled' THEN
        UPDATE public.orders
           SET status = 'cancelled',
               updated_at = NOW()
         WHERE id = NEW.order_id
           AND status = 'pending'
           AND payment_status = 'success';
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.sync_checkout_refund_order()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_sync_checkout_refund_order ON public.checkout_refunds;
DROP TRIGGER IF EXISTS trg_sync_checkout_refund_order_insert ON public.checkout_refunds;
CREATE TRIGGER trg_sync_checkout_refund_order_insert
AFTER INSERT ON public.checkout_refunds
FOR EACH ROW EXECUTE FUNCTION public.sync_checkout_refund_order();
CREATE TRIGGER trg_sync_checkout_refund_order
AFTER UPDATE OF status ON public.checkout_refunds
FOR EACH ROW EXECUTE FUNCTION public.sync_checkout_refund_order();

-- Replace broad participant visibility: farmers see only paid orders.
DROP POLICY IF EXISTS "orders_participant_or_admin_read" ON public.orders;
CREATE POLICY "orders_participant_or_admin_read"
ON public.orders FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        buyer_id = auth.uid()
        OR (
            farmer_id = auth.uid()
            AND public.get_my_role() = 'FARMER'
                    AND payment_status IN ('success', 'legacy_unverified')
        )
        OR public.get_my_role() = 'ADMIN'
    )
);

-- Order item visibility follows the same paid-order boundary.
DROP POLICY IF EXISTS "order_items_participant_read" ON public.order_items;
CREATE POLICY "order_items_participant_read"
ON public.order_items FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
          FROM public.orders AS o
         WHERE o.id = order_id
           AND (
               o.buyer_id = auth.uid()
               OR (
                   o.farmer_id = auth.uid()
                   AND public.get_my_role() = 'FARMER'
                   AND o.payment_status IN ('success', 'legacy_unverified')
               )
               OR public.get_my_role() = 'ADMIN'
           )
    )
);

-- Rejections must go through the server-side refund workflow. Direct farmer
-- updates may only accept a paid order or complete an accepted paid order.
DROP POLICY IF EXISTS "orders_farmer_status_update" ON public.orders;
CREATE POLICY "orders_farmer_status_update"
ON public.orders FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND payment_status = 'success'
    AND (
        (farmer_id = auth.uid() AND public.get_my_role() = 'FARMER')
        OR public.get_my_role() = 'ADMIN'
    )
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND payment_status = 'success'
    AND status IN ('accepted', 'completed')
    AND refund_status IN ('', 'failed')
    AND (
        (farmer_id = auth.uid() AND public.get_my_role() = 'FARMER')
        OR public.get_my_role() = 'ADMIN'
    )
);

-- Disable the former free checkout and free cancellation RPCs.
REVOKE ALL ON FUNCTION public.create_checkout_orders(JSONB)
FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.cancel_own_order(UUID)
FROM PUBLIC, anon, authenticated;

-- Create or resume one atomic checkout, priced from locked database rows.
CREATE OR REPLACE FUNCTION public.prepare_checkout_payment(
    p_buyer_id UUID,
    p_request_id UUID,
    p_items JSONB
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_profile public.profiles%ROWTYPE;
    v_payment public.checkout_payments%ROWTYPE;
    v_cart_id UUID;
    v_items JSONB;
    v_cart_items JSONB;
    v_item RECORD;
    v_product RECORD;
    v_seller RECORD;
    v_order_id UUID;
    v_order_total NUMERIC(12, 2);
    v_total_minor BIGINT := 0;
    v_payload_count INTEGER;
    v_cart_count INTEGER;
BEGIN
    IF p_buyer_id IS NULL OR p_request_id IS NULL THEN
        RAISE EXCEPTION 'Buyer and checkout request are required.';
    END IF;

    PERFORM pg_advisory_xact_lock(hashtextextended(p_buyer_id::TEXT, 0));

    SELECT * INTO v_profile
      FROM public.profiles
     WHERE id = p_buyer_id
       AND role = 'BUYER'
       AND is_active IS TRUE
     FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'An active buyer account is required.';
    END IF;

    IF p_items IS NULL
       OR jsonb_typeof(p_items) IS DISTINCT FROM 'array'
       OR jsonb_array_length(p_items) < 1
       OR jsonb_array_length(p_items) > 50 THEN
        RAISE EXCEPTION 'Checkout must contain between 1 and 50 products.';
    END IF;

    IF EXISTS (
        SELECT 1
          FROM jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
         WHERE x.product_id IS NULL
            OR x.quantity IS NULL
            OR x.quantity <= 0
            OR x.quantity <> ROUND(x.quantity, 2)
    ) THEN
        RAISE EXCEPTION 'Checkout contains an invalid product or quantity.';
    END IF;

    SELECT COUNT(*) INTO v_payload_count
      FROM jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC);
    IF v_payload_count <> jsonb_array_length(p_items) THEN
        RAISE EXCEPTION 'Checkout payload is invalid.';
    END IF;

    IF EXISTS (
        SELECT x.product_id
          FROM jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
         GROUP BY x.product_id
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Duplicate products are not allowed.';
    END IF;

    SELECT jsonb_agg(
               jsonb_build_object('product_id', x.product_id, 'quantity', ROUND(x.quantity, 2))
               ORDER BY x.product_id
           )
      INTO v_items
      FROM jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC);

    SELECT * INTO v_payment
      FROM public.checkout_payments
     WHERE buyer_id = p_buyer_id
       AND request_id = p_request_id
     FOR UPDATE;
    IF FOUND THEN
        IF v_payment.request_items IS DISTINCT FROM v_items THEN
            RAISE EXCEPTION 'This checkout request was already used for a different cart.';
        END IF;
        IF v_payment.status IN ('failed', 'cancelled', 'incomplete') THEN
            RAISE EXCEPTION 'This checkout has ended. Start a new payment attempt.';
        END IF;
        RETURN jsonb_build_object(
            'paymentId', v_payment.id,
            'requestId', v_payment.request_id,
            'status', v_payment.status,
            'amountMinor', v_payment.amount_minor,
            'currency', v_payment.currency,
            'merchantReference', v_payment.merchant_reference,
            'providerReference', v_payment.provider_reference,
            'checkoutUrl', v_payment.checkout_url,
            'expiresAt', v_payment.expires_at,
            'email', v_profile.email,
            'displayName', v_profile.display_name
        );
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.checkout_payments
         WHERE buyer_id = p_buyer_id
           AND status IN ('initializing', 'pending')
    ) THEN
        RAISE EXCEPTION 'Finish or cancel your existing checkout before starting another.';
    END IF;

    SELECT id INTO v_cart_id
      FROM public.carts
     WHERE user_id = p_buyer_id
     FOR UPDATE;
    IF v_cart_id IS NULL THEN
        RAISE EXCEPTION 'Your shopping cart is empty.';
    END IF;

    PERFORM 1
      FROM public.cart_items
     WHERE cart_id = v_cart_id
     ORDER BY product_id
     FOR UPDATE;

    SELECT COUNT(*) INTO v_cart_count
      FROM public.cart_items
     WHERE cart_id = v_cart_id;
    IF v_cart_count = 0 OR v_cart_count <> v_payload_count THEN
        RAISE EXCEPTION 'Checkout items do not match your cart.';
    END IF;

    SELECT jsonb_agg(
               jsonb_build_object('product_id', ci.product_id, 'quantity', ci.quantity)
               ORDER BY ci.product_id
           )
      INTO v_cart_items
      FROM public.cart_items AS ci
     WHERE ci.cart_id = v_cart_id;
    IF v_cart_items IS DISTINCT FROM v_items THEN
        RAISE EXCEPTION 'Checkout quantities must match your cart.';
    END IF;

    FOR v_item IN
        SELECT x.product_id, x.quantity
          FROM jsonb_to_recordset(v_items) AS x(product_id UUID, quantity NUMERIC)
         ORDER BY x.product_id
    LOOP
        SELECT p.id, p.seller_id, p.name, p.quantity, p.price_etb, p.status
          INTO v_product
          FROM public.products AS p
         WHERE p.id = v_item.product_id
         FOR UPDATE;
        IF NOT FOUND OR v_product.status IS DISTINCT FROM 'published' THEN
            RAISE EXCEPTION 'A selected product is no longer available.';
        END IF;
        IF v_product.quantity < v_item.quantity THEN
            RAISE EXCEPTION 'Insufficient stock for "%".', v_product.name;
        END IF;
        IF v_product.seller_id = p_buyer_id THEN
            RAISE EXCEPTION 'You cannot purchase your own product.';
        END IF;
        PERFORM 1
          FROM public.profiles
         WHERE id = v_product.seller_id
           AND role = 'FARMER'
           AND is_active IS TRUE
         FOR SHARE;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'A product seller is not currently available.';
        END IF;
    END LOOP;

    FOR v_seller IN
        SELECT DISTINCT p.seller_id
          FROM jsonb_to_recordset(v_items) AS x(product_id UUID, quantity NUMERIC)
          JOIN public.products AS p ON p.id = x.product_id
         ORDER BY p.seller_id
    LOOP
        SELECT ROUND(SUM(x.quantity * p.price_etb), 2)
          INTO v_order_total
          FROM jsonb_to_recordset(v_items) AS x(product_id UUID, quantity NUMERIC)
          JOIN public.products AS p ON p.id = x.product_id
         WHERE p.seller_id = v_seller.seller_id;
        IF v_order_total < 1.00 THEN
            RAISE EXCEPTION 'Each farmer order must total at least 1.00 ETB.';
        END IF;
        v_total_minor := v_total_minor + (v_order_total * 100)::BIGINT;
    END LOOP;

    IF v_total_minor < 100 THEN
        RAISE EXCEPTION 'The minimum Chapa payment is 1.00 ETB.';
    END IF;

    INSERT INTO public.checkout_payments (
        buyer_id, request_id, request_items, amount_minor, currency, status,
        merchant_reference, expires_at
    )
    VALUES (
        p_buyer_id, p_request_id, v_items, v_total_minor, 'ETB', 'initializing',
        'AG' || UPPER(SUBSTRING(REPLACE(gen_random_uuid()::TEXT, '-', '') FROM 1 FOR 18)),
        NOW() + INTERVAL '24 hours'
    )
    RETURNING * INTO v_payment;

    FOR v_seller IN
        SELECT DISTINCT p.seller_id
          FROM jsonb_to_recordset(v_items) AS x(product_id UUID, quantity NUMERIC)
          JOIN public.products AS p ON p.id = x.product_id
         ORDER BY p.seller_id
    LOOP
        SELECT ROUND(SUM(x.quantity * p.price_etb), 2)
          INTO v_order_total
          FROM jsonb_to_recordset(v_items) AS x(product_id UUID, quantity NUMERIC)
          JOIN public.products AS p ON p.id = x.product_id
         WHERE p.seller_id = v_seller.seller_id;

        INSERT INTO public.orders (
            buyer_id, farmer_id, status, total_etb, checkout_payment_id, payment_status
        )
        VALUES (p_buyer_id, v_seller.seller_id, 'pending', v_order_total, v_payment.id, 'initializing')
        RETURNING id INTO v_order_id;

        FOR v_item IN
            SELECT x.product_id, x.quantity, p.name AS product_name, p.price_etb
              FROM jsonb_to_recordset(v_items) AS x(product_id UUID, quantity NUMERIC)
              JOIN public.products AS p ON p.id = x.product_id
             WHERE p.seller_id = v_seller.seller_id
             ORDER BY p.id
        LOOP
            INSERT INTO public.order_items (order_id, product_id, product_name, quantity, unit_price_etb)
            VALUES (v_order_id, v_item.product_id, v_item.product_name, v_item.quantity, v_item.price_etb);

            UPDATE public.products
               SET quantity = quantity - v_item.quantity,
                   updated_at = NOW()
             WHERE id = v_item.product_id
               AND quantity >= v_item.quantity;
            IF NOT FOUND THEN
                RAISE EXCEPTION 'Stock changed during checkout. Please try again.';
            END IF;
        END LOOP;
    END LOOP;

    DELETE FROM public.cart_items WHERE cart_id = v_cart_id;

    RETURN jsonb_build_object(
        'paymentId', v_payment.id,
        'requestId', v_payment.request_id,
        'status', v_payment.status,
        'amountMinor', v_payment.amount_minor,
        'currency', v_payment.currency,
        'merchantReference', v_payment.merchant_reference,
        'providerReference', v_payment.provider_reference,
        'checkoutUrl', v_payment.checkout_url,
        'expiresAt', v_payment.expires_at,
        'email', v_profile.email,
        'displayName', v_profile.display_name
    );
END;
$function$;

CREATE OR REPLACE FUNCTION public.get_checkout_payment(
    p_buyer_id UUID,
    p_payment_id UUID
)
RETURNS JSONB
LANGUAGE SQL
SECURITY DEFINER
SET search_path = ''
AS $function$
    SELECT jsonb_build_object(
        'paymentId', cp.id,
        'requestId', cp.request_id,
        'status', cp.status,
        'amountMinor', cp.amount_minor,
        'currency', cp.currency,
        'merchantReference', cp.merchant_reference,
        'providerReference', cp.provider_reference,
        'checkoutUrl', cp.checkout_url,
        'expiresAt', cp.expires_at,
        'email', p.email,
        'displayName', p.display_name
    )
      FROM public.checkout_payments AS cp
      JOIN public.profiles AS p ON p.id = cp.buyer_id
     WHERE cp.id = p_payment_id
       AND cp.buyer_id = p_buyer_id
$function$;

CREATE OR REPLACE FUNCTION public.save_checkout_url(
    p_buyer_id UUID,
    p_payment_id UUID,
    p_checkout_url TEXT,
    p_provider_reference TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF p_checkout_url IS NULL OR p_checkout_url !~ '^https://' THEN
        RAISE EXCEPTION 'The payment provider returned an invalid checkout URL.';
    END IF;
    UPDATE public.checkout_payments
       SET checkout_url = p_checkout_url,
           provider_reference = NULLIF(p_provider_reference, ''),
           status = 'pending'
     WHERE id = p_payment_id
       AND buyer_id = p_buyer_id
       AND status IN ('initializing', 'pending');
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Checkout is no longer active.';
    END IF;
    RETURN public.get_checkout_payment(p_buyer_id, p_payment_id);
END;
$function$;

CREATE OR REPLACE FUNCTION public.finalize_checkout_payment(
    p_buyer_id UUID,
    p_payment_id UUID,
    p_status TEXT,
    p_provider_reference TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF p_status NOT IN ('success', 'failed', 'cancelled', 'incomplete') THEN
        RAISE EXCEPTION 'Invalid verified payment status.';
    END IF;
    UPDATE public.checkout_payments
       SET status = p_status,
           provider_reference = COALESCE(NULLIF(p_provider_reference, ''), provider_reference)
     WHERE id = p_payment_id
       AND buyer_id = p_buyer_id
       AND status IN ('initializing', 'pending');
    RETURN public.get_checkout_payment(p_buyer_id, p_payment_id);
END;
$function$;

CREATE OR REPLACE FUNCTION public.prepare_order_refund(
    p_user_id UUID,
    p_order_id UUID,
    p_order_action TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_order public.orders%ROWTYPE;
    v_payment public.checkout_payments%ROWTYPE;
    v_refund public.checkout_refunds%ROWTYPE;
    v_role TEXT;
    v_is_active BOOLEAN;
BEGIN
    SELECT role, is_active
      INTO v_role, v_is_active
      FROM public.profiles
     WHERE id = p_user_id
     FOR SHARE;
    IF NOT FOUND OR v_is_active IS DISTINCT FROM TRUE THEN
        RAISE EXCEPTION 'An active account is required.';
    END IF;

    IF p_order_action NOT IN ('rejected', 'cancelled') THEN
        RAISE EXCEPTION 'Invalid order resolution.';
    END IF;

    SELECT * INTO v_order
      FROM public.orders
     WHERE id = p_order_id
       AND payment_status = 'success'
       AND status = 'pending'
       AND (
           (p_order_action = 'rejected' AND farmer_id = p_user_id AND v_role = 'FARMER')
           OR (p_order_action = 'cancelled' AND buyer_id = p_user_id AND v_role = 'BUYER')
       )
     FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Only a pending, paid order owned by this account can be resolved.';
    END IF;

    SELECT * INTO v_payment
      FROM public.checkout_payments
     WHERE id = v_order.checkout_payment_id
       AND status = 'success'
     FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'The verified payment for this order was not found.';
    END IF;
    IF v_payment.provider_reference IS NULL THEN
        RAISE EXCEPTION 'The provider payment reference is missing. Contact support before refunding.';
    END IF;

    SELECT * INTO v_refund
      FROM public.checkout_refunds
     WHERE order_id = p_order_id
     FOR UPDATE;
    IF FOUND THEN
        IF v_refund.order_action <> p_order_action THEN
            RAISE EXCEPTION 'A different order resolution is already in progress.';
        END IF;
        IF v_refund.status = 'success' THEN
            RETURN jsonb_build_object(
                'orderId', v_order.id,
                'orderAction', v_refund.order_action,
                'paymentReference', v_payment.provider_reference,
                'refundReference', v_refund.merchant_reference,
                'providerReference', v_refund.provider_reference,
                'amountMinor', v_refund.amount_minor,
                'status', v_refund.status
            );
        END IF;
        IF v_refund.status IN ('initializing', 'pending') THEN
            RETURN jsonb_build_object(
                'orderId', v_order.id,
                'orderAction', v_refund.order_action,
                'paymentReference', v_payment.provider_reference,
                'refundReference', v_refund.merchant_reference,
                'providerReference', v_refund.provider_reference,
                'amountMinor', v_refund.amount_minor,
                'status', v_refund.status
            );
        END IF;
        UPDATE public.checkout_refunds
           SET status = 'initializing',
               merchant_reference = 'RF' || UPPER(SUBSTRING(REPLACE(gen_random_uuid()::TEXT, '-', '') FROM 1 FOR 18)),
               provider_reference = NULL
         WHERE id = v_refund.id
        RETURNING * INTO v_refund;
    ELSE
        IF v_order.total_etb < 1.00 THEN
            RAISE EXCEPTION 'This order is below the provider minimum refund amount.';
        END IF;
        INSERT INTO public.checkout_refunds (
            checkout_payment_id, order_id, order_action, merchant_reference, amount_minor, currency, status
        )
        VALUES (
            v_payment.id,
            v_order.id,
            p_order_action,
            'RF' || UPPER(SUBSTRING(REPLACE(gen_random_uuid()::TEXT, '-', '') FROM 1 FOR 18)),
            (v_order.total_etb * 100)::BIGINT,
            'ETB',
            'initializing'
        )
        RETURNING * INTO v_refund;
    END IF;

    RETURN jsonb_build_object(
        'orderId', v_order.id,
        'orderAction', v_refund.order_action,
        'paymentReference', v_payment.provider_reference,
        'refundReference', v_refund.merchant_reference,
        'providerReference', v_refund.provider_reference,
        'amountMinor', v_refund.amount_minor,
        'status', v_refund.status
    );
END;
$function$;

CREATE OR REPLACE FUNCTION public.get_order_refund(
    p_user_id UUID,
    p_order_id UUID
)
RETURNS JSONB
LANGUAGE SQL
SECURITY DEFINER
SET search_path = ''
AS $function$
    SELECT jsonb_build_object(
        'orderId', o.id,
        'orderAction', r.order_action,
        'paymentReference', cp.provider_reference,
        'refundReference', r.merchant_reference,
        'providerReference', r.provider_reference,
        'amountMinor', r.amount_minor,
        'status', r.status
    )
      FROM public.orders AS o
      JOIN public.checkout_payments AS cp ON cp.id = o.checkout_payment_id
      JOIN public.checkout_refunds AS r ON r.order_id = o.id
     WHERE o.id = p_order_id
       AND (
           o.buyer_id = p_user_id
           OR o.farmer_id = p_user_id
           OR EXISTS (
               SELECT 1
                 FROM public.profiles AS p
                WHERE p.id = p_user_id
                  AND p.role = 'ADMIN'
                  AND p.is_active IS TRUE
           )
       )
$function$;

CREATE OR REPLACE FUNCTION public.save_order_refund(
    p_user_id UUID,
    p_order_id UUID,
    p_provider_reference TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    UPDATE public.checkout_refunds AS r
       SET provider_reference = NULLIF(p_provider_reference, ''),
           status = 'pending'
      FROM public.orders AS o
     WHERE r.order_id = p_order_id
       AND o.id = r.order_id
        AND (
            (r.order_action = 'rejected' AND o.farmer_id = p_user_id)
            OR (r.order_action = 'cancelled' AND o.buyer_id = p_user_id)
        )
       AND r.status = 'initializing';
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Refund could not be saved.';
    END IF;
    RETURN public.get_order_refund(p_user_id, p_order_id);
END;
$function$;

CREATE OR REPLACE FUNCTION public.finalize_order_refund(
    p_user_id UUID,
    p_order_id UUID,
    p_status TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF p_status NOT IN ('success', 'failed', 'pending') THEN
        RAISE EXCEPTION 'Invalid refund status.';
    END IF;
    UPDATE public.checkout_refunds AS r
       SET status = p_status
      FROM public.orders AS o
     WHERE r.order_id = p_order_id
       AND o.id = r.order_id
        AND (
            o.buyer_id = p_user_id
            OR o.farmer_id = p_user_id
            OR EXISTS (
                SELECT 1
                  FROM public.profiles AS p
                 WHERE p.id = p_user_id
                   AND p.role = 'ADMIN'
                   AND p.is_active IS TRUE
            )
        )
       AND r.status IN ('initializing', 'pending');
    RETURN public.get_order_refund(p_user_id, p_order_id);
END;
$function$;

-- All privileged payment functions are callable only by Edge Functions using
-- a server secret key. Android clients receive no database write permission.
REVOKE ALL ON FUNCTION public.prepare_checkout_payment(UUID, UUID, JSONB) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.get_checkout_payment(UUID, UUID) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.save_checkout_url(UUID, UUID, TEXT, TEXT) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.finalize_checkout_payment(UUID, UUID, TEXT, TEXT) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.prepare_order_refund(UUID, UUID, TEXT) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.get_order_refund(UUID, UUID) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.save_order_refund(UUID, UUID, TEXT) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.finalize_order_refund(UUID, UUID, TEXT) FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.prepare_checkout_payment(UUID, UUID, JSONB) TO service_role;
GRANT EXECUTE ON FUNCTION public.get_checkout_payment(UUID, UUID) TO service_role;
GRANT EXECUTE ON FUNCTION public.save_checkout_url(UUID, UUID, TEXT, TEXT) TO service_role;
GRANT EXECUTE ON FUNCTION public.finalize_checkout_payment(UUID, UUID, TEXT, TEXT) TO service_role;
GRANT EXECUTE ON FUNCTION public.prepare_order_refund(UUID, UUID, TEXT) TO service_role;
GRANT EXECUTE ON FUNCTION public.get_order_refund(UUID, UUID) TO service_role;
GRANT EXECUTE ON FUNCTION public.save_order_refund(UUID, UUID, TEXT) TO service_role;
GRANT EXECUTE ON FUNCTION public.finalize_order_refund(UUID, UUID, TEXT) TO service_role;

COMMIT;
