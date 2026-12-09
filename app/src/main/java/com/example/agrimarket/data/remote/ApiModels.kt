package com.example.agrimarket.data.remote

import com.example.agrimarket.data.Product
import com.google.gson.JsonParser
import io.github.jan.supabase.exceptions.RestException
import retrofit2.HttpException
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

data class ApiEnvelope<T>(
    val success: Boolean,
    val data: T? = null,
    val message: String = ""
)

data class SessionUser(
    val id: String,
    val email: String,
    val displayName: String,
    val role: String,
    val isActive: Boolean = true
)

data class AuthPayload(val token: String, val user: SessionUser)
data class AuthRequest(val email: String, val password: String)
data class RegisterRequest(
    val email: String,
    val password: String,
    val displayName: String,
    val role: String
)
data class DisplayNameRequest(val displayName: String)

data class Category(
    val id: String,
    val name: String,
    val description: String = ""
)
data class CategoryRequest(val name: String, val description: String = "")

data class ProductRequest(
    val name: String,
    val categoryId: String,
    val description: String,
    val priceETB: Double,
    val quantity: Double,
    val unit: String,
    val imageUrl: String = "",
    val status: String = "draft"
)
data class OrderItem(
    val productId: String,
    val productName: String,
    val quantity: Double,
    val priceETB: Double,
    val subtotalETB: Double = quantity * priceETB
)
data class MarketplaceOrder(
    val id: String,
    val buyerId: String,
    val farmerId: String,
    val status: String,
    val totalETB: Double,
    val createdAt: String = "",
    val paymentId: String = "",
    val paymentStatus: String = "",
    val checkoutUrl: String = "",
    val refundStatus: String = "",
    val items: List<OrderItem> = emptyList(),
    val updatedAt: String = "",
    val buyerName: String = "",
    val farmerName: String = ""
)
data class OrderStatusRequest(val status: String)

data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val notificationType: String,
    val referenceId: String = "",
    val readAt: String? = null,
    val createdAt: String = ""
)
data class PushTokenRequest(val token: String)

data class CreateConversationRequest(val productId: String)
data class ChatConversation(
    val id: String,
    val productId: String = "",
    val productName: String = "",
    val otherUserId: String = "",
    val otherUserName: String = "",
    val lastMessage: String = "",
    val unreadCount: Int = 0,
    val lastMessageAt: String = ""
)
data class ChatMessagePage(
    val conversationId: String,
    val productName: String = "",
    val otherUserName: String = "",
    val messages: List<ChatMessage> = emptyList()
)
data class ChatMessage(
    val id: String,
    val senderId: String = "",
    val body: String,
    val createdAt: String = "",
    val isMine: Boolean = false
)
data class SendMessageRequest(val body: String)

data class SupportConversation(
    val id: String,
    val openedBy: String,
    val openedByName: String,
    val openedByRole: String,
    val subject: String,
    val status: String,
    val lastMessage: String,
    val unreadCount: Int,
    val updatedAt: String
)

data class SupportMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val senderRole: String,
    val body: String,
    val createdAt: String,
    val readAt: String?,
    val isMine: Boolean
)

data class AdvisoryArticle(
    val id: String,
    val title: String,
    val body: String,
    val category: String,
    val date: String = "",
    val isPublished: Boolean = true
)
data class AdvisoryRequest(
    val title: String,
    val body: String,
    val category: String,
    val isPublished: Boolean = true
)

data class UserAccount(
    val id: String,
    val email: String,
    val displayName: String,
    val role: String,
    val isActive: Boolean
)
data class CreateUserRequest(
    val email: String,
    val password: String,
    val displayName: String,
    val role: String
)
data class UserUpdateRequest(
    val role: String? = null,
    val isActive: Boolean? = null,
    val displayName: String? = null
)
data class CategoryCount(val category: String, val count: Int)
data class TopProduct(
    val productId: String,
    val productName: String,
    val quantity: Double,
    val unit: String = "",
    val farmerName: String = ""
)
data class DashboardSummary(
    val totalUsers: Int,
    val totalProducts: Int,
    val totalOrders: Int,
    val pendingOrders: Int,
    val productsByCategory: List<CategoryCount> = emptyList(),
    val ordersByCategory: List<CategoryCount> = emptyList(),
    val topProducts: List<TopProduct> = emptyList(),
    val buyerAccounts: Int = 0,
    val farmerAccounts: Int = 0,
    val adminAccounts: Int = 0,
    val inactiveAccounts: Int = 0,
    val totalListings: Int = 0,
    val draftListings: Int = 0,
    val outOfStockListings: Int = 0,
    val acceptedOrders: Int = 0,
    val completedOrders: Int = 0,
    val closedOrders: Int = 0,
    val verifiedPaidOrders: Int = 0,
    val pendingPayments: Int = 0,
    val legacyUnverifiedOrders: Int = 0,
    val verifiedPaidValueETB: Double = 0.0
)

/** Snapshot total for completed farmer order records. */
data class OrderValueSummary(
    val completedOrderValueETB: Double = 0.0
)

fun ApiEnvelope<*>.requireSuccess(): Unit {
    if (!success) throw IllegalStateException(message)
}

fun <T> ApiEnvelope<T>.requireData(): T =
    data ?: throw IllegalStateException(message)

fun Product.toRequest(): ProductRequest = ProductRequest(
    name = name,
    categoryId = categoryId,
    description = description,
    priceETB = priceETB,
    quantity = quantity,
    unit = unit,
    imageUrl = imageUrl,
    status = status
)

/**
 * Sanitizes exceptions to produce user-friendly error messages.
 * Never exposes raw Ktor/Retrofit exception strings, headers, bearer tokens, or API keys in the UI.
 */
fun Throwable.apiMessage(fallback: String): String {
    if (this is CancellationException) throw this

    // 1. Try to parse clean server error JSON message from Retrofit HttpException body
    val retrofitMessage = (this as? HttpException)?.response()?.errorBody()?.string()?.let { body ->
        runCatching {
            JsonParser.parseString(body).asJsonObject.get("message")?.asString
        }.getOrNull()
    }?.trim()
    if (!retrofitMessage.isNullOrBlank() && !retrofitMessage.containsSensitiveKeywords()) {
        return retrofitMessage
    }

    // 2. Try to parse clean server error message from Supabase RestException
    val restMessage = (this as? RestException)?.description?.trim()
    if (!restMessage.isNullOrBlank() && !restMessage.containsSensitiveKeywords()) {
        return restMessage
    }

    // 3. For custom IllegalArgumentException / IllegalStateException / IOException with short safe messages
    val rawMsg = message?.trim().orEmpty()
    if (rawMsg.isNotBlank() &&
        !rawMsg.containsSensitiveKeywords() &&
        !rawMsg.startsWith("http", ignoreCase = true) &&
        !rawMsg.contains("Exception", ignoreCase = true) &&
        rawMsg.length <= 150
    ) {
        return rawMsg
    }

    return fallback
}

private fun String.containsSensitiveKeywords(): Boolean {
    val lower = this.lowercase(Locale.ROOT)
    return lower.contains("authorization") ||
            lower.contains("bearer") ||
            lower.contains("apikey") ||
            lower.contains("header") ||
            lower.contains("token") ||
            lower.contains("secret") ||
            lower.contains("key=") ||
            lower.contains("http://") ||
            lower.contains("https://")
}
