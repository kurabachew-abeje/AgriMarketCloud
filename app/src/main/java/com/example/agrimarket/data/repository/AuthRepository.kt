package com.example.agrimarket.data.repository

import com.example.agrimarket.data.local.SessionStore
import com.example.agrimarket.data.remote.ApiService
import com.example.agrimarket.data.remote.AuthRequest
import com.example.agrimarket.data.remote.RegisterRequest
import com.example.agrimarket.data.remote.SessionUser
import com.example.agrimarket.data.remote.requireData
import com.example.agrimarket.data.remote.requireSuccess
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

class AuthRepository(
    private val api: ApiService,
    private val sessionStore: SessionStore
) {
    suspend fun register(email: String, password: String, displayName: String, role: String): SessionUser {
        val payload = api.register(RegisterRequest(email, password, displayName, role)).requireData()
        sessionStore.saveLegacySession(payload.token, payload.user)
        return payload.user
    }

    suspend fun signIn(email: String, password: String): SessionUser {
        val payload = api.login(AuthRequest(email, password)).requireData()
        sessionStore.saveLegacySession(payload.token, payload.user)
        return payload.user
    }

    suspend fun restoreSession(): SessionUser? {
        val saved = sessionStore.cachedUser.first() ?: return null
        return try {
            val user = api.profile().requireData()
            sessionStore.saveCachedUser(user)
            user
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: HttpException) {
            if (exception.code() == 401 || exception.code() == 403) {
                sessionStore.clearSessionUser()
                null
            } else {
                saved
            }
        } catch (_: Exception) {
            // Keep the local session cache during a temporary network outage; protected API calls
            // still rely on server validation whenever connectivity returns.
            saved
        }
    }

    suspend fun signOut() {
        try {
            api.logout().requireSuccess()
        } finally {
            sessionStore.clearSessionUser()
        }
    }

    suspend fun updateDisplayName(name: String): SessionUser {
        val user = api.updateProfile(com.example.agrimarket.data.remote.DisplayNameRequest(name)).requireData()
        sessionStore.saveCachedUser(user)
        return user
    }
}
