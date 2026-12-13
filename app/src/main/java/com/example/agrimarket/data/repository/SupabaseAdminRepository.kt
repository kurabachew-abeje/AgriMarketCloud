package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.CreateUserRequest
import com.example.agrimarket.data.remote.UserAccount
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.client.call.body
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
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
        require(request.password.toByteArray(Charsets.UTF_8).size <= 72) { "Password is too long. Choose a shorter password." }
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
        } catch (exception: RestException) {
            throw IllegalStateException(exception.toSafeCreateUserMessage())
        }
    }

    private fun RestException.toSafeCreateUserMessage(): String {
        if (statusCode == 404) {
            return "User creation is not available right now. Contact app support and try again later."
        }
        val body = runCatching { Json.parseToJsonElement(description.orEmpty()) as? JsonObject }.getOrNull()
        val serverMessage = sequenceOf("error", "message", "error_description")
            .mapNotNull { key -> runCatching { body?.get(key)?.jsonPrimitive?.contentOrNull }.getOrNull() }
            .firstOrNull { it.isNotBlank() && it.length <= 220 && !it.containsSensitiveResponseData() }
        if (serverMessage != null) {
            return IllegalStateException(serverMessage).apiMessage(
                "We couldn't create this account. Try again, and refresh the user list to check whether it was created."
            )
        }

        return when (statusCode) {
            401 -> "Your Admin sign-in has expired. Sign out and sign in again, then retry."
            403 -> "This account is not authorized to create users. Sign in with an active Admin account."
            409 -> "An account with this email may already exist. Refresh the user list and check before trying again."
            else -> "We couldn't create this account right now. Refresh the user list to check whether it was created, then try again."
        }
    }

    private fun String.containsSensitiveResponseData(): Boolean {
        val normalized = lowercase(Locale.ROOT)
        return listOf("authorization", "bearer", "token", "secret", "service_role", "apikey", "http://", "https://")
            .any(normalized::contains)
    }
}
