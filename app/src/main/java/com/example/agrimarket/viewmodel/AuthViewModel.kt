package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.R
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.SessionUser
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.repository.RegistrationResult
import com.example.agrimarket.data.repository.SessionRestoreResult
import com.example.agrimarket.notifications.FirebaseTokenProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isProfileVerified: Boolean = false,
    val userId: String? = null,
    val email: String? = null,
    val displayName: String = "",
    val role: String? = null,
    val message: String? = null,
    val isError: Boolean = false,
    val isSavingProfile: Boolean = false
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val supabaseAuthRepo = AppContainer.supabaseAuthRepository
    private val _uiState = MutableStateFlow(AuthUiState(isLoading = true))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    @Volatile
    private var isRestoringSession = false

    init { refreshAuthState() }

    fun register(email: String, password: String, displayName: String) {
        if (_uiState.value.isLoading) return
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            showError(getApplication<Application>().getString(R.string.auth_invalid_email)); return
        }
        if (cleanName.isBlank() || cleanName.length > 50) {
            showError(getApplication<Application>().getString(R.string.auth_invalid_display_name)); return
        }
        if (password.length < 8) {
            showError(getApplication<Application>().getString(R.string.auth_password_too_short)); return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            try {
                // Pass password exactly as entered (NO TRIMMING!)
                when (val result = supabaseAuthRepo.register(cleanEmail, password, cleanName)) {
                    is RegistrationResult.Authenticated -> {
                        runCatching {
                            val token = FirebaseTokenProvider.currentToken()
                            AppContainer.communicationRepository.registerToken(token)
                        }
                        _uiState.value = result.user.toUiState().copy(
                            message = getApplication<Application>().getString(R.string.auth_account_created)
                        )
                    }
                    is RegistrationResult.EmailConfirmationRequired -> {
                        _uiState.value = AuthUiState(
                            isLoading = false,
                            isAuthenticated = false,
                            isProfileVerified = false,
                            message = "Registration successful! Please check your email (${result.email}) to confirm your account before signing in.",
                            isError = false
                        )
                    }
                    is RegistrationResult.TemporarilyUnavailable -> {
                        _uiState.value = AuthUiState(
                            isLoading = false,
                            isAuthenticated = false,
                            isProfileVerified = false,
                            message = "Network or server is temporarily unavailable. Please try again.",
                            isError = true
                        )
                    }
                    is RegistrationResult.ProfileNotReady -> {
                        _uiState.value = AuthUiState(
                            isLoading = false,
                            isAuthenticated = false,
                            isProfileVerified = false,
                            message = "Account created, but profile verification is pending. Please sign in.",
                            isError = false
                        )
                    }
                }
            } catch (exception: Exception) {
                _uiState.value = AuthUiState(
                    isLoading = false,
                    isAuthenticated = false,
                    isProfileVerified = false,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.auth_error)),
                    isError = true
                )
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (_uiState.value.isLoading) return
        val cleanEmail = email.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() || password.isBlank()) {
            showError(getApplication<Application>().getString(R.string.auth_invalid_credentials_format)); return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            try {
                // Pass password exactly as entered (NO TRIMMING!)
                val user = supabaseAuthRepo.signIn(cleanEmail, password)
                runCatching {
                    val token = FirebaseTokenProvider.currentToken()
                    AppContainer.communicationRepository.registerToken(token)
                }
                _uiState.value = user.toUiState().copy(
                    message = getApplication<Application>().getString(R.string.auth_signed_in)
                )
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isProfileVerified = false,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.auth_error)),
                    isError = true
                )
            }
        }
    }

    fun signInWithGoogle(idToken: String, rawNonce: String) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            try {
                val user = supabaseAuthRepo.signInWithGoogle(idToken, rawNonce)
                runCatching {
                    AppContainer.communicationRepository.registerToken(FirebaseTokenProvider.currentToken())
                }
                _uiState.value = user.toUiState().copy(
                    message = getApplication<Application>().getString(R.string.auth_signed_in)
                )
            } catch (exception: Exception) {
                if (exception is kotlinx.coroutines.CancellationException) throw exception
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isAuthenticated = false,
                    isProfileVerified = false,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.auth_google_error)),
                    isError = true
                )
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            try {
                runCatching {
                    val token = FirebaseTokenProvider.currentToken()
                    AppContainer.communicationRepository.removeToken(token)
                }
                supabaseAuthRepo.signOut()
                _uiState.value = AuthUiState(message = getApplication<Application>().getString(R.string.auth_signed_out))
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.auth_sign_out_error)),
                    isError = true
                )
            }
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null, isError = false)
    }

    fun refreshAuthState() {
        if (isRestoringSession) return
        isRestoringSession = true

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                when (val result = supabaseAuthRepo.restoreSession()) {
                    is SessionRestoreResult.Authenticated -> {
                        runCatching {
                            AppContainer.communicationRepository.registerToken(FirebaseTokenProvider.currentToken())
                        }
                        _uiState.value = result.user.toUiState()
                    }
                    is SessionRestoreResult.NotAuthenticated -> {
                        _uiState.value = AuthUiState(isLoading = false, isAuthenticated = false, isProfileVerified = false)
                    }
                    is SessionRestoreResult.TemporarilyUnavailable -> {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            isProfileVerified = false,
                            message = "Working offline. Connect to network to verify session.",
                            isError = false
                        )
                    }
                }
            } finally {
                isRestoringSession = false
            }
        }
    }

    fun loadProfile() = refreshAuthState()

    fun saveDisplayName(name: String) {
        val cleaned = name.trim()
        if (cleaned.isBlank() || cleaned.length > 50) {
            showError(getApplication<Application>().getString(R.string.auth_profile_name_invalid)); return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingProfile = true, message = null, isError = false)
            try {
                val user = supabaseAuthRepo.updateDisplayName(cleaned)
                _uiState.value = user.toUiState().copy(
                    isSavingProfile = false,
                    message = getApplication<Application>().getString(R.string.auth_profile_updated)
                )
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSavingProfile = false,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.auth_profile_save_error)),
                    isError = true
                )
            }
        }
    }

    private fun SessionUser.toUiState() = AuthUiState(
        isLoading = false,
        isAuthenticated = true,
        isProfileVerified = true,
        userId = id,
        email = email,
        displayName = displayName,
        role = role
    )

    private fun showError(message: String) {
        _uiState.value = _uiState.value.copy(isLoading = false, message = message, isError = true)
    }
}
