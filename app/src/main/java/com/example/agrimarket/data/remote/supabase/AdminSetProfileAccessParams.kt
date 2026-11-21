package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Strict parameter DTO for PostgreSQL RPC public.admin_set_profile_access.
 */
@Serializable
data class AdminSetProfileAccessParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_role") val role: String,
    @SerialName("p_is_active") val isActive: Boolean
)
