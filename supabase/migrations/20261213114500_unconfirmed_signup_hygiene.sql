BEGIN;

-- Do not expose unconfirmed sign-ups as Buyer profiles. A public profile is
-- created only once Supabase Auth confirms the email (or creates an already
-- confirmed identity such as a verified OAuth account).
-- Unconfirmed Auth users are retained; this migration schedules no deletion.
CREATE OR REPLACE FUNCTION public.ensure_profile_for_confirmed_auth_user(
    p_user_id UUID,
    p_email TEXT,
    p_display_name TEXT,
    p_created_at TIMESTAMPTZ
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_display_name TEXT;
BEGIN
    v_display_name := COALESCE(
        NULLIF(pg_catalog.btrim(p_display_name), ''),
        NULLIF(pg_catalog.split_part(COALESCE(p_email, ''), '@', 1), ''),
        'AgriMarket User'
    );

    INSERT INTO public.profiles (
        id,
        email,
        display_name,
        role,
        is_active,
        created_at,
        updated_at
    )
    VALUES (
        p_user_id,
        COALESCE(p_email, ''),
        v_display_name,
        'BUYER',
        TRUE,
        COALESCE(p_created_at, pg_catalog.now()),
        pg_catalog.now()
    )
    ON CONFLICT (id) DO UPDATE
    SET
        email = EXCLUDED.email,
        updated_at = pg_catalog.now();
END;
$function$;

REVOKE ALL ON FUNCTION public.ensure_profile_for_confirmed_auth_user(UUID, TEXT, TEXT, TIMESTAMPTZ)
    FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF NEW.email_confirmed_at IS NOT NULL THEN
        PERFORM public.ensure_profile_for_confirmed_auth_user(
            NEW.id,
            NEW.email,
            NEW.raw_user_meta_data ->> 'display_name',
            NEW.created_at
        );
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.handle_new_user()
    FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.handle_confirmed_auth_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF OLD.email_confirmed_at IS NULL AND NEW.email_confirmed_at IS NOT NULL THEN
        PERFORM public.ensure_profile_for_confirmed_auth_user(
            NEW.id,
            NEW.email,
            NEW.raw_user_meta_data ->> 'display_name',
            NEW.created_at
        );
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.handle_confirmed_auth_user()
    FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS on_auth_user_confirmed ON auth.users;
CREATE TRIGGER on_auth_user_confirmed
AFTER UPDATE OF email_confirmed_at ON auth.users
FOR EACH ROW
WHEN (OLD.email_confirmed_at IS NULL AND NEW.email_confirmed_at IS NOT NULL)
EXECUTE FUNCTION public.handle_confirmed_auth_user();

COMMIT;
