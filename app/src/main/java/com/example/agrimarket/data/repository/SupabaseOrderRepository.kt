package com.example.agrimarket.data.repository

import com.example.agrimarket.data.CartItem
import com.example.agrimarket.data.remote.MarketplaceOrder
import com.example.agrimarket.data.remote.supabase.ChapaPaymentDto
import com.example.agrimarket.data.remote.supabase.ChapaRefundDto
import com.example.agrimarket.data.remote.supabase.CheckoutPaymentRowDto
import com.example.agrimarket.data.remote.supabase.OrderDto
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.client.call.body
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

/** Supabase order queries and authenticated Chapa payment Edge Function calls. */
class SupabaseOrderRepository {

    suspend fun startCheckoutPayment(items: List<CartItem>, requestId: String): ChapaPaymentDto {
        check(items.isNotEmpty()) { "Cart items cannot be empty." }
        check(requestId.isNotBlank()) { "Checkout request ID is required." }
        return invokePaymentAction("start_checkout") {
            put("requestId", requestId)
            put("items", buildJsonArray {
                items.forEach { item ->
                    add(buildJsonObject {
                        put("product_id", item.product.id.trim())
                        put("quantity", item.quantity)
                    })
                }
            })
        }
    }

    suspend fun resumeCheckout(paymentId: String): ChapaPaymentDto =
        invokePaymentAction("resume_checkout") { put("paymentId", paymentId) }

    suspend fun verifyPayment(paymentId: String): ChapaPaymentDto =
        invokePaymentAction("verify_payment") { put("paymentId", paymentId) }

    suspend fun cancelPayment(paymentId: String): ChapaPaymentDto =
        invokePaymentAction("cancel_payment") { put("paymentId", paymentId) }

    suspend fun rejectOrderWithRefund(orderId: String): ChapaRefundDto =
        invokePaymentAction("reject_order") { put("orderId", orderId) }

    suspend fun cancelOrderWithRefund(orderId: String): ChapaRefundDto =
        invokePaymentAction("cancel_order") { put("orderId", orderId) }

    suspend fun verifyRefund(orderId: String): ChapaRefundDto =
        invokePaymentAction("verify_refund") { put("orderId", orderId) }

    suspend fun getOpenCheckoutPayment(): CheckoutPaymentRowDto? {
        val userId = supabaseClient.auth.currentUserOrNull()?.id ?: return null
        return try {
            supabaseClient
                .from("checkout_payments")
                .select(Columns.raw("id,request_id,status,amount_minor,checkout_url,expires_at")) {
                    filter {
                        eq("buyer_id", userId)
                        isIn("status", listOf("initializing", "pending"))
                    }
                    order("created_at", Order.DESCENDING)
                    limit(1)
                }
                .decodeList<CheckoutPaymentRowDto>()
                .firstOrNull()
        } catch (cancellation: CancellationException) {
            throw cancellation
        }
    }

    suspend fun getBuyerOrders(): List<MarketplaceOrder> {
        val userId = supabaseClient.auth.currentUserOrNull()?.id ?: return emptyList()
        return try {
            supabaseClient
                .from("orders")
                .select(orderColumns) {
                    filter { eq("buyer_id", userId) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<OrderDto>()
                .map { it.toDomainMarketplaceOrder() }
        } catch (cancellation: CancellationException) {
            throw cancellation
        }
    }

    suspend fun getFarmerOrders(): List<MarketplaceOrder> {
        val userId = supabaseClient.auth.currentUserOrNull()?.id ?: return emptyList()
        return try {
            supabaseClient
                .from("orders")
                .select(orderColumns) {
                    filter { eq("farmer_id", userId) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<OrderDto>()
                .map { it.toDomainMarketplaceOrder() }
        } catch (cancellation: CancellationException) {
            throw cancellation
        }
    }

    suspend fun getAdminOrders(): List<MarketplaceOrder> = try {
        supabaseClient
            .from("orders")
            .select(orderColumns) {
                order("created_at", Order.DESCENDING)
            }
            .decodeList<OrderDto>()
            .map { it.toDomainMarketplaceOrder() }
    } catch (cancellation: CancellationException) {
        throw cancellation
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: String): MarketplaceOrder {
        val cleanOrderId = orderId.trim()
        val cleanStatus = newStatus.trim().lowercase(Locale.ROOT)
        check(cleanOrderId.isNotBlank()) { "Order ID is required." }
        check(cleanStatus in setOf("accepted", "completed")) {
            "Orders can only be accepted or completed through this operation. Rejection requires a verified refund."
        }
        check(supabaseClient.auth.currentUserOrNull()?.id != null) {
            "Authentication required."
        }

        return try {
            val dtos = supabaseClient
                .from("orders")
                .update({ set("status", cleanStatus) }) {
                    filter { eq("id", cleanOrderId) }
                    select(orderColumns)
                }
                .decodeList<OrderDto>()
            dtos.firstOrNull()?.toDomainMarketplaceOrder()
                ?: throw IllegalStateException("Order not found or update access denied.")
        } catch (cancellation: CancellationException) {
            throw cancellation
        }
    }

    private suspend inline fun <reified T> invokePaymentAction(
        action: String,
        crossinline fields: JsonObjectBuilder.() -> Unit
    ): T {
        val response = supabaseClient.functions.invoke(
            function = "chapa-payments",
            body = buildJsonObject {
                put("action", action)
                fields()
            }
        )
        return response.body()
    }

    private companion object {
        val orderColumns = Columns.raw(
            "*, order_items(*), checkout_payments(id,status,checkout_url)"
        )
    }
}
