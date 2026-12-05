BEGIN;

-- Farmer-mediated orders replace the demo payment button. The amount and
-- inventory remain server-authoritative, but payment is arranged privately.
ALTER TABLE public.orders
    DROP CONSTRAINT IF EXISTS orders_payment_status_check;
ALTER TABLE public.orders
    ADD CONSTRAINT orders_payment_status_check
    CHECK (payment_status IN (
        'legacy_unverified', 'initializing', 'pending', 'success',
        'failed', 'cancelled', 'incomplete', 'simulated',
        'manual_unverified'
    ));

CREATE TABLE IF NOT EXISTS public.farmer_payment_details (
    farmer_id UUID PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
    contact_phone TEXT NOT NULL DEFAULT '',
    telebirr_number TEXT NOT NULL DEFAULT '',
    cbe_account_name TEXT NOT NULL DEFAULT '',
    cbe_account_number TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT pg_catalog.now(),
    CONSTRAINT farmer_payment_details_length_check CHECK (
        pg_catalog.char_length(contact_phone) <= 40
        AND pg_catalog.char_length(telebirr_number) <= 40
        AND pg_catalog.char_length(cbe_account_name) <= 100
        AND pg_catalog.char_length(cbe_account_number) <= 80
    )
);
ALTER TABLE public.farmer_payment_details ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.farmer_payment_details FROM PUBLIC, anon, authenticated;

-- Client-generated request IDs make retries safe after an uncertain network
-- response. Rows are only visible to the trusted RPC owner.
CREATE TABLE IF NOT EXISTS public.farmer_order_request_keys (
    buyer_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    request_id UUID NOT NULL,
    items JSONB NOT NULL,
    order_id UUID UNIQUE REFERENCES public.orders(id) ON DELETE RESTRICT,
    farmer_id UUID REFERENCES public.profiles(id) ON DELETE RESTRICT,
    conversation_id UUID REFERENCES public.conversations(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT pg_catalog.now(),
    PRIMARY KEY (buyer_id, request_id)
);
ALTER TABLE public.farmer_order_request_keys ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.farmer_order_request_keys FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.save_my_farmer_payment_details(
    p_contact_phone TEXT,
    p_telebirr_number TEXT,
    p_cbe_account_name TEXT,
    p_cbe_account_number TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user UUID := auth.uid();
    v_role TEXT;
    v_contact TEXT := pg_catalog.btrim(coalesce(p_contact_phone, ''));
    v_telebirr TEXT := pg_catalog.btrim(coalesce(p_telebirr_number, ''));
    v_cbe_name TEXT := pg_catalog.btrim(coalesce(p_cbe_account_name, ''));
    v_cbe_number TEXT := pg_catalog.btrim(coalesce(p_cbe_account_number, ''));
BEGIN
    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_user AND p.is_active IS TRUE
     FOR SHARE;
    IF v_user IS NULL OR NOT FOUND OR v_role <> 'FARMER' THEN
        RAISE EXCEPTION 'An active farmer account is required.';
    END IF;
    IF pg_catalog.char_length(v_contact) > 40
       OR pg_catalog.char_length(v_telebirr) > 40
       OR pg_catalog.char_length(v_cbe_name) > 100
       OR pg_catalog.char_length(v_cbe_number) > 80 THEN
        RAISE EXCEPTION 'One or more payment details are too long.';
    END IF;
    INSERT INTO public.farmer_payment_details (
        farmer_id, contact_phone, telebirr_number,
        cbe_account_name, cbe_account_number, updated_at
    ) VALUES (
        v_user, v_contact, v_telebirr, v_cbe_name, v_cbe_number, pg_catalog.now()
    )
    ON CONFLICT (farmer_id) DO UPDATE SET
        contact_phone = EXCLUDED.contact_phone,
        telebirr_number = EXCLUDED.telebirr_number,
        cbe_account_name = EXCLUDED.cbe_account_name,
        cbe_account_number = EXCLUDED.cbe_account_number,
        updated_at = EXCLUDED.updated_at;

    RETURN pg_catalog.jsonb_build_object(
        'contact_phone', v_contact,
        'telebirr_number', v_telebirr,
        'cbe_account_name', v_cbe_name,
        'cbe_account_number', v_cbe_number
    );
END;
$function$;

CREATE OR REPLACE FUNCTION public.get_my_farmer_payment_details()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user UUID := auth.uid();
    v_role TEXT;
    v_details public.farmer_payment_details%ROWTYPE;
BEGIN
    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_user AND p.is_active IS TRUE;
    IF v_user IS NULL OR NOT FOUND OR v_role <> 'FARMER' THEN
        RAISE EXCEPTION 'An active farmer account is required.';
    END IF;
    SELECT d.* INTO v_details
      FROM public.farmer_payment_details AS d
     WHERE d.farmer_id = v_user;
    RETURN pg_catalog.jsonb_build_object(
        'contact_phone', coalesce(v_details.contact_phone, ''),
        'telebirr_number', coalesce(v_details.telebirr_number, ''),
        'cbe_account_name', coalesce(v_details.cbe_account_name, ''),
        'cbe_account_number', coalesce(v_details.cbe_account_number, '')
    );
END;
$function$;

-- Reveal a farmer's contact/payment details only to an active buyer who has
-- at least one of that farmer's products in the current cart.
CREATE OR REPLACE FUNCTION public.get_cart_farmer_contact(p_farmer_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user UUID := auth.uid();
    v_role TEXT;
    v_contact JSONB;
BEGIN
    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_user AND p.is_active IS TRUE;
    IF v_user IS NULL OR NOT FOUND OR v_role <> 'BUYER' THEN
        RAISE EXCEPTION 'An active buyer account is required.';
    END IF;

    SELECT pg_catalog.jsonb_build_object(
        'farmer_id', p.id,
        'display_name', p.display_name,
        'email', p.email,
        'contact_phone', coalesce(d.contact_phone, ''),
        'telebirr_number', coalesce(d.telebirr_number, ''),
        'cbe_account_name', coalesce(d.cbe_account_name, ''),
        'cbe_account_number', coalesce(d.cbe_account_number, '')
    )
      INTO v_contact
      FROM public.profiles AS p
      LEFT JOIN public.farmer_payment_details AS d ON d.farmer_id = p.id
     WHERE p.id = p_farmer_id
       AND p.role = 'FARMER'
       AND p.is_active IS TRUE
       AND EXISTS (
           SELECT 1
             FROM public.carts AS c
             JOIN public.cart_items AS ci ON ci.cart_id = c.id
             JOIN public.products AS pr ON pr.id = ci.product_id
            WHERE c.user_id = v_user
              AND pr.seller_id = p.id
       );
    IF v_contact IS NULL THEN
        RAISE EXCEPTION 'Farmer details are unavailable for this cart.';
    END IF;
    RETURN v_contact;
END;
$function$;

CREATE OR REPLACE FUNCTION public.create_farmer_order_request(
    p_request_id UUID,
    p_items JSONB
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_buyer UUID := auth.uid();
    v_role TEXT;
    v_cart_id UUID;
    v_payload JSONB;
    v_item RECORD;
    v_product RECORD;
    v_farmer UUID;
    v_order UUID;
    v_conversation UUID;
    v_total NUMERIC(12,2);
    v_expected INTEGER;
    v_matched INTEGER;
    v_inserted INTEGER;
    v_existing public.farmer_order_request_keys%ROWTYPE;
    v_message TEXT;
BEGIN
    IF v_buyer IS NULL OR p_request_id IS NULL
       OR p_items IS NULL OR pg_catalog.jsonb_typeof(p_items) IS DISTINCT FROM 'array'
       OR pg_catalog.jsonb_array_length(p_items) = 0
       OR pg_catalog.jsonb_array_length(p_items) > 50 THEN
        RAISE EXCEPTION 'A buyer, request ID, and one to fifty cart items are required.';
    END IF;
    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_buyer AND p.is_active IS TRUE
     FOR SHARE;
    IF NOT FOUND OR v_role <> 'BUYER' THEN
        RAISE EXCEPTION 'An active buyer account is required.';
    END IF;
    IF EXISTS (
        SELECT 1
          FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
         WHERE x.product_id IS NULL OR x.quantity IS NULL OR x.quantity <= 0
            OR x.quantity <> pg_catalog.round(x.quantity, 2)
    ) THEN
        RAISE EXCEPTION 'Invalid product ID or quantity.';
    END IF;
    SELECT pg_catalog.count(*) INTO v_expected
      FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC);
    IF v_expected <> pg_catalog.jsonb_array_length(p_items)
       OR EXISTS (
          SELECT x.product_id
            FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
           GROUP BY x.product_id HAVING pg_catalog.count(*) > 1
       ) THEN
        RAISE EXCEPTION 'Invalid or duplicate cart items.';
    END IF;
    SELECT pg_catalog.jsonb_agg(
        pg_catalog.jsonb_build_object('product_id', x.product_id, 'quantity', x.quantity)
        ORDER BY x.product_id
    ) INTO v_payload
      FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC);

    INSERT INTO public.farmer_order_request_keys (buyer_id, request_id, items)
    VALUES (v_buyer, p_request_id, v_payload)
    ON CONFLICT (buyer_id, request_id) DO NOTHING;
    GET DIAGNOSTICS v_inserted = ROW_COUNT;
    IF v_inserted = 0 THEN
        SELECT r.* INTO v_existing
          FROM public.farmer_order_request_keys AS r
         WHERE r.buyer_id = v_buyer AND r.request_id = p_request_id
         FOR UPDATE;
        IF v_existing.items IS DISTINCT FROM v_payload THEN
            RAISE EXCEPTION 'This request ID is already bound to different cart items.';
        END IF;
        IF v_existing.order_id IS NULL OR v_existing.conversation_id IS NULL THEN
            RAISE EXCEPTION 'The earlier order request did not finish; retry with a new request.';
        END IF;
        RETURN pg_catalog.jsonb_build_object(
            'order_id', v_existing.order_id,
            'farmer_id', v_existing.farmer_id,
            'conversation_id', v_existing.conversation_id
        );
    END IF;

    SELECT c.id INTO v_cart_id
      FROM public.carts AS c
     WHERE c.user_id = v_buyer
     FOR UPDATE;
    IF v_cart_id IS NULL THEN
        RAISE EXCEPTION 'Your cart is empty.';
    END IF;
    PERFORM 1
      FROM public.cart_items AS ci
     WHERE ci.cart_id = v_cart_id
       AND ci.product_id IN (
           SELECT x.product_id
             FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
       )
     FOR UPDATE;
    SELECT pg_catalog.count(*) INTO v_matched
      FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
      JOIN public.cart_items AS ci
        ON ci.cart_id = v_cart_id AND ci.product_id = x.product_id AND ci.quantity = x.quantity;
    IF v_matched <> v_expected THEN
        RAISE EXCEPTION 'The requested items changed in your cart. Refresh and try again.';
    END IF;

    FOR v_item IN
        SELECT x.product_id, x.quantity
          FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
         ORDER BY x.product_id
    LOOP
        SELECT p.id, p.seller_id, p.name, p.price_etb, p.quantity, p.status
          INTO v_product
          FROM public.products AS p
         WHERE p.id = v_item.product_id
         FOR UPDATE;
        IF NOT FOUND OR v_product.status <> 'published' THEN
            RAISE EXCEPTION 'A requested product is no longer available.';
        END IF;
        IF v_product.quantity < v_item.quantity THEN
            RAISE EXCEPTION 'There is not enough stock for "%".', v_product.name;
        END IF;
        IF v_product.seller_id = v_buyer THEN
            RAISE EXCEPTION 'You cannot order your own product.';
        END IF;
        IF v_farmer IS NULL THEN
            v_farmer := v_product.seller_id;
        ELSIF v_farmer <> v_product.seller_id THEN
            RAISE EXCEPTION 'Send a separate request for each farmer.';
        END IF;
        PERFORM 1
          FROM public.profiles AS f
         WHERE f.id = v_product.seller_id AND f.role = 'FARMER' AND f.is_active IS TRUE
         FOR SHARE;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'A seller is no longer active.';
        END IF;
    END LOOP;

    SELECT pg_catalog.round(pg_catalog.sum(x.quantity * p.price_etb), 2)
      INTO v_total
      FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
      JOIN public.products AS p ON p.id = x.product_id;
    INSERT INTO public.orders (buyer_id, farmer_id, status, total_etb, created_at, updated_at)
    VALUES (v_buyer, v_farmer, 'pending', v_total, pg_catalog.now(), pg_catalog.now())
    RETURNING id INTO v_order;

    FOR v_item IN
        SELECT x.product_id, x.quantity, p.name, p.price_etb
          FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
          JOIN public.products AS p ON p.id = x.product_id
         ORDER BY p.id
    LOOP
        INSERT INTO public.order_items (order_id, product_id, product_name, quantity, unit_price_etb)
        VALUES (v_order, v_item.product_id, v_item.name, v_item.quantity, v_item.price_etb);
        UPDATE public.products
           SET quantity = quantity - v_item.quantity, updated_at = pg_catalog.now()
         WHERE id = v_item.product_id AND quantity >= v_item.quantity;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Stock changed while sending the order request. Try again.';
        END IF;
    END LOOP;
    DELETE FROM public.cart_items AS ci
     WHERE ci.cart_id = v_cart_id
       AND ci.product_id IN (
           SELECT x.product_id
             FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
       );

    -- The first product provides the existing product-scoped chat context.
    INSERT INTO public.conversations (product_id, buyer_id, farmer_id)
    SELECT x.product_id, v_buyer, v_farmer
      FROM pg_catalog.jsonb_to_recordset(p_items) AS x(product_id UUID, quantity NUMERIC)
     ORDER BY x.product_id
     LIMIT 1
    ON CONFLICT ON CONSTRAINT uq_conversation_product_buyer
    DO UPDATE SET last_message_at = EXCLUDED.last_message_at
    RETURNING id INTO v_conversation;

    SELECT 'Order request #' || pg_catalog.left(v_order::TEXT, 8) ||
           E'\nItems: ' ||
           pg_catalog.string_agg(oi.product_name || ' × ' || oi.quantity::TEXT, ', ' ORDER BY oi.product_name) ||
           E'\nPlease confirm availability and discuss payment and delivery with me here.'
      INTO v_message
      FROM public.order_items AS oi
     WHERE oi.order_id = v_order;
    INSERT INTO public.messages (conversation_id, sender_id, body)
    VALUES (v_conversation, v_buyer, pg_catalog.left(v_message, 4000));

    UPDATE public.orders
       SET payment_status = 'manual_unverified', updated_at = pg_catalog.now()
     WHERE id = v_order;
    UPDATE public.farmer_order_request_keys
       SET order_id = v_order, farmer_id = v_farmer, conversation_id = v_conversation
     WHERE buyer_id = v_buyer AND request_id = p_request_id;

    RETURN pg_catalog.jsonb_build_object(
        'order_id', v_order,
        'farmer_id', v_farmer,
        'conversation_id', v_conversation
    );
END;
$function$;

CREATE OR REPLACE FUNCTION public.resolve_farmer_order_request(
    p_order_id UUID,
    p_action TEXT
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user UUID := auth.uid();
    v_role TEXT;
    v_order public.orders%ROWTYPE;
    v_next_status TEXT;
BEGIN
    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_user AND p.is_active IS TRUE
     FOR SHARE;
    IF v_user IS NULL OR NOT FOUND OR v_role NOT IN ('BUYER', 'FARMER') THEN
        RAISE EXCEPTION 'An active buyer or farmer account is required.';
    END IF;
    SELECT o.* INTO v_order
      FROM public.orders AS o
     WHERE o.id = p_order_id
     FOR UPDATE;
    IF NOT FOUND OR v_order.payment_status <> 'manual_unverified' THEN
        RAISE EXCEPTION 'This is not an open farmer-mediated order.';
    END IF;
    IF v_role = 'FARMER' AND v_order.farmer_id = v_user
       AND v_order.status = 'pending' AND p_action = 'accept' THEN
        v_next_status := 'accepted';
    ELSIF v_role = 'FARMER' AND v_order.farmer_id = v_user
       AND v_order.status = 'pending' AND p_action = 'decline' THEN
        v_next_status := 'rejected';
    ELSIF v_role = 'FARMER' AND v_order.farmer_id = v_user
       AND v_order.status = 'accepted' AND p_action = 'complete' THEN
        v_next_status := 'completed';
    ELSIF v_role = 'BUYER' AND v_order.buyer_id = v_user
       AND v_order.status IN ('pending', 'accepted') AND p_action = 'cancel' THEN
        v_next_status := 'cancelled';
    ELSE
        RAISE EXCEPTION 'You cannot perform that action on this order.';
    END IF;
    UPDATE public.orders SET status = v_next_status, updated_at = pg_catalog.now()
     WHERE id = p_order_id;
    RETURN TRUE;
END;
$function$;

-- Keep farmer visibility limited to their assigned orders, including the
-- new unpaid/manual-request state. Buyers and admins retain existing access.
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
            AND payment_status IN ('success', 'legacy_unverified', 'simulated', 'manual_unverified')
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
                   AND o.payment_status IN ('success', 'legacy_unverified', 'simulated', 'manual_unverified')
               )
               OR public.get_my_role() = 'ADMIN'
           )
    )
);

CREATE OR REPLACE FUNCTION public.enforce_order_status_transition()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = ''
AS $function$
BEGIN
    IF OLD.status IS NOT DISTINCT FROM NEW.status THEN RETURN NEW; END IF;
    IF OLD.status = 'pending' AND NEW.status = 'accepted'
       AND NEW.payment_status IN ('success', 'simulated', 'manual_unverified')
       AND NEW.refund_status IN ('', 'failed') THEN RETURN NEW; END IF;
    IF OLD.status = 'accepted' AND NEW.status = 'completed'
       AND NEW.payment_status IN ('success', 'simulated', 'manual_unverified')
       AND NEW.refund_status IN ('', 'failed') THEN RETURN NEW; END IF;
    IF OLD.status = 'pending' AND NEW.status = 'cancelled'
       AND (
           NEW.payment_status IN ('failed', 'cancelled', 'incomplete', 'simulated', 'manual_unverified')
           OR (NEW.payment_status = 'success' AND NEW.refund_status = 'success')
       ) THEN RETURN NEW; END IF;
    IF OLD.status = 'accepted' AND NEW.status = 'cancelled'
       AND NEW.payment_status = 'manual_unverified'
       AND NEW.refund_status IN ('', 'failed') THEN RETURN NEW; END IF;
    IF OLD.status = 'pending' AND NEW.status = 'rejected'
       AND (
           NEW.payment_status IN ('simulated', 'manual_unverified')
           OR (NEW.payment_status = 'success' AND NEW.refund_status = 'success')
       ) THEN RETURN NEW; END IF;
    RAISE EXCEPTION 'This order status transition is not allowed.';
END;
$function$;
REVOKE ALL ON FUNCTION public.enforce_order_status_transition() FROM PUBLIC, anon, authenticated;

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
    v_refund_action TEXT;
BEGIN
    IF OLD.payment_status IS DISTINCT FROM NEW.payment_status THEN
        IF NEW.payment_status = 'success' THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (NEW.farmer_id, 'New paid order', 'A buyer placed a paid order. Review it in your orders.', 'order', NEW.id::TEXT);
        ELSIF NEW.payment_status = 'simulated' THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (NEW.farmer_id, 'New demo order', 'A buyer placed a demo order. No money was charged.', 'order', NEW.id::TEXT);
        ELSIF NEW.payment_status = 'manual_unverified' THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (NEW.farmer_id, 'New order request', 'A buyer sent an order request. Reply in chat to arrange payment and delivery.', 'order', NEW.id::TEXT);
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
        v_recipient_id := NULL; v_title := NULL; v_body := NULL;
        IF NEW.status = 'accepted' THEN
            v_recipient_id := NEW.buyer_id; v_title := 'Order accepted'; v_body := 'The farmer accepted your request. Confirm payment and delivery details in chat.';
        ELSIF NEW.status = 'completed' THEN
            v_recipient_id := NEW.buyer_id; v_title := 'Order completed'; v_body := 'The farmer marked your order as completed.';
        ELSIF NEW.status = 'rejected' THEN
            v_recipient_id := NEW.buyer_id;
            IF NEW.payment_status = 'simulated' THEN
                v_title := 'Demo order declined'; v_body := 'The farmer declined the demo order. Reserved stock was restored.';
            ELSIF NEW.payment_status = 'manual_unverified' THEN
                v_title := 'Order request declined'; v_body := 'The farmer declined your request. Reserved stock was restored.';
            ELSE
                v_title := 'Order rejected'; v_body := 'The farmer rejected this order and its refund was confirmed.';
            END IF;
        ELSIF NEW.status = 'cancelled'
          AND (NEW.payment_status IN ('simulated', 'manual_unverified')
               OR (NEW.payment_status = 'success' AND NEW.refund_status = 'success')) THEN
            v_recipient_id := NEW.farmer_id;
            IF NEW.payment_status = 'manual_unverified' THEN
                v_title := 'Order request cancelled'; v_body := 'The buyer cancelled the request. Reserved stock was restored.';
            ELSIF NEW.payment_status = 'simulated' THEN
                v_title := 'Demo order cancelled'; v_body := 'The buyer cancelled the demo order. Reserved stock was restored.';
            ELSE
                v_title := 'Order cancelled'; v_body := 'The buyer cancelled this order and the refund was confirmed.';
            END IF;
        END IF;
        IF v_recipient_id IS NOT NULL THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (v_recipient_id, v_title, v_body, 'order', NEW.id::TEXT);
        END IF;
    END IF;
    RETURN NEW;
END;
$function$;
REVOKE ALL ON FUNCTION public.notify_order_event() FROM PUBLIC, anon, authenticated;

REVOKE ALL ON FUNCTION public.complete_demo_checkout(UUID, JSONB, TEXT) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.create_farmer_order_request(UUID, JSONB) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.resolve_farmer_order_request(UUID, TEXT) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.get_my_farmer_payment_details() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.save_my_farmer_payment_details(TEXT, TEXT, TEXT, TEXT) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.get_cart_farmer_contact(UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_farmer_order_request(UUID, JSONB) TO authenticated;
GRANT EXECUTE ON FUNCTION public.resolve_farmer_order_request(UUID, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_my_farmer_payment_details() TO authenticated;
GRANT EXECUTE ON FUNCTION public.save_my_farmer_payment_details(TEXT, TEXT, TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_cart_farmer_contact(UUID) TO authenticated;

COMMENT ON TABLE public.farmer_payment_details IS
'Private farmer-provided contact and payment details exposed to buyers only while that farmer has products in their cart.';
COMMENT ON TABLE public.farmer_order_request_keys IS
'Internal idempotency keys for atomic buyer requests to one farmer.';

COMMIT;
