package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.FarmerVerificationApplication
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AdminFarmerVerificationUiState(
    val isLoading: Boolean = false,
    val hasLoadedPending: Boolean = false,
    val isProcessingDecision: Boolean = false,
    val pendingApplications: List<FarmerVerificationApplication> = emptyList(),
    val adminUserId: String? = null,
    val previewUrls: Map<String, String> = emptyMap(),
    val loadingPreviewKeys: Set<String> = emptySet(),
    val previewErrors: Map<String, String> = emptyMap(),
    val message: String? = null,
    val isError: Boolean = false
)

class AdminFarmerVerificationViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppContainer.farmerVerificationRepository
    private val _uiState = MutableStateFlow(AdminFarmerVerificationUiState())
    val uiState: StateFlow<AdminFarmerVerificationUiState> = _uiState.asStateFlow()

    fun loadPendingApplications() {
        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            message = null,
            isError = false,
            adminUserId = supabaseClient.auth.currentUserOrNull()?.id
        )
        viewModelScope.launch {
            try {
                val applications = repository.getAdminPendingApplications()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    hasLoadedPending = true,
                    pendingApplications = applications
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    hasLoadedPending = false,
                    message = exception.apiMessage("Could not load pending Farmer applications."),
                    isError = true
                )
            }
        }
    }

    fun loadDocumentPreview(application: FarmerVerificationApplication, document: FarmerVerificationDocument) {
        val key = previewKey(application.submission.id, document)
        if (key in _uiState.value.loadingPreviewKeys) return
        val path = when (document) {
            FarmerVerificationDocument.NATIONAL_ID_FRONT -> application.submission.nationalIdFrontPath
            FarmerVerificationDocument.NATIONAL_ID_BACK -> application.submission.nationalIdBackPath
            FarmerVerificationDocument.BUSINESS_LICENSE -> application.submission.businessLicensePath
        }
        if (path.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(previewErrors = _uiState.value.previewErrors + (key to "This document was not submitted."))
            return
        }

        _uiState.value = _uiState.value.copy(
            previewErrors = _uiState.value.previewErrors - key,
            loadingPreviewKeys = _uiState.value.loadingPreviewKeys + key
        )
        viewModelScope.launch {
            try {
                val url = repository.createDocumentPreviewUrl(path)
                _uiState.value = _uiState.value.copy(previewUrls = _uiState.value.previewUrls + (key to url))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    previewErrors = _uiState.value.previewErrors +
                        (key to exception.apiMessage("This private document could not be loaded."))
                )
            } finally {
                _uiState.value = _uiState.value.copy(loadingPreviewKeys = _uiState.value.loadingPreviewKeys - key)
            }
        }
    }

    fun reviewApplication(
        application: FarmerVerificationApplication,
        decision: String,
        reason: String?,
        onSuccess: () -> Unit
    ) {
        if (_uiState.value.isProcessingDecision) return
        val cleanReason = reason?.trim().orEmpty()
        if (decision != "approved" && cleanReason.isBlank()) {
            _uiState.value = _uiState.value.copy(message = "Enter a reason before submitting this decision.", isError = true)
            return
        }
        if (cleanReason.length > 1000) {
            _uiState.value = _uiState.value.copy(message = "The reason must be 1,000 characters or fewer.", isError = true)
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessingDecision = true, message = null, isError = false)
            try {
                repository.reviewApplication(
                    submissionId = application.submission.id,
                    decision = decision,
                    reason = cleanReason.takeIf { decision != "approved" }
                )
                val statusText = when (decision) {
                    "approved" -> "Approval saved. The application is no longer pending review."
                    "rejected" -> "Rejection saved. The application is no longer pending review."
                    else -> "Document correction request saved. The application is no longer pending review."
                }
                val applicationId = application.submission.id
                _uiState.value = _uiState.value.copy(
                    isProcessingDecision = false,
                    pendingApplications = _uiState.value.pendingApplications.filterNot { it.submission.id == applicationId },
                    previewUrls = _uiState.value.previewUrls.filterKeys { !it.startsWith("$applicationId:") },
                    previewErrors = _uiState.value.previewErrors.filterKeys { !it.startsWith("$applicationId:") },
                    message = statusText,
                    isError = false
                )
                onSuccess()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                val failureMessage = exception.apiMessage("The review decision could not be confirmed. Refresh the list and check its status.")
                try {
                    val currentPending = repository.getAdminPendingApplications()
                    val stillPending = currentPending.any { it.submission.id == application.submission.id }
                    _uiState.value = _uiState.value.copy(
                        isProcessingDecision = false,
                        hasLoadedPending = true,
                        pendingApplications = currentPending,
                        message = if (stillPending) failureMessage else "This application is no longer pending and cannot be reviewed again.",
                        isError = stillPending
                    )
                    if (!stillPending) onSuccess()
                } catch (refreshCancellation: CancellationException) {
                    throw refreshCancellation
                } catch (_: Exception) {
                    _uiState.value = _uiState.value.copy(
                        isProcessingDecision = false,
                        message = "$failureMessage Refresh the pending list when your connection is available.",
                        isError = true
                    )
                }
            }
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null, isError = false)
    }

    private fun previewKey(submissionId: String, document: FarmerVerificationDocument) =
        "$submissionId:${document.objectName}"
}
