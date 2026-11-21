-- =====================================================================
-- AGRIMARKET CLOUD
-- Corrected RLS, database privileges, and workflow migration
-- Version: 20260301000001_rls_policies.sql
--
-- Depends on:
--   20260301000000_initial_schema.sql
--
-- IMPORTANT:
--   * Designed for the reviewed 14-table AgriMarketCloud schema.
--   * This file has NOT been executed or deployed to Supabase.
--   * Review and validate before deployment.
--   * Order cancellation: buyer and farmer.
--   * Consultation closing: owner, assigned expert, or admin.
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- 1. SECURITY-DEFINER HELPER FUNCTIONS
-- ---------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.get_my_is_active()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
    SELECT p.is_active
    FROM public.profiles AS p
    WHERE p.id = auth.uid();
$function$;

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
      AND p.is_active = TRUE;
$function$;

-- Compatibility helper used by the Storage migration.
-- A user can inspect their own role. Only an active ADMIN can inspect
-- another user's role. Inactive and anonymous users receive NULL.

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
       AND p.is_active = TRUE;

    RETURN v_role;
END;
$function$;

-- Restricted helper for conversation creation.
-- It reveals only whether the supplied account is an active FARMER.
-- It does not expose profile details or email addresses.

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
          AND p.is_active = TRUE
    );
$function$;

-- Remove both inherited and explicitly assigned permissions.
REVOKE ALL ON FUNCTION public.get_my_is_active()
FROM PUBLIC, anon, authenticated;

REVOKE ALL ON FUNCTION public.get_my_role()
FROM PUBLIC, anon, authenticated;

REVOKE ALL ON FUNCTION public.get_user_role(UUID)
FROM PUBLIC, anon, authenticated;

REVOKE ALL ON FUNCTION public.is_active_farmer(UUID)
FROM PUBLIC, anon, authenticated;

-- These two helpers are also needed when evaluating public policies.
GRANT EXECUTE ON FUNCTION public.get_my_is_active()
TO anon, authenticated;

GRANT EXECUTE ON FUNCTION public.get_my_role()
TO anon, authenticated;

-- These helpers are restricted to authenticated clients.
GRANT EXECUTE ON FUNCTION public.get_user_role(UUID)
TO authenticated;

GRANT EXECUTE ON FUNCTION public.is_active_farmer(UUID)
TO authenticated;

-- ---------------------------------------------------------------------
-- 2. ORDER STATUS TRANSITION VALIDATION
-- ---------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.validate_order_status_transition()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF OLD.status IS NOT DISTINCT FROM NEW.status THEN
        RETURN NEW;
    END IF;

    IF OLD.status = 'pending'
       AND NEW.status NOT IN ('accepted', 'rejected', 'cancelled') THEN
        RAISE EXCEPTION 'Invalid order status transition: % -> %',
            OLD.status, NEW.status;

    ELSIF OLD.status = 'accepted'
       AND NEW.status NOT IN ('completed', 'cancelled') THEN
        RAISE EXCEPTION 'Invalid order status transition: % -> %',
            OLD.status, NEW.status;

    ELSIF OLD.status IN ('completed', 'rejected', 'cancelled') THEN
        RAISE EXCEPTION 'Order status % is terminal', OLD.status;
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.validate_order_status_transition()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_validate_order_status
ON public.orders;

CREATE TRIGGER trg_validate_order_status
BEFORE UPDATE OF status ON public.orders
FOR EACH ROW
EXECUTE FUNCTION public.validate_order_status_transition();

-- ---------------------------------------------------------------------
-- 3. RESTORE INVENTORY WHEN AN ORDER IS REJECTED OR CANCELLED
-- ---------------------------------------------------------------------
-- Checkout deducts stock when an order is created.
-- This trigger restores the reserved quantities when the order becomes
-- rejected or cancelled.
--
-- It runs only on a genuine status change into one of those states.
-- The aggregate handles multiple order-item rows for the same product.
-- The trigger executes in the same transaction as the status update.

CREATE OR REPLACE FUNCTION public.restore_order_inventory()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF OLD.status IS DISTINCT FROM NEW.status
       AND NEW.status IN ('rejected', 'cancelled') THEN

        UPDATE public.products AS p
           SET quantity = p.quantity + restored.total_quantity,
               updated_at = NOW()
          FROM (
              SELECT
                  oi.product_id,
                  SUM(oi.quantity) AS total_quantity
              FROM public.order_items AS oi
              WHERE oi.order_id = NEW.id
              GROUP BY oi.product_id
          ) AS restored
         WHERE p.id = restored.product_id;
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.restore_order_inventory()
FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_restore_order_inventory
ON public.orders;

CREATE TRIGGER trg_restore_order_inventory
AFTER UPDATE OF status ON public.orders
FOR EACH ROW
EXECUTE FUNCTION public.restore_order_inventory();

-- ---------------------------------------------------------------------
-- 4. BUYER ORDER CANCELLATION RPC
-- ---------------------------------------------------------------------
-- Buyers may cancel only their own pending orders.
-- Buyers receive no direct UPDATE privilege on orders.
-- The status trigger above restores inventory automatically.

CREATE OR REPLACE FUNCTION public.cancel_own_order(
    p_order_id UUID
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() IS DISTINCT FROM 'BUYER' THEN
        RAISE EXCEPTION 'An active buyer account is required';
    END IF;

    IF p_order_id IS NULL THEN
        RAISE EXCEPTION 'Order ID is required';
    END IF;

    UPDATE public.orders
       SET status = 'cancelled',
           updated_at = NOW()
     WHERE id = p_order_id
       AND buyer_id = auth.uid()
       AND status = 'pending';

    RETURN FOUND;
END;
$function$;

REVOKE ALL ON FUNCTION public.cancel_own_order(UUID)
FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.cancel_own_order(UUID)
TO authenticated;

-- ---------------------------------------------------------------------
-- 5. SAFE PUBLIC PROFILE VIEW
-- ---------------------------------------------------------------------
-- This is an owner-rights view.
--
-- IMPORTANT:
-- The view owner can bypass the underlying profiles RLS policies.
-- Therefore, the explicit WHERE conditions and selected columns below
-- are the security boundary for this public view.
--
-- Only active, non-admin profiles are exposed.
-- Email addresses and other private fields are excluded.
--
-- Anonymous users receive SELECT on this view only, not on profiles.

CREATE OR REPLACE VIEW public.public_profiles
WITH (security_barrier = TRUE)
AS
SELECT
    p.id,
    p.display_name,
    p.role,
    p.created_at
FROM public.profiles AS p
WHERE p.is_active = TRUE
  AND p.role <> 'ADMIN';

REVOKE ALL ON TABLE public.public_profiles
FROM PUBLIC, anon, authenticated;

GRANT SELECT ON TABLE public.public_profiles
TO anon, authenticated;

-- ---------------------------------------------------------------------
-- 6. ADMIN-ONLY ROLE AND ACCOUNT MANAGEMENT
-- ---------------------------------------------------------------------
-- An active administrator may change another user's role or active
-- status. An administrator cannot change their own role or active status.

CREATE OR REPLACE FUNCTION public.admin_set_profile_access(
    p_user_id UUID,
    p_role TEXT,
    p_is_active BOOLEAN
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() IS DISTINCT FROM 'ADMIN' THEN
        RAISE EXCEPTION
            'Only an active administrator can manage account access';
    END IF;

    IF p_user_id IS NULL OR p_user_id = auth.uid() THEN
        RAISE EXCEPTION
            'An administrator cannot change their own role or active status';
    END IF;

    IF p_role IS NULL
       OR p_role NOT IN ('BUYER', 'FARMER', 'EXPERT', 'ADMIN') THEN
        RAISE EXCEPTION 'Invalid profile role';
    END IF;

    IF p_is_active IS NULL THEN
        RAISE EXCEPTION 'Account active status is required';
    END IF;


    -- ---------------------------------------------------------------
    -- PREVENT DEACTIVATION OF ACCOUNTS WITH UNRESOLVED ORDERS
    -- ---------------------------------------------------------------

    -- Lock the target profile to coordinate administrative
    -- deactivation with concurrent checkout operations.

    PERFORM 1
    FROM public.profiles
    WHERE id = p_user_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION
            'The target profile does not exist.';
    END IF;

    -- Do not deactivate an account involved in pending or
    -- accepted orders, whether as buyer or farmer.


    -- ---------------------------------------------------------------
    -- PROTECT ACCOUNTS WITH UNRESOLVED ORDERS
    -- ---------------------------------------------------------------

    -- Prevent deactivation or role changes while the target user
    -- is involved in pending or accepted marketplace orders.

    IF EXISTS (
        SELECT 1
        FROM public.orders
        WHERE status IN ('pending', 'accepted')
          AND (
              buyer_id = p_user_id
              OR farmer_id = p_user_id
          )
    )
    AND (
        p_is_active IS FALSE
        OR EXISTS (
            SELECT 1
            FROM public.profiles
            WHERE id = p_user_id
              AND role IS DISTINCT FROM p_role
        )
    )
    THEN
        RAISE EXCEPTION
            'This account cannot be deactivated or have its role changed while pending or accepted orders exist. Resolve those orders first.';
    END IF;



    UPDATE public.profiles
       SET role = p_role,
           is_active = p_is_active,
           updated_at = NOW()
     WHERE id = p_user_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Profile not found';
    END IF;
    IF p_is_active = FALSE THEN
        DELETE FROM public.fcm_tokens
        WHERE user_id = p_user_id;
    END IF;
END;
$function$;

REVOKE ALL ON FUNCTION
    public.admin_set_profile_access(UUID, TEXT, BOOLEAN)
FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION
    public.admin_set_profile_access(UUID, TEXT, BOOLEAN)
TO authenticated;

-- ---------------------------------------------------------------------
-- 6A. USER-INITIATED ACCOUNT DEACTIVATION
-- ---------------------------------------------------------------------
-- Users may deactivate their own BUYER, FARMER, or EXPERT account.
--
-- Historical records are preserved.
-- Accounts with pending or accepted orders must resolve those orders
-- before deactivation.
-- ADMIN accounts must be managed through a trusted administrator.
--
-- The application must sign the user out after this RPC succeeds.

CREATE OR REPLACE FUNCTION public.deactivate_own_account()
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_role TEXT;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;

    -- Lock the profile before checking unresolved orders.
    -- This coordinates deactivation with checkout operations.

    PERFORM 1
    FROM public.profiles
    WHERE id = auth.uid()
      AND is_active = TRUE
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'An active account is required';
    END IF;

    -- Read the role after acquiring the profile lock.
    v_role := public.get_my_role();

    IF v_role NOT IN ('BUYER', 'FARMER', 'EXPERT') THEN
        RAISE EXCEPTION
            'This account cannot be deactivated through this operation';
    END IF;

    -- Do not leave unresolved marketplace orders behind.
    IF EXISTS (
        SELECT 1
        FROM public.orders AS o
        WHERE (
            o.buyer_id = auth.uid()
            OR o.farmer_id = auth.uid()
        )
        AND o.status IN ('pending', 'accepted')
    ) THEN
        RAISE EXCEPTION
            'Resolve all pending or accepted orders before deactivating your account';
    END IF;

    UPDATE public.profiles
       SET is_active = FALSE
     WHERE id = auth.uid()
       AND is_active = TRUE;

    IF NOT FOUND THEN
        RETURN FALSE;
    END IF;

    -- Remove push-notification registration for the inactive account.
    DELETE FROM public.fcm_tokens
    WHERE user_id = auth.uid();

    RETURN TRUE;
END;
$function$;

REVOKE ALL ON FUNCTION public.deactivate_own_account()
FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.deactivate_own_account()
TO authenticated;

-- ---------------------------------------------------------------------
-- 7. CONSULTATION WORKFLOW RPCS
-- ---------------------------------------------------------------------
-- Direct client INSERT/UPDATE/DELETE privileges on consultations are
-- intentionally withheld. These functions enforce each workflow action.

CREATE OR REPLACE FUNCTION public.submit_consultation(
    p_topic TEXT,
    p_question TEXT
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
        RAISE EXCEPTION 'An active account is required';
    END IF;

    v_role := public.get_my_role();

    IF v_role NOT IN ('BUYER', 'FARMER') THEN
        RAISE EXCEPTION
            'Only buyers and farmers can submit consultations';
    END IF;

    IF NULLIF(BTRIM(p_topic), '') IS NULL
       OR NULLIF(BTRIM(p_question), '') IS NULL THEN
        RAISE EXCEPTION 'Topic and question are required';
    END IF;

    INSERT INTO public.expert_consultations
        (user_id, topic, question, answer, status)
    VALUES
        (auth.uid(), BTRIM(p_topic), BTRIM(p_question), '', 'open')
    RETURNING id INTO v_id;

    RETURN v_id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.update_own_open_consultation(
    p_consultation_id UUID,
    p_topic TEXT,
    p_question TEXT
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() NOT IN ('BUYER', 'FARMER') THEN
        RAISE EXCEPTION 'An active buyer or farmer account is required';
    END IF;

    IF NULLIF(BTRIM(p_topic), '') IS NULL
       OR NULLIF(BTRIM(p_question), '') IS NULL THEN
        RAISE EXCEPTION 'Topic and question are required';
    END IF;

    UPDATE public.expert_consultations
       SET topic = BTRIM(p_topic),
           question = BTRIM(p_question),
           updated_at = NOW()
     WHERE id = p_consultation_id
       AND user_id = auth.uid()
       AND status = 'open'
       AND expert_id IS NULL;

    RETURN FOUND;
END;
$function$;

CREATE OR REPLACE FUNCTION public.claim_consultation(
    p_consultation_id UUID
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() IS DISTINCT FROM 'EXPERT' THEN
        RAISE EXCEPTION 'Only an active expert can claim a consultation';
    END IF;

    UPDATE public.expert_consultations
       SET expert_id = auth.uid(),
           updated_at = NOW()
     WHERE id = p_consultation_id
       AND status = 'open'
       AND expert_id IS NULL;

    RETURN FOUND;
END;
$function$;

CREATE OR REPLACE FUNCTION public.answer_consultation(
    p_consultation_id UUID,
    p_answer TEXT
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE
       OR public.get_my_role() IS DISTINCT FROM 'EXPERT' THEN
        RAISE EXCEPTION 'Only an active expert can answer a consultation';
    END IF;

    IF NULLIF(BTRIM(p_answer), '') IS NULL THEN
        RAISE EXCEPTION 'An answer is required';
    END IF;

    UPDATE public.expert_consultations
       SET answer = BTRIM(p_answer),
           status = 'answered',
           updated_at = NOW()
     WHERE id = p_consultation_id
       AND expert_id = auth.uid()
       AND status = 'open';

    RETURN FOUND;
END;
$function$;

-- Consultation closing: owner, assigned expert, or ADMIN.
-- Only open or answered consultations may be closed.
-- A closed consultation cannot be reopened through this RPC.

CREATE OR REPLACE FUNCTION public.close_consultation(
    p_consultation_id UUID
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF auth.uid() IS NULL
       OR public.get_my_is_active() IS DISTINCT FROM TRUE THEN
        RAISE EXCEPTION 'An active account is required';
    END IF;

    UPDATE public.expert_consultations
       SET status = 'closed',
           updated_at = NOW()
     WHERE id = p_consultation_id
       AND status IN ('open', 'answered')
       AND (
           user_id = auth.uid()
           OR expert_id = auth.uid()
           OR public.get_my_role() = 'ADMIN'
       );

    RETURN FOUND;
END;
$function$;

REVOKE ALL ON FUNCTION public.submit_consultation(TEXT, TEXT)
FROM PUBLIC, anon, authenticated;

REVOKE ALL ON FUNCTION
    public.update_own_open_consultation(UUID, TEXT, TEXT)
FROM PUBLIC, anon, authenticated;

REVOKE ALL ON FUNCTION public.claim_consultation(UUID)
FROM PUBLIC, anon, authenticated;

REVOKE ALL ON FUNCTION public.answer_consultation(UUID, TEXT)
FROM PUBLIC, anon, authenticated;

REVOKE ALL ON FUNCTION public.close_consultation(UUID)
FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.submit_consultation(TEXT, TEXT)
TO authenticated;

GRANT EXECUTE ON FUNCTION
    public.update_own_open_consultation(UUID, TEXT, TEXT)
TO authenticated;

GRANT EXECUTE ON FUNCTION public.claim_consultation(UUID)
TO authenticated;

GRANT EXECUTE ON FUNCTION public.answer_consultation(UUID, TEXT)
TO authenticated;

GRANT EXECUTE ON FUNCTION public.close_consultation(UUID)
TO authenticated;

-- ---------------------------------------------------------------------
-- 8. REVOKE BROAD TABLE PRIVILEGES
-- ---------------------------------------------------------------------

REVOKE ALL ON TABLE
    public.profiles,
    public.categories,
    public.products,
    public.product_images,
    public.carts,
    public.cart_items,
    public.orders,
    public.order_items,
    public.conversations,
    public.messages,
    public.notifications,
    public.fcm_tokens,
    public.advisory_articles,
    public.expert_consultations
FROM PUBLIC, anon, authenticated;

REVOKE ALL ON TABLE public.public_profiles
FROM PUBLIC, anon, authenticated;

-- Authenticated users receive SELECT; RLS determines visible rows.

GRANT SELECT ON TABLE
    public.profiles,
    public.categories,
    public.products,
    public.product_images,
    public.carts,
    public.cart_items,
    public.orders,
    public.order_items,
    public.conversations,
    public.messages,
    public.notifications,
    public.fcm_tokens,
    public.advisory_articles,
    public.expert_consultations
TO authenticated;

-- Anonymous visitors can read only intentionally public resources.

GRANT SELECT ON TABLE
    public.public_profiles,
    public.categories,
    public.products,
    public.product_images,
    public.advisory_articles
TO anon;

GRANT SELECT ON TABLE public.public_profiles
TO authenticated;

-- Profiles: users may update their own display name only.

GRANT UPDATE (display_name, updated_at)
ON TABLE public.profiles TO authenticated;

-- Categories: writes are restricted by RLS to active administrators.

GRANT INSERT (name, description)
ON TABLE public.categories TO authenticated;

GRANT UPDATE (name, description)
ON TABLE public.categories TO authenticated;

GRANT DELETE ON TABLE public.categories TO authenticated;

-- Products: seller_id cannot be changed after insertion.

GRANT INSERT
    (seller_id, category_id, name, description, quantity,
     unit, price_etb, image_url, status)
ON TABLE public.products TO authenticated;

GRANT UPDATE
    (category_id, name, description, quantity, unit,
     price_etb, image_url, status, updated_at)
ON TABLE public.products TO authenticated;

GRANT DELETE ON TABLE public.products TO authenticated;

-- Product image rows.

GRANT INSERT
    (product_id, image_url, storage_path, is_primary, display_order)
ON TABLE public.product_images TO authenticated;

GRANT UPDATE
    (image_url, storage_path, is_primary, display_order)
ON TABLE public.product_images TO authenticated;

GRANT DELETE ON TABLE public.product_images TO authenticated;

-- Carts and cart items.

GRANT INSERT (user_id)
ON TABLE public.carts TO authenticated;

GRANT UPDATE (updated_at)
ON TABLE public.carts TO authenticated;

GRANT DELETE ON TABLE public.carts TO authenticated;

GRANT INSERT (cart_id, product_id, quantity)
ON TABLE public.cart_items TO authenticated;

GRANT UPDATE (quantity, updated_at)
ON TABLE public.cart_items TO authenticated;

GRANT DELETE ON TABLE public.cart_items TO authenticated;

-- Orders: no direct INSERT or DELETE.
-- Buyers cancel through cancel_own_order().
-- Farmers/admins update status under the relevant RLS policy.

GRANT UPDATE (status, updated_at)
ON TABLE public.orders TO authenticated;

-- Order items are read-only to clients.

-- Conversations and messages.

GRANT INSERT (product_id, buyer_id, farmer_id)
ON TABLE public.conversations TO authenticated;

GRANT INSERT (conversation_id, sender_id, body)
ON TABLE public.messages TO authenticated;

GRANT UPDATE (read_at)
ON TABLE public.messages TO authenticated;

-- Notifications: clients may update read_at only.

GRANT UPDATE (read_at)
ON TABLE public.notifications TO authenticated;

-- FCM tokens.

GRANT INSERT (user_id, token)
ON TABLE public.fcm_tokens TO authenticated;

GRANT UPDATE (token, updated_at)
ON TABLE public.fcm_tokens TO authenticated;

GRANT DELETE ON TABLE public.fcm_tokens TO authenticated;

-- Advisory articles.

GRANT INSERT (author_id, title, body, category, is_published)
ON TABLE public.advisory_articles TO authenticated;

GRANT UPDATE (title, body, category, is_published, updated_at)
ON TABLE public.advisory_articles TO authenticated;

GRANT DELETE ON TABLE public.advisory_articles TO authenticated;

-- No direct client writes on expert_consultations.

-- ---------------------------------------------------------------------
-- 9. ENABLE ROW LEVEL SECURITY ON ALL 14 APPLICATION TABLES
-- ---------------------------------------------------------------------

ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.products ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.product_images ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.carts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.cart_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.order_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fcm_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.advisory_articles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.expert_consultations ENABLE ROW LEVEL SECURITY;

-- ---------------------------------------------------------------------
-- 10. DROP PREVIOUS POLICY NAMES
-- ---------------------------------------------------------------------
-- Drop both earlier draft names and names used by this corrected version.
-- This permits the policy section to be recreated without duplicate names.

DROP POLICY IF EXISTS "Users view own full profile or Admins view all" ON public.profiles;
DROP POLICY IF EXISTS "Users can update own display_name" ON public.profiles;
DROP POLICY IF EXISTS "Admins can update any profile" ON public.profiles;
DROP POLICY IF EXISTS "profiles_select_self_or_admin" ON public.profiles;
DROP POLICY IF EXISTS "profiles_update_own_display_name" ON public.profiles;

DROP POLICY IF EXISTS "Categories readable by everyone" ON public.categories;
DROP POLICY IF EXISTS "Admins can manage categories" ON public.categories;
DROP POLICY IF EXISTS "categories_public_read" ON public.categories;
DROP POLICY IF EXISTS "categories_admin_insert" ON public.categories;
DROP POLICY IF EXISTS "categories_admin_update" ON public.categories;
DROP POLICY IF EXISTS "categories_admin_delete" ON public.categories;

DROP POLICY IF EXISTS "Products viewable by status and ownership" ON public.products;
DROP POLICY IF EXISTS "Farmers and Admins can create products" ON public.products;
DROP POLICY IF EXISTS "Sellers and Admins can update products" ON public.products;
DROP POLICY IF EXISTS "Sellers and Admins can delete products" ON public.products;
DROP POLICY IF EXISTS "products_public_published_or_owner_or_admin" ON public.products;
DROP POLICY IF EXISTS "products_farmer_insert" ON public.products;
DROP POLICY IF EXISTS "products_owner_or_admin_update" ON public.products;
DROP POLICY IF EXISTS "products_owner_or_admin_delete" ON public.products;

DROP POLICY IF EXISTS "Product images readable if product is visible" ON public.product_images;
DROP POLICY IF EXISTS "Sellers and Admins can manage product images" ON public.product_images;
DROP POLICY IF EXISTS "product_images_read_visible_products" ON public.product_images;
DROP POLICY IF EXISTS "product_images_owner_or_admin_insert" ON public.product_images;
DROP POLICY IF EXISTS "product_images_owner_or_admin_update" ON public.product_images;
DROP POLICY IF EXISTS "product_images_owner_or_admin_delete" ON public.product_images;

DROP POLICY IF EXISTS "Users can view and manage own cart" ON public.carts;
DROP POLICY IF EXISTS "Users can manage own cart items" ON public.cart_items;
DROP POLICY IF EXISTS "carts_owner_all" ON public.carts;
DROP POLICY IF EXISTS "cart_items_owner_all" ON public.cart_items;

DROP POLICY IF EXISTS "Orders viewable by buyer, farmer, or admin" ON public.orders;
DROP POLICY IF EXISTS "Only Admins can directly insert orders" ON public.orders;
DROP POLICY IF EXISTS "Farmers can update order status on own orders" ON public.orders;
DROP POLICY IF EXISTS "orders_participant_or_admin_read" ON public.orders;
DROP POLICY IF EXISTS "orders_farmer_status_update" ON public.orders;

DROP POLICY IF EXISTS "Order items viewable by order participants" ON public.order_items;
DROP POLICY IF EXISTS "Only Admins can directly insert order items" ON public.order_items;
DROP POLICY IF EXISTS "order_items_participant_read" ON public.order_items;

DROP POLICY IF EXISTS "Conversations viewable by participants" ON public.conversations;
DROP POLICY IF EXISTS "Buyers can start valid conversations" ON public.conversations;
DROP POLICY IF EXISTS "conversations_participant_or_admin_read" ON public.conversations;
DROP POLICY IF EXISTS "buyers_create_valid_conversations" ON public.conversations;

DROP POLICY IF EXISTS "Messages viewable by conversation participants" ON public.messages;
DROP POLICY IF EXISTS "Participants can send messages" ON public.messages;
DROP POLICY IF EXISTS "messages_participant_read" ON public.messages;
DROP POLICY IF EXISTS "messages_participant_insert" ON public.messages;
DROP POLICY IF EXISTS "messages_recipient_updates_read_receipt" ON public.messages;

DROP POLICY IF EXISTS "Notifications viewable by owner" ON public.notifications;
DROP POLICY IF EXISTS "Users can update own notification read_at status" ON public.notifications;
DROP POLICY IF EXISTS "Only system or Admins can insert notifications" ON public.notifications;
DROP POLICY IF EXISTS "notifications_owner_read" ON public.notifications;
DROP POLICY IF EXISTS "notifications_owner_read_receipt" ON public.notifications;

DROP POLICY IF EXISTS "Tokens viewable and manageable by owner" ON public.fcm_tokens;
DROP POLICY IF EXISTS "fcm_tokens_owner_all" ON public.fcm_tokens;

DROP POLICY IF EXISTS "Published advisory articles readable by everyone" ON public.advisory_articles;
DROP POLICY IF EXISTS "Experts and Admins can create advisory articles" ON public.advisory_articles;
DROP POLICY IF EXISTS "Authors and Admins can update advisory articles" ON public.advisory_articles;
DROP POLICY IF EXISTS "Authors and Admins can delete advisory articles" ON public.advisory_articles;
DROP POLICY IF EXISTS "advisory_public_published_or_author_or_admin_read" ON public.advisory_articles;
DROP POLICY IF EXISTS "advisory_expert_admin_insert" ON public.advisory_articles;
DROP POLICY IF EXISTS "advisory_author_admin_update" ON public.advisory_articles;
DROP POLICY IF EXISTS "advisory_author_admin_delete" ON public.advisory_articles;

DROP POLICY IF EXISTS "Consultations viewable by owner, assigned expert, open pool, or admin" ON public.expert_consultations;
DROP POLICY IF EXISTS "Users can submit consultations" ON public.expert_consultations;
DROP POLICY IF EXISTS "Users can update own open consultation question" ON public.expert_consultations;
DROP POLICY IF EXISTS "Experts can claim open unassigned consultations" ON public.expert_consultations;
DROP POLICY IF EXISTS "Assigned Experts and Admins can answer consultations" ON public.expert_consultations;
DROP POLICY IF EXISTS "consultations_owner_assigned_expert_open_pool_admin_read" ON public.expert_consultations;

-- ---------------------------------------------------------------------
-- 11. PROFILES
-- ---------------------------------------------------------------------

CREATE POLICY "profiles_select_self_or_admin"
ON public.profiles FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        id = auth.uid()
        OR public.get_my_role() = 'ADMIN'
    )
);

CREATE POLICY "profiles_update_own_display_name"
ON public.profiles FOR UPDATE
TO authenticated
USING (
    id = auth.uid()
    AND public.get_my_is_active() IS TRUE
)
WITH CHECK (
    id = auth.uid()
    AND public.get_my_is_active() IS TRUE
);

-- Role and active status changes are handled only by the admin RPC.

-- ---------------------------------------------------------------------
-- 12. CATEGORIES
-- ---------------------------------------------------------------------

CREATE POLICY "categories_public_read"
ON public.categories FOR SELECT
TO public
USING (TRUE);

CREATE POLICY "categories_admin_insert"
ON public.categories FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'ADMIN'
);

CREATE POLICY "categories_admin_update"
ON public.categories FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'ADMIN'
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'ADMIN'
);

CREATE POLICY "categories_admin_delete"
ON public.categories FOR DELETE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'ADMIN'
);

-- ---------------------------------------------------------------------
-- 13. PRODUCTS
-- ---------------------------------------------------------------------

CREATE POLICY "products_public_published_or_owner_or_admin"
ON public.products FOR SELECT
TO public
USING (
    (
        status = 'published'
        AND (
            auth.uid() IS NULL
            OR public.get_my_is_active() IS TRUE
        )
    )
    OR (
        auth.uid() IS NOT NULL
        AND public.get_my_is_active() IS TRUE
        AND (
            seller_id = auth.uid()
            OR public.get_my_role() = 'ADMIN'
        )
    )
);

CREATE POLICY "products_farmer_insert"
ON public.products FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'FARMER'
    AND seller_id = auth.uid()
);

CREATE POLICY "products_owner_or_admin_update"
ON public.products FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        (
            seller_id = auth.uid()
            AND public.get_my_role() = 'FARMER'
        )
        OR public.get_my_role() = 'ADMIN'
    )
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND (
        (
            seller_id = auth.uid()
            AND public.get_my_role() = 'FARMER'
        )
        OR public.get_my_role() = 'ADMIN'
    )
);

CREATE POLICY "products_owner_or_admin_delete"
ON public.products FOR DELETE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        (
            seller_id = auth.uid()
            AND public.get_my_role() = 'FARMER'
        )
        OR public.get_my_role() = 'ADMIN'
    )
);

-- ---------------------------------------------------------------------
-- 14. PRODUCT IMAGES
-- ---------------------------------------------------------------------

CREATE POLICY "product_images_read_visible_products"
ON public.product_images FOR SELECT
TO public
USING (
    EXISTS (
        SELECT 1
        FROM public.products AS p
        WHERE p.id = product_id
          AND (
              (
                  p.status = 'published'
                  AND (
                      auth.uid() IS NULL
                      OR public.get_my_is_active() IS TRUE
                  )
              )
              OR (
                  auth.uid() IS NOT NULL
                  AND public.get_my_is_active() IS TRUE
                  AND (
                      p.seller_id = auth.uid()
                      OR public.get_my_role() = 'ADMIN'
                  )
              )
          )
    )
);

CREATE POLICY "product_images_owner_or_admin_insert"
ON public.product_images FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.products AS p
        WHERE p.id = product_id
          AND (
              (
                  p.seller_id = auth.uid()
                  AND public.get_my_role() = 'FARMER'
              )
              OR public.get_my_role() = 'ADMIN'
          )
    )
);

CREATE POLICY "product_images_owner_or_admin_update"
ON public.product_images FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.products AS p
        WHERE p.id = product_id
          AND (
              (
                  p.seller_id = auth.uid()
                  AND public.get_my_role() = 'FARMER'
              )
              OR public.get_my_role() = 'ADMIN'
          )
    )
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.products AS p
        WHERE p.id = product_id
          AND (
              (
                  p.seller_id = auth.uid()
                  AND public.get_my_role() = 'FARMER'
              )
              OR public.get_my_role() = 'ADMIN'
          )
    )
);

CREATE POLICY "product_images_owner_or_admin_delete"
ON public.product_images FOR DELETE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.products AS p
        WHERE p.id = product_id
          AND (
              (
                  p.seller_id = auth.uid()
                  AND public.get_my_role() = 'FARMER'
              )
              OR public.get_my_role() = 'ADMIN'
          )
    )
);

-- ---------------------------------------------------------------------
-- 15. CARTS AND CART ITEMS
-- ---------------------------------------------------------------------

CREATE POLICY "carts_owner_all"
ON public.carts FOR ALL
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND user_id = auth.uid()
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND user_id = auth.uid()
);

CREATE POLICY "cart_items_owner_all"
ON public.cart_items FOR ALL
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.carts AS c
        WHERE c.id = cart_id
          AND c.user_id = auth.uid()
    )
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.carts AS c
        WHERE c.id = cart_id
          AND c.user_id = auth.uid()
    )
);

-- ---------------------------------------------------------------------
-- 16. ORDERS AND ORDER ITEMS
-- ---------------------------------------------------------------------

CREATE POLICY "orders_participant_or_admin_read"
ON public.orders FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        buyer_id = auth.uid()
        OR farmer_id = auth.uid()
        OR public.get_my_role() = 'ADMIN'
    )
);

-- No direct INSERT or DELETE policy.
-- Checkout creates orders through its SECURITY DEFINER RPC.

CREATE POLICY "orders_farmer_status_update"
ON public.orders FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        (
            farmer_id = auth.uid()
            AND public.get_my_role() = 'FARMER'
        )
        OR public.get_my_role() = 'ADMIN'
    )
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND (
        (
            farmer_id = auth.uid()
            AND public.get_my_role() = 'FARMER'
        )
        OR public.get_my_role() = 'ADMIN'
    )
);

CREATE POLICY "order_items_participant_read"
ON public.order_items FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.orders AS o
        WHERE o.id = order_id
          AND (
              o.buyer_id = auth.uid()
              OR o.farmer_id = auth.uid()
              OR public.get_my_role() = 'ADMIN'
          )
    )
);

-- No direct client INSERT, UPDATE, or DELETE on order_items.

-- ---------------------------------------------------------------------
-- 17. CONVERSATIONS AND MESSAGES
-- ---------------------------------------------------------------------

CREATE POLICY "conversations_participant_or_admin_read"
ON public.conversations FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        buyer_id = auth.uid()
        OR farmer_id = auth.uid()
        OR public.get_my_role() = 'ADMIN'
    )
);

CREATE POLICY "buyers_create_valid_conversations"
ON public.conversations FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() = 'BUYER'
    AND buyer_id = auth.uid()
    AND buyer_id <> farmer_id
    AND public.is_active_farmer(farmer_id) IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.products AS p
        WHERE p.id = product_id
          AND p.seller_id = farmer_id
          AND p.status = 'published'
    )
);

CREATE POLICY "messages_participant_read"
ON public.messages FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND EXISTS (
        SELECT 1
        FROM public.conversations AS c
        WHERE c.id = conversation_id
          AND (
              c.buyer_id = auth.uid()
              OR c.farmer_id = auth.uid()
              OR public.get_my_role() = 'ADMIN'
          )
    )
);

CREATE POLICY "messages_participant_insert"
ON public.messages FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND sender_id = auth.uid()
    AND EXISTS (
        SELECT 1
        FROM public.conversations AS c
        WHERE c.id = conversation_id
          AND (
              c.buyer_id = auth.uid()
              OR c.farmer_id = auth.uid()
          )
    )
);

-- A participant may mark an unread message from the other participant
-- as read. Column-level privileges prevent changes to message content,
-- sender identity, or conversation identity.

CREATE POLICY "messages_recipient_updates_read_receipt"
ON public.messages FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND read_at IS NULL
    AND EXISTS (
        SELECT 1
        FROM public.conversations AS c
        WHERE c.id = conversation_id
          AND (
              (
                  c.buyer_id = auth.uid()
                  AND sender_id = c.farmer_id
              )
              OR (
                  c.farmer_id = auth.uid()
                  AND sender_id = c.buyer_id
              )
          )
    )
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND read_at IS NOT NULL
    AND EXISTS (
        SELECT 1
        FROM public.conversations AS c
        WHERE c.id = conversation_id
          AND (
              (
                  c.buyer_id = auth.uid()
                  AND sender_id = c.farmer_id
              )
              OR (
                  c.farmer_id = auth.uid()
                  AND sender_id = c.buyer_id
              )
          )
    )
);

-- ---------------------------------------------------------------------
-- 18. NOTIFICATIONS AND FCM TOKENS
-- ---------------------------------------------------------------------

CREATE POLICY "notifications_owner_read"
ON public.notifications FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND user_id = auth.uid()
);

CREATE POLICY "notifications_owner_read_receipt"
ON public.notifications FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND user_id = auth.uid()
    AND read_at IS NULL
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND user_id = auth.uid()
    AND read_at IS NOT NULL
);

CREATE POLICY "fcm_tokens_owner_all"
ON public.fcm_tokens FOR ALL
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND user_id = auth.uid()
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND user_id = auth.uid()
);

-- ---------------------------------------------------------------------
-- 19. ADVISORY ARTICLES
-- ---------------------------------------------------------------------

CREATE POLICY "advisory_public_published_or_author_or_admin_read"
ON public.advisory_articles FOR SELECT
TO public
USING (
    (
        is_published = TRUE
        AND (
            auth.uid() IS NULL
            OR public.get_my_is_active() IS TRUE
        )
    )
    OR (
        auth.uid() IS NOT NULL
        AND public.get_my_is_active() IS TRUE
        AND (
            author_id = auth.uid()
            OR public.get_my_role() IN ('EXPERT', 'ADMIN')
        )
    )
);

CREATE POLICY "advisory_expert_admin_insert"
ON public.advisory_articles FOR INSERT
TO authenticated
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND public.get_my_role() IN ('EXPERT', 'ADMIN')
    AND author_id = auth.uid()
);

CREATE POLICY "advisory_author_admin_update"
ON public.advisory_articles FOR UPDATE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        (
            author_id = auth.uid()
            AND public.get_my_role() IN ('EXPERT', 'ADMIN')
        )
        OR public.get_my_role() = 'ADMIN'
    )
)
WITH CHECK (
    public.get_my_is_active() IS TRUE
    AND (
        (
            author_id = auth.uid()
            AND public.get_my_role() IN ('EXPERT', 'ADMIN')
        )
        OR public.get_my_role() = 'ADMIN'
    )
);

CREATE POLICY "advisory_author_admin_delete"
ON public.advisory_articles FOR DELETE
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        (
            author_id = auth.uid()
            AND public.get_my_role() IN ('EXPERT', 'ADMIN')
        )
        OR public.get_my_role() = 'ADMIN'
    )
);

-- ---------------------------------------------------------------------
-- 20. EXPERT CONSULTATIONS
-- ---------------------------------------------------------------------

CREATE POLICY "consultations_owner_assigned_expert_open_pool_admin_read"
ON public.expert_consultations FOR SELECT
TO authenticated
USING (
    public.get_my_is_active() IS TRUE
    AND (
        user_id = auth.uid()
        OR expert_id = auth.uid()
        OR (
            status = 'open'
            AND expert_id IS NULL
            AND public.get_my_role() = 'EXPERT'
        )
        OR public.get_my_role() = 'ADMIN'
    )
);

-- No direct INSERT, UPDATE, or DELETE policies.
-- Consultation actions are available only through the workflow RPCs.

COMMIT;

-- ---------------------------------------------------------------------
-- 21. DEPLOYMENT AND VALIDATION NOTES
-- ---------------------------------------------------------------------
-- 1. Apply only after migration 00000 has been reviewed and applied.
-- 2. Public signups must receive BUYER regardless of user metadata.
--    The corrected handle_new_user() function in migration 00000 does this.
-- 3. The Storage migration may use get_user_role(auth.uid()).
-- 4. The checkout RPC in migration 00003 must create orders and order
--    items through its SECURITY DEFINER function, not direct client writes.
-- 5. Checkout must deduct stock transactionally. This migration restores
--    that stock when an order is rejected or cancelled.
-- 6. Buyer cancellation uses cancel_own_order(UUID).
-- 7. Consultation closing uses close_consultation(UUID).
-- 8. The first ADMIN must be provisioned manually by a trusted project
--    owner after the account's profile has been created.
-- 9. Verify the public_profiles view's ownership and access behavior
--    against the actual Supabase PostgreSQL version and roles.
-- 10. No live database, SQL parser, RLS impersonation test, or Supabase
--     deployment has been performed by preparing this file.
-- =====================================================================