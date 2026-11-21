package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal

/**
 * Strict DTO for PostgreSQL public.products UPDATE operations.
 * Omits seller_id because column-level UPDATE permission on products.seller_id is restricted.
 * Uses BigDecimalSerializer to write exact NUMERIC(12,2) values to Supabase PostgREST.
 */
@Serializable
data class ProductUpdateWriteDto(
    @SerialName("category_id") val categoryId: String,
    val name: String,
    val description: String = "",
    @Serializable(with = BigDecimalSerializer::class) val quantity: BigDecimal,
    val unit: String = "kg",
    @SerialName("price_etb") @Serializable(with = BigDecimalSerializer::class) val priceEtb: BigDecimal,
    @SerialName("image_url") val imageUrl: String = "",
    val status: String = "draft"
)
