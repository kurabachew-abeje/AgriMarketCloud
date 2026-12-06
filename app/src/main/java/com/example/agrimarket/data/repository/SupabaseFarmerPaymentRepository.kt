package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.supabase.FarmerCartContactDto
import com.example.agrimarket.data.remote.supabase.FarmerPaymentDetailsDto
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseFarmerPaymentRepository {
    suspend fun getMyDetails(): FarmerPaymentDetailsDto =
        supabaseClient.postgrest.rpc(
            function = "get_my_farmer_payment_details",
            parameters = buildJsonObject {}
        ).decodeAs<FarmerPaymentDetailsDto>()

    suspend fun saveMyDetails(details: FarmerPaymentDetailsDto): FarmerPaymentDetailsDto {
        supabaseClient.postgrest.rpc(
            function = "save_my_farmer_payment_details",
            parameters = buildJsonObject {
                put("p_contact_phone", details.contactPhone.trim())
                put("p_telebirr_number", details.telebirrNumber.trim())
                put("p_cbe_account_name", details.cbeAccountName.trim())
                put("p_cbe_account_number", details.cbeAccountNumber.trim())
                put("p_address_region", details.addressRegion.trim())
                put("p_address_zone", details.addressZone.trim())
                put("p_address_city", details.addressCity.trim())
            }
        )
        // The server has already accepted the write when rpc() returns. Avoid
        // decoding an unused JSONB response after the payment details are saved.
        return details.copy(
            contactPhone = details.contactPhone.trim(),
            telebirrNumber = details.telebirrNumber.trim(),
            cbeAccountName = details.cbeAccountName.trim(),
            cbeAccountNumber = details.cbeAccountNumber.trim(),
            addressCountry = "Ethiopia",
            addressRegion = details.addressRegion.trim(),
            addressZone = details.addressZone.trim(),
            addressCity = details.addressCity.trim()
        )
    }

    suspend fun getCartContact(farmerId: String): FarmerCartContactDto =
        supabaseClient.postgrest.rpc(
            function = "get_cart_farmer_contact",
            parameters = buildJsonObject { put("p_farmer_id", farmerId) }
        ).decodeAs<FarmerCartContactDto>()
}
