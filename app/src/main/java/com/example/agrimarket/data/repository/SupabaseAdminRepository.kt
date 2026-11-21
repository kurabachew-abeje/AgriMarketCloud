package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.CreateUserRequest
import com.example.agrimarket.data.remote.UserAccount
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.call.body
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

@Serializable
private data class AdminCreatedUserDto(
    val id: String,
    val email: String,
    val displayName: String,
    val role: String,
    val isActive: Boolean
) {
    fun toDomain() = UserAccount(
        id = id,
        email = email,
        displayName = displayName,
        role = role.lowercase(Locale.ROOT),
        isActive = isActive
    )
}

/** Privileged administrator operations that must never use service credentials on the device. */
class SupabaseAdminRepository {
    suspend fun createUser(request: CreateUserRequest): UserAccount {
        val email = request.email.trim()
        val displayName = request.displayName.trim()
        val role = request.role.trim().uppercase(Locale.ROOT)
        require(email.isNotBlank()) { "Email is required." }
        require(displayName.isNotBlank() && displayName.length <= 50) {
            "Display name must contain 1 to 50 characters."
        }
        require(request.password.length >= 8) { "Password must contain at least 8 characters." }
        require(role in setOf("BUYER", "FARMER", "EXPERT", "ADMIN")) { "Select a valid account role." }

        return try {
            val response = supabaseClient.functions.invoke(
                function = "admin-users",
                body = buildJsonObject {
                    put("action", "create_user")
                    put("email", email)
                    put("password", request.password)
                    put("displayName", displayName)
                    put("role", role)
                }
            )
            response.body<AdminCreatedUserDto>().toDomain()
        } catch (cancellation: CancellationException) {
            throw cancellation
        }
    }
}
