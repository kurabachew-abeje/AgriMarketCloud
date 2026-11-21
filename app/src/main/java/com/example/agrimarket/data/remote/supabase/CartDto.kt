package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Strict DTO for PostgreSQL public.carts table records.
 */
@Serializable
data class CartDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

/**
 * Strict DTO for PostgreSQL public.carts INSERT operations.
 */
@Serializable
data class CartWriteDto(
    @SerialName("user_id") val userId: String
)
