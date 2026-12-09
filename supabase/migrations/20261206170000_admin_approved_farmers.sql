BEGIN;

-- Admin-only roster: a FARMER is eligible only when their latest verification
-- submission is approved. FARMER profiles with no submission remain eligible
-- under the existing legacy compatibility rule.
CREATE OR REPLACE FUNCTION public.admin_list_approved_farmers()
RETURNS TABLE (
    farmer_id UUID,
    display_name TEXT,
    email TEXT,
    is_active BOOLEAN,
    profile_created_at TIMESTAMPTZ,
    verification_status TEXT,
    approval_date TIMESTAMPTZ,
    reviewer_name TEXT,
    contact_phone TEXT
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() IS DISTINCT FROM 'ADMIN' THEN
        RAISE EXCEPTION 'Only an active administrator can view approved Farmers.';
    END IF;

    RETURN QUERY
    SELECT
        p.id,
        p.display_name,
        p.email,
        p.is_active,
        p.created_at,
        COALESCE(latest.status, 'legacy_approved'),
        latest.reviewed_at,
        latest.reviewer_name,
        COALESCE(details.contact_phone, '')
    FROM public.profiles AS p
    LEFT JOIN LATERAL (
        SELECT
            s.status,
            s.reviewed_at,
            reviewer.display_name AS reviewer_name
        FROM public.farmer_verification_submissions AS s
        LEFT JOIN public.profiles AS reviewer ON reviewer.id = s.reviewed_by
        WHERE s.farmer_id = p.id
        ORDER BY s.created_at DESC, s.id DESC
        LIMIT 1
    ) AS latest ON TRUE
    LEFT JOIN public.farmer_payment_details AS details ON details.farmer_id = p.id
    WHERE p.role = 'FARMER'
      AND (latest.status = 'approved' OR latest.status IS NULL)
    ORDER BY p.created_at DESC, p.id;
END;
$function$;

REVOKE ALL ON FUNCTION public.admin_list_approved_farmers()
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.admin_list_approved_farmers()
    TO authenticated;

-- Detailed data is fetched only after an Admin selects one Farmer. Verification
-- documents are returned as private object paths, never as public URLs; signed
-- previews are created separately by the existing Storage-authorized client.
CREATE OR REPLACE FUNCTION public.admin_get_approved_farmer_details(p_farmer_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_profile public.profiles%ROWTYPE;
    v_latest public.farmer_verification_submissions%ROWTYPE;
    v_has_submission BOOLEAN := FALSE;
    v_payment public.farmer_payment_details%ROWTYPE;
    v_history JSONB;
    v_reviewer_name TEXT;
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() IS DISTINCT FROM 'ADMIN' THEN
        RAISE EXCEPTION 'Only an active administrator can view approved Farmer details.';
    END IF;
    IF p_farmer_id IS NULL THEN
        RAISE EXCEPTION 'Select a Farmer account.';
    END IF;

    SELECT p.* INTO v_profile
    FROM public.profiles AS p
    WHERE p.id = p_farmer_id AND p.role = 'FARMER';
    IF NOT FOUND THEN
        RAISE EXCEPTION 'This approved Farmer account is unavailable.';
    END IF;

    SELECT s.* INTO v_latest
    FROM public.farmer_verification_submissions AS s
    WHERE s.farmer_id = p_farmer_id
    ORDER BY s.created_at DESC, s.id DESC
    LIMIT 1;
    v_has_submission := FOUND;
    IF v_has_submission AND v_latest.status <> 'approved' THEN
        RAISE EXCEPTION 'This Farmer is no longer eligible for the approved list.';
    END IF;

    SELECT d.* INTO v_payment
    FROM public.farmer_payment_details AS d
    WHERE d.farmer_id = p_farmer_id;

    IF v_has_submission AND v_latest.reviewed_by IS NOT NULL THEN
        SELECT reviewer.display_name INTO v_reviewer_name
        FROM public.profiles AS reviewer
        WHERE reviewer.id = v_latest.reviewed_by;
    END IF;

    SELECT COALESCE(
        pg_catalog.jsonb_agg(
            pg_catalog.jsonb_build_object(
                'submission_id', s.id,
                'status', s.status,
                'created_at', s.created_at,
                'submitted_at', s.submitted_at,
                'reviewed_at', s.reviewed_at,
                'review_reason', s.review_reason,
                'reviewer_name', reviewer.display_name
            ) ORDER BY s.created_at DESC, s.id DESC
        ),
        '[]'::JSONB
    ) INTO v_history
    FROM public.farmer_verification_submissions AS s
    LEFT JOIN public.profiles AS reviewer ON reviewer.id = s.reviewed_by
    WHERE s.farmer_id = p_farmer_id;

    RETURN pg_catalog.jsonb_build_object(
        'farmer_id', v_profile.id,
        'display_name', v_profile.display_name,
        'email', v_profile.email,
        'role', v_profile.role,
        'is_active', v_profile.is_active,
        'profile_created_at', v_profile.created_at,
        'verification_status', CASE WHEN v_has_submission THEN v_latest.status ELSE 'legacy_approved' END,
        'approval_date', CASE WHEN v_has_submission THEN v_latest.reviewed_at ELSE NULL END,
        'reviewer_name', v_reviewer_name,
        'contact_phone', COALESCE(v_payment.contact_phone, ''),
        'telebirr_number', COALESCE(v_payment.telebirr_number, ''),
        'cbe_account_name', COALESCE(v_payment.cbe_account_name, ''),
        'cbe_account_number', COALESCE(v_payment.cbe_account_number, ''),
        'address_country', CASE
            WHEN v_payment.farmer_id IS NULL THEN ''
            ELSE COALESCE(v_payment.address_country, 'Ethiopia')
        END,
        'address_region', COALESCE(v_payment.address_region, ''),
        'address_zone', COALESCE(v_payment.address_zone, ''),
        'address_city', COALESCE(v_payment.address_city, ''),
        'submissions', v_history,
        'approved_document_paths', CASE
            WHEN v_has_submission THEN pg_catalog.jsonb_build_object(
                'national_id_front_path', v_latest.national_id_front_path,
                'national_id_back_path', v_latest.national_id_back_path,
                'business_license_path', v_latest.business_license_path
            )
            ELSE NULL
        END
    );
END;
$function$;

REVOKE ALL ON FUNCTION public.admin_get_approved_farmer_details(UUID)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.admin_get_approved_farmer_details(UUID)
    TO authenticated;

COMMIT;
