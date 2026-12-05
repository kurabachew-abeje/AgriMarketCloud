package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class PublicProfileNameDto(
    val id: String = "",
    @SerialName("display_name") val displayName: String = ""
)

/** Reads the deliberately public seller-name view instead of exposing full profiles. */
internal suspend fun fetchPublicProfileNames(userIds: Collection<String>): Map<String, String> {
    val ids = userIds.asSequence().map(String::trim).filter(String::isNotBlank).distinct().toList()
    if (ids.isEmpty()) return emptyMap()

    return supabaseClient
        .from("public_profiles")
        .select(Columns.raw("id, display_name")) {
            filter { isIn("id", ids) }
        }
        .decodeList<PublicProfileNameDto>()
        .associate { it.id to it.displayName }
}
