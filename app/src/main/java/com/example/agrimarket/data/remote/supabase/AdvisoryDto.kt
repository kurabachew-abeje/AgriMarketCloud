package com.example.agrimarket.data.remote.supabase

import com.example.agrimarket.data.remote.AdvisoryArticle
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Strict DTO for PostgreSQL public.advisory_articles table records.
 */
@Serializable
data class AdvisoryDto(
    val id: String = "",
    @SerialName("author_id") val authorId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "",
    @SerialName("is_published") val isPublished: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
) {
    fun toDomainArticle(): AdvisoryArticle = AdvisoryArticle(
        id = id,
        title = title,
        body = body,
        category = category,
        date = createdAt?.take(10).orEmpty(),
        isPublished = isPublished
    )
}

/**
 * Strict DTO for PostgreSQL public.advisory_articles INSERT and UPDATE operations.
 */
@Serializable
data class AdvisoryWriteDto(
    val id: String? = null,
    @SerialName("author_id") val authorId: String,
    val title: String,
    val body: String,
    val category: String,
    @SerialName("is_published") val isPublished: Boolean = true
)
