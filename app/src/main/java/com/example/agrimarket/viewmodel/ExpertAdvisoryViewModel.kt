package com.example.agrimarket.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.remote.AdvisoryArticle
import com.example.agrimarket.data.remote.apiMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ExpertAdvisoryUiState(
    val articles: List<AdvisoryArticle> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

class ExpertAdvisoryViewModel : ViewModel() {
    private val repository = AppContainer.supabaseAdvisoryRepository
    private val _state = MutableStateFlow(ExpertAdvisoryUiState())
    val state: StateFlow<ExpertAdvisoryUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null, message = null)
            try {
                _state.value = _state.value.copy(articles = repository.getMyAdvisories())
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _state.value = _state.value.copy(
                    error = exception.apiMessage("Couldn't load your articles. Check your connection and try again.")
                )
            } finally {
                _state.value = _state.value.copy(isLoading = false)
            }
        }
    }

    fun save(id: String?, title: String, body: String, category: String) = viewModelScope.launch {
        if (_state.value.isSaving) return@launch
        _state.value = _state.value.copy(isSaving = true, error = null, message = null)
        try {
            val savedArticle = repository.saveAdvisory(id, title, body, category)
            val articles = (_state.value.articles.filterNot { it.id == savedArticle.id } + savedArticle)
                .sortedByDescending { it.date }
            _state.value = _state.value.copy(
                articles = articles,
                message = if (id == null) "Article published for the community." else "Article changes saved."
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            _state.value = _state.value.copy(
                error = exception.apiMessage("Couldn't save the article. Check your connection and try again.")
            )
        } finally {
            _state.value = _state.value.copy(isSaving = false)
        }
    }

    fun delete(id: String) = viewModelScope.launch {
        if (_state.value.isSaving) return@launch
        _state.value = _state.value.copy(isSaving = true, error = null, message = null)
        try {
            repository.deleteAdvisory(id)
            val articles = _state.value.articles.filterNot { it.id == id }
            _state.value = _state.value.copy(articles = articles, message = "Article deleted.")
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            _state.value = _state.value.copy(
                error = exception.apiMessage("Couldn't delete the article. Try again.")
            )
        } finally {
            _state.value = _state.value.copy(isSaving = false)
        }
    }

    fun clearFeedback() {
        _state.value = _state.value.copy(error = null, message = null)
    }
}
