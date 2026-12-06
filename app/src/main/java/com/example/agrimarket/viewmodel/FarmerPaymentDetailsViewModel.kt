package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.location.EthiopianAdministrativeAreas
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.FarmerPaymentDetailsDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class FarmerPaymentDetailsLoadState {
    Loading,
    Empty,
    Saved,
    Error
}

class FarmerPaymentDetailsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppContainer.farmerPaymentRepository

    var contactPhone by mutableStateOf("")
        private set
    var telebirrNumber by mutableStateOf("")
        private set
    var cbeAccountName by mutableStateOf("")
        private set
    var cbeAccountNumber by mutableStateOf("")
        private set
    var addressCountry by mutableStateOf(EthiopianAdministrativeAreas.country)
        private set
    var addressRegion by mutableStateOf("")
        private set
    var addressZone by mutableStateOf("")
        private set
    var addressCity by mutableStateOf("")
        private set
    var hasSavedDetails by mutableStateOf(false)
        private set
    var loadState by mutableStateOf(FarmerPaymentDetailsLoadState.Loading)
        private set
    var isEditing by mutableStateOf(false)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var isError by mutableStateOf(false)
        private set
    private var persistedDetails: FarmerPaymentDetailsDto? = null

    fun load() {
        if (isLoading || isSaving) return
        viewModelScope.launch {
            isLoading = true
            loadState = FarmerPaymentDetailsLoadState.Loading
            message = null
            isError = false
            try {
                applyDetails(repository.getMyDetails())
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                // A failed lookup is not proof that this is a first-time account.
                loadState = FarmerPaymentDetailsLoadState.Error
                message = error.apiMessage("Could not load your saved details. Check your connection and try again.")
                isError = true
            } finally {
                isLoading = false
            }
        }
    }

    fun beginEditing() {
        if (!hasSavedDetails) return
        isEditing = true
        clearMessage()
    }

    fun cancelEditing() {
        persistedDetails?.let(::applyDetails)
    }

    fun updateContactPhone(value: String) { contactPhone = value.take(40); clearMessage() }
    fun updateTelebirr(value: String) { telebirrNumber = value.take(40); clearMessage() }
    fun updateCbeAccountName(value: String) { cbeAccountName = value.take(100); clearMessage() }
    fun updateCbeAccountNumber(value: String) { cbeAccountNumber = value.take(80); clearMessage() }
    fun updateAddressCity(value: String) { addressCity = value.take(120); clearMessage() }

    fun selectAddressRegion(value: String) {
        if (value !in EthiopianAdministrativeAreas.regions) return
        if (addressRegion != value) addressZone = ""
        addressRegion = value
        clearMessage()
    }

    fun selectAddressZone(value: String) {
        if (value !in EthiopianAdministrativeAreas.zonesByRegion[addressRegion].orEmpty()) return
        addressZone = value
        clearMessage()
    }

    fun save() {
        if (isSaving) return
        validationMessage()?.let {
            message = it
            isError = true
            return
        }
        viewModelScope.launch {
            isSaving = true
            message = null
            isError = false
            try {
                val requested = FarmerPaymentDetailsDto(
                    contactPhone = contactPhone.trim(),
                    telebirrNumber = telebirrNumber.trim(),
                    cbeAccountName = cbeAccountName.trim(),
                    cbeAccountNumber = cbeAccountNumber.trim(),
                    addressCountry = EthiopianAdministrativeAreas.country,
                    addressRegion = addressRegion.trim(),
                    addressZone = addressZone.trim(),
                    addressCity = addressCity.trim()
                )
                val saved = try {
                    repository.saveMyDetails(requested)
                } catch (writeError: Exception) {
                    if (writeError is CancellationException) throw writeError
                    // A request can commit even when its response is lost. Read back before reporting failure.
                    val persisted = try {
                        repository.getMyDetails()
                    } catch (readError: Exception) {
                        if (readError is CancellationException) throw readError
                        throw writeError
                    }
                    if (persisted != requested) throw writeError
                    persisted
                }
                applyDetails(saved)
                message = "Payment and contact details saved."
                isError = false
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                message = error.apiMessage("Could not save your details. Check the required fields and try again.")
                isError = true
            } finally {
                isSaving = false
            }
        }
    }

    private fun validationMessage(): String? {
        if (contactPhone.isBlank()) return "Enter your phone number."
        if (telebirrNumber.isBlank()) return "Enter your Telebirr number."
        if (cbeAccountName.isBlank()) return "Enter the CBE account holder name."
        if (cbeAccountNumber.isBlank()) return "Enter the CBE account number."
        if (addressRegion !in EthiopianAdministrativeAreas.regions) return "Choose your region."
        if (addressZone !in EthiopianAdministrativeAreas.zonesByRegion[addressRegion].orEmpty()) return "Choose a zone in your region."
        if (addressCity.isBlank()) return "Enter your city."
        return null
    }

    private fun applyDetails(details: FarmerPaymentDetailsDto) {
        contactPhone = details.contactPhone
        telebirrNumber = details.telebirrNumber
        cbeAccountName = details.cbeAccountName
        cbeAccountNumber = details.cbeAccountNumber
        addressCountry = EthiopianAdministrativeAreas.country
        addressRegion = details.addressRegion
        addressZone = details.addressZone
        addressCity = details.addressCity
        hasSavedDetails = listOf(
            contactPhone, telebirrNumber, cbeAccountName, cbeAccountNumber,
            addressRegion, addressZone, addressCity
        ).any(String::isNotBlank)
        isEditing = !hasSavedDetails
        persistedDetails = details.takeIf { hasSavedDetails }
        loadState = if (hasSavedDetails) FarmerPaymentDetailsLoadState.Saved else FarmerPaymentDetailsLoadState.Empty
        message = null
        isError = false
    }

    private fun clearMessage() {
        message = null
        isError = false
    }
}
