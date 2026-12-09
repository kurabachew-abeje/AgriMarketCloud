package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.SessionUser

/**
 * Typed result representing outcomes of Supabase registration attempts.
 */
sealed interface RegistrationResult {
    data class Authenticated(val user: SessionUser) : RegistrationResult
    data class EmailConfirmationRequired(val email: String) : RegistrationResult
    data class TemporarilyUnavailable(val email: String) : RegistrationResult
    data class ProfileNotReady(val email: String, val message: String) : RegistrationResult
}

/**
 * Typed result representing outcomes of Supabase session restoration upon application launch.
 */
sealed interface SessionRestoreResult {
    data class Authenticated(val user: SessionUser) : SessionRestoreResult
    data object NotAuthenticated : SessionRestoreResult
    data class TemporarilyUnavailable(
        val cachedUser: SessionUser? = null,
        val sessionMayBeActive: Boolean = cachedUser != null
    ) : SessionRestoreResult
}

/**
 * Typed result representing outcomes of Supabase profile retrieval and refresh operations.
 */
sealed interface ProfileResult {
    data class Success(val user: SessionUser) : ProfileResult
    data object InactiveAccount : ProfileResult
    data object ProfileNotFound : ProfileResult
    data object TemporarilyUnavailable : ProfileResult
}
