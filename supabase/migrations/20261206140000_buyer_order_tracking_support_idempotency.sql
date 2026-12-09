BEGIN;

-- Link each automatic order message to the order row and expand it with the
-- complete line-item and total details before the order transaction commits.
ALTER TABLE public.messages
    ADD COLUMN IF NOT EXISTS order_id UUID REFERENCES public.orders(id) ON DELETE SET NULL;

CREATE UNIQUE INDEX IF NOT EXISTS messages_order_id_unique_idx
    ON public.messages (order_id)
    WHERE order_id IS NOT NULL;

CREATE OR REPLACE FUNCTION public.attach_order_request_to_chat_message()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_total NUMERIC(12, 2);
    v_body TEXT;
    v_updated INTEGER;
BEGIN
    SELECT o.total_etb INTO v_total
      FROM public.orders AS o
     WHERE o.id = NEW.order_id
       AND o.buyer_id = NEW.buyer_id
       AND o.farmer_id = NEW.farmer_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'The order request could not be linked to its buyer and farmer.';
    END IF;

    SELECT 'Order request #' || NEW.order_id::TEXT || E'\nItems:\n' ||
           pg_catalog.string_agg(
               oi.product_name || ' × ' || oi.quantity::TEXT ||
               ' @ ETB ' || pg_catalog.to_char(oi.unit_price_etb, 'FM999999999999990.00') ||
               ' = ETB ' || pg_catalog.to_char(oi.quantity * oi.unit_price_etb, 'FM999999999999990.00'),
               E'\n' ORDER BY oi.product_name
           ) ||
           E'\nTotal: ETB ' || pg_catalog.to_char(v_total, 'FM999999999999990.00') ||
           E'\nPlease confirm availability and discuss payment and delivery with me here.'
      INTO v_body
      FROM public.order_items AS oi
     WHERE oi.order_id = NEW.order_id;

    UPDATE public.messages AS m
       SET order_id = NEW.order_id,
           body = pg_catalog.left(v_body, 4000)
     WHERE m.id = (
           SELECT candidate.id
             FROM public.messages AS candidate
            WHERE candidate.conversation_id = NEW.conversation_id
              AND candidate.sender_id = NEW.buyer_id
              AND candidate.order_id IS NULL
              AND candidate.body LIKE
                  'Order request #' || pg_catalog.left(NEW.order_id::TEXT, 8) || E'\nItems:%'
            ORDER BY candidate.created_at DESC, candidate.id DESC
            LIMIT 1
     );
    GET DIAGNOSTICS v_updated = ROW_COUNT;
    IF v_updated <> 1 THEN
        RAISE EXCEPTION 'The automatic order message could not be linked to the order.';
    END IF;
    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.attach_order_request_to_chat_message()
    FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_attach_order_request_to_chat_message
    ON public.farmer_order_request_keys;
CREATE TRIGGER trg_attach_order_request_to_chat_message
AFTER UPDATE OF order_id, conversation_id ON public.farmer_order_request_keys
FOR EACH ROW
WHEN (OLD.order_id IS NULL AND NEW.order_id IS NOT NULL AND NEW.conversation_id IS NOT NULL)
EXECUTE FUNCTION public.attach_order_request_to_chat_message();

-- Keep a client request key on each support thread so retrying after a lost
-- response returns the existing conversation instead of creating a duplicate.
ALTER TABLE public.support_conversations
    ADD COLUMN IF NOT EXISTS client_request_id UUID;

CREATE UNIQUE INDEX IF NOT EXISTS support_conversations_owner_request_id_idx
    ON public.support_conversations (opened_by, client_request_id);

GRANT INSERT (opened_by, subject, client_request_id)
    ON public.support_conversations TO authenticated;

CREATE OR REPLACE FUNCTION public.create_support_conversation(
    p_subject TEXT,
    p_body TEXT,
    p_request_id UUID
)
RETURNS UUID
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $function$
DECLARE
    v_user_id UUID := auth.uid();
    v_conversation_id UUID;
BEGIN
    IF v_user_id IS NULL OR public.get_my_is_active() IS NOT TRUE
       OR public.get_my_role() NOT IN ('BUYER', 'FARMER', 'ADMIN') THEN
        RAISE EXCEPTION 'An active buyer, farmer, or admin account is required.';
    END IF;
    IF p_request_id IS NULL THEN
        RAISE EXCEPTION 'A support request ID is required.';
    END IF;
    IF char_length(btrim(p_subject)) NOT BETWEEN 1 AND 120
       OR char_length(btrim(p_body)) NOT BETWEEN 1 AND 4000 THEN
        RAISE EXCEPTION 'Enter a subject and a message of up to 4,000 characters.';
    END IF;

    INSERT INTO public.support_conversations (opened_by, subject, client_request_id)
    VALUES (v_user_id, btrim(p_subject), p_request_id)
    ON CONFLICT (opened_by, client_request_id) DO NOTHING
    RETURNING id INTO v_conversation_id;

    IF v_conversation_id IS NULL THEN
        SELECT c.id INTO v_conversation_id
          FROM public.support_conversations AS c
         WHERE c.opened_by = v_user_id
           AND c.client_request_id = p_request_id;
        IF v_conversation_id IS NULL THEN
            RAISE EXCEPTION 'The earlier support request could not be recovered. Try again.';
        END IF;
        RETURN v_conversation_id;
    END IF;

    INSERT INTO public.support_messages (conversation_id, sender_id, body)
    VALUES (v_conversation_id, v_user_id, btrim(p_body));

    RETURN v_conversation_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.create_support_conversation(TEXT, TEXT, UUID)
    FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_support_conversation(TEXT, TEXT, UUID)
    TO authenticated;

-- Include the current database status in the buyer's existing request lookup.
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
    v_status TEXT;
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
           r.conversation_id,
           o.status
      INTO v_found, v_committed, v_order, v_farmer, v_conversation, v_status
      FROM public.farmer_order_request_keys AS r
      LEFT JOIN public.orders AS o ON o.id = r.order_id
     WHERE r.buyer_id = v_buyer AND r.request_id = p_request_id;

    IF NOT FOUND THEN
        RETURN pg_catalog.jsonb_build_object(
            'found', FALSE,
            'committed', FALSE,
            'status', NULL
        );
    END IF;
    RETURN pg_catalog.jsonb_build_object(
        'found', v_found,
        'committed', v_committed,
        'order_id', v_order,
        'farmer_id', v_farmer,
        'conversation_id', v_conversation,
        'status', v_status
    );
END;
$function$;

REVOKE ALL ON FUNCTION public.get_farmer_order_request_status(UUID)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_farmer_order_request_status(UUID)
    TO authenticated;

NOTIFY pgrst, 'reload schema';
COMMIT;
