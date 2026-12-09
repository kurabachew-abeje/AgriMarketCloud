package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.supabase.ApprovedFarmerDetailsDto
import com.example.agrimarket.data.remote.supabase.ApprovedFarmerSummaryDto
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Admin-only Approved Farmer reads; database functions enforce the active Admin check. */
class SupabaseApprovedFarmerRepository {
    suspend fun getApprovedFarmers(): List<ApprovedFarmerSummaryDto> =
        supabaseClient.postgrest.rpc(
            function = "admin_list_approved_farmers",
            parameters = buildJsonObject {}
        ).decodeList()

    suspend fun getFarmerDetails(farmerId: String): ApprovedFarmerDetailsDto =
        supabaseClient.postgrest.rpc(
            function = "admin_get_approved_farmer_details",
            parameters = buildJsonObject { put("p_farmer_id", farmerId) }
        ).decodeAs()

    /** Reuses the existing Admin-only RPC; role remains FARMER and only access changes. */
    suspend fun setFarmerActive(farmerId: String, isActive: Boolean) {
        com.example.agrimarket.data.AppContainer.supabaseAuthRepository.setProfileAccess(
            userId = farmerId,
            role = "FARMER",
            isActive = isActive
        )
    }
}
