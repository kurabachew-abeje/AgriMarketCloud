-- Farmer verification foundation.
-- New applicants remain active BUYER accounts until an authorized admin
-- approves their submitted documents. Existing FARMER accounts without any
-- verification record are grandfathered and keep their existing access.

BEGIN;

CREATE TABLE IF NOT EXISTS public.farmer_verification_submissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    farmer_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    status TEXT NOT NULL DEFAULT 'draft'
        CHECK (status IN (
            'draft',
            'pending_review',
            'approved',
            'rejected',
            'document_correction_required'
        )),
    national_id_front_path TEXT,
    national_id_back_path TEXT,
    business_license_path TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    submitted_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    reviewed_by UUID REFERENCES public.profiles(id) ON DELETE RESTRICT,
    reviewed_at TIMESTAMPTZ,
    review_reason TEXT,
    CONSTRAINT farmer_verification_submission_documents_complete CHECK (
        status = 'draft'
        OR (
            national_id_front_path IS NOT NULL
            AND national_id_back_path IS NOT NULL
            AND business_license_path IS NOT NULL
        )
    ),
    CONSTRAINT farmer_verification_submission_dates_consistent CHECK (
        (status = 'draft' AND submitted_at IS NULL)
        OR (status <> 'draft' AND submitted_at IS NOT NULL)
    ),
    CONSTRAINT farmer_verification_submission_review_consistent CHECK (
        (
            status IN ('draft', 'pending_review')
            AND reviewed_by IS NULL
            AND reviewed_at IS NULL
        )
        OR (
            status IN ('approved', 'rejected', 'document_correction_required')
            AND reviewed_by IS NOT NULL
            AND reviewed_at IS NOT NULL
        )
    ),
    CONSTRAINT farmer_verification_submission_reason_required CHECK (
        status NOT IN ('rejected', 'document_correction_required')
        OR NULLIF(BTRIM(review_reason), '') IS NOT NULL
    )
);

CREATE INDEX IF NOT EXISTS farmer_verification_submissions_farmer_created_idx
    ON public.farmer_verification_submissions (farmer_id, created_at DESC);

CREATE INDEX IF NOT EXISTS farmer_verification_submissions_status_created_idx
    ON public.farmer_verification_submissions (status, created_at DESC);

-- A profile may have a single open draft or review at a time. Completed and
-- correction/rejection outcomes remain as history; a later attempt creates a
-- new submission row linked to the same profile.
CREATE UNIQUE INDEX IF NOT EXISTS farmer_verification_one_open_submission_idx
    ON public.farmer_verification_submissions (farmer_id)
    WHERE status IN ('draft', 'pending_review');

DROP TRIGGER IF EXISTS farmer_verification_submissions_set_updated_at
    ON public.farmer_verification_submissions;
CREATE TRIGGER farmer_verification_submissions_set_updated_at
    BEFORE UPDATE ON public.farmer_verification_submissions
    FOR EACH ROW
    EXECUTE FUNCTION public.set_updated_at();

ALTER TABLE public.farmer_verification_submissions ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.farmer_verification_submissions
    FROM PUBLIC, anon, authenticated;
GRANT SELECT ON TABLE public.farmer_verification_submissions TO authenticated;

DROP POLICY IF EXISTS farmer_verification_owner_or_admin_read
    ON public.farmer_verification_submissions;
CREATE POLICY farmer_verification_owner_or_admin_read
    ON public.farmer_verification_submissions
    FOR SELECT
    TO authenticated
    USING (
        public.get_my_is_active() IS TRUE
        AND (
            farmer_id = (SELECT auth.uid())
            OR public.get_my_role() = 'ADMIN'
        )
    );

-- Keep verification independent from general account activation and role.
-- Public app registrations still start as BUYER; the account role is promoted
-- only by the trusted approval RPC below.
CREATE OR REPLACE FUNCTION public.get_my_role()
RETURNS TEXT
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
    SELECT p.role
      FROM public.profiles AS p
     WHERE p.id = auth.uid()
       AND p.is_active IS TRUE
       AND (
            p.role <> 'FARMER'
            OR NOT EXISTS (
                SELECT 1
                  FROM public.farmer_verification_submissions AS any_submission
                 WHERE any_submission.farmer_id = p.id
            )
            OR EXISTS (
                SELECT 1
                  FROM public.farmer_verification_submissions AS approved_submission
                 WHERE approved_submission.farmer_id = p.id
                   AND approved_submission.status = 'approved'
            )
       );
$function$;

CREATE OR REPLACE FUNCTION public.get_user_role(u_id UUID)
RETURNS TEXT
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_role TEXT;
BEGIN
    IF auth.uid() IS NULL THEN
        RETURN NULL;
    END IF;

    IF u_id IS DISTINCT FROM auth.uid()
       AND public.get_my_role() IS DISTINCT FROM 'ADMIN' THEN
        RETURN NULL;
    END IF;

    SELECT p.role
      INTO v_role
      FROM public.profiles AS p
     WHERE p.id = u_id
       AND p.is_active IS TRUE
       AND (
            p.role <> 'FARMER'
            OR NOT EXISTS (
                SELECT 1
                  FROM public.farmer_verification_submissions AS any_submission
                 WHERE any_submission.farmer_id = p.id
            )
            OR EXISTS (
                SELECT 1
                  FROM public.farmer_verification_submissions AS approved_submission
                 WHERE approved_submission.farmer_id = p.id
                   AND approved_submission.status = 'approved'
            )
       );

    RETURN v_role;
END;
$function$;

CREATE OR REPLACE FUNCTION public.is_active_farmer(p_user_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
    SELECT EXISTS (
        SELECT 1
          FROM public.profiles AS p
         WHERE p.id = p_user_id
           AND p.role = 'FARMER'
           AND p.is_active IS TRUE
           AND (
                NOT EXISTS (
                    SELECT 1
                      FROM public.farmer_verification_submissions AS any_submission
                     WHERE any_submission.farmer_id = p.id
                )
                OR EXISTS (
                    SELECT 1
                      FROM public.farmer_verification_submissions AS approved_submission
                     WHERE approved_submission.farmer_id = p.id
                       AND approved_submission.status = 'approved'
                )
           )
    );
$function$;

REVOKE ALL ON FUNCTION public.get_my_role()
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_my_role() TO anon, authenticated;
REVOKE ALL ON FUNCTION public.get_user_role(UUID)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_user_role(UUID) TO authenticated;
REVOKE ALL ON FUNCTION public.is_active_farmer(UUID)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.is_active_farmer(UUID) TO authenticated;

-- Defense in depth: trusted service operations and the older admin role RPC
-- cannot promote a new applicant unless an approved verification record exists.
CREATE OR REPLACE FUNCTION public.guard_farmer_role_promotion()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF NEW.role = 'FARMER' AND OLD.role IS DISTINCT FROM 'FARMER'
       AND NOT EXISTS (
            SELECT 1
              FROM public.farmer_verification_submissions AS approved_submission
             WHERE approved_submission.farmer_id = NEW.id
               AND approved_submission.status = 'approved'
       ) THEN
        RAISE EXCEPTION
            'A Farmer account requires an approved document-verification submission.';
    END IF;
    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.guard_farmer_role_promotion()
    FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS profiles_guard_farmer_role_promotion ON public.profiles;
CREATE TRIGGER profiles_guard_farmer_role_promotion
    BEFORE UPDATE OF role ON public.profiles
    FOR EACH ROW
    EXECUTE FUNCTION public.guard_farmer_role_promotion();

-- Create/return the authenticated BUYER's current draft or pending submission.
-- A rejected or correction-required attempt remains in history; the next call
-- creates a fresh draft associated with the same auth/profile account.
CREATE OR REPLACE FUNCTION public.begin_farmer_verification_application()
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user_id UUID := auth.uid();
    v_role TEXT;
    v_submission_id UUID;
BEGIN
    IF v_user_id IS NULL OR public.get_my_is_active() IS DISTINCT FROM TRUE THEN
        RAISE EXCEPTION 'An active signed-in account is required.';
    END IF;

    SELECT p.role
      INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_user_id
     FOR UPDATE;

    IF NOT FOUND OR v_role <> 'BUYER' THEN
        RAISE EXCEPTION 'Only an active Buyer account can apply to become a Farmer.';
    END IF;

    SELECT s.id
      INTO v_submission_id
      FROM public.farmer_verification_submissions AS s
     WHERE s.farmer_id = v_user_id
       AND s.status IN ('draft', 'pending_review')
     ORDER BY s.created_at DESC
     LIMIT 1;

    IF v_submission_id IS NOT NULL THEN
        RETURN v_submission_id;
    END IF;

    INSERT INTO public.farmer_verification_submissions (farmer_id, status)
    VALUES (v_user_id, 'draft')
    RETURNING id INTO v_submission_id;

    RETURN v_submission_id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.submit_farmer_verification_application(
    p_submission_id UUID,
    p_national_id_front_path TEXT,
    p_national_id_back_path TEXT,
    p_business_license_path TEXT
)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user_id UUID := auth.uid();
    v_status TEXT;
    v_front_pattern TEXT;
    v_back_pattern TEXT;
    v_license_pattern TEXT;
BEGIN
    IF v_user_id IS NULL OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() IS DISTINCT FROM 'BUYER' THEN
        RAISE EXCEPTION 'An active Buyer applicant account is required.';
    END IF;

    IF p_submission_id IS NULL THEN
        RAISE EXCEPTION 'A verification application is required.';
    END IF;

    SELECT s.status
      INTO v_status
      FROM public.farmer_verification_submissions AS s
     WHERE s.id = p_submission_id
       AND s.farmer_id = v_user_id
     FOR UPDATE;

    IF NOT FOUND OR v_status <> 'draft' THEN
        RAISE EXCEPTION 'This verification application is not an editable draft.';
    END IF;

    v_front_pattern := '^' || v_user_id::TEXT || '/' || p_submission_id::TEXT || '/national_id_front\.(jpg|jpeg|png|webp)$';
    v_back_pattern := '^' || v_user_id::TEXT || '/' || p_submission_id::TEXT || '/national_id_back\.(jpg|jpeg|png|webp)$';
    v_license_pattern := '^' || v_user_id::TEXT || '/' || p_submission_id::TEXT || '/business_license\.(jpg|jpeg|png|webp)$';

    IF p_national_id_front_path IS NULL OR p_national_id_front_path !~ v_front_pattern
       OR p_national_id_back_path IS NULL OR p_national_id_back_path !~ v_back_pattern
       OR p_business_license_path IS NULL OR p_business_license_path !~ v_license_pattern THEN
        RAISE EXCEPTION 'Upload all three required verification images to this application.';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM storage.objects AS o
         WHERE o.bucket_id = 'farmer-verification-documents'
           AND o.name = p_national_id_front_path
           AND o.owner_id = v_user_id::TEXT
    ) OR NOT EXISTS (
        SELECT 1 FROM storage.objects AS o
         WHERE o.bucket_id = 'farmer-verification-documents'
           AND o.name = p_national_id_back_path
           AND o.owner_id = v_user_id::TEXT
    ) OR NOT EXISTS (
        SELECT 1 FROM storage.objects AS o
         WHERE o.bucket_id = 'farmer-verification-documents'
           AND o.name = p_business_license_path
           AND o.owner_id = v_user_id::TEXT
    ) THEN
        RAISE EXCEPTION 'One or more verification images could not be confirmed in private storage.';
    END IF;

    UPDATE public.farmer_verification_submissions
       SET national_id_front_path = p_national_id_front_path,
           national_id_back_path = p_national_id_back_path,
           business_license_path = p_business_license_path,
           status = 'pending_review',
           submitted_at = NOW(),
           reviewed_by = NULL,
           reviewed_at = NULL,
           review_reason = NULL
     WHERE id = p_submission_id
       AND farmer_id = v_user_id;

    RETURN p_submission_id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.admin_review_farmer_verification(
    p_submission_id UUID,
    p_decision TEXT,
    p_reason TEXT DEFAULT NULL
)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_admin_id UUID := auth.uid();
    v_farmer_id UUID;
    v_clean_reason TEXT := NULLIF(BTRIM(p_reason), '');
BEGIN
    IF v_admin_id IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() IS DISTINCT FROM 'ADMIN' THEN
        RAISE EXCEPTION 'Only an active administrator can review Farmer applications.';
    END IF;

    IF p_submission_id IS NULL
       OR p_decision NOT IN ('approved', 'rejected', 'document_correction_required') THEN
        RAISE EXCEPTION 'Select a valid Farmer verification decision.';
    END IF;

    IF p_decision IN ('rejected', 'document_correction_required')
       AND v_clean_reason IS NULL THEN
        RAISE EXCEPTION 'A reason is required for rejection or document correction.';
    END IF;
    IF v_clean_reason IS NOT NULL AND char_length(v_clean_reason) > 1000 THEN
        RAISE EXCEPTION 'The review reason must be 1,000 characters or fewer.';
    END IF;

    SELECT s.farmer_id
      INTO v_farmer_id
      FROM public.farmer_verification_submissions AS s
     WHERE s.id = p_submission_id
       AND s.status = 'pending_review'
     FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'This Farmer application is no longer awaiting review.';
    END IF;

    IF v_farmer_id = v_admin_id THEN
        RAISE EXCEPTION 'An administrator cannot review their own application.';
    END IF;

    IF p_decision = 'approved' THEN
        PERFORM 1
          FROM public.profiles AS p
         WHERE p.id = v_farmer_id
           AND p.role = 'BUYER'
           AND p.is_active IS TRUE
         FOR UPDATE;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Only an active Buyer applicant can be approved.';
        END IF;
    END IF;

    UPDATE public.farmer_verification_submissions
       SET status = p_decision,
           reviewed_by = v_admin_id,
           reviewed_at = NOW(),
           review_reason = CASE
               WHEN p_decision = 'approved' THEN NULL
               ELSE v_clean_reason
           END
     WHERE id = p_submission_id;

    IF p_decision = 'approved' THEN
        UPDATE public.profiles
           SET role = 'FARMER',
               updated_at = NOW()
         WHERE id = v_farmer_id
           AND role = 'BUYER'
           AND is_active IS TRUE;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'The applicant profile could not be promoted to Farmer.';
        END IF;
    END IF;

    RETURN v_farmer_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.begin_farmer_verification_application()
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.begin_farmer_verification_application()
    TO authenticated;
REVOKE ALL ON FUNCTION public.submit_farmer_verification_application(UUID, TEXT, TEXT, TEXT)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.submit_farmer_verification_application(UUID, TEXT, TEXT, TEXT)
    TO authenticated;
REVOKE ALL ON FUNCTION public.admin_review_farmer_verification(UUID, TEXT, TEXT)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.admin_review_farmer_verification(UUID, TEXT, TEXT)
    TO authenticated;

-- Private bucket for sensitive identity and business-license images.
INSERT INTO storage.buckets (
    id,
    name,
    public,
    file_size_limit,
    allowed_mime_types
)
VALUES (
    'farmer-verification-documents',
    'farmer-verification-documents',
    FALSE,
    5242880,
    ARRAY['image/jpeg', 'image/png', 'image/webp']
)
ON CONFLICT (id) DO UPDATE
SET name = EXCLUDED.name,
    public = FALSE,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

DROP POLICY IF EXISTS farmer_verification_documents_owner_admin_read ON storage.objects;
CREATE POLICY farmer_verification_documents_owner_admin_read
    ON storage.objects
    FOR SELECT
    TO authenticated
    USING (
        bucket_id = 'farmer-verification-documents'
        AND public.get_my_is_active() IS TRUE
        AND (
            (
                owner_id = (SELECT auth.uid())::TEXT
                AND EXISTS (
                    SELECT 1
                      FROM public.farmer_verification_submissions AS s
                     WHERE s.farmer_id = (SELECT auth.uid())
                       AND (
                            s.national_id_front_path = name
                            OR s.national_id_back_path = name
                            OR s.business_license_path = name
                            OR s.status = 'draft'
                       )
                       AND name LIKE (SELECT auth.uid())::TEXT || '/' || s.id::TEXT || '/%'
                )
            )
            OR public.get_my_role() = 'ADMIN'
        )
    );

DROP POLICY IF EXISTS farmer_verification_documents_draft_upload ON storage.objects;
CREATE POLICY farmer_verification_documents_draft_upload
    ON storage.objects
    FOR INSERT
    TO authenticated
    WITH CHECK (
        bucket_id = 'farmer-verification-documents'
        AND public.get_my_is_active() IS TRUE
        AND owner_id = (SELECT auth.uid())::TEXT
        AND name ~ ('^' || (SELECT auth.uid())::TEXT || '/[0-9a-f-]{36}/(national_id_front|national_id_back|business_license)\.(jpg|jpeg|png|webp)$')
        AND EXISTS (
            SELECT 1
              FROM public.farmer_verification_submissions AS s
             WHERE s.farmer_id = (SELECT auth.uid())
               AND s.id::TEXT = split_part(name, '/', 2)
               AND s.status = 'draft'
        )
    );

DROP POLICY IF EXISTS farmer_verification_documents_draft_update ON storage.objects;
CREATE POLICY farmer_verification_documents_draft_update
    ON storage.objects
    FOR UPDATE
    TO authenticated
    USING (
        bucket_id = 'farmer-verification-documents'
        AND public.get_my_is_active() IS TRUE
        AND owner_id = (SELECT auth.uid())::TEXT
        AND EXISTS (
            SELECT 1
              FROM public.farmer_verification_submissions AS s
             WHERE s.farmer_id = (SELECT auth.uid())
               AND s.id::TEXT = split_part(name, '/', 2)
               AND s.status = 'draft'
        )
    )
    WITH CHECK (
        bucket_id = 'farmer-verification-documents'
        AND public.get_my_is_active() IS TRUE
        AND owner_id = (SELECT auth.uid())::TEXT
        AND name ~ ('^' || (SELECT auth.uid())::TEXT || '/[0-9a-f-]{36}/(national_id_front|national_id_back|business_license)\.(jpg|jpeg|png|webp)$')
        AND EXISTS (
            SELECT 1
              FROM public.farmer_verification_submissions AS s
             WHERE s.farmer_id = (SELECT auth.uid())
               AND s.id::TEXT = split_part(name, '/', 2)
               AND s.status = 'draft'
        )
    );

DROP POLICY IF EXISTS farmer_verification_documents_draft_delete ON storage.objects;
CREATE POLICY farmer_verification_documents_draft_delete
    ON storage.objects
    FOR DELETE
    TO authenticated
    USING (
        bucket_id = 'farmer-verification-documents'
        AND public.get_my_is_active() IS TRUE
        AND owner_id = (SELECT auth.uid())::TEXT
        AND name ~ ('^' || (SELECT auth.uid())::TEXT || '/[0-9a-f-]{36}/(national_id_front|national_id_back|business_license)\.(jpg|jpeg|png|webp)$')
        AND EXISTS (
            SELECT 1
              FROM public.farmer_verification_submissions AS s
             WHERE s.farmer_id = (SELECT auth.uid())
               AND s.id::TEXT = split_part(name, '/', 2)
               AND s.status = 'draft'
        )
    );

COMMENT ON TABLE public.farmer_verification_submissions IS
    'Private Farmer document-verification submission history; public signup users remain Buyers until admin approval.';

COMMIT;
