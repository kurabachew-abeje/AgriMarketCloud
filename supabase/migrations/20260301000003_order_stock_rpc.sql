
-- =====================================================================
-- AGRIMARKET CLOUD
-- ATOMIC ORDER AND STOCK MANAGEMENT
-- Migration Version: 20260301000003_order_stock_rpc.sql
--
-- Description:
--   Secure checkout, cart validation, server-side pricing,
--   stock locking, order creation, and cart cleanup.
--
-- Dependencies:
--   00000_initial_schema.sql
--   00001_rls_policies.sql
--
-- IMPORTANT:
--   * Checkout is available only to authenticated active BUYERS.
--   * Prices are always obtained from the database.
--   * Product stock is locked before order creation.
--   * One order is created per farmer.
--   * Failed checkout operations roll back atomically.
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- 1. SECURE CHECKOUT FUNCTION
-- ---------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.create_checkout_orders(
    p_items JSONB
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$

DECLARE
    v_buyer_id UUID;
    v_cart_id UUID;

    v_item RECORD;
    v_product RECORD;

    v_seller_id UUID;
    v_order_id UUID;

    v_total_etb NUMERIC(12, 2);

    v_created_orders JSONB := '[]'::jsonb;

    v_sellers UUID[];

    v_seller UUID;

    v_cart_count INTEGER;
    v_payload_count INTEGER;

BEGIN

    -- ---------------------------------------------------------------
    -- 2. AUTHENTICATION AND ACCOUNT VALIDATION
    -- ---------------------------------------------------------------

    v_buyer_id := auth.uid();

    IF v_buyer_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required.';
    END IF;

    -- Lock the buyer profile to coordinate checkout with account
    -- deactivation and administrative account changes.

    PERFORM 1
    FROM public.profiles
    WHERE id = v_buyer_id
      AND is_active = TRUE
      AND role = 'BUYER'
    FOR SHARE;

    IF NOT FOUND THEN
        RAISE EXCEPTION
            'An active buyer account is required.';
    END IF;

    IF public.get_my_is_active() IS DISTINCT FROM TRUE THEN
        RAISE EXCEPTION 'Your account is inactive.';
    END IF;

    IF public.get_my_role() IS DISTINCT FROM 'BUYER' THEN
        RAISE EXCEPTION
            'Only active buyers can place orders.';
    END IF;


    -- ---------------------------------------------------------------
    -- 3. VALIDATE CHECKOUT PAYLOAD
    -- ---------------------------------------------------------------

    IF p_items IS NULL
       OR jsonb_typeof(p_items) IS DISTINCT FROM 'array'
       OR jsonb_array_length(p_items) = 0
    THEN
        RAISE EXCEPTION
            'Checkout items must be a non-empty JSON array.';
    END IF;

    -- Validate every product ID and quantity.

    IF EXISTS (
        SELECT 1
        FROM jsonb_to_recordset(p_items)
        AS x(
            product_id UUID,
            quantity NUMERIC
        )
        WHERE x.product_id IS NULL
           OR x.quantity IS NULL
           OR x.quantity <= 0
           OR x.quantity <> ROUND(x.quantity, 2)
    ) THEN
        RAISE EXCEPTION
            'Invalid product ID or quantity.';
    END IF;

    -- Ensure every array element represents a valid item.

    SELECT COUNT(*)
    INTO v_payload_count
    FROM jsonb_to_recordset(p_items)
    AS x(
        product_id UUID,
        quantity NUMERIC
    );

    IF v_payload_count <> jsonb_array_length(p_items) THEN
        RAISE EXCEPTION
            'Invalid checkout payload.';
    END IF;

    -- Reject duplicate product IDs.

    IF EXISTS (
        SELECT product_id
        FROM jsonb_to_recordset(p_items)
        AS x(
            product_id UUID,
            quantity NUMERIC
        )
        GROUP BY product_id
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION
            'Duplicate products are not allowed.';
    END IF;


    -- ---------------------------------------------------------------
    -- 4. LOCK AND VALIDATE BUYER CART
    -- ---------------------------------------------------------------

    SELECT id
    INTO v_cart_id
    FROM public.carts
    WHERE user_id = v_buyer_id
    FOR UPDATE;

    IF v_cart_id IS NULL THEN
        RAISE EXCEPTION
            'Your shopping cart does not exist.';
    END IF;

    -- Lock all existing cart items.

    PERFORM 1
    FROM public.cart_items
    WHERE cart_id = v_cart_id
    FOR UPDATE;

    SELECT COUNT(*)
    INTO v_cart_count
    FROM public.cart_items
    WHERE cart_id = v_cart_id;

    IF v_cart_count = 0
       OR v_cart_count <> v_payload_count
    THEN
        RAISE EXCEPTION
            'Checkout items do not match your cart.';
    END IF;

    -- Every submitted product and quantity must match the cart.

    IF EXISTS (
        SELECT 1
        FROM jsonb_to_recordset(p_items)
        AS x(
            product_id UUID,
            quantity NUMERIC
        )
        LEFT JOIN public.cart_items ci
            ON ci.cart_id = v_cart_id
           AND ci.product_id = x.product_id
        WHERE ci.id IS NULL
           OR ci.quantity <> x.quantity
    ) THEN
        RAISE EXCEPTION
            'Checkout quantities must match your cart.';
    END IF;


    -- ---------------------------------------------------------------
    -- 5. LOCK PRODUCTS IN DETERMINISTIC ORDER
    -- ---------------------------------------------------------------
    -- Locking products in UUID order reduces the risk of deadlocks
    -- when multiple buyers purchase overlapping products.

    FOR v_item IN
        SELECT
            x.product_id,
            x.quantity
        FROM jsonb_to_recordset(p_items)
        AS x(
            product_id UUID,
            quantity NUMERIC
        )
        ORDER BY x.product_id
    LOOP

        SELECT p.*
        INTO v_product
        FROM public.products p
        WHERE p.id = v_item.product_id
        FOR UPDATE;

        IF NOT FOUND THEN
            RAISE EXCEPTION
                'Product % does not exist.',
                v_item.product_id;
        END IF;

        IF v_product.status IS DISTINCT FROM 'published' THEN
            RAISE EXCEPTION
                'Product "%" is unavailable.',
                v_product.name;
        END IF;

        IF v_product.quantity < v_item.quantity THEN
            RAISE EXCEPTION
                'Insufficient stock for "%". Requested: %, Available: %',
                v_product.name,
                v_item.quantity,
                v_product.quantity;
        END IF;

        IF v_product.seller_id = v_buyer_id THEN
            RAISE EXCEPTION
                'You cannot purchase your own product: %',
                v_product.name;
        END IF;

        -- Validate seller account, role, and active status.
        -- FOR SHARE prevents concurrent profile changes from
        -- invalidating the seller check during this checkout.

        PERFORM 1
        FROM public.profiles
        WHERE id = v_product.seller_id
          AND role = 'FARMER'
          AND is_active IS TRUE
        FOR SHARE;

        IF NOT FOUND THEN
            RAISE EXCEPTION
                'The seller of product "%" is unavailable.',
                v_product.name;
        END IF;

    END LOOP;


    -- ---------------------------------------------------------------
    -- 6. COLLECT UNIQUE SELLERS
    -- ---------------------------------------------------------------

    SELECT ARRAY_AGG(
        DISTINCT p.seller_id
        ORDER BY p.seller_id
    )
    INTO v_sellers
    FROM jsonb_to_recordset(p_items)
    AS x(
        product_id UUID,
        quantity NUMERIC
    )
    JOIN public.products p
        ON p.id = x.product_id;


    -- ---------------------------------------------------------------
    -- 7. CREATE ONE ORDER PER SELLER
    -- ---------------------------------------------------------------

    FOREACH v_seller IN ARRAY v_sellers
    LOOP

        -- Calculate the total using trusted database prices.
        -- Explicitly round the currency total to two decimal places.

        SELECT ROUND(
            COALESCE(
                SUM(x.quantity * p.price_etb),
                0
            ),
            2
        )
        INTO v_total_etb
        FROM jsonb_to_recordset(p_items)
        AS x(
            product_id UUID,
            quantity NUMERIC
        )
        JOIN public.products p
            ON p.id = x.product_id
        WHERE p.seller_id = v_seller;


        -- -----------------------------------------------------------
        -- 7.1 CREATE ORDER
        -- -----------------------------------------------------------

        INSERT INTO public.orders (
            buyer_id,
            farmer_id,
            status,
            total_etb,
            created_at,
            updated_at
        )
        VALUES (
            v_buyer_id,
            v_seller,
            'pending',
            v_total_etb,
            NOW(),
            NOW()
        )
        RETURNING id INTO v_order_id;


        -- -----------------------------------------------------------
        -- 7.2 CREATE ORDER ITEMS AND DEDUCT STOCK
        -- -----------------------------------------------------------

        FOR v_item IN
            SELECT
                x.product_id,
                x.quantity,
                p.name AS product_name,
                p.price_etb
            FROM jsonb_to_recordset(p_items)
            AS x(
                product_id UUID,
                quantity NUMERIC
            )
            JOIN public.products p
                ON p.id = x.product_id
            WHERE p.seller_id = v_seller
            ORDER BY p.id
        LOOP

            -- Preserve product information at purchase time.

            INSERT INTO public.order_items (
                order_id,
                product_id,
                product_name,
                quantity,
                unit_price_etb
            )
            VALUES (
                v_order_id,
                v_item.product_id,
                v_item.product_name,
                v_item.quantity,
                v_item.price_etb
            );


            -- Deduct stock only if sufficient inventory remains.

            UPDATE public.products
            SET
                quantity = quantity - v_item.quantity,
                updated_at = NOW()
            WHERE id = v_item.product_id
              AND quantity >= v_item.quantity;

            IF NOT FOUND THEN
                RAISE EXCEPTION
                    'Stock changed during checkout. Please try again.';
            END IF;

        END LOOP;


        -- -----------------------------------------------------------
        -- 7.3 ADD ORDER TO RESPONSE
        -- -----------------------------------------------------------

        v_created_orders :=
            v_created_orders ||
            jsonb_build_array(
                jsonb_build_object(
                    'order_id', v_order_id,
                    'farmer_id', v_seller,
                    'total_etb', v_total_etb
                )
            );

    END LOOP;


    -- ---------------------------------------------------------------
    -- 8. REMOVE PURCHASED CART ITEMS
    -- ---------------------------------------------------------------

    DELETE FROM public.cart_items
    WHERE cart_id = v_cart_id
      AND product_id IN (
          SELECT product_id
          FROM jsonb_to_recordset(p_items)
          AS x(
              product_id UUID,
              quantity NUMERIC
          )
      );


    -- ---------------------------------------------------------------
    -- 9. RETURN SUCCESSFUL ORDERS
    -- ---------------------------------------------------------------

    RETURN v_created_orders;

END;
$$;


-- ---------------------------------------------------------------------
-- 10. FUNCTION EXECUTION PERMISSIONS
-- ---------------------------------------------------------------------
-- Remove default execution access and grant it only to authenticated
-- users. The function itself performs the buyer and account checks.

REVOKE ALL
ON FUNCTION public.create_checkout_orders(JSONB)
FROM PUBLIC, anon, authenticated;

GRANT EXECUTE
ON FUNCTION public.create_checkout_orders(JSONB)
TO authenticated;


-- ---------------------------------------------------------------------
-- 11. FUNCTION DOCUMENTATION
-- ---------------------------------------------------------------------

COMMENT ON FUNCTION public.create_checkout_orders(JSONB)
IS
'Creates atomic marketplace checkout orders, validates the buyer cart,
uses database product prices, locks inventory, creates one order per
farmer, deducts stock, and removes purchased cart items.';


COMMIT;

-- =====================================================================
-- END OF ORDER AND STOCK MIGRATION
-- =====================================================================

-- DEPLOYMENT VALIDATION NOTES:
--
-- 1. Migration 00000 and 00001 must be applied first.
--
-- 2. Confirm that the orders table contains:
--      buyer_id, farmer_id, status, total_etb,
--      created_at, updated_at.
--
-- 3. Confirm that order_items contains:
--      order_id, product_id, product_name,
--      quantity, unit_price_etb.
--
-- 4. Confirm that products contains:
--      id, seller_id, name, price_etb,
--      quantity, status, updated_at.
--
-- 5. Confirm that carts and cart_items contain the expected
--    user_id, cart_id, product_id, and quantity columns.
--
-- 6. Confirm that the migration 00001 helper functions exist.
--
-- 7. Test simultaneous checkouts for the same product.
--
-- 8. Test rollback when one product has insufficient stock.
--
-- 9. Test multiple farmers in one buyer checkout.
--
-- 10. This migration has NOT been deployed or live-tested.
