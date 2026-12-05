package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.AppNotification
import com.example.agrimarket.data.remote.ChatConversation
import com.example.agrimarket.data.remote.apiMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CommunicationListState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val conversations: List<ChatConversation> = emptyList(),
    val hasUnreadMessages: Boolean = false,
    val notifications: List<AppNotification> = emptyList()
)

class CommunicationViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppContainer.communicationRepository
    private val _state = MutableStateFlow(CommunicationListState())
    val state: StateFlow<CommunicationListState> = _state.asStateFlow()

    fun loadConversations(includeAdminConversations: Boolean = false) = load {
        val conversations = repository.conversations(includeAdminConversations)
        _state.value = _state.value.copy(
            conversations = conversations,
            hasUnreadMessages = conversations.any { it.unreadCount > 0 }
        )
    }

    suspend fun refreshUnreadCount() {
        try {
            _state.value = _state.value.copy(hasUnreadMessages = repository.hasUnreadMessages())
        } catch (cancellation: kotlinx.coroutines.CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Keep the last known badge state when a background refresh has a network error.
        }
    }

    fun loadNotifications() = load {
        _state.value = _state.value.copy(notifications = repository.notifications())
    }

    fun markRead(id: String) {
        viewModelScope.launch {
            runCatching { repository.markRead(id) }
            _state.value = _state.value.copy(
                notifications = _state.value.notifications.map {
                    if (it.id == id) it.copy(readAt = it.readAt ?: "read") else it
                }
            )
        }
    }

    private fun load(action: suspend () -> Unit) = viewModelScope.launch {
        _state.value = _state.value.copy(isLoading = true, error = null)
        try {
            action()
        } catch (error: Exception) {
            _state.value = _state.value.copy(error = error.apiMessage("Could not load right now. Check your connection."))
        } finally {
            _state.value = _state.value.copy(isLoading = false)
        }
    }
}
