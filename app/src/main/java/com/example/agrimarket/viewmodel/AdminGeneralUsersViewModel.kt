package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.CreateUserRequest
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.GeneralUserDetailsDto
import com.example.agrimarket.data.remote.supabase.GeneralUserSummaryDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

data class AdminGeneralUsersUiState(
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val users: List<GeneralUserSummaryDto> = emptyList(),
    val listError: String? = null,
    val selectedUserId: String? = null,
    val selectedUser: GeneralUserDetailsDto? = null,
    val isLoadingDetails: Boolean = false,
    val detailsError: String? = null,
    val processingUserId: String? = null,
    val isCreatingUser: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)

class AdminGeneralUsersViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppContainer.generalUsersRepository
    private val _uiState = MutableStateFlow(AdminGeneralUsersUiState())
    val uiState: StateFlow<AdminGeneralUsersUiState> = _uiState.asStateFlow()

    fun loadUsers() {
        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(isLoading = true, listError = null)
        viewModelScope.launch {
            try {
                val users = repository.getGeneralUsers()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    hasLoaded = true,
                    users = users,
                    listError = null
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    listError = exception.apiMessage("General Users could not be loaded. Check your connection and retry.")
                )
            }
        }
    }

    fun openUser(userId: String) {
        if (_uiState.value.isLoadingDetails && _uiState.value.selectedUserId == userId) return
        _uiState.value = _uiState.value.copy(
            selectedUserId = userId,
            selectedUser = null,
            isLoadingDetails = true,
            detailsError = null,
            message = null
        )
        viewModelScope.launch {
            try {
                val user = repository.getUserDetails(userId)
                if (_uiState.value.selectedUserId == userId) {
                    _uiState.value = _uiState.value.copy(isLoadingDetails = false, selectedUser = user)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (_uiState.value.selectedUserId == userId) {
                    _uiState.value = _uiState.value.copy(
                        isLoadingDetails = false,
                        detailsError = exception.apiMessage("User details could not be loaded. Refresh and try again.")
                    )
                }
            }
        }
    }

    fun retryDetails() {
        _uiState.value.selectedUserId?.let(::openUser)
    }

    fun closeUser() {
        _uiState.value = _uiState.value.copy(
            selectedUserId = null,
            selectedUser = null,
            isLoadingDetails = false,
            detailsError = null
        )
    }

    fun setUserActive(userId: String, isActive: Boolean) {
        val current = _uiState.value.users.firstOrNull { it.userId == userId } ?: return
        val role = current.role.trim().uppercase(Locale.ROOT)
        if (role !in setOf("BUYER", "EXPERT") || current.isActive == isActive || _uiState.value.processingUserId != null) {
            return
        }
        _uiState.value = _uiState.value.copy(processingUserId = userId, message = null, isError = false)
        viewModelScope.launch {
            try {
                repository.setActive(current, isActive)
                applyConfirmedAccess(userId, isActive)
                refreshAfterAccessChange(userId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                var refreshedUsers: List<GeneralUserSummaryDto>? = null
                var refreshedDetails: GeneralUserDetailsDto? = null
                try {
                    refreshedUsers = repository.getGeneralUsers()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // Reconciliation is best effort; the backend error remains visible below.
                }
                if (_uiState.value.selectedUserId == userId) {
                    try {
                        refreshedDetails = repository.getUserDetails(userId)
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        // The list may still resolve an uncertain request.
                    }
                }
                val actualActive = refreshedDetails?.isActive
                    ?: refreshedUsers?.firstOrNull { it.userId == userId }?.isActive
                val confirmed = actualActive == isActive
                _uiState.value = _uiState.value.copy(
                    processingUserId = null,
                    users = refreshedUsers ?: _uiState.value.users,
                    selectedUser = refreshedDetails ?: _uiState.value.selectedUser,
                    message = if (confirmed) accessMessage(isActive) else exception.apiMessage(
                        "Account access could not be changed. Refresh the user and try again."
                    ),
                    isError = !confirmed
                )
            }
        }
    }

    fun createUser(request: CreateUserRequest, onSuccess: () -> Unit) {
        if (_uiState.value.isCreatingUser) return
        val name = request.displayName.trim()
        val email = request.email.trim().lowercase(Locale.ROOT)
        val role = request.role.trim().uppercase(Locale.ROOT)
        val emailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        val validationError = when {
            name.isBlank() || name.length > 50 -> "Enter a display name between 1 and 50 characters."
            !emailPattern.matches(email) || email.length > 254 -> "Enter a valid email address."
            request.password.length < 8 -> "Use a password with at least 8 characters."
            request.password.toByteArray(Charsets.UTF_8).size > 72 ->
                "Password is too long. Choose a shorter password."
            role !in setOf("BUYER", "EXPERT", "ADMIN") -> "Choose a supported general account role."
            else -> null
        }
        if (validationError != null) {
            _uiState.value = _uiState.value.copy(message = validationError, isError = true)
            return
        }

        val visibleEmailsBeforeRequest = _uiState.value.users.mapTo(mutableSetOf()) { it.email.lowercase(Locale.ROOT) }
        _uiState.value = _uiState.value.copy(isCreatingUser = true, message = null, isError = false)
        viewModelScope.launch {
            try {
                repository.createUser(CreateUserRequest(email, request.password, name, role))
                val refreshed = try {
                    repository.getGeneralUsers()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    null
                }
                if (refreshed != null) {
                    _uiState.value = _uiState.value.copy(users = refreshed, hasLoaded = true, listError = null)
                }
                val successMessage = when {
                    role == "ADMIN" -> "Admin account created. Admin accounts are not listed in General Users."
                    refreshed == null -> "Account created. Refresh the list to confirm it appears."
                    else -> "${role.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }} account created."
                }
                _uiState.value = _uiState.value.copy(
                    isCreatingUser = false,
                    message = successMessage,
                    isError = false
                )
                onSuccess()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                // The Edge Function is authoritative. If its response was lost,
                // refresh before asking the Admin to retry and risk a duplicate.
                var refreshed: List<GeneralUserSummaryDto>? = null
                try {
                    refreshed = repository.getGeneralUsers()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // Leave current data in place and show the sanitized error.
                }
                val newlyVisible = refreshed?.firstOrNull {
                    it.email.equals(email, ignoreCase = true) && email !in visibleEmailsBeforeRequest
                }
                if (refreshed != null) {
                    _uiState.value = _uiState.value.copy(users = refreshed, hasLoaded = true, listError = null)
                }
                val responseLostAfterCreate = newlyVisible != null
                _uiState.value = _uiState.value.copy(
                    isCreatingUser = false,
                    message = if (responseLostAfterCreate) "Account created. The response was delayed; the user is now in the list."
                    else exception.apiMessage("Account creation could not be confirmed. Refresh the list and verify the email before retrying."),
                    isError = !responseLostAfterCreate
                )
                if (responseLostAfterCreate) onSuccess()
            }
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null, isError = false)
    }

    private fun applyConfirmedAccess(userId: String, isActive: Boolean) {
        _uiState.value = _uiState.value.copy(
            processingUserId = null,
            users = _uiState.value.users.map { if (it.userId == userId) it.copy(isActive = isActive) else it },
            selectedUser = _uiState.value.selectedUser?.takeIf { it.userId == userId }?.copy(isActive = isActive),
            message = accessMessage(isActive),
            isError = false
        )
    }

    private suspend fun refreshAfterAccessChange(userId: String) {
        try {
            _uiState.value = _uiState.value.copy(users = repository.getGeneralUsers())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // The access RPC already confirmed the update; retain the confirmed state.
        }
        if (_uiState.value.selectedUserId == userId) {
            try {
                _uiState.value = _uiState.value.copy(selectedUser = repository.getUserDetails(userId))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Retain the confirmed access status if the detail refresh is offline.
            }
        }
    }

    private fun accessMessage(isActive: Boolean) =
        if (isActive) "Account activated." else "Account deactivated."
}
