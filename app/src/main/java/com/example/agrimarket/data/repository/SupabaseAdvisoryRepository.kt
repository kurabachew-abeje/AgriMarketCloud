package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.AdvisoryArticle
import com.example.agrimarket.data.remote.supabase.AdvisoryDto
import com.example.agrimarket.data.remote.supabase.AdvisoryWriteDto
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException

/**
 * Supabase Repository for PostgreSQL public.advisory_articles table.
 * Enforces `is_published = true` for public advisory feeds, and respects RLS policies for management.
 */
class SupabaseAdvisoryRepository {

    suspend fun getPublishedAdvisories(
        search: String = "",
        category: String? = null
    ): List<AdvisoryArticle> {
        try {
            val cleanSearch = search.trim()
            val cleanCategory = category?.trim()

            val dtos = supabaseClient
                .from("advisory_articles")
                .select {
                    filter {
                        eq("is_published", true)
                        if (!cleanCategory.isNullOrBlank()) {
                            eq("category", cleanCategory)
                        }
                        if (cleanSearch.isNotBlank()) {
                            ilike("title", "%$cleanSearch%")
                        }
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<AdvisoryDto>()

            return dtos.map { it.toDomainArticle() }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun getMyAdvisories(
        search: String = "",
        category: String? = null
    ): List<AdvisoryArticle> {
        try {
            val userId = supabaseClient.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("Sign in to manage your advisory articles.")
            val cleanSearch = search.trim()
            val cleanCategory = category?.trim()

            val dtos = supabaseClient
                .from("advisory_articles")
                .select {
                    filter {
                        eq("author_id", userId)
                        if (!cleanCategory.isNullOrBlank()) {
                            eq("category", cleanCategory)
                        }
                        if (cleanSearch.isNotBlank()) {
                            ilike("title", "%$cleanSearch%")
                        }
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<AdvisoryDto>()

            return dtos.map { it.toDomainArticle() }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun saveAdvisory(
        id: String?,
        title: String,
        body: String,
        category: String,
        isPublished: Boolean = true
    ): AdvisoryArticle {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        val cleanCategory = category.trim()

        check(cleanTitle.isNotBlank()) { "Article title cannot be blank." }
        check(cleanBody.isNotBlank()) { "Article body cannot be blank." }
        check(cleanCategory.isNotBlank()) { "Article category cannot be blank." }

        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("An active authenticated account is required to save an article.")

        try {
            val cleanId = id?.trim()
            return if (cleanId.isNullOrBlank()) {
                val writeDto = AdvisoryWriteDto(
                    authorId = userId,
                    title = cleanTitle,
                    body = cleanBody,
                    category = cleanCategory,
                    isPublished = isPublished
                )

                val createdDto = supabaseClient
                    .from("advisory_articles")
                    .insert(writeDto) {
                        select()
                    }
                    .decodeSingle<AdvisoryDto>()

                createdDto.toDomainArticle()
            } else {
                val writeDto = AdvisoryWriteDto(
                    id = cleanId,
                    authorId = userId,
                    title = cleanTitle,
                    body = cleanBody,
                    category = cleanCategory,
                    isPublished = isPublished
                )

                val dtos = supabaseClient
                    .from("advisory_articles")
                    .update(writeDto) {
                        filter {
                            eq("id", cleanId)
                        }
                        select()
                    }
                    .decodeList<AdvisoryDto>()

                dtos.firstOrNull()?.toDomainArticle()
                    ?: throw IllegalStateException("Advisory article not found or update access denied.")
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun deleteAdvisory(id: String) {
        val cleanId = id.trim()
        if (cleanId.isBlank()) return

        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("An active authenticated account is required to delete an article.")

        try {
            supabaseClient
                .from("advisory_articles")
                .delete {
                    filter {
                        eq("id", cleanId)
                    }
                }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }
}
