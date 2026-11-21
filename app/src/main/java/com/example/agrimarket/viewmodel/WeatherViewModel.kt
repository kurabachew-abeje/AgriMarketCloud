package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.R
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.weather.WeatherPlace
import com.example.agrimarket.data.weather.WeatherSnapshot
import com.example.agrimarket.data.weather.defaultWeatherPlace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class WeatherUiState(
    val selectedPlace: WeatherPlace = defaultWeatherPlace,
    val snapshot: WeatherSnapshot? = null,
    val searchQuery: String = "",
    val searchResults: List<WeatherPlace> = emptyList(),
    val hasSearched: Boolean = false,
    val isLoading: Boolean = true,
    val isSearching: Boolean = false,
    val errorMessage: String? = null,
    val searchErrorMessage: String? = null
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppContainer.weatherRepository
    private val locationStore = AppContainer.weatherLocationStore
    private val _uiState = MutableStateFlow(WeatherUiState())
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private var forecastJob: Job? = null
    private var searchJob: Job? = null

    init {
        forecastJob = viewModelScope.launch {
            val savedPlace = try {
                locationStore.lastLocation.firstOrNull()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            } ?: defaultWeatherPlace
            _uiState.value = _uiState.value.copy(selectedPlace = savedPlace)
            loadForecast(savedPlace)
        }
    }

    fun updateSearchQuery(query: String) {
        searchJob?.cancel()
        _uiState.value = _uiState.value.copy(
            searchQuery = query,
            searchResults = emptyList(),
            hasSearched = false,
            isSearching = false,
            searchErrorMessage = null
        )

        val normalizedQuery = query.trim()
        if (normalizedQuery.length >= 2) {
            searchJob = viewModelScope.launch {
                delay(350)
                loadLocationSuggestions(normalizedQuery)
            }
        }
    }

    fun searchLocations() {
        val query = _uiState.value.searchQuery.trim()
        searchJob?.cancel()
        if (query.length < 2) {
            _uiState.value = _uiState.value.copy(
                searchResults = emptyList(),
                hasSearched = true,
                isSearching = false,
                searchErrorMessage = getApplication<Application>().getString(R.string.weather_search_short)
            )
            return
        }

        searchJob = viewModelScope.launch { loadLocationSuggestions(query) }
    }

    private suspend fun loadLocationSuggestions(query: String) {
        _uiState.value = _uiState.value.copy(
            isSearching = true,
            hasSearched = true,
            searchResults = emptyList(),
            searchErrorMessage = null
        )
        try {
            val locations = repository.searchLocations(query)
            if (_uiState.value.searchQuery.trim() != query) return
            _uiState.value = _uiState.value.copy(
                isSearching = false,
                searchResults = locations
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            if (_uiState.value.searchQuery.trim() != query) return
            _uiState.value = _uiState.value.copy(
                isSearching = false,
                searchErrorMessage = getApplication<Application>().getString(weatherErrorString(exception))
            )
        }
    }

    fun selectLocation(place: WeatherPlace) {
        searchJob?.cancel()
        forecastJob?.cancel()
        _uiState.value = _uiState.value.copy(
            selectedPlace = place,
            snapshot = null,
            searchQuery = "",
            searchResults = emptyList(),
            hasSearched = false,
            isSearching = false,
            searchErrorMessage = null
        )
        forecastJob = viewModelScope.launch {
            try {
                locationStore.save(place)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // The selected location still works for this session if local storage is unavailable.
            }
            loadForecast(place)
        }
    }

    fun refresh() {
        forecastJob?.cancel()
        val place = _uiState.value.selectedPlace
        forecastJob = viewModelScope.launch { loadForecast(place) }
    }

    private suspend fun loadForecast(place: WeatherPlace) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        try {
            val snapshot = repository.forecast(place)
            _uiState.value = _uiState.value.copy(isLoading = false, snapshot = snapshot)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                errorMessage = getApplication<Application>().getString(weatherErrorString(exception))
            )
        }
    }

    private fun weatherErrorString(exception: Exception): Int = when (exception) {
        is IOException -> R.string.weather_network_error
        is HttpException -> R.string.weather_service_error
        else -> R.string.weather_generic_error
    }
}
