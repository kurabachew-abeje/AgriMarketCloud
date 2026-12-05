package com.example.agrimarket.data.remote.supabase

import com.example.agrimarket.data.Product
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CategoryJoinedDto(
    val name: String = ""
)

@Serializable
data class ProfileJoinedDto(
    @SerialName("display_name") val displayName: String = ""
)

/**
 * Strict DTO for PostgreSQL public.products table records.
 * Supports embedded PostgREST joins for category and seller display names.
 */
@Serializable
data class ProductDto(
    val id: String = "",
    @SerialName("seller_id") val sellerId: String = "",
    @SerialName("category_id") val categoryId: String = "",
    val name: String = "",
    val description: String = "",
    val quantity: Double = 0.0,
    val unit: String = "kg",
    @SerialName("price_etb") val priceEtb: Double = 0.0,
    @SerialName("image_url") val imageUrl: String = "",
    val status: String = "draft",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    val categories: CategoryJoinedDto? = null,
    val profiles: ProfileJoinedDto? = null
) {
    fun toDomainProduct(categoryNameOverride: String? = null, sellerNameOverride: String? = null): Product = Product(
        id = id,
        name = name,
        category = categoryNameOverride ?: categories?.name.orEmpty(),
        description = description,
        priceETB = priceEtb,
        quantity = quantity,
        unit = unit,
        imageUrl = imageUrl,
        sellerId = sellerId,
        sellerName = sellerNameOverride ?: profiles?.displayName.orEmpty(),
        status = status,
        categoryId = categoryId,
        createdAt = createdAt.orEmpty()
    )
}
