package com.example.agrimarket.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.agrimarket.data.remote.SessionUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "agrimarket_session")

class SessionStore(context: Context) {
    private val dataStore = context.applicationContext.sessionDataStore
    private val legacyTokenKey = stringPreferencesKey("legacy_php_token")
    private val userIdKey = stringPreferencesKey("user_id")
    private val emailKey = stringPreferencesKey("email")
    private val displayNameKey = stringPreferencesKey("display_name")
    private val roleKey = stringPreferencesKey("role")
    private val onboardingCompletedKey = booleanPreferencesKey("onboarding_completed")

    val isOnboardingCompleted: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[onboardingCompletedKey] ?: false
    }

    val legacyToken: Flow<String?> = dataStore.data.map { preferences ->
        preferences[legacyTokenKey]
    }

    val cachedUser: Flow<SessionUser?> = dataStore.data.map { preferences ->
        val id = preferences[userIdKey]
        val email = preferences[emailKey]
        val displayName = preferences[displayNameKey]
        val role = preferences[roleKey]
        if (id == null || email == null || displayName == null || role == null) null
        else SessionUser(id, email, displayName, role)
    }

    suspend fun saveLegacySession(token: String, user: SessionUser) {
        dataStore.edit { preferences ->
            preferences[legacyTokenKey] = token
            preferences[userIdKey] = user.id
            preferences[emailKey] = user.email
            preferences[displayNameKey] = user.displayName
            preferences[roleKey] = user.role
        }
    }

    suspend fun saveCachedUser(user: SessionUser) {
        dataStore.edit { preferences ->
            preferences[userIdKey] = user.id
            preferences[emailKey] = user.email
            preferences[displayNameKey] = user.displayName
            preferences[roleKey] = user.role
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean = true) {
        dataStore.edit { preferences ->
            preferences[onboardingCompletedKey] = completed
        }
    }

    /**
     * Clears cached user metadata and legacy PHP token upon sign-out.
     * Preserves onboarding completion state.
     */
    suspend fun clearSessionUser() {
        dataStore.edit { preferences ->
            preferences.remove(legacyTokenKey)
            preferences.remove(userIdKey)
            preferences.remove(emailKey)
            preferences.remove(displayNameKey)
            preferences.remove(roleKey)
        }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}
