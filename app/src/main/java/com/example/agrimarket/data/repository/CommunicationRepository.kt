package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.ApiService
import com.example.agrimarket.data.remote.AppNotification
import com.example.agrimarket.data.remote.ChatConversation
import com.example.agrimarket.data.remote.ChatMessage
import com.example.agrimarket.data.remote.ChatMessagePage
import com.example.agrimarket.data.remote.CreateConversationRequest
import com.example.agrimarket.data.remote.PushTokenRequest
import com.example.agrimarket.data.remote.SendMessageRequest
import com.example.agrimarket.data.remote.requireData
import com.example.agrimarket.data.remote.requireSuccess

class CommunicationRepository(private val api: ApiService) {
    suspend fun conversations(): List<ChatConversation> = api.conversations().requireData()
    suspend fun createConversation(productId: String): ChatConversation =
        api.createConversation(CreateConversationRequest(productId)).requireData()
    suspend fun messages(id: String, afterId: String = "0"): ChatMessagePage =
        api.messages(id, afterId).requireData()
    suspend fun sendMessage(id: String, body: String): ChatMessage =
        api.sendMessage(id, SendMessageRequest(body)).requireData()

    suspend fun notifications(): List<AppNotification> = api.notifications().requireData()
    suspend fun markRead(id: String) = api.markNotificationRead(id).requireSuccess()
    suspend fun registerToken(token: String) =
        api.registerNotificationToken(PushTokenRequest(token)).requireSuccess()
    suspend fun removeToken(token: String) =
        api.removeNotificationToken(PushTokenRequest(token)).requireSuccess()
}
