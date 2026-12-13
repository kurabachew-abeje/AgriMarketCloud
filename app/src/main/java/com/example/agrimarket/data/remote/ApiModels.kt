package com.example.agrimarket.data.remote

import com.google.gson.JsonParser
import io.github.jan.supabase.exceptions.RestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

data class SessionUser(
    val id: String,
    val email: String,
    val displayName: String,
    val role: String,
    val isActive: Boolean = true
)

data class Category(
    val id: String,
    val name: String,
    val description: String = ""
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
data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val notificationType: String,
    val referenceId: String = "",
    val readAt: String? = null,
    val createdAt: String = ""
)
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
data class ContactRecipient(
    val id: String,
    val displayName: String
)
data class SupportConversation(
    val id: String,
    val openedBy: String,
    val openedByName: String,
    val openedByRole: String,
    val subject: String,
    val status: String,
    val lastMessage: String,
    val unreadCount: Int,
    val updatedAt: String,
    val assignedAdminId: String? = null,
    val assignedAdminName: String = ""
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

/** Converts backend and transport failures into user-facing messages without leaking raw API details. */
fun Throwable.apiMessage(
    fallback: String,
    invalidCredentialsMessage: String? = null
): String {
    if (this is CancellationException) throw this

    val chain = generateSequence(this as Throwable?) { it.cause }.take(5).toList()
    val restException = chain.filterIsInstance<RestException>().firstOrNull()
    val retrofitException = chain.filterIsInstance<HttpException>().firstOrNull()
    val ktorResponseException = chain.filterIsInstance<ResponseException>().firstOrNull()

    val serverMessages = buildList {
        restException?.description?.let { addAll(it.extractServerMessages()) }
        retrofitException?.response()?.errorBody()?.string()?.let { addAll(it.extractServerMessages()) }
        chain.mapNotNullTo(this) { it.message?.trim()?.takeIf(String::isNotBlank) }
    }
    val searchable = serverMessages.joinToString(" ").lowercase(Locale.ROOT)

    friendlyBackendMessage(searchable, invalidCredentialsMessage)?.let { return it }

    val networkFailure = chain.any { it.isKnownNetworkFailure() } || searchable.indicatesNetworkFailure()
    if (networkFailure) return "Couldn't connect right now. Check your internet connection and try again."

    val statusCode = restException?.statusCode ?: retrofitException?.code()
    when {
        statusCode == 401 -> return "Your sign-in session has expired. Sign in again and retry."
        statusCode == 403 -> return "You don't have permission to do this with this account."
        statusCode == 429 -> return "There have been too many attempts. Wait a few minutes, then try again."
        statusCode != null && statusCode >= 500 -> return "The service is temporarily unavailable. Please try again shortly."
    }

    val hasBackendFailure = restException != null || retrofitException != null || ktorResponseException != null
    if (hasBackendFailure) return fallback

    // Preserve short, app-authored validation and state messages. Do not expose raw transport or SQL errors.
    val rawMessage = message?.trim().orEmpty()
    val appDefinedException = this is IllegalArgumentException || this is IllegalStateException || this is IOException
    if (appDefinedException && rawMessage.isSafeUserMessage()) return rawMessage

    return fallback
}

private fun String.extractServerMessages(): List<String> {
    val text = trim()
    if (text.isBlank()) return emptyList()
    val fromJson = runCatching {
        val json = JsonParser.parseString(text).asJsonObject
        listOf("message", "msg", "error_description", "error", "code")
            .mapNotNull { key -> json.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim() }
            .filter(String::isNotBlank)
    }.getOrDefault(emptyList())
    return fromJson.ifEmpty { listOf(text) }
}

private fun friendlyBackendMessage(text: String, invalidCredentialsMessage: String?): String? = when {
    listOf("invalid_credentials", "invalid login credentials", "invalid email or password", "email or password is incorrect")
        .any(text::contains) -> invalidCredentialsMessage
    listOf("email_not_confirmed", "email not confirmed", "email address is not confirmed")
        .any(text::contains) -> "Please confirm your email before signing in. Check your inbox for the confirmation link."
    listOf("otp_expired", "otp_invalid", "email link is invalid", "email link has expired")
        .any(text::contains) -> "This confirmation link has expired or was already used. Request a new email and open the latest link."
    listOf("user_already_exists", "email_exists", "already registered", "already been registered", "user already exists")
        .any(text::contains) -> "An account already exists for this email. Sign in or use a different email address."
    listOf("weak_password", "password should be at least", "password is too short", "password must be at least")
        .any(text::contains) -> "Choose a stronger password that meets the password requirements, then try again."
    listOf("invalid email", "email address is invalid", "email is invalid")
        .any(text::contains) -> "Enter a valid email address."
    listOf("too many requests", "rate limit", "too many attempts", "email rate limit exceeded")
        .any(text::contains) -> "There have been too many attempts. Wait a few minutes, then try again."
    listOf("jwt expired", "session expired", "refresh token has expired", "refresh token not found", "invalid refresh token", "refresh_token_not_found")
        .any(text::contains) -> "Your sign-in session has expired. Sign in again and retry."
    listOf("authentication required", "authenticated account is required", "sign in required", "not authenticated")
        .any(text::contains) -> "Please sign in to continue."
    listOf("row-level security", "row level security", "permission denied", "insufficient privilege", "not authorized", "unauthorized")
        .any(text::contains) -> "You don't have permission to do this with this account."
    listOf("not found or access denied", "not found and access denied")
        .any(text::contains) -> "This item is no longer available or you don't have access. Refresh and try again."
    listOf("duplicate key", "unique constraint", "already exists")
        .any(text::contains) -> "This information is already in use. Check it and try again."
    text.indicatesNetworkFailure() -> "Couldn't connect right now. Check your internet connection and try again."
    else -> null
}

private fun Throwable.isKnownNetworkFailure(): Boolean =
    this is UnknownHostException || this is ConnectException || this is NoRouteToHostException ||
        this is SocketException || this is SocketTimeoutException || this is HttpRequestTimeoutException

private fun String.indicatesNetworkFailure(): Boolean = listOf(
    "unable to resolve host", "unknown host", "failed to connect", "connection refused",
    "connection reset", "no route to host", "network is unreachable", "socket timeout",
    "request timeout", "timed out", "timeout while"
).any { phrase -> lowercase(Locale.ROOT).contains(phrase) }

private fun String.isSafeUserMessage(): Boolean {
    val lower = lowercase(Locale.ROOT)
    val looksTechnical = listOf(
        "auth api error", "authapi", "invalid_credentials", "exception", "postgrest", "pgrst", "sqlstate", "sql error",
        "row-level security", "row level security", "violates ", "constraint", "schema cache",
        "status code", "http exception", "responseexception", "database error", "api error", "jwt ", "token="
    ).any(lower::contains)
    return isNotBlank() && length <= 180 && !containsSensitiveKeywords() && !looksTechnical &&
        !startsWith("http", ignoreCase = true) && !startsWith("{", ignoreCase = true)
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
