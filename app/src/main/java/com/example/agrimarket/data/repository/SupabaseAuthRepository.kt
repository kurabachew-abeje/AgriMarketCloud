package com.example.agrimarket.data.repository

import com.example.agrimarket.data.local.SessionStore
import com.example.agrimarket.data.remote.SessionUser
import com.example.agrimarket.data.remote.UserAccount
import com.example.agrimarket.data.remote.supabase.ProfileDto
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale

/**
 * Hardened Supabase Authentication & Profile Repository.
 * Enforces strict password handling, typed registration/session results,
 * network vs. auth exception distinction, coroutine cancellation preservation,
 * and authoritative database security.
 */
class SupabaseAuthRepository(
    private val sessionStore: SessionStore
) {
    suspend fun register(
        email: String,
        password: String,
        displayName: String,
        redirectUrl: String? = null,
        farmerApplicantIntent: Boolean = false
    ): RegistrationResult {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()

        // 1. Register with Supabase Auth (Sending only permitted display_name metadata)
        val signUpResponse = try {
            supabaseClient.auth.signUpWith(Email, redirectUrl = redirectUrl) {
                this.email = cleanEmail
                this.password = password
                data = buildJsonObject {
                    put("display_name", cleanName)
                    if (farmerApplicantIntent) {
                        // Preserve the application flow across email confirmation. This never grants Farmer permissions.
                        put("registration_intent", "farmer_verification")
                    }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (isTemporaryFailure(e)) {
                return RegistrationResult.TemporarilyUnavailable(cleanEmail)
            }
            throw e
        }

        // With email confirmation enabled, Supabase intentionally returns an obfuscated
        // user with no identities for an email that already belongs to an account.
        // Check this before interpreting the missing session as a successful pending signup.
        if (signUpResponse?.identities?.isEmpty() == true) {
            throw IllegalStateException("An account already exists for this email.")
        }

        val userId = supabaseClient.auth.currentUserOrNull()?.id
        if (userId == null) {
            // Email confirmation required by Supabase Auth configuration
            return RegistrationResult.EmailConfirmationRequired(cleanEmail)
        }

        // 2. Retrieve authoritative profile from PostgreSQL public.profiles
        val profile = try {
            fetchProfile(userId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (isTemporaryFailure(e)) {
                // Temporary network/server failure: preserve created Auth account, do NOT sign out
                return RegistrationResult.TemporarilyUnavailable(cleanEmail)
            }
            // Definitive profile retrieval failure (e.g. database permission error or trigger delay)
            return RegistrationResult.ProfileNotReady(cleanEmail, e.message ?: "User profile is not yet available.")
        }

        if (!profile.isActive) {
            signOut()
            throw IllegalStateException("Your account has been deactivated.")
        }

        val user = profile.toSessionUser()
        sessionStore.saveCachedUser(user)
        return RegistrationResult.Authenticated(user)
    }

    suspend fun signIn(email: String, password: String): SessionUser {
        val cleanEmail = email.trim()

        // 1. Authenticate credentials with Supabase Auth
        try {
            supabaseClient.auth.signInWith(Email) {
                this.email = cleanEmail
                this.password = password
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw e
        }

        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Your sign-in could not be completed. Please try again.")

        // 2. Retrieve authoritative profile from PostgreSQL public.profiles
        val profile = try {
            fetchProfile(userId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (isTemporaryFailure(e)) {
                // Do NOT sign out or clear session on temporary failure; report profile verification unavailable
                throw IllegalStateException("We couldn't verify your account right now. Check your internet connection and try again.")
            }
            // Keep the Auth session. A profile endpoint failure is not proof that credentials were revoked.
            throw IllegalStateException("Your account profile couldn't be loaded after sign-in. Try again; contact support if it continues.")
        }

        // 3. Enforce active account policy
        if (!profile.isActive) {
            signOut()
            throw IllegalStateException("Your account has been deactivated. Please contact an administrator.")
        }

        val user = profile.toSessionUser()
        sessionStore.saveCachedUser(user)
        return user
    }

    suspend fun signInWithGoogle(idToken: String, rawNonce: String): SessionUser {
        require(idToken.isNotBlank()) { "Google did not provide an identity token." }
        require(rawNonce.isNotBlank()) { "The Google sign-in request was invalid." }

        supabaseClient.auth.signInWith(IDToken) {
            provider = Google
            this.idToken = idToken
            nonce = rawNonce
        }

        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Google sign-in couldn't be completed. Please try again.")
        val profile = try {
            fetchProfile(userId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (isTemporaryFailure(e)) {
                throw IllegalStateException("We couldn't verify your account right now. Check your internet connection and try again.")
            }
            throw IllegalStateException("Your account profile couldn't be loaded after sign-in. Try again; contact support if it continues.")
        }

        if (!profile.isActive) {
            signOut()
            throw IllegalStateException("Your account has been deactivated. Please contact an administrator.")
        }

        val user = profile.toSessionUser()
        sessionStore.saveCachedUser(user)
        return user
    }

    suspend fun restoreSession(): SessionRestoreResult {
        val auth = supabaseClient.auth
        val sessionStatus = try {
            // Auth loads its persisted session asynchronously during plugin initialization.
            // Do not interpret the initial empty state as a user sign-out.
            auth.awaitInitialization()
            auth.sessionStatus.value
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return temporarilyUnavailable(sessionMayBeActive = true)
        }

        when (sessionStatus) {
            is SessionStatus.Authenticated -> Unit
            is SessionStatus.RefreshFailure -> {
                // Supabase is retaining and retrying this session after a transient refresh failure.
                return temporarilyUnavailable(sessionMayBeActive = true)
            }
            is SessionStatus.NotAuthenticated -> {
                sessionStore.clearSessionUser()
                return SessionRestoreResult.NotAuthenticated
            }
            SessionStatus.Initializing -> return temporarilyUnavailable(sessionMayBeActive = true)
        }

        return when (val profileResult = fetchAuthenticatedProfile()) {
            is ProfileResult.Success -> {
                SessionRestoreResult.Authenticated(profileResult.user)
            }
            is ProfileResult.InactiveAccount -> {
                SessionRestoreResult.NotAuthenticated
            }
            is ProfileResult.ProfileNotFound -> {
                temporarilyUnavailable(sessionMayBeActive = true)
            }
            is ProfileResult.TemporarilyUnavailable -> {
                temporarilyUnavailable(sessionMayBeActive = true)
            }
        }
    }

    suspend fun fetchAuthenticatedProfile(): ProfileResult {
        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: return ProfileResult.ProfileNotFound

        return try {
            val profile = fetchProfile(userId)
            if (!profile.isActive) {
                signOut()
                ProfileResult.InactiveAccount
            } else {
                val user = profile.toSessionUser()
                sessionStore.saveCachedUser(user)
                ProfileResult.Success(user)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (isTemporaryFailure(e)) {
                ProfileResult.TemporarilyUnavailable
            } else {
                // A profile/RLS/schema response failure must not erase a valid Auth session.
                ProfileResult.ProfileNotFound
            }
        }
    }

    private suspend fun temporarilyUnavailable(sessionMayBeActive: Boolean): SessionRestoreResult.TemporarilyUnavailable {
        val cachedUser = try {
            sessionStore.cachedUser.first()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        return SessionRestoreResult.TemporarilyUnavailable(
            cachedUser = cachedUser,
            sessionMayBeActive = sessionMayBeActive || cachedUser != null
        )
    }

    suspend fun refreshProfile(): ProfileResult = fetchAuthenticatedProfile()

    suspend fun signOut() {
        try {
            supabaseClient.auth.signOut()
            sessionStore.clearSessionUser()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw e
        }
    }

    suspend fun updateDisplayName(name: String): SessionUser {
        val cleanName = name.trim()
        check(cleanName.isNotBlank()) { "Display name cannot be empty." }

        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Authentication required.")

        try {
            supabaseClient.postgrest["profiles"]
                .update({
                    set("display_name", cleanName)
                }) {
                    filter {
                        eq("id", userId)
                    }
                }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw e
        }

        val profile = fetchProfile(userId)
        val user = profile.toSessionUser()
        sessionStore.saveCachedUser(user)
        return user
    }

    /** Updates the password for the currently authenticated account through Supabase Auth. */
    suspend fun changePassword(newPassword: String) {
        check(supabaseClient.auth.currentUserOrNull()?.id != null) { "Sign in before changing your password." }
        require(newPassword.length >= 8 && newPassword.toByteArray(Charsets.UTF_8).size <= 72) {
            if (newPassword.length < 8) "Use a password with at least 8 characters."
            else "Password is too long. Choose a shorter password."
        }
        supabaseClient.auth.updateUser {
            password = newPassword
        }
    }

    suspend fun getAllUserProfiles(): List<UserAccount> {
        val currentUserId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Authentication required.")
        check(currentUserId.isNotBlank()) { "Authentication required." }

        return try {
            val profiles = supabaseClient.postgrest["profiles"]
                .select {
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ProfileDto>()
            profiles.map { it.toUserAccount() }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw e
        }
    }

    suspend fun setProfileAccess(userId: String, role: String, isActive: Boolean) {
        val cleanUserId = userId.trim()
        check(cleanUserId.isNotBlank()) { "Target user ID cannot be blank." }

        val normalizedRole = role.trim().uppercase(Locale.ROOT)
        check(normalizedRole in setOf("BUYER", "FARMER", "EXPERT", "ADMIN")) { "Invalid role: $role" }

        val currentUserId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Authentication required.")
        check(currentUserId != cleanUserId) {
            "An administrator cannot change their own role or active status."
        }

        try {
            supabaseClient.postgrest.rpc(
                function = "admin_set_profile_access",
                parameters = buildJsonObject {
                    put("p_user_id", cleanUserId)
                    put("p_role", normalizedRole)
                    put("p_is_active", isActive)
                }
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw e
        }
    }

    private suspend fun fetchProfile(userId: String): ProfileDto {
        return try {
            supabaseClient.postgrest["profiles"]
                .select {
                    filter {
                        eq("id", userId)
                    }
                }
                .decodeSingle<ProfileDto>()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw e
        }
    }

    private fun isTemporaryFailure(e: Throwable): Boolean {
        var current: Throwable? = e
        while (current != null) {
            if (current is CancellationException) throw current
            if (current is UnknownHostException ||
                current is SocketTimeoutException ||
                current is ConnectException ||
                current is NoRouteToHostException ||
                current is SocketException ||
                current is IOException ||
                current is HttpRequestTimeoutException
            ) {
                return true
            }
            if (current is ResponseException) {
                if (current.response.status.value in 500..599) {
                    return true
                }
            }
            if (current is RestException) {
                if (current.statusCode in 500..599) {
                    return true
                }
            }
            current = current.cause
        }
        return false
    }
}
