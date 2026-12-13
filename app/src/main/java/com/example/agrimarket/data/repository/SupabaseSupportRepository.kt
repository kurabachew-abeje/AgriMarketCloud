package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.SupportConversation
import com.example.agrimarket.data.remote.SupportMessage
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
import kotlinx.coroutines.CancellationException
import java.time.Instant

@Serializable
private data class SupportConversationRecord(
    val id: String,
    @SerialName("opened_by") val openedBy: String,
    @SerialName("assigned_admin_id") val assignedAdminId: String? = null,
    val subject: String,
    val status: String,
    @SerialName("updated_at") val updatedAt: String
)

@Serializable
private data class SupportMessageRecord(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("read_at") val readAt: String? = null
)

@Serializable
private data class SupportProfileRecord(
    val id: String,
    @SerialName("display_name") val displayName: String,
    val role: String
)

@Serializable
private data class SupportRecipientRecord(
    @SerialName("admin_id") val id: String,
    @SerialName("display_name") val displayName: String
) {
    fun toDomain() = ContactRecipient(id, displayName)
}

@Serializable
private data class SupportMessageInsert(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String
)

@Serializable
private data class SupportReadUpdate(@SerialName("read_at") val readAt: String)

/** The support inbox is separate from private buyer/farmer marketplace conversations. */
class SupabaseSupportRepository {

    suspend fun supportAdmins(): List<ContactRecipient> = supabaseClient.postgrest
        .rpc(function = "list_support_admins")
        .decodeList<SupportRecipientRecord>()
        .map(SupportRecipientRecord::toDomain)

    suspend fun conversations(isAdmin: Boolean): List<SupportConversation> {
        val userId = currentUserId()
        val query = supabaseClient.from("support_conversations").select(
            Columns.raw("id, opened_by, subject, status, updated_at")
        ) {
            if (!isAdmin) filter { eq("opened_by", userId) }
            order("updated_at", Order.DESCENDING)
            limit(200)
        }
        val records = query.decodeList<SupportConversationRecord>()
        if (records.isEmpty()) return emptyList()

        val profiles = if (isAdmin) {
            val profileIds = (records.map { it.openedBy } + records.mapNotNull { it.assignedAdminId }).distinct()
            supabaseClient.from("profiles").select(Columns.raw("id, display_name, role")) {
                filter { isIn("id", profileIds) }
            }.decodeList<SupportProfileRecord>().associateBy { it.id }
        } else emptyMap()
        val recipientsById = if (!isAdmin) {
            try {
                supportAdmins().associateBy { it.id }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                emptyMap()
            }
        } else emptyMap()

        return records.map { record ->
            val latest = supabaseClient.from("support_messages").select(Columns.raw("body, created_at")) {
                filter { eq("conversation_id", record.id) }
                order("created_at", Order.DESCENDING)
                limit(1)
            }.decodeList<SupportLatestRecord>().firstOrNull()
            val unread = supabaseClient.from("support_messages").select(Columns.raw("id")) {
                filter {
                    eq("conversation_id", record.id)
                    neq("sender_id", userId)
                    filter("read_at", FilterOperator.IS, null)
                }
            }.decodeList<SupportIdRecord>().size
            val profile = profiles[record.openedBy]
            SupportConversation(
                id = record.id,
                openedBy = record.openedBy,
                openedByName = profile?.displayName?.ifBlank { "Marketplace user" } ?: "Your support request",
                openedByRole = profile?.role?.lowercase() ?: "",
                subject = record.subject,
                status = record.status,
                lastMessage = latest?.body.orEmpty(),
                unreadCount = unread,
                updatedAt = latest?.createdAt ?: record.updatedAt,
                assignedAdminId = record.assignedAdminId,
                assignedAdminName = record.assignedAdminId?.let { assignedId ->
                    profiles[assignedId]?.displayName?.ifBlank { null }
                        ?: recipientsById[assignedId]?.displayName?.ifBlank { null }
                        ?: "Assigned administrator"
                }.orEmpty()
            )
        }
    }

    suspend fun messages(conversationId: String, isAdmin: Boolean): List<SupportMessage> {
        val userId = currentUserId()
        val records = supabaseClient.from("support_messages").select(
            Columns.raw("id, conversation_id, sender_id, body, created_at, read_at")
        ) {
            filter { eq("conversation_id", conversationId.trim()) }
            order("created_at", Order.ASCENDING)
            limit(500)
        }.decodeList<SupportMessageRecord>()

        val profiles = if (isAdmin && records.isNotEmpty()) {
            supabaseClient.from("profiles").select(Columns.raw("id, display_name, role")) {
                filter { isIn("id", records.map { it.senderId }.distinct()) }
            }.decodeList<SupportProfileRecord>().associateBy { it.id }
        } else emptyMap()

        return records.map { record ->
            val profile = profiles[record.senderId]
            val mine = record.senderId == userId
            SupportMessage(
                id = record.id,
                conversationId = record.conversationId,
                senderId = record.senderId,
                senderName = when {
                    mine -> "You"
                    profile != null -> profile.displayName.ifBlank { "Marketplace user" }
                    else -> "AgriMarket support"
                },
                senderRole = profile?.role?.lowercase() ?: if (mine) "you" else "admin",
                body = record.body,
                createdAt = record.createdAt,
                readAt = record.readAt,
                isMine = mine
            )
        }
    }

    suspend fun createConversation(subject: String, body: String, requestId: String, adminId: String): String {
        val cleanSubject = subject.trim()
        val cleanBody = body.trim()
        val cleanRequestId = requestId.trim()
        require(cleanSubject.isNotEmpty() && cleanSubject.length <= 120) { "Enter a subject of up to 120 characters." }
        require(cleanBody.isNotEmpty() && cleanBody.length <= 4000) { "Enter a message of up to 4,000 characters." }
        require(cleanRequestId.isNotEmpty()) { "A support request ID is required." }
        require(adminId.isNotBlank()) { "Choose an administrator." }
        val result = supabaseClient.postgrest.rpc(
            function = "create_support_conversation",
            parameters = buildJsonObject {
                put("p_subject", cleanSubject)
                put("p_body", cleanBody)
                put("p_request_id", cleanRequestId)
                put("p_admin_id", adminId.trim())
            }
        )
        return result.decodeAs<String>()
    }

    suspend fun sendMessage(conversationId: String, body: String): SupportMessage {
        val userId = currentUserId()
        val cleanBody = body.trim()
        require(cleanBody.isNotEmpty() && cleanBody.length <= 4000) { "Enter a message of up to 4,000 characters." }
        val record = supabaseClient.from("support_messages").insert(
            SupportMessageInsert(conversationId.trim(), userId, cleanBody)
        ) {
            select(Columns.raw("id, conversation_id, sender_id, body, created_at, read_at"))
        }.decodeSingle<SupportMessageRecord>()
        return SupportMessage(
            id = record.id,
            conversationId = record.conversationId,
            senderId = record.senderId,
            senderName = "You",
            senderRole = "you",
            body = record.body,
            createdAt = record.createdAt,
            readAt = record.readAt,
            isMine = true
        )
    }

    suspend fun markReceivedMessagesRead(conversationId: String) {
        val userId = currentUserId()
        supabaseClient.from("support_messages").update(SupportReadUpdate(Instant.now().toString())) {
            filter {
                eq("conversation_id", conversationId.trim())
                neq("sender_id", userId)
                filter("read_at", FilterOperator.IS, null)
            }
        }
    }

    suspend fun hasUnreadMessages(): Boolean {
        val userId = currentUserId()
        return supabaseClient.from("support_messages").select(Columns.raw("id")) {
            filter {
                neq("sender_id", userId)
                filter("read_at", FilterOperator.IS, null)
            }
            limit(1)
        }.decodeList<SupportIdRecord>().isNotEmpty()
    }

    private fun currentUserId(): String = supabaseClient.auth.currentUserOrNull()?.id
        ?: throw IllegalStateException("Sign in to contact support.")
}

@Serializable
private data class SupportLatestRecord(val body: String, @SerialName("created_at") val createdAt: String)

@Serializable
private data class SupportIdRecord(val id: String)
