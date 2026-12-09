package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.ChatConversation
import com.example.agrimarket.data.remote.ChatMessage
import com.example.agrimarket.data.remote.apiMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChatUiState(
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val conversation: ChatConversation? = null,
    val messages: List<ChatMessage> = emptyList(),
    val error: String? = null
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppContainer.communicationRepository
    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()
    private var activeConversationId: String? = null
    private var isAdminReadOnly = false

    fun openProduct(productId: String) {
        if (_uiState.value.isLoading) return
        isAdminReadOnly = false
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val conversation = repository.createConversation(productId)
                activeConversationId = conversation.id
                _uiState.value = _uiState.value.copy(conversation = conversation)
                refreshMessages()
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(error = error.apiMessage("Could not open this conversation."))
            } finally {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun openConversation(conversationId: String, isAdmin: Boolean = false) {
        if (activeConversationId == conversationId) {
            // A conversation can be reopened after the order RPC has inserted
            // its automatic message. Refresh it even when this ViewModel still
            // points at the same conversation ID.
            isAdminReadOnly = isAdmin
            viewModelScope.launch { refreshMessages() }
            return
        }
        activeConversationId = conversationId
        isAdminReadOnly = isAdmin
        viewModelScope.launch {
            _uiState.value = ChatUiState(isLoading = true)
            try {
                val conversation = repository.conversations(includeAdminConversations = isAdmin).firstOrNull { it.id == conversationId }
                _uiState.value = _uiState.value.copy(conversation = conversation)
                refreshMessages()
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(error = error.apiMessage("Could not load this conversation."))
            } finally {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    suspend fun refreshMessages() {
        val id = activeConversationId ?: return
        try {
            val lastCreatedAt = _uiState.value.messages.lastOrNull()?.createdAt ?: "0"
            val page = repository.messages(id, lastCreatedAt)
            val current = _uiState.value.messages
            val merged = if (lastCreatedAt == "0") page.messages else current + page.messages
            _uiState.value = _uiState.value.copy(
                conversation = _uiState.value.conversation ?: ChatConversation(
                    id = page.conversationId,
                    productName = page.productName,
                    otherUserName = page.otherUserName
                ),
                messages = merged.distinctBy { it.id },
                error = null
            )
            if (!isAdminReadOnly) repository.markMessagesRead(id)
        } catch (error: Exception) {
            _uiState.value = _uiState.value.copy(error = error.apiMessage("Messages could not refresh. Check your connection."))
        }
    }

    fun send(body: String) {
        val id = activeConversationId ?: return
        val cleanBody = body.trim()
        if (cleanBody.isEmpty() || _uiState.value.isSending) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSending = true, error = null)
            try {
                val message = repository.sendMessage(id, cleanBody)
                _uiState.value = _uiState.value.copy(messages = (_uiState.value.messages + message).distinctBy { it.id })
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(error = error.apiMessage("Message could not be sent. Try again."))
            } finally {
                _uiState.value = _uiState.value.copy(isSending = false)
            }
        }
    }
}
