
-- ====================================================================
-- AGRIMARKET CLOUD - INITIAL POSTGRESQL SCHEMA MIGRATION
-- Migration Version: 20260301000000_initial_schema.sql
-- Description: Core tables, UUID keys, constraints, secure triggers,
--              indexes, and seed data.
-- Target: Supabase PostgreSQL (Public Schema)
--
-- SECURITY:
--   * Every public signup receives the BUYER role.
--   * Signup metadata cannot assign FARMER, EXPERT, or ADMIN.
--   * Trusted administrators must provision elevated roles separately.
--   * This migration is designed for a fresh AgriMarketCloud database.
-- ====================================================================

-- Supabase PostgreSQL supports gen_random_uuid() natively.
-- No uuid-ossp extension is required.
BEGIN;
-- --------------------------------------------------------------------
-- 1. PROFILES TABLE (Extends Supabase auth.users)
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.profiles (
id UUID PRIMARY KEY
    REFERENCES auth.users(id) ON DELETE RESTRICT,

    email TEXT NOT NULL,
    display_name TEXT NOT NULL,

    role TEXT NOT NULL DEFAULT 'BUYER'
        CHECK (role IN ('BUYER', 'FARMER', 'EXPERT', 'ADMIN')),

    is_active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_profiles_role
    ON public.profiles(role);

CREATE INDEX IF NOT EXISTS idx_profiles_email
    ON public.profiles(email);


-- --------------------------------------------------------------------
-- 1A. SECURE AUTOMATIC PROFILE CREATION TRIGGER
-- --------------------------------------------------------------------
-- IMPORTANT:
-- The role supplied in raw_user_meta_data is intentionally ignored.
-- Every account created through public signup starts as BUYER.
--
-- SECURITY DEFINER is required because this trigger writes to public
-- profiles when a user is created in Supabase Auth.
--
-- An empty search_path prevents object-shadowing attacks. The profiles
-- table is explicitly schema-qualified.

-- ============================================================
-- AUTOMATIC UPDATED_AT MANAGEMENT
-- ============================================================

CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = ''
AS $function$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.set_updated_at()
FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_display_name TEXT;
BEGIN
    -- Use a non-empty supplied display name when available.
    -- Otherwise use the email prefix, then a safe fallback.
    v_display_name :=
        COALESCE(
            NULLIF(
                BTRIM(NEW.raw_user_meta_data ->> 'display_name'),
                ''
            ),
            NULLIF(
                SPLIT_PART(COALESCE(NEW.email, ''), '@', 1),
                ''
            ),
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
        NEW.id,
        COALESCE(NEW.email, ''),
        v_display_name,
        'BUYER',
        TRUE,
        NOW(),
        NOW()
    )
    ON CONFLICT (id) DO UPDATE
    SET
        email = EXCLUDED.email,
        updated_at = NOW();

    RETURN NEW;
END;
$function$;

-- ============================================================
-- AUTH EMAIL SYNCHRONIZATION
-- Keep public.profiles.email synchronized with auth.users.email
-- ============================================================

CREATE OR REPLACE FUNCTION public.handle_auth_email_update()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF NEW.email IS DISTINCT FROM OLD.email THEN
        UPDATE public.profiles
        SET email = COALESCE(NEW.email, '')
        WHERE id = NEW.id;
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.handle_auth_email_update()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS on_auth_email_updated
ON auth.users;

CREATE TRIGGER on_auth_email_updated
AFTER UPDATE OF email ON auth.users
FOR EACH ROW
WHEN (OLD.email IS DISTINCT FROM NEW.email)
EXECUTE FUNCTION public.handle_auth_email_update();


-- The function is invoked by the trusted auth.users trigger.
-- Clients do not need permission to execute it directly.

REVOKE ALL ON FUNCTION public.handle_new_user()
FROM PUBLIC, anon, authenticated;


-- --------------------------------------------------------------------
-- 1B. AUTH USER CREATION TRIGGER
-- --------------------------------------------------------------------

DROP TRIGGER IF EXISTS on_auth_user_created
ON auth.users;

CREATE TRIGGER on_auth_user_created
AFTER INSERT ON auth.users
FOR EACH ROW
EXECUTE FUNCTION public.handle_new_user();




-- --------------------------------------------------------------------
-- 2. CATEGORIES TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    name TEXT NOT NULL UNIQUE,
    description TEXT NOT NULL DEFAULT '',

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);


-- --------------------------------------------------------------------
-- 3. PRODUCTS TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

seller_id UUID NOT NULL
    REFERENCES public.profiles(id) ON DELETE RESTRICT,

    category_id UUID NOT NULL
        REFERENCES public.categories(id) ON DELETE RESTRICT,

    name TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',

    quantity NUMERIC(12, 2) NOT NULL DEFAULT 0.00
        CHECK (quantity >= 0),

    unit TEXT NOT NULL DEFAULT 'kg',

    price_etb NUMERIC(12, 2) NOT NULL
        CHECK (price_etb >= 0),

    image_url TEXT NOT NULL DEFAULT '',

    status TEXT NOT NULL DEFAULT 'draft'
        CHECK (status IN ('draft', 'published', 'unavailable')),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_products_seller
    ON public.products(seller_id);

CREATE INDEX IF NOT EXISTS idx_products_category
    ON public.products(category_id);

CREATE INDEX IF NOT EXISTS idx_products_status
    ON public.products(status);


-- --------------------------------------------------------------------
-- 4. PRODUCT IMAGES TABLE (Multi-image support)
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.product_images (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    product_id UUID NOT NULL
        REFERENCES public.products(id) ON DELETE CASCADE,

    image_url TEXT NOT NULL,
    storage_path TEXT NOT NULL DEFAULT '',

    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INT NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_product_images_product
    ON public.product_images(product_id);

-- A product may have multiple images, but at most one primary image.
CREATE UNIQUE INDEX IF NOT EXISTS uq_product_images_one_primary
    ON public.product_images(product_id)
    WHERE is_primary IS TRUE;


-- --------------------------------------------------------------------
-- 5. CARTS TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.carts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    user_id UUID NOT NULL UNIQUE
        REFERENCES public.profiles(id) ON DELETE CASCADE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);


-- --------------------------------------------------------------------
-- 6. CART ITEMS TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.cart_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    cart_id UUID NOT NULL
        REFERENCES public.carts(id) ON DELETE CASCADE,

    product_id UUID NOT NULL
        REFERENCES public.products(id) ON DELETE CASCADE,

    quantity NUMERIC(12, 2) NOT NULL
        CHECK (quantity > 0),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_cart_product
        UNIQUE (cart_id, product_id)
);

CREATE INDEX IF NOT EXISTS idx_cart_items_cart
    ON public.cart_items(cart_id);


-- --------------------------------------------------------------------
-- 7. ORDERS TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

buyer_id UUID NOT NULL
    REFERENCES public.profiles(id) ON DELETE RESTRICT,

farmer_id UUID NOT NULL
    REFERENCES public.profiles(id) ON DELETE RESTRICT,

    status TEXT NOT NULL DEFAULT 'pending'
        CHECK (
            status IN (
                'pending',
                'accepted',
                'rejected',
                'completed',
                'cancelled'
            )
        ),

    total_etb NUMERIC(12, 2) NOT NULL
        CHECK (total_etb >= 0),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_order_different_participants
        CHECK (buyer_id <> farmer_id)
);

CREATE INDEX IF NOT EXISTS idx_orders_buyer
    ON public.orders(buyer_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_orders_farmer
    ON public.orders(farmer_id, status, created_at DESC);


-- --------------------------------------------------------------------
-- 8. ORDER ITEMS TABLE (Purchase-Time Historical Snapshots)
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.order_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    order_id UUID NOT NULL
        REFERENCES public.orders(id) ON DELETE CASCADE,

    product_id UUID NOT NULL
        REFERENCES public.products(id) ON DELETE RESTRICT,

    product_name TEXT NOT NULL,

    quantity NUMERIC(12, 2) NOT NULL
        CHECK (quantity > 0),

    unit_price_etb NUMERIC(12, 2) NOT NULL
        CHECK (unit_price_etb >= 0),

    subtotal_etb NUMERIC(12, 2)
        GENERATED ALWAYS AS (quantity * unit_price_etb) STORED
);

CREATE INDEX IF NOT EXISTS idx_order_items_order
    ON public.order_items(order_id);

CREATE INDEX IF NOT EXISTS idx_order_items_product
    ON public.order_items(product_id);


-- --------------------------------------------------------------------
-- 9. CONVERSATIONS TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    product_id UUID NOT NULL
        REFERENCES public.products(id) ON DELETE RESTRICT,

buyer_id UUID NOT NULL
    REFERENCES public.profiles(id) ON DELETE RESTRICT,

farmer_id UUID NOT NULL
    REFERENCES public.profiles(id) ON DELETE RESTRICT,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_message_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_conversation_product_buyer
        UNIQUE (product_id, buyer_id),

    CONSTRAINT chk_conversation_different_participants
        CHECK (buyer_id <> farmer_id)
);

CREATE INDEX IF NOT EXISTS idx_conversations_buyer
    ON public.conversations(buyer_id, last_message_at DESC);

CREATE INDEX IF NOT EXISTS idx_conversations_farmer
    ON public.conversations(farmer_id, last_message_at DESC);


-- --------------------------------------------------------------------
-- 10. MESSAGES TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    conversation_id UUID NOT NULL
        REFERENCES public.conversations(id) ON DELETE RESTRICT,

    sender_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE RESTRICT,

    body TEXT NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    read_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_messages_conversation
    ON public.messages(conversation_id, created_at ASC);

-- ============================================================
-- AUTOMATIC CONVERSATION ACTIVITY UPDATE
-- ============================================================

CREATE OR REPLACE FUNCTION public.update_conversation_last_message()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    UPDATE public.conversations
    SET last_message_at = NOW()
    WHERE id = NEW.conversation_id;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.update_conversation_last_message()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_update_conversation_last_message
ON public.messages;

CREATE TRIGGER trg_update_conversation_last_message
AFTER INSERT ON public.messages
FOR EACH ROW
EXECUTE FUNCTION public.update_conversation_last_message();


-- --------------------------------------------------------------------
-- 11. NOTIFICATIONS TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    user_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE RESTRICT,

    title TEXT NOT NULL,
    body TEXT NOT NULL,
    notification_type TEXT NOT NULL,

    reference_id TEXT NOT NULL DEFAULT '',

    read_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notifications_user
    ON public.notifications(user_id, read_at, created_at DESC);


-- --------------------------------------------------------------------
-- 12. FCM TOKENS TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.fcm_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    user_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE CASCADE,

    token TEXT NOT NULL UNIQUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_fcm_tokens_user
    ON public.fcm_tokens(user_id);


-- --------------------------------------------------------------------
-- 13. ADVISORY ARTICLES TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.advisory_articles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    author_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE RESTRICT,

    title TEXT NOT NULL,
    body TEXT NOT NULL,
    category TEXT NOT NULL,

    is_published BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_advisory_category
    ON public.advisory_articles(is_published, category);


-- --------------------------------------------------------------------
-- 14. EXPERT CONSULTATIONS TABLE
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.expert_consultations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    user_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE RESTRICT,

    expert_id UUID
        REFERENCES public.profiles(id) ON DELETE SET NULL,

    topic TEXT NOT NULL,
    question TEXT NOT NULL,

    answer TEXT NOT NULL DEFAULT '',

    status TEXT NOT NULL DEFAULT 'open'
        CHECK (status IN ('open', 'answered', 'closed')),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_consultations_user
    ON public.expert_consultations(user_id, status);

CREATE INDEX IF NOT EXISTS idx_consultations_open_queue
    ON public.expert_consultations(created_at ASC)
    WHERE status = 'open'
      AND expert_id IS NULL;


-- ============================================================
-- UPDATED_AT TRIGGERS
-- ============================================================

DROP TRIGGER IF EXISTS trg_profiles_updated_at
ON public.profiles;

CREATE TRIGGER trg_profiles_updated_at
BEFORE UPDATE ON public.profiles
FOR EACH ROW
EXECUTE FUNCTION public.set_updated_at();


DROP TRIGGER IF EXISTS trg_products_updated_at
ON public.products;

CREATE TRIGGER trg_products_updated_at
BEFORE UPDATE ON public.products
FOR EACH ROW
EXECUTE FUNCTION public.set_updated_at();


DROP TRIGGER IF EXISTS trg_carts_updated_at
ON public.carts;

CREATE TRIGGER trg_carts_updated_at
BEFORE UPDATE ON public.carts
FOR EACH ROW
EXECUTE FUNCTION public.set_updated_at();


DROP TRIGGER IF EXISTS trg_cart_items_updated_at
ON public.cart_items;

CREATE TRIGGER trg_cart_items_updated_at
BEFORE UPDATE ON public.cart_items
FOR EACH ROW
EXECUTE FUNCTION public.set_updated_at();


DROP TRIGGER IF EXISTS trg_orders_updated_at
ON public.orders;

CREATE TRIGGER trg_orders_updated_at
BEFORE UPDATE ON public.orders
FOR EACH ROW
EXECUTE FUNCTION public.set_updated_at();


DROP TRIGGER IF EXISTS trg_fcm_tokens_updated_at
ON public.fcm_tokens;

CREATE TRIGGER trg_fcm_tokens_updated_at
BEFORE UPDATE ON public.fcm_tokens
FOR EACH ROW
EXECUTE FUNCTION public.set_updated_at();


DROP TRIGGER IF EXISTS trg_advisory_articles_updated_at
ON public.advisory_articles;

CREATE TRIGGER trg_advisory_articles_updated_at
BEFORE UPDATE ON public.advisory_articles
FOR EACH ROW
EXECUTE FUNCTION public.set_updated_at();


DROP TRIGGER IF EXISTS trg_expert_consultations_updated_at
ON public.expert_consultations;

CREATE TRIGGER trg_expert_consultations_updated_at
BEFORE UPDATE ON public.expert_consultations
FOR EACH ROW
EXECUTE FUNCTION public.set_updated_at();


-- --------------------------------------------------------------------
-- 15. SEED DATA (PRODUCT CATEGORIES)
-- --------------------------------------------------------------------

INSERT INTO public.categories (name, description)
VALUES
    ('Grains', 'Cereals and staple grains'),
    ('Vegetables', 'Fresh vegetables and produce'),
    ('Fruits', 'Fresh and seasonal fruits'),
    ('Seeds', 'Seeds and planting materials'),
    ('Fertilizers', 'Soil nutrients and fertilizers'),
    ('Livestock', 'Livestock and animal products')
ON CONFLICT (name) DO NOTHING;

COMMIT;

-- ====================================================================
-- END OF INITIAL SCHEMA MIGRATION
-- ====================================================================
