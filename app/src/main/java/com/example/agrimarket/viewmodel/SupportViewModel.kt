package com.example.agrimarket.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.SupportConversation
import com.example.agrimarket.data.remote.SupportMessage
import com.example.agrimarket.data.remote.ContactRecipient
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.UUID

data class SupportUiState(
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    val conversations: List<SupportConversation> = emptyList(),
    val supportAdmins: List<ContactRecipient> = emptyList(),
    val isLoadingSupportAdmins: Boolean = false,
    val supportAdminsError: String? = null,
    val conversationId: String? = null,
    val messages: List<SupportMessage> = emptyList(),
    val hasUnreadMessages: Boolean = false
)

class SupportViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppContainer.supportRepository
    private val requestPreferences = application.getSharedPreferences("support_request_attempts", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(SupportUiState())
    val state: StateFlow<SupportUiState> = _state.asStateFlow()

    fun loadInbox(isAdmin: Boolean) = launchLoading {
        refreshInbox(isAdmin)
    }

    fun loadSupportAdmins() {
        if (_state.value.isLoadingSupportAdmins) return
        _state.value = _state.value.copy(
            isLoadingSupportAdmins = true,
            supportAdminsError = null,
            error = null,
            successMessage = null
        )
        viewModelScope.launch {
            try {
                val admins = repository.supportAdmins()
                _state.value = _state.value.copy(
                    supportAdmins = admins,
                    isLoadingSupportAdmins = false,
                    supportAdminsError = null
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    isLoadingSupportAdmins = false,
                    supportAdminsError = error.apiMessage("Could not load Admin accounts. Check your connection and retry.")
                )
            }
        }
    }

    fun openConversation(id: String, isAdmin: Boolean) = launchLoading {
        _state.value = _state.value.copy(conversationId = id, messages = emptyList())
        val messages = repository.messages(id, isAdmin)
        _state.value = _state.value.copy(messages = messages)
        // A read-receipt update must not prevent a user from opening support messages.
        try {
            repository.markReceivedMessagesRead(id)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Keep the conversation usable if a backend read-receipt policy is unavailable.
        }
        refreshUnreadCount()
        try {
            refreshInbox(isAdmin)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // The thread has loaded; an inbox refresh is secondary.
        }
    }

    fun createConversation(subject: String, body: String, adminId: String, onCreated: (String) -> Unit) {
        if (_state.value.isSending) return
        val cleanSubject = subject.trim()
        val cleanBody = body.trim()
        val cleanAdminId = adminId.trim()
        if (cleanAdminId.isBlank()) {
            _state.value = _state.value.copy(error = "Choose an administrator before sending.", successMessage = null)
            return
        }
        _state.value = _state.value.copy(isSending = true, error = null, successMessage = null)
        viewModelScope.launch {
            try {
                val userId = supabaseClient.auth.currentUserOrNull()?.id
                    ?: throw IllegalStateException("Sign in to contact support.")
                val requestId = supportRequestId(userId, cleanAdminId, cleanSubject, cleanBody)
                val id = repository.createConversation(cleanSubject, cleanBody, requestId, cleanAdminId)
                _state.value = _state.value.copy(
                    isSending = false,
                    conversationId = id,
                    error = null,
                    successMessage = "Your support request was sent successfully."
                )
                try {
                    onCreated(id)
                    clearSupportRequest(userId, requestId)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // The backend accepted the request; only navigation failed.
                    _state.value = _state.value.copy(
                        isSending = false,
                        error = null,
                        successMessage = "Your request was sent. Open Support messages to continue."
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    isSending = false,
                    error = error.supportMessage("Could not send your support request. Check your connection and try again."),
                    successMessage = null
                )
            } finally {
                _state.value = _state.value.copy(isSending = false)
            }
        }
    }

    fun clearSuccessMessage() {
        _state.value = _state.value.copy(successMessage = null)
    }

    private fun supportRequestId(userId: String, adminId: String, subject: String, body: String): String {
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest("$adminId\u0000$subject\u0000$body".toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
        val key = "$userId.pending_request_id"
        val fingerprintKey = "$userId.pending_fingerprint"
        val existingId = requestPreferences.getString(key, null)
        val existingFingerprint = requestPreferences.getString(fingerprintKey, null)
        if (existingId != null && existingFingerprint == fingerprint) return existingId

        val newId = UUID.randomUUID().toString()
        val saved = requestPreferences.edit()
            .putString(key, newId)
            .putString(fingerprintKey, fingerprint)
            .commit()
        check(saved) { "Could not safely save the support request for retry." }
        return newId
    }

    private fun clearSupportRequest(userId: String, requestId: String) {
        val key = "$userId.pending_request_id"
        if (requestPreferences.getString(key, null) == requestId) {
            requestPreferences.edit()
                .remove(key)
                .remove("$userId.pending_fingerprint")
                .apply()
        }
    }

    fun sendMessage(body: String, isAdmin: Boolean, onSent: () -> Unit = {}) {
        val id = _state.value.conversationId ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(isSending = true, error = null)
            try {
                val sent = repository.sendMessage(id, body)
                _state.value = _state.value.copy(
                    messages = (_state.value.messages.filterNot { it.id == sent.id } + sent).sortedBy { it.createdAt },
                    isSending = false,
                    error = null
                )
                onSent()
                // Sending is already complete; refreshes must not misreport it as a failure.
                try {
                    _state.value = _state.value.copy(messages = repository.messages(id, isAdmin))
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // Keep the sent message visible from the successful insert response.
                }
                try {
                    refreshInbox(isAdmin)
                    refreshUnreadCount()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // Inbox and badge refreshes are separate from message delivery.
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _state.value = _state.value.copy(error = error.apiMessage("Message could not be sent. Check your connection and try again."))
            } finally {
                _state.value = _state.value.copy(isSending = false)
            }
        }
    }

    fun refreshThread(isAdmin: Boolean) {
        val id = _state.value.conversationId ?: return
        viewModelScope.launch {
            try {
                _state.value = _state.value.copy(messages = repository.messages(id, isAdmin))
                repository.markReceivedMessagesRead(id)
                refreshUnreadCount()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Preserve the loaded thread during transient read-receipt/network failures.
            }
        }
    }

    suspend fun refreshUnreadCount() {
        try {
            _state.value = _state.value.copy(hasUnreadMessages = repository.hasUnreadMessages())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Preserve the most recent unread state during temporary connectivity failures.
        }
    }

    fun clearForAccountChange() {
        _state.value = SupportUiState()
    }

    private suspend fun refreshInbox(isAdmin: Boolean) {
        val conversations = repository.conversations(isAdmin)
        _state.value = _state.value.copy(
            conversations = conversations,
            hasUnreadMessages = conversations.any { it.unreadCount > 0 }
        )
    }

    private fun launchLoading(action: suspend () -> Unit) = viewModelScope.launch {
        _state.value = _state.value.copy(isLoading = true, error = null)
        try {
            action()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            _state.value = _state.value.copy(error = error.supportMessage("Could not load support messages. Check your connection."))
        } finally {
            _state.value = _state.value.copy(isLoading = false)
        }
    }

    private fun Exception.supportMessage(fallback: String): String {
        val details = sequenceOf(message, (this as? RestException)?.description)
            .filterNotNull()
            .joinToString(" ")
            .lowercase()
        val supportSchemaMissing =
            ("schema cache" in details && "create_support_conversation" in details) ||
                ("support_conversations" in details && ("does not exist" in details || "not found" in details)) ||
                ("support_messages" in details && ("does not exist" in details || "not found" in details)) ||
                "pgrst202" in details || "pgrst205" in details
        return if (supportSchemaMissing) {
            "Support is not enabled on this project's backend yet. The administrator must deploy the support inbox migrations."
        } else {
            apiMessage(fallback)
        }
    }
}
