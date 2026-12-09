package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.ApprovedFarmerDetailsDto
import com.example.agrimarket.data.remote.supabase.ApprovedFarmerSummaryDto
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AdminApprovedFarmersUiState(
    val isLoadingFarmers: Boolean = false,
    val hasLoadedFarmers: Boolean = false,
    val farmers: List<ApprovedFarmerSummaryDto> = emptyList(),
    val listError: String? = null,
    val selectedFarmerId: String? = null,
    val selectedFarmer: ApprovedFarmerDetailsDto? = null,
    val isLoadingDetails: Boolean = false,
    val detailsError: String? = null,
    val processingFarmerId: String? = null,
    val previewUrls: Map<String, String> = emptyMap(),
    val loadingPreviewKeys: Set<String> = emptySet(),
    val previewErrors: Map<String, String> = emptyMap(),
    val message: String? = null,
    val isError: Boolean = false
)

class AdminApprovedFarmersViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppContainer.approvedFarmerRepository
    private val verificationRepository = AppContainer.farmerVerificationRepository
    private val _uiState = MutableStateFlow(AdminApprovedFarmersUiState())
    val uiState: StateFlow<AdminApprovedFarmersUiState> = _uiState.asStateFlow()

    fun loadFarmers() {
        if (_uiState.value.isLoadingFarmers) return
        _uiState.value = _uiState.value.copy(isLoadingFarmers = true, listError = null, message = null)
        viewModelScope.launch {
            try {
                val farmers = repository.getApprovedFarmers()
                _uiState.value = _uiState.value.copy(
                    isLoadingFarmers = false,
                    hasLoadedFarmers = true,
                    farmers = farmers,
                    listError = null
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoadingFarmers = false,
                    listError = exception.apiMessage("Approved Farmers could not be loaded. Check your connection and try again.")
                )
            }
        }
    }

    fun openFarmer(farmerId: String) {
        if (_uiState.value.isLoadingDetails && _uiState.value.selectedFarmerId == farmerId) return
        _uiState.value = _uiState.value.copy(
            selectedFarmerId = farmerId,
            selectedFarmer = null,
            isLoadingDetails = true,
            detailsError = null,
            previewUrls = emptyMap(),
            loadingPreviewKeys = emptySet(),
            previewErrors = emptyMap(),
            message = null
        )
        viewModelScope.launch {
            try {
                val details = repository.getFarmerDetails(farmerId)
                if (_uiState.value.selectedFarmerId == farmerId) {
                    _uiState.value = _uiState.value.copy(isLoadingDetails = false, selectedFarmer = details)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (_uiState.value.selectedFarmerId == farmerId) {
                    _uiState.value = _uiState.value.copy(
                        isLoadingDetails = false,
                        detailsError = exception.apiMessage("Farmer details could not be loaded. Refresh and try again.")
                    )
                }
            }
        }
    }

    fun closeFarmer() {
        _uiState.value = _uiState.value.copy(
            selectedFarmerId = null,
            selectedFarmer = null,
            isLoadingDetails = false,
            detailsError = null,
            previewUrls = emptyMap(),
            loadingPreviewKeys = emptySet(),
            previewErrors = emptyMap()
        )
    }

    fun retryFarmerDetails() {
        _uiState.value.selectedFarmerId?.let(::openFarmer)
    }

    fun loadDocumentPreview(farmer: ApprovedFarmerDetailsDto, document: FarmerVerificationDocument) {
        val (key, path) = when (document) {
            FarmerVerificationDocument.NATIONAL_ID_FRONT -> "${farmer.farmerId}:front" to farmer.approvedDocumentPaths?.nationalIdFrontPath
            FarmerVerificationDocument.NATIONAL_ID_BACK -> "${farmer.farmerId}:back" to farmer.approvedDocumentPaths?.nationalIdBackPath
            FarmerVerificationDocument.BUSINESS_LICENSE -> "${farmer.farmerId}:license" to farmer.approvedDocumentPaths?.businessLicensePath
        }
        if (key in _uiState.value.loadingPreviewKeys || key in _uiState.value.previewUrls) return
        if (path.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                previewErrors = _uiState.value.previewErrors + (key to "No verification document is available for this Farmer.")
            )
            return
        }
        _uiState.value = _uiState.value.copy(
            previewErrors = _uiState.value.previewErrors - key,
            loadingPreviewKeys = _uiState.value.loadingPreviewKeys + key
        )
        viewModelScope.launch {
            try {
                val url = verificationRepository.createDocumentPreviewUrl(path)
                if (_uiState.value.selectedFarmerId == farmer.farmerId) {
                    _uiState.value = _uiState.value.copy(previewUrls = _uiState.value.previewUrls + (key to url))
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (_uiState.value.selectedFarmerId == farmer.farmerId) {
                    _uiState.value = _uiState.value.copy(
                        previewErrors = _uiState.value.previewErrors +
                            (key to exception.apiMessage("This private verification document could not be loaded."))
                    )
                }
            } finally {
                _uiState.value = _uiState.value.copy(loadingPreviewKeys = _uiState.value.loadingPreviewKeys - key)
            }
        }
    }

    fun refreshDocumentPreview(farmer: ApprovedFarmerDetailsDto, document: FarmerVerificationDocument) {
        val key = previewKey(farmer.farmerId, document)
        _uiState.value = _uiState.value.copy(previewUrls = _uiState.value.previewUrls - key)
        loadDocumentPreview(farmer, document)
    }

    fun setFarmerActive(farmerId: String, isActive: Boolean) {
        val current = _uiState.value.farmers.firstOrNull { it.farmerId == farmerId }
        if (current == null || current.isActive == isActive || _uiState.value.processingFarmerId != null) return
        _uiState.value = _uiState.value.copy(processingFarmerId = farmerId, message = null, isError = false)
        viewModelScope.launch {
            try {
                repository.setFarmerActive(farmerId, isActive)
                val updatedFarmers = _uiState.value.farmers.map {
                    if (it.farmerId == farmerId) it.copy(isActive = isActive) else it
                }
                _uiState.value = _uiState.value.copy(
                    processingFarmerId = null,
                    farmers = updatedFarmers,
                    selectedFarmer = _uiState.value.selectedFarmer?.takeIf { it.farmerId == farmerId }
                        ?.copy(isActive = isActive),
                    message = if (isActive) "Farmer account activated." else "Farmer account deactivated.",
                    isError = false
                )
                // The server has confirmed the change. Refresh from the source of truth;
                // if that follow-up read fails, retain the confirmed state and success.
                refreshAfterAccessChange(farmerId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                // A response can be lost after the database commits. Re-read before
                // reporting failure so a completed activation is not presented as failed.
                var refreshedFarmers: List<ApprovedFarmerSummaryDto>? = null
                var refreshedDetails: ApprovedFarmerDetailsDto? = null
                try {
                    refreshedFarmers = repository.getApprovedFarmers()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // Keep the last confirmed data and the safe error below.
                }
                if (_uiState.value.selectedFarmerId == farmerId) {
                    try {
                        refreshedDetails = repository.getFarmerDetails(farmerId)
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        // The list may still confirm an uncertain mutation.
                    }
                }
                val actualActive = refreshedDetails?.isActive
                    ?: refreshedFarmers?.firstOrNull { it.farmerId == farmerId }?.isActive
                val confirmed = actualActive == isActive
                _uiState.value = _uiState.value.copy(
                    processingFarmerId = null,
                    farmers = refreshedFarmers ?: _uiState.value.farmers,
                    selectedFarmer = refreshedDetails ?: _uiState.value.selectedFarmer,
                    message = if (confirmed) {
                        if (isActive) "Farmer account activated." else "Farmer account deactivated."
                    } else {
                        exception.apiMessage("Account access could not be changed. Refresh the Farmer details and try again.")
                    },
                    isError = !confirmed
                )
            }
        }
    }

    private suspend fun refreshAfterAccessChange(farmerId: String) {
        try {
            val refreshed = repository.getApprovedFarmers()
            _uiState.value = _uiState.value.copy(farmers = refreshed)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // The RPC already confirmed the access change; retain the updated local row.
        }
        if (_uiState.value.selectedFarmerId == farmerId) {
            try {
                val details = repository.getFarmerDetails(farmerId)
                _uiState.value = _uiState.value.copy(selectedFarmer = details)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Same reasoning as the list refresh above.
            }
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null, isError = false)
    }

    private fun previewKey(farmerId: String, document: FarmerVerificationDocument): String =
        when (document) {
            FarmerVerificationDocument.NATIONAL_ID_FRONT -> "$farmerId:front"
            FarmerVerificationDocument.NATIONAL_ID_BACK -> "$farmerId:back"
            FarmerVerificationDocument.BUSINESS_LICENSE -> "$farmerId:license"
        }
}
