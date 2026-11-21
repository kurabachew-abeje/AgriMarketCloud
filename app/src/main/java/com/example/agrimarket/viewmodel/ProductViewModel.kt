package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.R
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.Product
import com.example.agrimarket.data.remote.Category
import com.example.agrimarket.data.remote.apiMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProductUiState(
    val isLoading: Boolean = false,
    val products: List<Product> = emptyList(),
    val categories: List<Category> = emptyList(),
    val message: String? = null,
    val isError: Boolean = false
)

class ProductViewModel(application: Application) : AndroidViewModel(application) {
    private val supabaseProducts = AppContainer.supabaseProductRepository
    private val supabaseCategories = AppContainer.supabaseCategoryRepository
    private val _uiState = MutableStateFlow(ProductUiState())
    val uiState: StateFlow<ProductUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    fun loadCategories() {
        viewModelScope.launch {
            runCatching { supabaseCategories.getCategories() }
                .onSuccess { categories -> _uiState.value = _uiState.value.copy(categories = categories) }
        }
    }

    fun loadProducts(search: String = "", category: String? = null) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (search.length >= 2) delay(250)
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            try {
                val products = supabaseProducts.getPublishedProducts(search, category)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    products = products,
                    message = null,
                    isError = false
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.product_load_error)),
                    isError = true
                )
            }
        }
    }
}
