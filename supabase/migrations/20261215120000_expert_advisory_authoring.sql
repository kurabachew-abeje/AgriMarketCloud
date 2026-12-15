BEGIN;

-- Published articles remain readable to the community. Unpublished articles are
-- visible only to their author, and Experts own all create/edit/delete actions.
DROP POLICY IF EXISTS "advisory_public_published_or_author_or_admin_read"
    ON public.advisory_articles;
DROP POLICY IF EXISTS "advisory_expert_admin_insert"
    ON public.advisory_articles;
DROP POLICY IF EXISTS "advisory_author_admin_update"
    ON public.advisory_articles;
DROP POLICY IF EXISTS "advisory_author_admin_delete"
    ON public.advisory_articles;

CREATE POLICY "advisory_published_or_author_read"
ON public.advisory_articles FOR SELECT
TO public
USING (
    (
        is_published IS TRUE
        AND (
            auth.uid() IS NULL
            OR public.get_my_is_active() IS TRUE
        )
    )
    OR (
        auth.uid() IS NOT NULL
        AND public.get_my_is_active() IS TRUE
        AND author_id = auth.uid()
    )
);

CREATE POLICY "advisory_active_expert_insert"
ON public.advisory_articles FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'EXPERT'
    AND author_id = auth.uid()
);

CREATE POLICY "advisory_expert_author_update"
ON public.advisory_articles FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'EXPERT'
    AND author_id = auth.uid()
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'EXPERT'
    AND author_id = auth.uid()
);

CREATE POLICY "advisory_expert_author_delete"
ON public.advisory_articles FOR DELETE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'EXPERT'
    AND author_id = auth.uid()
);

COMMIT;
