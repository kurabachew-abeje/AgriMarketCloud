BEGIN;

ALTER TABLE public.farmer_payment_details
    ADD COLUMN IF NOT EXISTS address_country TEXT NOT NULL DEFAULT 'Ethiopia',
    ADD COLUMN IF NOT EXISTS address_region TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS address_zone TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS address_city TEXT NOT NULL DEFAULT '';

ALTER TABLE public.farmer_payment_details
    DROP CONSTRAINT IF EXISTS farmer_payment_details_address_length_check;
ALTER TABLE public.farmer_payment_details
    ADD CONSTRAINT farmer_payment_details_address_length_check CHECK (
        pg_catalog.char_length(address_country) <= 80
        AND pg_catalog.char_length(address_region) <= 100
        AND pg_catalog.char_length(address_zone) <= 120
        AND pg_catalog.char_length(address_city) <= 120
    );

CREATE OR REPLACE FUNCTION public.save_my_farmer_payment_details(
    p_contact_phone TEXT,
    p_telebirr_number TEXT,
    p_cbe_account_name TEXT,
    p_cbe_account_number TEXT,
    p_address_region TEXT,
    p_address_zone TEXT,
    p_address_city TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user UUID := auth.uid();
    v_role TEXT;
    v_contact TEXT := pg_catalog.btrim(coalesce(p_contact_phone, ''));
    v_telebirr TEXT := pg_catalog.btrim(coalesce(p_telebirr_number, ''));
    v_cbe_name TEXT := pg_catalog.btrim(coalesce(p_cbe_account_name, ''));
    v_cbe_number TEXT := pg_catalog.btrim(coalesce(p_cbe_account_number, ''));
    v_region TEXT := pg_catalog.btrim(coalesce(p_address_region, ''));
    v_zone TEXT := pg_catalog.btrim(coalesce(p_address_zone, ''));
    v_city TEXT := pg_catalog.btrim(coalesce(p_address_city, ''));
BEGIN
    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_user AND p.is_active IS TRUE
     FOR SHARE;
    IF v_user IS NULL OR NOT FOUND OR v_role <> 'FARMER' THEN
        RAISE EXCEPTION 'An active farmer account is required.';
    END IF;
    IF v_contact = '' OR v_telebirr = '' OR v_cbe_name = '' OR v_cbe_number = ''
       OR v_region = '' OR v_zone = '' OR v_city = '' THEN
        RAISE EXCEPTION 'Complete all contact, payment, and address fields.';
    END IF;
    IF pg_catalog.char_length(v_contact) > 40
       OR pg_catalog.char_length(v_telebirr) > 40
       OR pg_catalog.char_length(v_cbe_name) > 100
       OR pg_catalog.char_length(v_cbe_number) > 80
       OR pg_catalog.char_length(v_region) > 100
       OR pg_catalog.char_length(v_zone) > 120
       OR pg_catalog.char_length(v_city) > 120 THEN
        RAISE EXCEPTION 'One or more details are too long.';
    END IF;

    INSERT INTO public.farmer_payment_details (
        farmer_id, contact_phone, telebirr_number, cbe_account_name,
        cbe_account_number, address_country, address_region, address_zone,
        address_city, updated_at
    ) VALUES (
        v_user, v_contact, v_telebirr, v_cbe_name, v_cbe_number,
        'Ethiopia', v_region, v_zone, v_city, pg_catalog.now()
    )
    ON CONFLICT (farmer_id) DO UPDATE SET
        contact_phone = EXCLUDED.contact_phone,
        telebirr_number = EXCLUDED.telebirr_number,
        cbe_account_name = EXCLUDED.cbe_account_name,
        cbe_account_number = EXCLUDED.cbe_account_number,
        address_country = EXCLUDED.address_country,
        address_region = EXCLUDED.address_region,
        address_zone = EXCLUDED.address_zone,
        address_city = EXCLUDED.address_city,
        updated_at = EXCLUDED.updated_at;

    RETURN pg_catalog.jsonb_build_object(
        'contact_phone', v_contact,
        'telebirr_number', v_telebirr,
        'cbe_account_name', v_cbe_name,
        'cbe_account_number', v_cbe_number,
        'address_country', 'Ethiopia',
        'address_region', v_region,
        'address_zone', v_zone,
        'address_city', v_city
    );
END;
$function$;

CREATE OR REPLACE FUNCTION public.get_my_farmer_payment_details()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user UUID := auth.uid();
    v_role TEXT;
    v_details public.farmer_payment_details%ROWTYPE;
BEGIN
    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_user AND p.is_active IS TRUE;
    IF v_user IS NULL OR NOT FOUND OR v_role <> 'FARMER' THEN
        RAISE EXCEPTION 'An active farmer account is required.';
    END IF;
    SELECT d.* INTO v_details
      FROM public.farmer_payment_details AS d
     WHERE d.farmer_id = v_user;
    RETURN pg_catalog.jsonb_build_object(
        'contact_phone', coalesce(v_details.contact_phone, ''),
        'telebirr_number', coalesce(v_details.telebirr_number, ''),
        'cbe_account_name', coalesce(v_details.cbe_account_name, ''),
        'cbe_account_number', coalesce(v_details.cbe_account_number, ''),
        'address_country', coalesce(v_details.address_country, 'Ethiopia'),
        'address_region', coalesce(v_details.address_region, ''),
        'address_zone', coalesce(v_details.address_zone, ''),
        'address_city', coalesce(v_details.address_city, '')
    );
END;
$function$;

CREATE OR REPLACE FUNCTION public.get_cart_farmer_contact(p_farmer_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user UUID := auth.uid();
    v_role TEXT;
    v_contact JSONB;
BEGIN
    SELECT p.role INTO v_role
      FROM public.profiles AS p
     WHERE p.id = v_user AND p.is_active IS TRUE;
    IF v_user IS NULL OR NOT FOUND OR v_role <> 'BUYER' THEN
        RAISE EXCEPTION 'An active buyer account is required.';
    END IF;

    SELECT pg_catalog.jsonb_build_object(
        'farmer_id', p.id,
        'display_name', p.display_name,
        'email', p.email,
        'contact_phone', coalesce(d.contact_phone, ''),
        'telebirr_number', coalesce(d.telebirr_number, ''),
        'cbe_account_name', coalesce(d.cbe_account_name, ''),
        'cbe_account_number', coalesce(d.cbe_account_number, ''),
        'address_country', coalesce(d.address_country, 'Ethiopia'),
        'address_region', coalesce(d.address_region, ''),
        'address_zone', coalesce(d.address_zone, ''),
        'address_city', coalesce(d.address_city, '')
    )
      INTO v_contact
      FROM public.profiles AS p
      LEFT JOIN public.farmer_payment_details AS d ON d.farmer_id = p.id
     WHERE p.id = p_farmer_id
       AND p.role = 'FARMER'
       AND p.is_active IS TRUE
       AND EXISTS (
           SELECT 1
             FROM public.carts AS c
             JOIN public.cart_items AS ci ON ci.cart_id = c.id
             JOIN public.products AS pr ON pr.id = ci.product_id
            WHERE c.user_id = v_user
              AND pr.seller_id = p.id
       );
    IF v_contact IS NULL THEN
        RAISE EXCEPTION 'Farmer details are unavailable for this cart.';
    END IF;
    RETURN v_contact;
END;
$function$;

REVOKE ALL ON FUNCTION public.save_my_farmer_payment_details(TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.save_my_farmer_payment_details(TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT) TO authenticated;
NOTIFY pgrst, 'reload schema';

COMMIT;
