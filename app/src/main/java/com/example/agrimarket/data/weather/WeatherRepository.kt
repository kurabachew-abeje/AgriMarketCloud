package com.example.agrimarket.data.weather

class WeatherRepository(
    private val geocodingApi: GeocodingApi,
    private val forecastApi: ForecastApi
) {
    suspend fun searchLocations(query: String): List<WeatherPlace> {
        val normalizedQuery = query.trim()
            .replace(Regex("(?:,\\s*|\\s+)(?:Ethiopia|ET)$", RegexOption.IGNORE_CASE), "")
            .trim()
        if (normalizedQuery.length < 2) return emptyList()
        return geocodingApi.search(normalizedQuery).results
            .filter { it.name.isNotBlank() && it.latitude.isFinite() && it.longitude.isFinite() }
            .map(GeocodingResult::toWeatherPlace)
    }

    suspend fun forecast(place: WeatherPlace): WeatherSnapshot {
        val response = forecastApi.forecast(place.latitude, place.longitude)
        val currentResponse = requireNotNull(response.current) { "Current weather is unavailable." }
        val dailyResponse = requireNotNull(response.daily) { "The daily forecast is unavailable." }
        val current = CurrentWeather(
            temperatureC = requireNotNull(currentResponse.temperatureC) { "Current temperature is unavailable." },
            humidityPercent = currentResponse.humidityPercent,
            apparentTemperatureC = currentResponse.apparentTemperatureC,
            isDay = currentResponse.isDay == 1,
            precipitationMm = currentResponse.precipitation,
            weatherCode = currentResponse.weatherCode ?: 0,
            windSpeedKmh = currentResponse.windSpeedKmh
        )
        val days = dailyResponse.time.indices.mapNotNull { index ->
            val maximum = dailyResponse.maximumTemperaturesC.getOrNull(index) ?: return@mapNotNull null
            val minimum = dailyResponse.minimumTemperaturesC.getOrNull(index) ?: return@mapNotNull null
            DailyWeather(
                date = dailyResponse.time[index],
                weatherCode = dailyResponse.weatherCodes.getOrNull(index) ?: 0,
                maximumC = maximum,
                minimumC = minimum,
                precipitationProbability = dailyResponse.precipitationProbabilityMax.getOrNull(index)
            )
        }
        return WeatherSnapshot(current, days, response.timezone.ifBlank { place.timezone })
    }
}
