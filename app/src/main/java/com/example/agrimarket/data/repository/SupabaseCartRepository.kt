package com.example.agrimarket.data.repository

import com.example.agrimarket.data.CartItem
import com.example.agrimarket.data.remote.supabase.CartDto
import com.example.agrimarket.data.remote.supabase.CartItemDto
import com.example.agrimarket.data.remote.supabase.CartItemQuantityUpdateDto
import com.example.agrimarket.data.remote.supabase.CartItemWriteDto
import com.example.agrimarket.data.remote.supabase.CartWriteDto
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Supabase Repository for PostgreSQL public.carts and public.cart_items tables.
 * Enforces ownership by deriving user_id strictly from the authenticated session.
 */
class SupabaseCartRepository {

    suspend fun getOrCreateCartId(): String {
        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("An active authenticated account is required to access the shopping cart.")

        try {
            val existing = supabaseClient
                .from("carts")
                .select {
                    filter {
                        eq("user_id", userId)
                    }
                }
                .decodeList<CartDto>()
                .firstOrNull()

            if (existing != null) {
                return existing.id
            }

            return try {
                val created = supabaseClient
                    .from("carts")
                    .insert(CartWriteDto(userId = userId)) {
                        select()
                    }
                    .decodeSingle<CartDto>()

                created.id
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Handle concurrent creation race condition safely
                val retry = supabaseClient
                    .from("carts")
                    .select {
                        filter {
                            eq("user_id", userId)
                        }
                    }
                    .decodeList<CartDto>()
                    .firstOrNull()

                retry?.id ?: throw e
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun getCartItems(): List<CartItem> {
        try {
            val cartId = getOrCreateCartId()

            val dtos = supabaseClient
                .from("cart_items")
                .select(Columns.raw("*, products(*, categories(name))")) {
                    filter {
                        eq("cart_id", cartId)
                    }
                    order("created_at", Order.ASCENDING)
                }
                .decodeList<CartItemDto>()

            val sellerNames = fetchPublicProfileNames(dtos.mapNotNull { it.products?.sellerId })
            return dtos.mapNotNull { dto ->
                val sellerId = dto.products?.sellerId.orEmpty()
                dto.toDomainCartItem(sellerNames[sellerId].orEmpty())
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun addItem(productId: String, quantity: Double = 1.0) {
        val cleanProductId = productId.trim()
        if (cleanProductId.isBlank() || quantity <= 0.0) return

        try {
            val cartId = getOrCreateCartId()
            val existingItems = supabaseClient
                .from("cart_items")
                .select {
                    filter {
                        eq("cart_id", cartId)
                        eq("product_id", cleanProductId)
                    }
                }
                .decodeList<CartItemDto>()

            val existing = existingItems.firstOrNull()

            if (existing != null) {
                val newQuantity = BigDecimal.valueOf(existing.quantity + quantity)
                    .setScale(2, RoundingMode.HALF_UP)

                val updateDto = CartItemQuantityUpdateDto(
                    quantity = newQuantity
                )

                supabaseClient
                    .from("cart_items")
                    .update(updateDto) {
                        filter {
                            eq("id", existing.id)
                        }
                    }
            } else {
                val scaledQuantity = BigDecimal.valueOf(quantity)
                    .setScale(2, RoundingMode.HALF_UP)

                val createDto = CartItemWriteDto(
                    cartId = cartId,
                    productId = cleanProductId,
                    quantity = scaledQuantity
                )

                supabaseClient
                    .from("cart_items")
                    .insert(createDto)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun updateItemQuantity(productId: String, newQuantity: Double) {
        val cleanProductId = productId.trim()
        if (cleanProductId.isBlank()) return

        if (newQuantity <= 0.0) {
            removeItem(cleanProductId)
            return
        }

        try {
            val cartId = getOrCreateCartId()
            val scaledQuantity = BigDecimal.valueOf(newQuantity)
                .setScale(2, RoundingMode.HALF_UP)

            val updateDto = CartItemQuantityUpdateDto(
                quantity = scaledQuantity
            )

            supabaseClient
                .from("cart_items")
                .update(updateDto) {
                    filter {
                        eq("cart_id", cartId)
                        eq("product_id", cleanProductId)
                    }
                }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun removeItem(productId: String) {
        val cleanProductId = productId.trim()
        if (cleanProductId.isBlank()) return

        try {
            val cartId = getOrCreateCartId()

            supabaseClient
                .from("cart_items")
                .delete {
                    filter {
                        eq("cart_id", cartId)
                        eq("product_id", cleanProductId)
                    }
                }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun clearCart() {
        try {
            val cartId = getOrCreateCartId()

            supabaseClient
                .from("cart_items")
                .delete {
                    filter {
                        eq("cart_id", cartId)
                    }
                }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }
}
