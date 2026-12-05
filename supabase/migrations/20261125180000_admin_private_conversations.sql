-- Keep private buyer/farmer conversations visible only to their participants.
-- Administrators communicate with users through the separate support inbox.

DROP POLICY IF EXISTS conversations_participant_or_admin_read ON public.conversations;
DROP POLICY IF EXISTS conversations_participant_read ON public.conversations;

CREATE POLICY conversations_participant_read
    ON public.conversations
    FOR SELECT
    TO authenticated
    USING (
        public.get_my_is_active() IS TRUE
        AND (buyer_id = auth.uid() OR farmer_id = auth.uid())
    );

DROP POLICY IF EXISTS messages_participant_read ON public.messages;

CREATE POLICY messages_participant_read
    ON public.messages
    FOR SELECT
    TO authenticated
    USING (
        public.get_my_is_active() IS TRUE
        AND EXISTS (
            SELECT 1
              FROM public.conversations AS c
             WHERE c.id = messages.conversation_id
               AND (c.buyer_id = auth.uid() OR c.farmer_id = auth.uid())
        )
    );
