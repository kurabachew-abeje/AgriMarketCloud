BEGIN;

-- General Users excludes every Farmer verification applicant, regardless of
-- profile role or application outcome. FARMER/ADMIN roles are also excluded;
-- unknown non-privileged roles remain visible and are rendered as Other.
CREATE OR REPLACE FUNCTION public.admin_list_general_users()
RETURNS TABLE (
    user_id UUID,
    display_name TEXT,
    email TEXT,
    role TEXT,
    is_active BOOLEAN,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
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
        RAISE EXCEPTION 'Only an active administrator can view General Users.';
    END IF;

    RETURN QUERY
    SELECT p.id, p.display_name, p.email, p.role, p.is_active, p.created_at, p.updated_at
    FROM public.profiles AS p
    WHERE pg_catalog.upper(pg_catalog.btrim(p.role)) NOT IN ('FARMER', 'ADMIN')
      AND NOT EXISTS (
          SELECT 1
          FROM public.farmer_verification_submissions AS s
          WHERE s.farmer_id = p.id
      )
    ORDER BY p.created_at DESC, p.id;
END;
$function$;

REVOKE ALL ON FUNCTION public.admin_list_general_users()
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.admin_list_general_users()
    TO authenticated;

-- Detail lookup repeats the same eligibility predicate, so an Admin cannot
-- use a modified client request to inspect an applicant or Farmer profile.
CREATE OR REPLACE FUNCTION public.admin_get_general_user_details(p_user_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_profile public.profiles%ROWTYPE;
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() IS DISTINCT FROM 'ADMIN' THEN
        RAISE EXCEPTION 'Only an active administrator can view General User details.';
    END IF;
    IF p_user_id IS NULL THEN
        RAISE EXCEPTION 'Select a General User account.';
    END IF;

    SELECT p.* INTO v_profile
    FROM public.profiles AS p
    WHERE p.id = p_user_id
      AND pg_catalog.upper(pg_catalog.btrim(p.role)) NOT IN ('FARMER', 'ADMIN')
      AND NOT EXISTS (
          SELECT 1
          FROM public.farmer_verification_submissions AS s
          WHERE s.farmer_id = p.id
      );
    IF NOT FOUND THEN
        RAISE EXCEPTION 'This account is not available in General Users.';
    END IF;

    RETURN pg_catalog.jsonb_build_object(
        'user_id', v_profile.id,
        'display_name', v_profile.display_name,
        'email', v_profile.email,
        'role', v_profile.role,
        'is_active', v_profile.is_active,
        'created_at', v_profile.created_at,
        'updated_at', v_profile.updated_at
    );
END;
$function$;

REVOKE ALL ON FUNCTION public.admin_get_general_user_details(UUID)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.admin_get_general_user_details(UUID)
    TO authenticated;

COMMIT;
