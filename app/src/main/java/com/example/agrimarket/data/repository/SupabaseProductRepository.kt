package com.example.agrimarket.data.repository

import com.example.agrimarket.data.Product
import com.example.agrimarket.data.remote.supabase.ProductDto
import com.example.agrimarket.data.remote.supabase.ProductUpdateWriteDto
import com.example.agrimarket.data.remote.supabase.ProductWriteDto
import com.example.agrimarket.data.remote.supabase.SupabaseClientConfig
import com.example.agrimarket.data.remote.supabase.VerifiedProductInput
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

private const val PRODUCT_PHOTO_BUCKET = "product-photos"

@Serializable
private data class ProductImageUrlDto(@SerialName("image_url") val imageUrl: String)

private data class UploadedProductPhoto(val path: String, val publicUrl: String)

/**
 * Supabase Repository for PostgreSQL public.products table.
 * Handles public reads (published only) and farmer management (create, edit, delete, my products).
 */
class SupabaseProductRepository {

    suspend fun getPublishedProducts(
        search: String = "",
        categoryId: String? = null
    ): List<Product> {
        try {
            val cleanSearch = search.trim()
            val catId = categoryId?.trim()

            val dtos = supabaseClient
                .from("products")
                .select(Columns.raw("*, categories(name)")) {
                    filter {
                        eq("status", "published")
                        if (!catId.isNullOrBlank()) {
                            eq("category_id", catId)
                        }
                        if (cleanSearch.isNotBlank()) {
                            ilike("name", "%$cleanSearch%")
                        }
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ProductDto>()

            val sellerNames = fetchPublicProfileNames(dtos.map { it.sellerId })
            return dtos.map { it.toDomainProduct(sellerNameOverride = sellerNames[it.sellerId].orEmpty()) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun getMyProducts(): List<Product> {
        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: return emptyList()

        try {
            val dtos = supabaseClient
                .from("products")
                .select(Columns.raw("*, categories(name), profiles:seller_id(display_name)")) {
                    filter {
                        eq("seller_id", userId)
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ProductDto>()

            return dtos.map { it.toDomainProduct() }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    /** Full product set; PostgreSQL RLS restricts this management query to active admins. */
    suspend fun getAdminProducts(): List<Product> {
        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Authentication required.")
        check(userId.isNotBlank()) { "Authentication required." }
        return supabaseClient
            .from("products")
            .select(Columns.raw("*, categories(name), profiles:seller_id(display_name)")) {
                order("created_at", Order.DESCENDING)
            }
            .decodeList<ProductDto>()
            .map { it.toDomainProduct() }
    }

    suspend fun getProductById(id: String): Product? {
        if (id.isBlank()) return null
        try {
            val dtos = supabaseClient
                .from("products")
                .select(Columns.raw("*, categories(name)")) {
                    filter {
                        eq("id", id.trim())
                    }
                }
                .decodeList<ProductDto>()

            val sellerNames = fetchPublicProfileNames(dtos.map { it.sellerId })
            return dtos.firstOrNull()?.let {
                it.toDomainProduct(sellerNameOverride = sellerNames[it.sellerId].orEmpty())
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun createProduct(
        input: VerifiedProductInput,
        description: String = "",
        imageUrl: String = "",
        photoBytes: ByteArray? = null
    ): Product {
        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("An active authenticated account is required to create a product.")

        val uploadedPhoto = photoBytes?.let { uploadProductPhoto(userId, it) }

        try {
            val writeDto = ProductWriteDto(
                sellerId = userId,
                categoryId = input.categoryId,
                name = input.name,
                description = description.trim(),
                quantity = input.quantity,
                unit = input.unit,
                priceEtb = input.price,
                imageUrl = uploadedPhoto?.publicUrl ?: imageUrl.trim(),
                status = input.status
            )

            val createdDto = supabaseClient
                .from("products")
                .insert(writeDto) {
                    select(Columns.raw("*, categories(name), profiles:seller_id(display_name)"))
                }
                .decodeSingle<ProductDto>()

            return createdDto.toDomainProduct()
        } catch (cancellation: CancellationException) {
            uploadedPhoto?.let { deleteUploadedPhoto(it.path) }
            throw cancellation
        } catch (e: Exception) {
            uploadedPhoto?.let { deleteUploadedPhoto(it.path) }
            throw e
        }
    }

    suspend fun updateProduct(
        productId: String,
        input: VerifiedProductInput,
        description: String = "",
        imageUrl: String = "",
        photoBytes: ByteArray? = null
    ): Product {
        if (productId.isBlank()) throw IllegalArgumentException("Product ID is required for updates.")

        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("An active authenticated account is required to edit a product.")

        val existingImage = supabaseClient
            .from("products")
            .select(Columns.raw("image_url")) {
                filter {
                    eq("id", productId.trim())
                    eq("seller_id", userId)
                }
            }
            .decodeList<ProductImageUrlDto>()
            .firstOrNull()?.imageUrl
            ?: throw IllegalStateException("Product not found or access denied.")
        val uploadedPhoto = photoBytes?.let { uploadProductPhoto(userId, it) }
        val updatedImageUrl = uploadedPhoto?.publicUrl ?: imageUrl.trim()

        val saved = try {
            val updateDto = ProductUpdateWriteDto(
                categoryId = input.categoryId,
                name = input.name,
                description = description.trim(),
                quantity = input.quantity,
                unit = input.unit,
                priceEtb = input.price,
                imageUrl = updatedImageUrl,
                status = input.status
            )

            val dtos = supabaseClient
                .from("products")
                .update(updateDto) {
                    filter {
                        eq("id", productId.trim())
                        eq("seller_id", userId)
                    }
                    select(Columns.raw("*, categories(name), profiles:seller_id(display_name)"))
                }
                .decodeList<ProductDto>()

            dtos.firstOrNull()?.toDomainProduct()
                ?: throw IllegalStateException("Product not found or access denied.")
        } catch (cancellation: CancellationException) {
            uploadedPhoto?.let { deleteUploadedPhoto(it.path) }
            throw cancellation
        } catch (e: Exception) {
            uploadedPhoto?.let { deleteUploadedPhoto(it.path) }
            throw e
        }
        if (existingImage != updatedImageUrl) {
            deleteOwnedProductPhoto(existingImage, userId)
        }
        return saved
    }

    suspend fun deleteProduct(productId: String) {
        if (productId.isBlank()) return

        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("An active authenticated account is required to delete a product.")

        val imageUrl = supabaseClient
            .from("products")
            .select(Columns.raw("image_url")) {
                filter {
                    eq("id", productId.trim())
                    eq("seller_id", userId)
                }
            }
            .decodeList<ProductImageUrlDto>()
            .firstOrNull()?.imageUrl
            ?: return

        try {
            supabaseClient
                .from("products")
                .delete {
                    filter {
                        eq("id", productId.trim())
                        eq("seller_id", userId)
                    }
                }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
        deleteOwnedProductPhoto(imageUrl, userId)
    }

    private suspend fun uploadProductPhoto(userId: String, bytes: ByteArray): UploadedProductPhoto {
        require(bytes.isNotEmpty()) { "The selected product photo is empty." }
        require(bytes.size <= 5 * 1024 * 1024) { "The product photo must be 5 MB or smaller." }
        val path = "$userId/${UUID.randomUUID()}.jpg"
        supabaseClient.storage.from(PRODUCT_PHOTO_BUCKET).upload(path, bytes) {
            upsert = false
            contentType = ContentType.Image.JPEG
        }
        return UploadedProductPhoto(
            path = path,
            publicUrl = supabaseClient.storage.from(PRODUCT_PHOTO_BUCKET).publicUrl(path)
        )
    }

    private suspend fun deleteUploadedPhoto(path: String) {
        try {
            supabaseClient.storage.from(PRODUCT_PHOTO_BUCKET).delete(path)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // The product row remains the source of truth; storage cleanup can be retried separately.
        }
    }

    /** Deletes only UUID-named images uploaded by this account to this app's bucket. */
    private suspend fun deleteOwnedProductPhoto(imageUrl: String, userId: String) {
        val base = "${SupabaseClientConfig.url.trimEnd('/')}/storage/v1/object/public/$PRODUCT_PHOTO_BUCKET/"
        if (!imageUrl.startsWith(base)) return
        val path = imageUrl.removePrefix(base)
        val ownedGeneratedPath = Regex("${Regex.escape(userId)}/[0-9a-fA-F-]{36}\\.jpg")
        if (!ownedGeneratedPath.matches(path)) return
        deleteUploadedPhoto(path)
    }
}
