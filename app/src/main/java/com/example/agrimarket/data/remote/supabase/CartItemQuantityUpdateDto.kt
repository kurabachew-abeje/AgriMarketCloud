package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.Serializable
import java.math.BigDecimal

/**
 * Strict DTO for quantity-only UPDATE operations on public.cart_items.
 * Omits cart_id and product_id because authenticated users have column-level UPDATE permission
 * only on quantity and updated_at.
 */
@Serializable
data class CartItemQuantityUpdateDto(
    @Serializable(with = BigDecimalSerializer::class) val quantity: BigDecimal
)
