-- =====================================================================
-- AGRIMARKET CLOUD
-- STORAGE BUCKET CONFIGURATION AND RLS POLICIES
-- Version: 20260301000002_storage_setup.sql
--
-- Purpose:
--   Secure storage for marketplace product images.
--
-- Dependencies:
--   Migration 00001 must create:
--     public.get_my_is_active()
--     public.get_my_role()
--
-- IMPORTANT:
--   * This migration has NOT been executed on Supabase.
--   * Public image retrieval is enabled through the public bucket.
--   * Anonymous users cannot list bucket objects.
--   * Only active farmers and admins can upload.
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- 1. CREATE OR CONFIGURE PRODUCT PHOTO BUCKET
-- ---------------------------------------------------------------------

INSERT INTO storage.buckets (
    id,
    name,
    public,
    file_size_limit,
    allowed_mime_types
)
VALUES (
    'product-photos',
    'product-photos',
    TRUE,
    5242880,
    ARRAY[
        'image/jpeg',
        'image/png',
        'image/webp'
    ]
)
ON CONFLICT (id)
DO UPDATE SET
    name = EXCLUDED.name,
    public = EXCLUDED.public,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;


-- ---------------------------------------------------------------------
-- 2. REMOVE PREVIOUS STORAGE POLICIES
-- ---------------------------------------------------------------------
-- These names include the policies from the earlier migration.
-- Dropping them first allows this migration to be reapplied safely.

DROP POLICY IF EXISTS
    "Public Access for Product Photos"
ON storage.objects;

DROP POLICY IF EXISTS
    "Farmers and Admins Upload Product Photos"
ON storage.objects;

DROP POLICY IF EXISTS
    "Owners and Admins Manage Product Photos"
ON storage.objects;

DROP POLICY IF EXISTS
    "Owners and Admins Delete Product Photos"
ON storage.objects;

DROP POLICY IF EXISTS
    "AgriMarket photo owners and admins view photos"
ON storage.objects;

DROP POLICY IF EXISTS
    "AgriMarket active farmers and admins upload photos"
ON storage.objects;

DROP POLICY IF EXISTS
    "AgriMarket photo owners and admins update photos"
ON storage.objects;

DROP POLICY IF EXISTS
    "AgriMarket photo owners and admins delete photos"
ON storage.objects;


-- ---------------------------------------------------------------------
-- 3. SELECT PERMISSION
-- ---------------------------------------------------------------------
-- Active farmers can list only their own product photos.
-- Active admins can list all product photos.
-- Anonymous users cannot list objects.
--
-- This permission is required for replacing existing files (upsert)
-- and for Storage operations that need to read object metadata.

CREATE POLICY "AgriMarket photo owners and admins view photos"
ON storage.objects
FOR SELECT
TO authenticated
USING (
    bucket_id = 'product-photos'
    AND public.get_my_is_active() IS TRUE
    AND (
        owner_id = (SELECT auth.uid())::text
        OR public.get_my_role() = 'ADMIN'
    )
);


-- ---------------------------------------------------------------------
-- 4. UPLOAD PERMISSION
-- ---------------------------------------------------------------------
-- Only authenticated, active FARMER and ADMIN accounts can upload.
--
-- The bucket restriction prevents this policy from granting upload
-- permissions to any other Supabase Storage bucket.

CREATE POLICY "AgriMarket active farmers and admins upload photos"
ON storage.objects
FOR INSERT
TO authenticated
WITH CHECK (
    bucket_id = 'product-photos'
    AND public.get_my_is_active() IS TRUE
    AND public.get_my_role() IN ('FARMER', 'ADMIN')
);


-- ---------------------------------------------------------------------
-- 5. UPDATE PERMISSION
-- ---------------------------------------------------------------------
-- An uploader may update their own product photo.
-- An active ADMIN may update any product photo in this bucket.
--
-- USING checks the existing object.
-- WITH CHECK checks the resulting object after the update.

CREATE POLICY "AgriMarket photo owners and admins update photos"
ON storage.objects
FOR UPDATE
TO authenticated
USING (
    bucket_id = 'product-photos'
    AND public.get_my_is_active() IS TRUE
    AND (
        owner_id = (SELECT auth.uid())::text
        OR public.get_my_role() = 'ADMIN'
    )
)
WITH CHECK (
    bucket_id = 'product-photos'
    AND public.get_my_is_active() IS TRUE
    AND (
        owner_id = (SELECT auth.uid())::text
        OR public.get_my_role() = 'ADMIN'
    )
);


-- ---------------------------------------------------------------------
-- 6. DELETE PERMISSION
-- ---------------------------------------------------------------------
-- An uploader may delete their own product photo.
-- An active ADMIN may delete any product photo in this bucket.

CREATE POLICY "AgriMarket photo owners and admins delete photos"
ON storage.objects
FOR DELETE
TO authenticated
USING (
    bucket_id = 'product-photos'
    AND public.get_my_is_active() IS TRUE
    AND (
        owner_id = (SELECT auth.uid())::text
        OR public.get_my_role() = 'ADMIN'
    )
);


-- ---------------------------------------------------------------------
-- 7. PUBLIC IMAGE ACCESS
-- ---------------------------------------------------------------------
-- No anonymous SELECT policy is created on storage.objects.
--
-- Because product-photos is a public bucket, public image retrieval
-- through Supabase public URLs does not require an object SELECT policy.
--
-- This avoids allowing anonymous users to list all stored objects.
--
-- Upload, update, and delete remain controlled by the policies above.

COMMIT;

-- =====================================================================
-- END OF STORAGE MIGRATION
-- =====================================================================

-- DEPLOYMENT VALIDATION NOTES:
--
-- 1. Migration 00001 must be applied before this migration because
--    the upload/update/delete policies call its helper functions.
--
-- 2. Verify that the deployed Supabase storage.objects table contains
--    owner_id with the expected TEXT data type.
--
-- 3. Verify that public URLs can retrieve images from product-photos.
--
-- 4. Verify that anonymous users cannot upload, update, delete, or
--    list objects through the Storage API.
--
-- 5. Verify that an active FARMER can upload and manage their own files.
--
-- 6. Verify that one farmer cannot update or delete another farmer's
--    files, and that an active ADMIN can manage files in this bucket.
--
-- 7. The 5 MB limit and allowed MIME types are configured at bucket level.
--
-- 8. This migration has not been deployed or live-tested.