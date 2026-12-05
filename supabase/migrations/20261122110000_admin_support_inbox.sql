-- Add a private support inbox. Marketplace buyer/farmer chats remain participant-only.
-- Local migration source only; not deployed to the connected Supabase project.

BEGIN;

DROP POLICY IF EXISTS "conversations_participant_or_admin_read" ON public.conversations;
CREATE POLICY "conversations_participant_read"
ON public.conversations FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (buyer_id = auth.uid() OR farmer_id = auth.uid())
);

DROP POLICY IF EXISTS "messages_participant_read" ON public.messages;
CREATE POLICY "messages_participant_read"
ON public.messages FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.conversations AS c
        WHERE c.id = conversation_id
          AND (c.buyer_id = auth.uid() OR c.farmer_id = auth.uid())
    )
);

CREATE TABLE public.support_conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    opened_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    subject TEXT NOT NULL CHECK (char_length(btrim(subject)) BETWEEN 1 AND 120),
    status TEXT NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'closed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE public.support_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES public.support_conversations(id) ON DELETE CASCADE,
    sender_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    body TEXT NOT NULL CHECK (char_length(btrim(body)) BETWEEN 1 AND 4000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    read_at TIMESTAMPTZ
);

CREATE INDEX support_conversations_opened_by_updated_idx
    ON public.support_conversations (opened_by, updated_at DESC);
CREATE INDEX support_messages_conversation_created_idx
    ON public.support_messages (conversation_id, created_at DESC);
CREATE INDEX support_messages_unread_idx
    ON public.support_messages (conversation_id, read_at)
    WHERE read_at IS NULL;

ALTER TABLE public.support_conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.support_messages ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.support_conversations FROM PUBLIC, anon, authenticated;
REVOKE ALL ON public.support_messages FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.support_conversations TO authenticated;
GRANT INSERT (opened_by, subject) ON public.support_conversations TO authenticated;
GRANT SELECT ON public.support_messages TO authenticated;
GRANT INSERT (conversation_id, sender_id, body) ON public.support_messages TO authenticated;
GRANT UPDATE (read_at) ON public.support_messages TO authenticated;

CREATE POLICY support_conversations_owner_or_admin_read
ON public.support_conversations FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (opened_by = auth.uid() OR public.get_my_role() = 'ADMIN')
);

CREATE POLICY support_conversations_open_for_active_users
ON public.support_conversations FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND opened_by = auth.uid()
    AND public.get_my_role() IN ('BUYER', 'FARMER', 'ADMIN')
);

CREATE POLICY support_messages_owner_or_admin_read
ON public.support_messages FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1 FROM public.support_conversations AS c
        WHERE c.id = conversation_id
          AND (c.opened_by = auth.uid() OR public.get_my_role() = 'ADMIN')
    )
);

CREATE POLICY support_messages_owner_or_admin_insert
ON public.support_messages FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND sender_id = auth.uid()
    AND EXISTS (
        SELECT 1 FROM public.support_conversations AS c
        WHERE c.id = conversation_id
          AND (c.opened_by = auth.uid() OR public.get_my_role() = 'ADMIN')
          AND c.status = 'open'
    )
);

CREATE POLICY support_messages_received_read_receipt
ON public.support_messages FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND read_at IS NULL
    AND sender_id <> auth.uid()
    AND EXISTS (
        SELECT 1 FROM public.support_conversations AS c
        WHERE c.id = conversation_id
          AND (c.opened_by = auth.uid() OR public.get_my_role() = 'ADMIN')
    )
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND read_at IS NOT NULL
    AND sender_id <> auth.uid()
    AND EXISTS (
        SELECT 1 FROM public.support_conversations AS c
        WHERE c.id = conversation_id
          AND (c.opened_by = auth.uid() OR public.get_my_role() = 'ADMIN')
    )
);

CREATE OR REPLACE FUNCTION public.create_support_conversation(p_subject TEXT, p_body TEXT)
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
    IF char_length(btrim(p_subject)) NOT BETWEEN 1 AND 120
       OR char_length(btrim(p_body)) NOT BETWEEN 1 AND 4000 THEN
        RAISE EXCEPTION 'Enter a subject and a message of up to 4,000 characters.';
    END IF;

    INSERT INTO public.support_conversations (opened_by, subject)
    VALUES (v_user_id, btrim(p_subject))
    RETURNING id INTO v_conversation_id;

    INSERT INTO public.support_messages (conversation_id, sender_id, body)
    VALUES (v_conversation_id, v_user_id, btrim(p_body));

    RETURN v_conversation_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.create_support_conversation(TEXT, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_support_conversation(TEXT, TEXT) TO authenticated;

CREATE OR REPLACE FUNCTION public.touch_support_conversation()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    UPDATE public.support_conversations
       SET updated_at = NEW.created_at
     WHERE id = NEW.conversation_id;
    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.touch_support_conversation() FROM PUBLIC, anon, authenticated;
CREATE TRIGGER trg_touch_support_conversation
AFTER INSERT ON public.support_messages
FOR EACH ROW EXECUTE FUNCTION public.touch_support_conversation();

CREATE OR REPLACE FUNCTION public.notify_support_message()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_owner_id UUID;
    v_sender_role TEXT;
BEGIN
    SELECT c.opened_by INTO v_owner_id
      FROM public.support_conversations AS c
     WHERE c.id = NEW.conversation_id;
    SELECT p.role INTO v_sender_role
      FROM public.profiles AS p
     WHERE p.id = NEW.sender_id;

    IF v_owner_id IS NULL THEN
        RETURN NEW;
    END IF;

    IF NEW.sender_id = v_owner_id AND v_sender_role <> 'ADMIN' THEN
        INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
        SELECT p.id, 'New support message', LEFT(NEW.body, 180), 'support', NEW.conversation_id::TEXT
          FROM public.profiles AS p
         WHERE p.role = 'ADMIN' AND p.is_active IS TRUE;
    ELSIF NEW.sender_id = v_owner_id AND v_sender_role = 'ADMIN' THEN
        INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
        SELECT p.id, 'New admin support message', LEFT(NEW.body, 180), 'support', NEW.conversation_id::TEXT
          FROM public.profiles AS p
         WHERE p.role = 'ADMIN' AND p.is_active IS TRUE AND p.id <> NEW.sender_id;
    ELSE
        INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
        VALUES (v_owner_id, 'Support replied', LEFT(NEW.body, 180), 'support', NEW.conversation_id::TEXT);
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.notify_support_message() FROM PUBLIC, anon, authenticated;
CREATE TRIGGER trg_notify_support_message
AFTER INSERT ON public.support_messages
FOR EACH ROW EXECUTE FUNCTION public.notify_support_message();

COMMIT;
