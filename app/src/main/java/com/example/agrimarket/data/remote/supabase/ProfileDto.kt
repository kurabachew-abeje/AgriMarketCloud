package com.example.agrimarket.data.remote.supabase

import com.example.agrimarket.data.remote.SessionUser
import com.example.agrimarket.data.remote.UserAccount
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale

/**
 * Strict DTO for PostgreSQL public.profiles table records.
 * Contains no default values for security-critical fields (id, role, is_active).
 */
@Serializable
data class ProfileDto(
    val id: String,
    val email: String,
    @SerialName("display_name") val displayName: String,
    val role: String,
    @SerialName("is_active") val isActive: Boolean
) {
    fun toSessionUser(): SessionUser = SessionUser(
        id = id,
        email = email,
        displayName = displayName,
        role = role,
        isActive = isActive
    )

    fun toUserAccount(): UserAccount = UserAccount(
        id = id,
        email = email,
        displayName = displayName,
        role = role.lowercase(Locale.ROOT),
        isActive = isActive
    )
}
