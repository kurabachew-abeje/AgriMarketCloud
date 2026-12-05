package com.example.agrimarket.data.remote.supabase

import com.example.agrimarket.data.CartItem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal

/**
 * Strict DTO for PostgreSQL public.cart_items table records.
 * Supports embedded PostgREST joins for product details.
 */
@Serializable
data class CartItemDto(
    val id: String = "",
    @SerialName("cart_id") val cartId: String = "",
    @SerialName("product_id") val productId: String = "",
    val quantity: Double = 0.0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    val products: ProductDto? = null
) {
    fun toDomainCartItem(sellerName: String? = null): CartItem? {
        val domainProduct = products?.toDomainProduct(sellerNameOverride = sellerName) ?: return null
        return CartItem(
            product = domainProduct,
            quantity = quantity
        )
    }
}

/**
 * Strict DTO for PostgreSQL public.cart_items INSERT and UPDATE operations.
 */
@Serializable
data class CartItemWriteDto(
    val id: String? = null,
    @SerialName("cart_id") val cartId: String,
    @SerialName("product_id") val productId: String,
    @Serializable(with = BigDecimalSerializer::class) val quantity: BigDecimal
)
