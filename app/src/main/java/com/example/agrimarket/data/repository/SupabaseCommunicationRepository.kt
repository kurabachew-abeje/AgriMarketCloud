package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.AppNotification
import com.example.agrimarket.data.remote.ChatConversation
import com.example.agrimarket.data.remote.ChatMessage
import com.example.agrimarket.data.remote.ChatMessagePage
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
private data class ConversationRecord(
    val id: String,
    @SerialName("product_id") val productId: String,
    @SerialName("buyer_id") val buyerId: String,
    @SerialName("farmer_id") val farmerId: String,
    @SerialName("last_message_at") val lastMessageAt: String
)

@Serializable
private data class ConversationInsert(
    @SerialName("product_id") val productId: String,
    @SerialName("buyer_id") val buyerId: String,
    @SerialName("farmer_id") val farmerId: String
)

@Serializable
private data class ProductOwnerRecord(@SerialName("seller_id") val sellerId: String)

@Serializable
private data class ProductNameRecord(val id: String, val name: String)

@Serializable
private data class PublicProfileRecord(
    val id: String,
    @SerialName("display_name") val displayName: String
)

@Serializable
private data class MessageRecord(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("read_at") val readAt: String? = null
)

@Serializable
private data class MessageInsert(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String
)

@Serializable
private data class ReadReceiptUpdate(@SerialName("read_at") val readAt: String)

@Serializable
private data class NotificationRecord(
    val id: String,
    val title: String,
    val body: String,
    @SerialName("notification_type") val notificationType: String,
    @SerialName("reference_id") val referenceId: String,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("created_at") val createdAt: String
)

@Serializable
private data class UnreadNotificationRecord(
    val id: String,
    @SerialName("notification_type") val notificationType: String
)

@Serializable
private data class NotificationReadUpdate(@SerialName("read_at") val readAt: String)

@Serializable
private data class FcmTokenRecord(val id: String)

@Serializable
private data class FcmTokenInsert(
    @SerialName("user_id") val userId: String,
    val token: String
)

@Serializable
private data class FcmTokenTouch(@SerialName("updated_at") val updatedAt: String)

/** Direct Supabase implementation of the participant-scoped messaging and notification APIs. */
class SupabaseCommunicationRepository {

    suspend fun conversations(includeAdminConversations: Boolean = false): List<ChatConversation> {
        val userId = currentUserId()
        val records = if (includeAdminConversations) {
            supabaseClient.from("conversations")
                .select(Columns.raw("id, product_id, buyer_id, farmer_id, last_message_at")) {
                    order("last_message_at", Order.DESCENDING)
                }
                .decodeList<ConversationRecord>()
        } else {
            val buyerConversations = supabaseClient.from("conversations")
                .select(Columns.raw("id, product_id, buyer_id, farmer_id, last_message_at")) {
                    filter { eq("buyer_id", userId) }
                    order("last_message_at", Order.DESCENDING)
                }
                .decodeList<ConversationRecord>()
            val farmerConversations = supabaseClient.from("conversations")
                .select(Columns.raw("id, product_id, buyer_id, farmer_id, last_message_at")) {
                    filter { eq("farmer_id", userId) }
                    order("last_message_at", Order.DESCENDING)
                }
                .decodeList<ConversationRecord>()
            (buyerConversations + farmerConversations).distinctBy { it.id }
        }
        if (records.isEmpty()) return emptyList()

        val productIds = records.map { it.productId }.distinct()
        val productNames = supabaseClient.from("products")
            .select(Columns.raw("id, name")) {
                filter { isIn("id", productIds) }
            }
            .decodeList<ProductNameRecord>()
            .associate { it.id to it.name }
        val otherUserIds = if (includeAdminConversations) {
            records.flatMap { listOf(it.buyerId, it.farmerId) }.distinct()
        } else {
            records.map { if (it.buyerId == userId) it.farmerId else it.buyerId }.distinct()
        }
        val publicNames = supabaseClient.from("public_profiles")
            .select(Columns.raw("id, display_name")) {
                filter { isIn("id", otherUserIds) }
            }
            .decodeList<PublicProfileRecord>()
            .associate { it.id to it.displayName }
        val conversationIds = records.map { it.id }
        val unreadCounts = supabaseClient.from("messages")
            .select(Columns.raw("conversation_id")) {
                filter {
                    isIn("conversation_id", conversationIds)
                    neq("sender_id", userId)
                    filter("read_at", FilterOperator.IS, null)
                }
            }
            .decodeList<UnreadMessageRecord>()
            .groupingBy { it.conversationId }
            .eachCount()

        return records.map { conversation ->
            val otherUserId = if (conversation.buyerId == userId) conversation.farmerId else conversation.buyerId
            val otherUserName = if (includeAdminConversations) {
                "Buyer: ${publicNames[conversation.buyerId].orEmpty().ifBlank { "Marketplace member" }} · Farmer: ${publicNames[conversation.farmerId].orEmpty().ifBlank { "Marketplace member" }}"
            } else {
                publicNames[otherUserId].orEmpty()
            }
            val latestMessage = supabaseClient.from("messages")
                .select(Columns.raw("body, created_at")) {
                    filter { eq("conversation_id", conversation.id) }
                    order("created_at", Order.DESCENDING)
                    limit(1)
                }
                .decodeList<MessagePreviewRecord>()
                .firstOrNull()
            ChatConversation(
                id = conversation.id,
                productId = conversation.productId,
                productName = productNames[conversation.productId].orEmpty(),
                otherUserId = otherUserId,
                otherUserName = otherUserName,
                lastMessage = latestMessage?.body.orEmpty(),
                unreadCount = unreadCounts[conversation.id] ?: 0,
                lastMessageAt = latestMessage?.createdAt ?: conversation.lastMessageAt
            )
        }.sortedByDescending { it.lastMessageAt }
    }

    suspend fun createConversation(productId: String): ChatConversation {
        val userId = currentUserId()
        val cleanProductId = productId.trim()
        require(cleanProductId.isNotEmpty()) { "A product is required to start a conversation." }
        val owner = supabaseClient.from("products")
            .select(Columns.raw("seller_id")) {
                filter {
                    eq("id", cleanProductId)
                    eq("status", "published")
                }
            }
            .decodeList<ProductOwnerRecord>()
            .firstOrNull()
            ?: throw IllegalStateException("This product is no longer available for messaging.")

        val conversation = try {
            supabaseClient.from("conversations")
                .insert(ConversationInsert(cleanProductId, userId, owner.sellerId)) {
                    select(Columns.raw("id, product_id, buyer_id, farmer_id, last_message_at"))
                }
                .decodeSingle<ConversationRecord>()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (insertError: Exception) {
            // A previous or concurrent request may already have created this unique conversation.
            val existing = supabaseClient.from("conversations")
                .select(Columns.raw("id, product_id, buyer_id, farmer_id, last_message_at")) {
                    filter {
                        eq("product_id", cleanProductId)
                        eq("buyer_id", userId)
                    }
                }
                .decodeList<ConversationRecord>()
                .firstOrNull()
            existing ?: throw insertError
        }
        return conversation.toChatConversation(userId)
    }

    /** afterCreatedAt is a timestamp cursor; a short overlap avoids dropping same-time inserts. */
    suspend fun messages(id: String, afterCreatedAt: String = "0"): ChatMessagePage {
        val userId = currentUserId()
        val conversation = getConversation(id)
            ?: throw IllegalStateException("Conversation not found or access denied.")
        val productName = getProductName(conversation.productId)
        val otherId = if (conversation.buyerId == userId) conversation.farmerId else conversation.buyerId
        val otherName = getPublicName(otherId)
        val cursor = runCatching { Instant.parse(afterCreatedAt).minusSeconds(2).toString() }.getOrNull()
        val query = supabaseClient.from("messages").select(Columns.raw("id, conversation_id, sender_id, body, created_at, read_at")) {
            filter {
                eq("conversation_id", conversation.id)
                if (cursor != null) gte("created_at", cursor)
            }
            order("created_at", Order.DESCENDING)
            order("id", Order.DESCENDING)
            limit(500)
        }
        val records = query.decodeList<MessageRecord>().asReversed()
        return ChatMessagePage(
            conversationId = conversation.id,
            productName = productName,
            otherUserName = otherName,
            messages = records.map { it.toChatMessage(userId) }
        )
    }

    suspend fun sendMessage(id: String, body: String): ChatMessage {
        val userId = currentUserId()
        val cleanBody = body.trim()
        require(cleanBody.isNotEmpty()) { "A message cannot be empty." }
        require(cleanBody.length <= 4000) { "Messages must be 4,000 characters or fewer." }
        val sent = supabaseClient.from("messages")
            .insert(MessageInsert(id.trim(), userId, cleanBody)) {
                select(Columns.raw("id, conversation_id, sender_id, body, created_at, read_at"))
            }
            .decodeSingle<MessageRecord>()
        return sent.toChatMessage(userId)
    }

    suspend fun markMessagesRead(conversationId: String) {
        val userId = currentUserId()
        supabaseClient.from("messages").update(ReadReceiptUpdate(Instant.now().toString())) {
            filter {
                eq("conversation_id", conversationId)
                neq("sender_id", userId)
                filter("read_at", FilterOperator.IS, null)
            }
        }
    }

    suspend fun hasUnreadMessages(): Boolean {
        val userId = currentUserId()
        return supabaseClient.from("messages")
            .select(Columns.raw("id")) {
                filter {
                    neq("sender_id", userId)
                    filter("read_at", FilterOperator.IS, null)
                }
                limit(1)
            }
            .decodeList<UnreadMessageIdRecord>()
            .isNotEmpty()
    }

    suspend fun notifications(): List<AppNotification> {
        val userId = currentUserId()
        return supabaseClient.from("notifications")
            .select(Columns.raw("id, title, body, notification_type, reference_id, read_at, created_at")) {
                filter { eq("user_id", userId) }
                order("created_at", Order.DESCENDING)
                limit(100)
            }
            .decodeList<NotificationRecord>()
            .map {
                AppNotification(
                    id = it.id,
                    title = it.title,
                    body = it.body,
                    notificationType = it.notificationType,
                    referenceId = it.referenceId,
                    readAt = it.readAt,
                    createdAt = it.createdAt
                )
            }
    }

    suspend fun unreadNotificationCounts(): Pair<Int, Int> {
        val userId = currentUserId()
        val unread = supabaseClient.from("notifications")
            .select(Columns.raw("id, notification_type")) {
                filter {
                    eq("user_id", userId)
                    filter("read_at", FilterOperator.IS, null)
                }
                order("created_at", Order.DESCENDING)
                limit(1000)
            }
            .decodeList<UnreadNotificationRecord>()
        return unread.size to unread.count { it.notificationType.equals("order", ignoreCase = true) }
    }

    suspend fun markRead(id: String) {
        val userId = currentUserId()
        supabaseClient.from("notifications").update(NotificationReadUpdate(Instant.now().toString())) {
            filter {
                eq("id", id)
                eq("user_id", userId)
                filter("read_at", FilterOperator.IS, null)
            }
        }
    }

    suspend fun markOrderNotificationsRead() {
        val userId = currentUserId()
        supabaseClient.from("notifications").update(NotificationReadUpdate(Instant.now().toString())) {
            filter {
                eq("user_id", userId)
                eq("notification_type", "order")
                filter("read_at", FilterOperator.IS, null)
            }
        }
    }

    suspend fun registerToken(token: String) {
        val userId = currentUserId()
        val cleanToken = token.trim()
        require(cleanToken.isNotEmpty() && cleanToken.length <= 4096) { "The push token is invalid." }
        val existing = supabaseClient.from("fcm_tokens")
            .select(Columns.raw("id")) {
                filter {
                    eq("user_id", userId)
                    eq("token", cleanToken)
                }
            }
            .decodeList<FcmTokenRecord>()
            .firstOrNull()
        if (existing == null) {
            supabaseClient.from("fcm_tokens").insert(FcmTokenInsert(userId, cleanToken))
        } else {
            supabaseClient.from("fcm_tokens").update(FcmTokenTouch(Instant.now().toString())) {
                filter {
                    eq("id", existing.id)
                    eq("user_id", userId)
                }
            }
        }
    }

    suspend fun removeToken(token: String) {
        val userId = currentUserId()
        supabaseClient.from("fcm_tokens").delete {
            filter {
                eq("user_id", userId)
                eq("token", token.trim())
            }
        }
    }

    private suspend fun ConversationRecord.toChatConversation(userId: String): ChatConversation {
        val otherUserId = if (buyerId == userId) farmerId else buyerId
        val latestMessage = supabaseClient.from("messages")
            .select(Columns.raw("body, created_at")) {
                filter { eq("conversation_id", id) }
                order("created_at", Order.DESCENDING)
                limit(1)
            }
            .decodeList<MessagePreviewRecord>()
            .firstOrNull()
        val unreadCount = supabaseClient.from("messages")
            .select(Columns.raw("id")) {
                filter {
                    eq("conversation_id", id)
                    neq("sender_id", userId)
                    filter("read_at", FilterOperator.IS, null)
                }
            }
            .decodeList<FcmTokenRecord>()
            .size
        return ChatConversation(
            id = id,
            productId = productId,
            productName = getProductName(productId),
            otherUserId = otherUserId,
            otherUserName = getPublicName(otherUserId),
            lastMessage = latestMessage?.body.orEmpty(),
            unreadCount = unreadCount,
            lastMessageAt = latestMessage?.createdAt ?: lastMessageAt
        )
    }

    private suspend fun getConversation(id: String): ConversationRecord? = supabaseClient
        .from("conversations")
        .select(Columns.raw("id, product_id, buyer_id, farmer_id, last_message_at")) {
            filter { eq("id", id.trim()) }
        }
        .decodeList<ConversationRecord>()
        .firstOrNull()

    private suspend fun getProductName(productId: String): String = supabaseClient
        .from("products")
        .select(Columns.raw("id, name")) {
            filter { eq("id", productId) }
        }
        .decodeList<ProductNameRecord>()
        .firstOrNull()?.name.orEmpty()

    private suspend fun getPublicName(userId: String): String = supabaseClient
        .from("public_profiles")
        .select(Columns.raw("id, display_name")) {
            filter { eq("id", userId) }
        }
        .decodeList<PublicProfileRecord>()
        .firstOrNull()?.displayName.orEmpty()

    private fun MessageRecord.toChatMessage(userId: String) = ChatMessage(
        id = id,
        senderId = senderId,
        body = body,
        createdAt = createdAt,
        isMine = senderId == userId
    )

    private suspend fun currentUserId(): String = supabaseClient.auth.currentUserOrNull()?.id
        ?: throw IllegalStateException("Sign in to use messaging and notifications.")
}

@Serializable
private data class MessagePreviewRecord(val body: String, @SerialName("created_at") val createdAt: String)

@Serializable
private data class UnreadMessageRecord(@SerialName("conversation_id") val conversationId: String)

@Serializable
private data class UnreadMessageIdRecord(val id: String)
