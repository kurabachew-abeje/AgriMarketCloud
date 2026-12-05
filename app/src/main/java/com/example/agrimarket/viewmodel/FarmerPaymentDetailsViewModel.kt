package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.FarmerPaymentDetailsDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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
    var isLoading by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var isError by mutableStateOf(false)
        private set

    fun load() {
        if (isLoading || isSaving) return
        viewModelScope.launch {
            isLoading = true
            message = null
            try {
                val details = repository.getMyDetails()
                contactPhone = details.contactPhone
                telebirrNumber = details.telebirrNumber
                cbeAccountName = details.cbeAccountName
                cbeAccountNumber = details.cbeAccountNumber
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                message = error.apiMessage("Could not load your payment details.")
                isError = true
            } finally {
                isLoading = false
            }
        }
    }

    fun updateContactPhone(value: String) { contactPhone = value.take(40) }
    fun updateTelebirr(value: String) { telebirrNumber = value.take(40) }
    fun updateCbeAccountName(value: String) { cbeAccountName = value.take(100) }
    fun updateCbeAccountNumber(value: String) { cbeAccountNumber = value.take(80) }

    fun save() {
        if (isSaving) return
        viewModelScope.launch {
            isSaving = true
            message = null
            try {
                val requested = FarmerPaymentDetailsDto(
                    contactPhone = contactPhone.trim(),
                    telebirrNumber = telebirrNumber.trim(),
                    cbeAccountName = cbeAccountName.trim(),
                    cbeAccountNumber = cbeAccountNumber.trim()
                )
                val saved = try {
                    repository.saveMyDetails(requested)
                } catch (writeError: Exception) {
                    if (writeError is CancellationException) throw writeError
                    // A write can commit while its HTTP response is lost. Read
                    // back the owner's row before showing a false save failure.
                    val persisted = try {
                        repository.getMyDetails()
                    } catch (readError: Exception) {
                        if (readError is CancellationException) throw readError
                        throw writeError
                    }
                    if (persisted != requested) throw writeError
                    persisted
                }
                contactPhone = saved.contactPhone
                telebirrNumber = saved.telebirrNumber
                cbeAccountName = saved.cbeAccountName
                cbeAccountNumber = saved.cbeAccountNumber
                message = "Payment and contact details saved."
                isError = false
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                message = error.apiMessage("Could not save your payment details.")
                isError = true
            } finally {
                isSaving = false
            }
        }
    }
}
