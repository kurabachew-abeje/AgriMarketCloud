-- Create participant-visible in-app notifications for messaging and order events.
-- Local migration source only; this file has not been applied to Supabase.

BEGIN;

CREATE OR REPLACE FUNCTION public.notify_new_message()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_buyer_id UUID;
    v_farmer_id UUID;
    v_recipient_id UUID;
BEGIN
    SELECT c.buyer_id, c.farmer_id
      INTO v_buyer_id, v_farmer_id
      FROM public.conversations AS c
     WHERE c.id = NEW.conversation_id;

    IF NOT FOUND THEN
        RETURN NEW;
    END IF;

    IF NEW.sender_id = v_buyer_id THEN
        v_recipient_id := v_farmer_id;
    ELSIF NEW.sender_id = v_farmer_id THEN
        v_recipient_id := v_buyer_id;
    ELSE
        RETURN NEW;
    END IF;

    INSERT INTO public.notifications (
        user_id, title, body, notification_type, reference_id
    )
    VALUES (
        v_recipient_id,
        'New marketplace message',
        LEFT(NEW.body, 180),
        'message',
        NEW.conversation_id::TEXT
    );

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.notify_new_message()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_notify_new_message ON public.messages;
CREATE TRIGGER trg_notify_new_message
AFTER INSERT ON public.messages
FOR EACH ROW EXECUTE FUNCTION public.notify_new_message();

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
            INSERT INTO public.notifications (
                user_id, title, body, notification_type, reference_id
            ) VALUES (
                NEW.farmer_id, 'New paid order',
                'A buyer placed a paid order. Review it in your orders.',
                'order', NEW.id::TEXT
            );
        ELSIF NEW.payment_status IN ('failed', 'cancelled', 'incomplete') THEN
            INSERT INTO public.notifications (
                user_id, title, body, notification_type, reference_id
            ) VALUES (
                NEW.buyer_id, 'Checkout ended',
                'The payment did not complete. Reserved items were returned to your cart.',
                'payment', NEW.id::TEXT
            );
        END IF;
    END IF;

    IF OLD.refund_status IS DISTINCT FROM NEW.refund_status THEN
        SELECT cr.order_action
          INTO v_refund_action
          FROM public.checkout_refunds AS cr
         WHERE cr.order_id = NEW.id;

        IF NEW.refund_status = 'pending' THEN
            IF v_refund_action = 'rejected' THEN
                v_recipient_id := NEW.buyer_id;
                v_title := 'Refund started';
                v_body := 'The farmer requested a refund for this order.';
            ELSIF v_refund_action = 'cancelled' THEN
                v_recipient_id := NEW.farmer_id;
                v_title := 'Cancellation requested';
                v_body := 'The buyer requested to cancel this order.';
            END IF;
        ELSIF NEW.refund_status = 'failed' THEN
            IF v_refund_action = 'rejected' THEN
                v_recipient_id := NEW.farmer_id;
            ELSIF v_refund_action = 'cancelled' THEN
                v_recipient_id := NEW.buyer_id;
            END IF;
            v_title := 'Refund needs review';
            v_body := 'The payment provider could not confirm the refund.';
        END IF;

        IF v_recipient_id IS NOT NULL THEN
            INSERT INTO public.notifications (
                user_id, title, body, notification_type, reference_id
            ) VALUES (
                v_recipient_id, v_title, v_body, 'refund', NEW.id::TEXT
            );
        END IF;
    END IF;

    IF OLD.status IS DISTINCT FROM NEW.status THEN
        v_recipient_id := NULL;
        v_title := NULL;
        v_body := NULL;
        v_type := 'order';

        IF NEW.status = 'accepted' THEN
            v_recipient_id := NEW.buyer_id;
            v_title := 'Order accepted';
            v_body := 'The farmer accepted your order.';
        ELSIF NEW.status = 'completed' THEN
            v_recipient_id := NEW.buyer_id;
            v_title := 'Order completed';
            v_body := 'The farmer marked your order as completed.';
        ELSIF NEW.status = 'rejected' THEN
            v_recipient_id := NEW.buyer_id;
            v_title := 'Order rejected';
            v_body := 'The farmer rejected your order and the refund was confirmed.';
            v_type := 'refund';
        ELSIF NEW.status = 'cancelled'
              AND NEW.payment_status = 'success'
              AND NEW.refund_status = 'success' THEN
            v_recipient_id := NEW.farmer_id;
            v_title := 'Order cancelled';
            v_body := 'The buyer cancelled this order and the refund was confirmed.';
            v_type := 'refund';
        END IF;

        IF v_recipient_id IS NOT NULL THEN
            INSERT INTO public.notifications (
                user_id, title, body, notification_type, reference_id
            ) VALUES (
                v_recipient_id, v_title, v_body, v_type, NEW.id::TEXT
            );
        END IF;
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.notify_order_event()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_notify_order_event ON public.orders;
CREATE TRIGGER trg_notify_order_event
AFTER UPDATE OF status, payment_status, refund_status ON public.orders
FOR EACH ROW EXECUTE FUNCTION public.notify_order_event();

COMMIT;
