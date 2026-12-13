package com.example.agrimarket.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.ExpertConsultation
import com.example.agrimarket.data.remote.ContactRecipient
import com.example.agrimarket.data.remote.apiMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ExpertConsultationUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSubmittingQuestion: Boolean = false,
    val processingConsultationId: String? = null,
    val consultations: List<ExpertConsultation> = emptyList(),
    val activeExperts: List<ContactRecipient> = emptyList(),
    val isLoadingExperts: Boolean = false,
    val expertsError: String? = null,
    val expertId: String? = null,
    val error: String? = null,
    val message: String? = null
) {
    val openQueue: List<ExpertConsultation>
        get() = consultations.filter { it.status == "open" && it.expertId == null }

    val myConsultations: List<ExpertConsultation>
        get() = consultations.filter { it.expertId == expertId && it.status in setOf("open", "answered") }

    val requestedConsultations: List<ExpertConsultation>
        get() = consultations.filter { it.requesterId == expertId }.sortedByDescending { it.createdAt }

    val closedConsultations: List<ExpertConsultation>
        get() = consultations.filter { it.expertId == expertId && it.status == "closed" }
}

class ExpertConsultationViewModel : ViewModel() {
    private val repository = AppContainer.expertConsultationRepository
    private val _state = MutableStateFlow(ExpertConsultationUiState())
    val state: StateFlow<ExpertConsultationUiState> = _state.asStateFlow()
    private var accountInitialized = false
    private var activeJob: Job? = null
    private var expertDirectoryJob: Job? = null

    fun onAccountChanged(userId: String?) {
        if (accountInitialized && _state.value.expertId == userId) return
        accountInitialized = true
        activeJob?.cancel()
        activeJob = null
        expertDirectoryJob?.cancel()
        expertDirectoryJob = null
        _state.value = ExpertConsultationUiState(expertId = userId)
        if (userId != null) refresh(isInitial = true)
    }

    fun load() {
        if (_state.value.isLoading || _state.value.isRefreshing) return
        refresh(isInitial = _state.value.consultations.isEmpty())
    }

    fun refresh() {
        if (_state.value.isLoading || _state.value.isRefreshing || _state.value.processingConsultationId != null) return
        refresh(isInitial = false)
    }

    fun loadExperts() {
        if (_state.value.isLoadingExperts) return
        expertDirectoryJob?.cancel()
        _state.value = _state.value.copy(isLoadingExperts = true, expertsError = null)
        expertDirectoryJob = viewModelScope.launch {
            try {
                val experts = repository.activeExperts()
                _state.value = _state.value.copy(activeExperts = experts, isLoadingExperts = false, expertsError = null)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _state.value = _state.value.copy(
                    isLoadingExperts = false,
                    expertsError = exception.apiMessage("Could not load active Expert accounts. Check your connection and retry.")
                )
            }
        }
    }

    fun claim(consultationId: String) = performAction(consultationId, "Question claimed") {
        repository.claim(consultationId)
    }

    fun answer(consultationId: String, answer: String) {
        val cleanAnswer = answer.trim()
        if (cleanAnswer.isBlank()) {
            _state.value = _state.value.copy(error = "Write an answer before sending.", message = null)
            return
        }
        if (cleanAnswer.length > MAX_ANSWER_LENGTH) {
            _state.value = _state.value.copy(error = "Keep the answer under $MAX_ANSWER_LENGTH characters.", message = null)
            return
        }
        performAction(consultationId, "Your answer was sent") {
            repository.answer(consultationId, cleanAnswer)
        }
    }

    fun close(consultationId: String) = performAction(consultationId, "Consultation closed") {
        repository.close(consultationId)
    }

    fun submitQuestion(topic: String, question: String, expertId: String) {
        if (_state.value.isSubmittingQuestion || _state.value.processingConsultationId != null) return
        val cleanTopic = topic.trim()
        val cleanQuestion = question.trim()
        val cleanExpertId = expertId.trim()
        val selectedExpert = _state.value.activeExperts.firstOrNull { it.id == cleanExpertId }
        val validationMessage = when {
            cleanTopic.isBlank() -> "Add a short topic for your question."
            cleanTopic.length > 120 -> "Keep the topic under 120 characters."
            cleanQuestion.isBlank() -> "Write the question you need help with."
            cleanQuestion.length > MAX_ANSWER_LENGTH -> "Keep the question under $MAX_ANSWER_LENGTH characters."
            selectedExpert == null -> "Choose an active Expert before sending your question."
            else -> null
        }
        if (validationMessage != null) {
            _state.value = _state.value.copy(error = validationMessage, message = null)
            return
        }

        _state.value = _state.value.copy(isSubmittingQuestion = true, error = null, message = null)
        activeJob = viewModelScope.launch {
            try {
                repository.submitQuestion(cleanTopic, cleanQuestion, cleanExpertId)
                _state.value = _state.value.copy(
                    isSubmittingQuestion = false,
                    message = "Your question was sent to ${selectedExpert?.displayName?.ifBlank { "the selected Expert" } ?: "the selected Expert"}.",
                    error = null
                )
                refreshAfterSuccessfulAction()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _state.value = _state.value.copy(
                    isSubmittingQuestion = false,
                    error = exception.apiMessage("Could not send your question. Check your connection and try again."),
                    message = null
                )
            }
        }
    }

    fun clearFeedback() {
        _state.value = _state.value.copy(error = null, message = null)
    }

    private fun refresh(isInitial: Boolean) {
        _state.value = _state.value.copy(
            isLoading = isInitial,
            isRefreshing = !isInitial,
            error = null,
            message = null
        )
        activeJob = viewModelScope.launch {
            try {
                val expertId = repository.currentUserId()
                val consultations = repository.getVisibleConsultations()
                _state.value = _state.value.copy(
                    isLoading = false,
                    isRefreshing = false,
                    consultations = consultations,
                    expertId = expertId,
                    error = null
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    isRefreshing = false,
                    error = exception.apiMessage("Could not load Expert questions. Check your connection and try again."),
                    message = null
                )
            }
        }
    }

    private fun performAction(consultationId: String, successMessage: String, action: suspend () -> Unit) {
        if (_state.value.processingConsultationId != null) return
        _state.value = _state.value.copy(processingConsultationId = consultationId, error = null, message = null)
        activeJob = viewModelScope.launch {
            try {
                action()
                _state.value = _state.value.copy(
                    processingConsultationId = null,
                    message = successMessage,
                    error = null
                )
                refreshAfterSuccessfulAction()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _state.value = _state.value.copy(
                    processingConsultationId = null,
                    error = exception.apiMessage("Could not update this consultation. Refresh and try again."),
                    message = null
                )
            }
        }
    }

    private suspend fun refreshAfterSuccessfulAction() {
        try {
            val consultations = repository.getVisibleConsultations()
            val expertId = repository.currentUserId()
            _state.value = _state.value.copy(consultations = consultations, expertId = expertId)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            _state.value = _state.value.copy(
                error = "The action succeeded, but the latest consultation list could not refresh. Tap Refresh to reload it."
            )
        }
    }

    private companion object {
        const val MAX_ANSWER_LENGTH = 4000
    }
}
