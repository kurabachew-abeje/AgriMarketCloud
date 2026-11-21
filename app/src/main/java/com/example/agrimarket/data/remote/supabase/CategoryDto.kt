package com.example.agrimarket.data.remote.supabase

import com.example.agrimarket.data.remote.Category
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Strict DTO for PostgreSQL public.categories table records.
 */
@Serializable
data class CategoryDto(
    val id: String,
    val name: String,
    val description: String = "",
    @SerialName("created_at") val createdAt: String? = null
) {
    fun toDomainCategory(): Category = Category(
        id = id,
        name = name,
        description = description
    )
}
