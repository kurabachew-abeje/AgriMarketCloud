package com.example.agrimarket.data.repository

import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.CreateUserRequest
import com.example.agrimarket.data.remote.UserAccount
import com.example.agrimarket.data.remote.supabase.GeneralUserDetailsDto
import com.example.agrimarket.data.remote.supabase.GeneralUserSummaryDto
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Reads and manages only users eligible for the separate Admin General Users workflow. */
class SupabaseGeneralUsersRepository {
    suspend fun getGeneralUsers(): List<GeneralUserSummaryDto> =
        supabaseClient.postgrest.rpc(
            function = "admin_list_general_users",
            parameters = buildJsonObject {}
        ).decodeList()

    suspend fun getUserDetails(userId: String): GeneralUserDetailsDto =
        supabaseClient.postgrest.rpc(
            function = "admin_get_general_user_details",
            parameters = buildJsonObject { put("p_user_id", userId) }
        ).decodeAs()

    /** Uses the existing Admin RPC with the user's unchanged role. */
    suspend fun setActive(user: GeneralUserSummaryDto, isActive: Boolean) {
        AppContainer.supabaseAuthRepository.setProfileAccess(
            userId = user.userId,
            role = user.role,
            isActive = isActive
        )
    }

    suspend fun setActive(user: GeneralUserDetailsDto, isActive: Boolean) {
        AppContainer.supabaseAuthRepository.setProfileAccess(
            userId = user.userId,
            role = user.role,
            isActive = isActive
        )
    }

    suspend fun createUser(request: CreateUserRequest): UserAccount =
        AppContainer.supabaseAdminRepository.createUser(request)
}
