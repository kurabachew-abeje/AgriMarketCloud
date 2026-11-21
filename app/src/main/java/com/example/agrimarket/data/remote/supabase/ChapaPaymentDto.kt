package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChapaPaymentDto(
    @SerialName("paymentId") val paymentId: String = "",
    @SerialName("requestId") val requestId: String = "",
    val status: String = "",
    @SerialName("amountMinor") val amountMinor: Long = 0,
    val currency: String = "ETB",
    @SerialName("checkoutUrl") val checkoutUrl: String? = null,
    @SerialName("expiresAt") val expiresAt: String? = null
)

@Serializable
data class CheckoutPaymentRowDto(
    val id: String = "",
    @SerialName("request_id") val requestId: String = "",
    val status: String = "",
    @SerialName("amount_minor") val amountMinor: Long = 0,
    @SerialName("checkout_url") val checkoutUrl: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null
)

@Serializable
data class CheckoutPaymentEmbedDto(
    val id: String = "",
    val status: String = "",
    @SerialName("checkout_url") val checkoutUrl: String? = null
)

@Serializable
data class ChapaRefundDto(
    @SerialName("orderId") val orderId: String = "",
    @SerialName("orderAction") val orderAction: String = "",
    @SerialName("amountMinor") val amountMinor: Long = 0,
    val status: String = ""
)
