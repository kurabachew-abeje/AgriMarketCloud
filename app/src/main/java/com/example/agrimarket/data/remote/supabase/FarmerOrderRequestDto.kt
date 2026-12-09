package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class FarmerOrderRequestItem(
    val productId: String,
    val quantity: Double
)

@Serializable
data class FarmerOrderRequestDto(
    @SerialName("order_id") val orderId: String,
    @SerialName("farmer_id") val farmerId: String,
    @SerialName("conversation_id") val conversationId: String
)

@Serializable
data class FarmerOrderRequestStatusDto(
    val found: Boolean = false,
    val committed: Boolean = false,
    @SerialName("order_id") val orderId: String? = null,
    @SerialName("farmer_id") val farmerId: String? = null,
    @SerialName("conversation_id") val conversationId: String? = null,
    @SerialName("status") val status: String? = null
)

@Serializable
data class FarmerPaymentDetailsDto(
    @SerialName("contact_phone") val contactPhone: String = "",
    @SerialName("telebirr_number") val telebirrNumber: String = "",
    @SerialName("cbe_account_name") val cbeAccountName: String = "",
    @SerialName("cbe_account_number") val cbeAccountNumber: String = "",
    @SerialName("address_country") val addressCountry: String = "Ethiopia",
    @SerialName("address_region") val addressRegion: String = "",
    @SerialName("address_zone") val addressZone: String = "",
    @SerialName("address_city") val addressCity: String = ""
)

@Serializable
data class FarmerCartContactDto(
    @SerialName("farmer_id") val farmerId: String,
    @SerialName("display_name") val displayName: String = "",
    val email: String = "",
    @SerialName("contact_phone") val contactPhone: String = "",
    @SerialName("telebirr_number") val telebirrNumber: String = "",
    @SerialName("cbe_account_name") val cbeAccountName: String = "",
    @SerialName("cbe_account_number") val cbeAccountNumber: String = "",
    @SerialName("address_country") val addressCountry: String = "Ethiopia",
    @SerialName("address_region") val addressRegion: String = "",
    @SerialName("address_zone") val addressZone: String = "",
    @SerialName("address_city") val addressCity: String = ""
)
