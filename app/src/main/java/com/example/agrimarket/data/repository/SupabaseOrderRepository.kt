package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.MarketplaceOrder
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
        // Keep legacy orders readable on deployments that have not applied the
        // checkout migration. Payment fields in OrderDto have safe defaults.
        val orderColumns = Columns.raw("*, order_items(*)")
    }
}
