package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.Category
import com.example.agrimarket.data.remote.supabase.CategoryDto
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

@Serializable
private data class CategoryWriteDto(val name: String, val description: String)

/**
 * Supabase repository for public category reads and administrator writes.
 */
class SupabaseCategoryRepository {

    suspend fun getCategories(): List<Category> {
        try {
            val dtos = supabaseClient
                .from("categories")
                .select {
                    order("name", Order.ASCENDING)
                }
                .decodeList<CategoryDto>()

            return dtos.map { it.toDomainCategory() }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun saveCategory(id: String?, name: String, description: String): Category {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty() && cleanName.length <= 80) {
            "Category name must contain 1 to 80 characters."
        }
        require(description.length <= 500) { "Category description must be 500 characters or fewer." }
        val value = CategoryWriteDto(cleanName, description.trim())
        val saved = if (id.isNullOrBlank()) {
            supabaseClient.from("categories").insert(value) {
                select(Columns.raw("id, name, description, created_at"))
            }.decodeSingle<CategoryDto>()
        } else {
            supabaseClient.from("categories").update(value) {
                filter { eq("id", id.trim()) }
                select(Columns.raw("id, name, description, created_at"))
            }.decodeList<CategoryDto>().firstOrNull()
                ?: throw IllegalStateException("Category not found or access denied.")
        }
        return saved.toDomainCategory()
    }

    suspend fun deleteCategory(id: String) {
        require(id.isNotBlank()) { "Category ID is required." }
        supabaseClient.from("categories").delete {
            filter { eq("id", id.trim()) }
        }
    }
}
