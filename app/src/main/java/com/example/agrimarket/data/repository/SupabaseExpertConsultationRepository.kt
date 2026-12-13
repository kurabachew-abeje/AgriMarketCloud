package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.ExpertConsultation
import com.example.agrimarket.data.remote.ContactRecipient
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class ExpertConsultationRecord(
    val id: String,
    @SerialName("user_id") val requesterId: String,
    @SerialName("expert_id") val expertId: String? = null,
    val topic: String,
    val question: String,
    val answer: String = "",
    val status: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String
) {
    fun toDomain() = ExpertConsultation(
        id = id,
        requesterId = requesterId,
        expertId = expertId,
        topic = topic,
        question = question,
        answer = answer,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Serializable
private data class ExpertRecipientRecord(
    @SerialName("expert_id") val id: String,
    @SerialName("display_name") val displayName: String
) {
    fun toDomain() = ContactRecipient(id, displayName)
}

/** Uses the existing consultation table and workflow RPCs; PostgreSQL RLS remains authoritative. */
class SupabaseExpertConsultationRepository {
    suspend fun activeExperts(): List<ContactRecipient> = supabaseClient.postgrest
        .rpc(function = "list_active_experts")
        .decodeList<ExpertRecipientRecord>()
        .map(ExpertRecipientRecord::toDomain)

    suspend fun getVisibleConsultations(): List<ExpertConsultation> {
        val userId = currentUserId()
        val columns = Columns.raw("id, user_id, expert_id, topic, question, answer, status, created_at, updated_at")
        val openQueue = supabaseClient.from("expert_consultations").select(columns) {
            filter {
                eq("status", "open")
                filter("expert_id", FilterOperator.IS, null)
            }
            order("created_at", Order.ASCENDING)
            limit(200)
        }.decodeList<ExpertConsultationRecord>()
        val assignedToMe = supabaseClient.from("expert_consultations").select(columns) {
            filter { eq("expert_id", userId) }
            order("updated_at", Order.DESCENDING)
            limit(200)
        }.decodeList<ExpertConsultationRecord>()
        val requestedByMe = supabaseClient.from("expert_consultations").select(columns) {
            filter { eq("user_id", userId) }
            order("created_at", Order.DESCENDING)
            limit(200)
        }.decodeList<ExpertConsultationRecord>()

        return (openQueue + assignedToMe + requestedByMe)
            .distinctBy(ExpertConsultationRecord::id)
            .map(ExpertConsultationRecord::toDomain)
    }

    suspend fun submitQuestion(topic: String, question: String, expertId: String): String =
        supabaseClient.postgrest.rpc(
            function = "submit_consultation",
            parameters = buildJsonObject {
                put("p_topic", topic)
                put("p_question", question)
                put("p_expert_id", expertId)
            }
        ).decodeAs<String>()

    suspend fun claim(consultationId: String) {
        val claimed = supabaseClient.postgrest.rpc(
            function = "claim_consultation",
            parameters = buildJsonObject { put("p_consultation_id", consultationId) }
        ).decodeAs<Boolean>()
        check(claimed) { "This question was already claimed or is no longer available." }
    }

    suspend fun answer(consultationId: String, answer: String) {
        val saved = supabaseClient.postgrest.rpc(
            function = "answer_consultation",
            parameters = buildJsonObject {
                put("p_consultation_id", consultationId)
                put("p_answer", answer)
            }
        ).decodeAs<Boolean>()
        check(saved) { "This question is no longer assigned to you or is no longer open." }
    }

    suspend fun close(consultationId: String) {
        val closed = supabaseClient.postgrest.rpc(
            function = "close_consultation",
            parameters = buildJsonObject { put("p_consultation_id", consultationId) }
        ).decodeAs<Boolean>()
        check(closed) { "This consultation is already closed or is no longer assigned to you." }
    }

    fun currentUserId(): String = supabaseClient.auth.currentUserOrNull()?.id
        ?: throw IllegalStateException("Sign in again to access Expert consultations.")
}
