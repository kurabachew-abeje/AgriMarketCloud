package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.MarketplaceOrder
import com.example.agrimarket.data.remote.OrderValueSummary
import com.example.agrimarket.data.remote.supabase.FarmerOrderRequestDto
import com.example.agrimarket.data.remote.supabase.FarmerOrderRequestItem
import com.example.agrimarket.data.remote.supabase.FarmerOrderRequestStatusDto
import com.example.agrimarket.data.remote.supabase.OrderDto
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** Supabase order queries and server-controlled farmer order requests. */
class SupabaseOrderRepository {

    suspend fun createFarmerOrderRequest(
        items: List<FarmerOrderRequestItem>,
        requestId: String
    ): FarmerOrderRequestDto {
        check(items.isNotEmpty()) { "Cart items cannot be empty." }
        check(requestId.isNotBlank()) { "Order request ID is required." }
        return supabaseClient.postgrest.rpc(
            function = "create_farmer_order_request",
            parameters = buildJsonObject {
                put("p_request_id", requestId)
                put("p_items", buildJsonArray {
                    items.forEach { item ->
                        add(buildJsonObject {
                            put("product_id", item.productId.trim())
                            put("quantity", item.quantity)
                        })
                    }
                })
            }
        ).decodeAs<FarmerOrderRequestDto>()
    }

    suspend fun resolveFarmerOrderRequest(orderId: String, action: String) {
        check(orderId.isNotBlank()) { "Order ID is required." }
        check(action in setOf("accept", "decline", "complete", "cancel")) { "Invalid order action." }
        supabaseClient.postgrest.rpc(
            function = "resolve_farmer_order_request",
            parameters = buildJsonObject {
                put("p_order_id", orderId.trim())
                put("p_action", action)
            }
        )
        // The database action is authoritative. The RPC returns a scalar, which
        // is not needed by the UI and must not turn a committed write into a
        // client-side decoding failure.
    }

    suspend fun getFarmerOrderRequestStatus(requestId: String): FarmerOrderRequestStatusDto {
        check(requestId.isNotBlank()) { "Request ID is required." }
        return supabaseClient.postgrest.rpc(
            function = "get_farmer_order_request_status",
            parameters = buildJsonObject { put("p_request_id", requestId.trim()) }
        ).decodeAs<FarmerOrderRequestStatusDto>()
    }

    /** Reads the buyer-visible order row as a fallback for older RPC responses. */
    suspend fun getBuyerOrderStatus(orderId: String): String {
        check(orderId.isNotBlank()) { "Order ID is required." }
        val buyerId = supabaseClient.auth.currentUserOrNull()?.id
            ?: error("Sign in to check this order's status.")
        return supabaseClient
            .from("orders")
            .select(Columns.raw("status")) {
                filter {
                    eq("id", orderId.trim())
                    eq("buyer_id", buyerId)
                }
            }
            .decodeSingle<OrderDto>()
            .status
            .trim()
            .lowercase(Locale.ROOT)
            .also { check(it.isNotBlank()) { "The order has no status yet." } }
    }

    suspend fun resolveDemoOrder(orderId: String, action: String) {
        check(orderId.isNotBlank()) { "Order ID is required." }
        check(action in setOf("accept", "complete", "cancel", "reject")) { "Invalid order action." }
        supabaseClient.postgrest.rpc(
            function = "resolve_demo_order",
            parameters = buildJsonObject {
                put("p_order_id", orderId.trim())
                put("p_action", action)
            }
        )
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
        val records = supabaseClient
            .from("orders")
            .select(orderColumns) {
                order("created_at", Order.DESCENDING)
            }
            .decodeList<OrderDto>()
        val profileNames = try {
            fetchPublicProfileNames(records.flatMap { listOf(it.buyerId, it.farmerId) })
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            emptyMap()
        }
        records.map { record ->
            record.toDomainMarketplaceOrder().copy(
                buyerName = profileNames[record.buyerId].orEmpty(),
                farmerName = profileNames[record.farmerId].orEmpty()
            )
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    }

    /** Reads the signed-in farmer's completed order value history. */
    suspend fun getFarmerOrderValueSummary(): OrderValueSummary {
        val farmerId = supabaseClient.auth.currentUserOrNull()?.id
            ?: error("Sign in to view your order value.")
        return getOrderValueSummary(farmerId)
    }

    /** Reads completed order value across farmers; Admin RLS remains authoritative. */
    suspend fun getAdminOrderValueSummary(): OrderValueSummary {
        check(supabaseClient.auth.currentUserOrNull()?.id != null) { "Authentication required." }
        return getOrderValueSummary(farmerId = null)
    }

    private suspend fun getOrderValueSummary(farmerId: String?): OrderValueSummary {
        var completedTotal = BigDecimal.ZERO
        var offset = 0L

        while (true) {
            val page = supabaseClient
                .from("orders")
                .select(Columns.raw("id,status,total_etb,refund_status")) {
                    filter {
                        if (farmerId != null) eq("farmer_id", farmerId)
                        eq("status", "completed")
                    }
                    order("created_at", Order.ASCENDING)
                    order("id", Order.ASCENDING)
                    range(offset, offset + ORDER_VALUE_PAGE_SIZE - 1)
                }
                .decodeList<OrderDto>()

            page.forEach { order ->
                if (order.refundStatus.equals("success", ignoreCase = true)) return@forEach
                val value = BigDecimal.valueOf(order.totalEtb)
                if (order.status.equals("completed", ignoreCase = true)) {
                    completedTotal = completedTotal.add(value)
                }
            }

            if (page.size < ORDER_VALUE_PAGE_SIZE) break
            offset += page.size
        }

        return OrderValueSummary(
            completedOrderValueETB = completedTotal.setScale(2, RoundingMode.HALF_UP).toDouble()
        )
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

    private companion object {
        const val ORDER_VALUE_PAGE_SIZE = 500L
        // Keep legacy orders readable on deployments that have not applied the
        // checkout migration. Payment fields in OrderDto have safe defaults.
        val orderColumns = Columns.raw("*, order_items(*)")
    }
}
