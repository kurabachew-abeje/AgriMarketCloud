package com.example.agrimarket.data.remote.supabase

import com.example.agrimarket.data.remote.MarketplaceOrder
import com.example.agrimarket.data.remote.OrderItem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Strict DTO for PostgreSQL public.order_items table records.
 */
@Serializable
data class OrderItemDto(
    val id: String = "",
    @SerialName("order_id") val orderId: String = "",
    @SerialName("product_id") val productId: String = "",
    @SerialName("product_name") val productName: String = "",
    val quantity: Double = 0.0,
    @SerialName("unit_price_etb") val unitPriceEtb: Double = 0.0,
    @SerialName("subtotal_etb") val subtotalEtb: Double = 0.0
) {
    fun toDomainOrderItem(): OrderItem = OrderItem(
        productId = productId,
        productName = productName,
        quantity = quantity,
        priceETB = unitPriceEtb
    )
}

/**
 * Strict DTO for PostgreSQL public.orders table records.
 * Supports embedded PostgREST joins for order_items.
 */
@Serializable
data class OrderDto(
    val id: String = "",
    @SerialName("buyer_id") val buyerId: String = "",
    @SerialName("farmer_id") val farmerId: String = "",
    val status: String = "pending",
    @SerialName("total_etb") val totalEtb: Double = 0.0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("checkout_payment_id") val checkoutPaymentId: String? = null,
    @SerialName("payment_status") val paymentStatus: String = "legacy_unverified",
    @SerialName("refund_status") val refundStatus: String = "",
    @SerialName("checkout_payments") val checkoutPayment: CheckoutPaymentEmbedDto? = null,
    @SerialName("order_items") val orderItems: List<OrderItemDto> = emptyList()
) {
    fun toDomainMarketplaceOrder(): MarketplaceOrder = MarketplaceOrder(
        id = id,
        buyerId = buyerId,
        farmerId = farmerId,
        status = status,
        totalETB = totalEtb,
        createdAt = createdAt?.take(10).orEmpty(),
        paymentId = checkoutPayment?.id ?: checkoutPaymentId.orEmpty(),
        paymentStatus = paymentStatus,
        checkoutUrl = checkoutPayment?.checkoutUrl.orEmpty(),
        refundStatus = refundStatus,
        items = orderItems.map { it.toDomainOrderItem() }
    )
}
