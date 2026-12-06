package com.example.agrimarket.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.R
import com.example.agrimarket.data.weather.DailyWeather
import com.example.agrimarket.data.weather.WeatherPlace
import com.example.agrimarket.data.weather.WeatherSnapshot
import com.example.agrimarket.viewmodel.WeatherUiState
import com.example.agrimarket.viewmodel.WeatherViewModel
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
fun WeatherScreen(onBack: () -> Unit = {}, viewModel: WeatherViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            WeatherHeader(
                place = state.selectedPlace,
                isLoading = state.isLoading,
                onBack = onBack,
                onRefresh = viewModel::refresh
            )
        }
        item {
            WeatherSearchCard(
                query = state.searchQuery,
                onQueryChange = viewModel::updateSearchQuery,
                onSearch = viewModel::searchLocations
            )
        }
        if (state.isSearching) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        state.searchErrorMessage?.let { message ->
            item { WeatherMessageCard(message, isError = true) }
        }
        if (state.hasSearched && !state.isSearching && state.searchResults.isEmpty() && state.searchErrorMessage == null) {
            item { WeatherMessageCard(stringResource(R.string.weather_no_locations), isError = false) }
        }
        if (state.searchResults.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.weather_suggestions),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(state.searchResults, key = { "${it.name}-${it.latitude}-${it.longitude}" }) { place ->
            WeatherLocationResult(place = place, onClick = { viewModel.selectLocation(place) })
        }
        state.errorMessage?.let { message ->
            item {
                WeatherErrorCard(message = message, onRetry = viewModel::refresh)
            }
        }
        if (state.isLoading && state.snapshot == null) {
            item { WeatherLoadingCard() }
        }
        state.snapshot?.let { snapshot ->
            item { CurrentWeatherCard(snapshot = snapshot, place = state.selectedPlace) }
            item { WeatherMetrics(snapshot = snapshot) }
            item { FiveDayForecast(snapshot = snapshot) }
            item { WeatherAttribution() }
        }
    }
}

@Composable
private fun WeatherHeader(place: WeatherPlace, isLoading: Boolean, onBack: () -> Unit, onRefresh: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.padding(12.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stringResource(R.string.weather_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.weather_subtitle), style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.weather_refresh))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (place.displayArea.isNotBlank()) {
                        Text(place.displayArea, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherSearchCard(query: String, onQueryChange: (String) -> Unit, onSearch: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.weather_choose_location), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.weather_search_label)) },
                placeholder = { Text(stringResource(R.string.weather_search_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() })
            )
            Text(
                stringResource(R.string.weather_search_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onSearch, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.weather_search_button))
            }
            Text(stringResource(R.string.weather_location_privacy), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeatherLocationResult(place: WeatherPlace, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface) {
                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.padding(10.dp),
                    tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(place.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(place.displayArea, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CurrentWeatherCard(snapshot: WeatherSnapshot, place: WeatherPlace) {
    val current = snapshot.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)) {
                Icon(
                    imageVector = weatherIcon(current.weatherCode),
                    contentDescription = null,
                    modifier = Modifier.padding(17.dp).size(42.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(stringResource(R.string.weather_current_conditions), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(place.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(conditionResource(current.weatherCode)), style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                stringResource(R.string.weather_temperature_format, current.temperatureC),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun WeatherMetrics(snapshot: WeatherSnapshot) {
    val current = snapshot.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WeatherMetricCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Thermostat,
                label = stringResource(R.string.weather_feels_like),
                value = current.apparentTemperatureC?.let { stringResource(R.string.weather_temperature_format, it) } ?: "—"
            )
            WeatherMetricCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.WaterDrop,
                label = stringResource(R.string.weather_humidity),
                value = current.humidityPercent?.let { stringResource(R.string.weather_percent_format, it) } ?: "—"
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WeatherMetricCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Air,
                label = stringResource(R.string.weather_wind),
                value = current.windSpeedKmh?.let { stringResource(R.string.weather_speed_format, it) } ?: "—"
            )
            WeatherMetricCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Umbrella,
                label = stringResource(R.string.weather_precipitation),
                value = current.precipitationMm?.let { stringResource(R.string.weather_rain_amount_format, it) } ?: "—"
            )
        }
    }
}

@Composable
private fun WeatherMetricCard(modifier: Modifier, icon: ImageVector, label: String, value: String) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun FiveDayForecast(snapshot: WeatherSnapshot) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.weather_five_day_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            snapshot.days.forEachIndexed { index, day ->
                if (index > 0) androidx.compose.material3.HorizontalDivider()
                DailyWeatherRow(day)
            }
            if (snapshot.days.isEmpty()) {
                Text(stringResource(R.string.weather_forecast_unavailable), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DailyWeatherRow(day: DailyWeather) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(dateLabel(day.date), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold)
        Icon(weatherIcon(day.weatherCode), contentDescription = null, modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(conditionResource(day.weatherCode)), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            day.precipitationProbability?.let {
                Text(stringResource(R.string.weather_rain_chance, it), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
        Text(
            stringResource(R.string.weather_high_low_format, day.maximumC, day.minimumC),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun WeatherErrorCard(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
            Button(onClick = onRetry) { Text(stringResource(R.string.weather_retry)) }
        }
    }
}

@Composable
private fun WeatherMessageCard(message: String, isError: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Text(message, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun WeatherLoadingCard() {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.weather_loading), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun WeatherAttribution() {
    val uriHandler = LocalUriHandler.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.weather_attribution), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { uriHandler.openUri("https://open-meteo.com/") }) {
            Text(stringResource(R.string.weather_attribution_link), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@StringRes
private fun conditionResource(code: Int): Int = when (code) {
    0 -> R.string.weather_condition_clear
    1, 2 -> R.string.weather_condition_partly_cloudy
    3 -> R.string.weather_condition_cloudy
    45, 48 -> R.string.weather_condition_fog
    51, 53, 55, 56, 57 -> R.string.weather_condition_drizzle
    61, 63, 65, 66, 67, 80, 81, 82 -> R.string.weather_condition_rain
    71, 73, 75, 77, 85, 86 -> R.string.weather_condition_snow
    95, 96, 99 -> R.string.weather_condition_thunderstorm
    else -> R.string.weather_condition_unknown
}

private fun weatherIcon(code: Int): ImageVector = when (code) {
    0 -> Icons.Default.WbSunny
    1, 2 -> Icons.Default.WbCloudy
    3, 45, 48 -> Icons.Default.Cloud
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Default.Umbrella
    71, 73, 75, 77, 85, 86 -> Icons.Default.AcUnit
    95, 96, 99 -> Icons.Default.Thunderstorm
    else -> Icons.Default.Cloud
}

private fun dateLabel(value: String): String {
    val utc = TimeZone.getTimeZone("UTC")
    val date = runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }.parse(value)
    }.getOrNull() ?: return value
    return SimpleDateFormat("EEE", Locale.getDefault()).apply { timeZone = utc }.format(date)
}
