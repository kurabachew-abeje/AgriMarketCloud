-- Route support conversations to a selected active Admin and advisory questions
-- to a selected active Expert. Existing unassigned rows remain readable.
BEGIN;

ALTER TABLE public.support_conversations
    ADD COLUMN IF NOT EXISTS assigned_admin_id UUID
        REFERENCES public.profiles(id) ON DELETE RESTRICT;

CREATE INDEX IF NOT EXISTS support_conversations_assigned_admin_updated_idx
    ON public.support_conversations (assigned_admin_id, updated_at DESC)
    WHERE assigned_admin_id IS NOT NULL;

CREATE OR REPLACE FUNCTION public.list_support_admins()
RETURNS TABLE(admin_id UUID, display_name TEXT)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() NOT IN ('BUYER', 'FARMER', 'EXPERT') THEN
        RAISE EXCEPTION 'An active Buyer, Farmer, or Expert account is required.';
    END IF;

    RETURN QUERY
    SELECT p.id, p.display_name
      FROM public.profiles AS p
     WHERE p.role = 'ADMIN'
       AND p.is_active IS TRUE
     ORDER BY pg_catalog.lower(p.display_name), p.id;
END;
$function$;

REVOKE ALL ON FUNCTION public.list_support_admins() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.list_support_admins() TO authenticated;

CREATE OR REPLACE FUNCTION public.list_active_experts()
RETURNS TABLE(expert_id UUID, display_name TEXT)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() NOT IN ('BUYER', 'FARMER') THEN
        RAISE EXCEPTION 'An active Buyer or Farmer account is required.';
    END IF;

    RETURN QUERY
    SELECT p.id, p.display_name
      FROM public.profiles AS p
     WHERE p.role = 'EXPERT'
       AND p.is_active IS TRUE
     ORDER BY pg_catalog.lower(p.display_name), p.id;
END;
$function$;

REVOKE ALL ON FUNCTION public.list_active_experts() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.list_active_experts() TO authenticated;

-- The new client path records the selected Admin and creates the opening
-- message atomically. Repeated requests recover the original conversation.
CREATE OR REPLACE FUNCTION public.create_support_conversation(
    p_subject TEXT,
    p_body TEXT,
    p_request_id UUID,
    p_admin_id UUID
)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user_id UUID := auth.uid();
    v_role TEXT;
    v_conversation_id UUID;
    v_existing_admin_id UUID;
BEGIN
    IF v_user_id IS NULL OR public.get_my_is_active() IS NOT TRUE THEN
        RAISE EXCEPTION 'An active account is required.';
    END IF;
    v_role := public.get_my_role();
    IF v_role NOT IN ('BUYER', 'FARMER', 'EXPERT') THEN
        RAISE EXCEPTION 'An active Buyer, Farmer, or Expert account is required.';
    END IF;
    IF p_request_id IS NULL THEN
        RAISE EXCEPTION 'A support request ID is required.';
    END IF;
    IF p_subject IS NULL OR p_body IS NULL
       OR pg_catalog.char_length(pg_catalog.btrim(p_subject)) NOT BETWEEN 1 AND 120
       OR pg_catalog.char_length(pg_catalog.btrim(p_body)) NOT BETWEEN 1 AND 4000 THEN
        RAISE EXCEPTION 'Enter a subject and a message of up to 4,000 characters.';
    END IF;
    IF p_admin_id IS NULL OR NOT EXISTS (
        SELECT 1
          FROM public.profiles AS admin_profile
         WHERE admin_profile.id = p_admin_id
           AND admin_profile.role = 'ADMIN'
           AND admin_profile.is_active IS TRUE
    ) THEN
        RAISE EXCEPTION 'Choose an active administrator.';
    END IF;

    INSERT INTO public.support_conversations
        (opened_by, subject, client_request_id, assigned_admin_id)
    VALUES
        (v_user_id, pg_catalog.btrim(p_subject), p_request_id, p_admin_id)
    ON CONFLICT (opened_by, client_request_id) DO NOTHING
    RETURNING id INTO v_conversation_id;

    IF v_conversation_id IS NULL THEN
        SELECT c.id, c.assigned_admin_id
          INTO v_conversation_id, v_existing_admin_id
          FROM public.support_conversations AS c
         WHERE c.opened_by = v_user_id
           AND c.client_request_id = p_request_id;
        IF v_conversation_id IS NULL THEN
            RAISE EXCEPTION 'The earlier support request could not be recovered. Try again.';
        END IF;
        IF v_existing_admin_id IS NOT NULL AND v_existing_admin_id <> p_admin_id THEN
            RAISE EXCEPTION 'This request was already sent to a different administrator.';
        END IF;
        RETURN v_conversation_id;
    END IF;

    INSERT INTO public.support_messages (conversation_id, sender_id, body)
    VALUES (v_conversation_id, v_user_id, pg_catalog.btrim(p_body));

    RETURN v_conversation_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.create_support_conversation(TEXT, TEXT, UUID, UUID)
    FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_support_conversation(TEXT, TEXT, UUID, UUID)
    TO authenticated;

-- A directly routed advisory request appears in the selected Expert's own
-- queue. The original two-argument overload remains for older app versions.
CREATE OR REPLACE FUNCTION public.submit_consultation(
    p_topic TEXT,
    p_question TEXT,
    p_expert_id UUID
)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_id UUID;
    v_role TEXT;
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE THEN
        RAISE EXCEPTION 'An active account is required.';
    END IF;
    v_role := public.get_my_role();
    IF v_role NOT IN ('BUYER', 'FARMER') THEN
        RAISE EXCEPTION 'Only Buyers and Farmers can submit consultations.';
    END IF;
    IF p_topic IS NULL OR p_question IS NULL
       OR pg_catalog.char_length(pg_catalog.btrim(p_topic)) NOT BETWEEN 1 AND 120
       OR pg_catalog.char_length(pg_catalog.btrim(p_question)) NOT BETWEEN 1 AND 4000 THEN
        RAISE EXCEPTION 'Enter a topic and a question of up to 4,000 characters.';
    END IF;
    IF p_expert_id IS NULL OR NOT EXISTS (
        SELECT 1
          FROM public.profiles AS expert_profile
         WHERE expert_profile.id = p_expert_id
           AND expert_profile.role = 'EXPERT'
           AND expert_profile.is_active IS TRUE
    ) THEN
        RAISE EXCEPTION 'Choose an active Expert.';
    END IF;

    INSERT INTO public.expert_consultations
        (user_id, expert_id, topic, question, answer, status)
    VALUES
        (auth.uid(), p_expert_id, pg_catalog.btrim(p_topic), pg_catalog.btrim(p_question), '', 'open')
    RETURNING id INTO v_id;

    RETURN v_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.submit_consultation(TEXT, TEXT, UUID)
    FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.submit_consultation(TEXT, TEXT, UUID)
    TO authenticated;

-- Restrict new support threads and replies to their selected Admin. Legacy
-- rows without an assignment remain visible to all active Admins.
DROP POLICY IF EXISTS support_conversations_owner_or_admin_read
    ON public.support_conversations;
CREATE POLICY support_conversations_owner_or_admin_read
ON public.support_conversations FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        opened_by = auth.uid()
        OR (
            public.get_my_role() = 'ADMIN'
            AND (
                assigned_admin_id = auth.uid()
                OR assigned_admin_id IS NULL
                OR NOT EXISTS (
                    SELECT 1
                      FROM public.profiles AS assigned_admin
                     WHERE assigned_admin.id = support_conversations.assigned_admin_id
                       AND assigned_admin.is_active IS TRUE
                )
            )
        )
    )
);

DROP POLICY IF EXISTS support_conversations_open_for_active_users
    ON public.support_conversations;
CREATE POLICY support_conversations_open_for_active_users
ON public.support_conversations FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND opened_by = auth.uid()
    AND public.get_my_role() IN ('BUYER', 'FARMER', 'EXPERT', 'ADMIN')
);

DROP POLICY IF EXISTS support_messages_owner_or_admin_read
    ON public.support_messages;
CREATE POLICY support_messages_owner_or_admin_read
ON public.support_messages FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
          FROM public.support_conversations AS c
         WHERE c.id = conversation_id
           AND (
               c.opened_by = auth.uid()
               OR (
                   public.get_my_role() = 'ADMIN'
                   AND (
                       c.assigned_admin_id = auth.uid()
                       OR c.assigned_admin_id IS NULL
                       OR NOT EXISTS (
                           SELECT 1
                             FROM public.profiles AS assigned_admin
                            WHERE assigned_admin.id = c.assigned_admin_id
                              AND assigned_admin.is_active IS TRUE
                       )
                   )
               )
           )
    )
);

DROP POLICY IF EXISTS support_messages_owner_or_admin_insert
    ON public.support_messages;
CREATE POLICY support_messages_owner_or_admin_insert
ON public.support_messages FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND sender_id = auth.uid()
    AND EXISTS (
        SELECT 1
          FROM public.support_conversations AS c
         WHERE c.id = conversation_id
           AND c.status = 'open'
           AND (
               c.opened_by = auth.uid()
               OR (
                   public.get_my_role() = 'ADMIN'
                   AND (
                       c.assigned_admin_id = auth.uid()
                       OR c.assigned_admin_id IS NULL
                       OR NOT EXISTS (
                           SELECT 1
                             FROM public.profiles AS assigned_admin
                            WHERE assigned_admin.id = c.assigned_admin_id
                              AND assigned_admin.is_active IS TRUE
                       )
                   )
               )
           )
    )
);

DROP POLICY IF EXISTS support_messages_received_read_receipt
    ON public.support_messages;
CREATE POLICY support_messages_received_read_receipt
ON public.support_messages FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND read_at IS NULL
    AND sender_id <> auth.uid()
    AND EXISTS (
        SELECT 1
          FROM public.support_conversations AS c
         WHERE c.id = conversation_id
           AND (
               c.opened_by = auth.uid()
               OR (
                   public.get_my_role() = 'ADMIN'
                   AND (
                       c.assigned_admin_id = auth.uid()
                       OR c.assigned_admin_id IS NULL
                       OR NOT EXISTS (
                           SELECT 1
                             FROM public.profiles AS assigned_admin
                            WHERE assigned_admin.id = c.assigned_admin_id
                              AND assigned_admin.is_active IS TRUE
                       )
                   )
               )
           )
    )
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND read_at IS NOT NULL
    AND sender_id <> auth.uid()
    AND EXISTS (
        SELECT 1
          FROM public.support_conversations AS c
         WHERE c.id = conversation_id
           AND (
               c.opened_by = auth.uid()
               OR (
                   public.get_my_role() = 'ADMIN'
                   AND (
                       c.assigned_admin_id = auth.uid()
                       OR c.assigned_admin_id IS NULL
                       OR NOT EXISTS (
                           SELECT 1
                             FROM public.profiles AS assigned_admin
                            WHERE assigned_admin.id = c.assigned_admin_id
                              AND assigned_admin.is_active IS TRUE
                       )
                   )
               )
           )
    )
);

CREATE OR REPLACE FUNCTION public.notify_support_message()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_owner_id UUID;
    v_admin_id UUID;
    v_sender_role TEXT;
BEGIN
    SELECT c.opened_by, c.assigned_admin_id
      INTO v_owner_id, v_admin_id
      FROM public.support_conversations AS c
     WHERE c.id = NEW.conversation_id;
    SELECT p.role INTO v_sender_role
      FROM public.profiles AS p
     WHERE p.id = NEW.sender_id;

    IF v_owner_id IS NULL THEN
        RETURN NEW;
    END IF;

    IF NEW.sender_id = v_owner_id AND v_sender_role <> 'ADMIN' THEN
        IF v_admin_id IS NOT NULL AND EXISTS (
            SELECT 1 FROM public.profiles AS p
             WHERE p.id = v_admin_id AND p.role = 'ADMIN' AND p.is_active IS TRUE
        ) THEN
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            VALUES (v_admin_id, 'New support message', LEFT(NEW.body, 180), 'support', NEW.conversation_id::TEXT);
        ELSE
            INSERT INTO public.notifications (user_id, title, body, notification_type, reference_id)
            SELECT p.id, 'New support message', LEFT(NEW.body, 180), 'support', NEW.conversation_id::TEXT
              FROM public.profiles AS p
             WHERE p.role = 'ADMIN' AND p.is_active IS TRUE;
        END IF;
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

COMMIT;
