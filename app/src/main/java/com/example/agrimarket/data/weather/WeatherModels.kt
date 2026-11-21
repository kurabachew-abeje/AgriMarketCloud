package com.example.agrimarket.data.weather

import com.google.gson.annotations.SerializedName

data class WeatherPlace(
    val name: String,
    val country: String = "",
    val admin1: String = "",
    val latitude: Double,
    val longitude: Double,
    val timezone: String = ""
) {
    val displayArea: String
        get() = listOf(admin1, country).filter(String::isNotBlank).distinct().joinToString(", ")
}

val defaultWeatherPlace = WeatherPlace(
    name = "Addis Ababa",
    country = "Ethiopia",
    latitude = 8.9806,
    longitude = 38.7578,
    timezone = "Africa/Addis_Ababa"
)

data class GeocodingResponse(
    @SerializedName("results") val results: List<GeocodingResult> = emptyList()
)

data class GeocodingResult(
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val country: String = "",
    @SerializedName("country_code") val countryCode: String = "",
    val admin1: String = "",
    val timezone: String = ""
) {
    fun toWeatherPlace(): WeatherPlace {
        val resolvedCountry = country.ifBlank {
            if (countryCode.equals("ET", ignoreCase = true)) "Ethiopia" else countryCode
        }
        return WeatherPlace(name, resolvedCountry, admin1, latitude, longitude, timezone)
    }
}

data class WeatherForecastResponse(
    @SerializedName("current") val current: CurrentWeatherResponse? = null,
    @SerializedName("daily") val daily: DailyWeatherResponse? = null,
    val timezone: String = ""
)

data class CurrentWeatherResponse(
    val time: String = "",
    @SerializedName("temperature_2m") val temperatureC: Double? = null,
    @SerializedName("relative_humidity_2m") val humidityPercent: Int? = null,
    @SerializedName("apparent_temperature") val apparentTemperatureC: Double? = null,
    @SerializedName("is_day") val isDay: Int? = null,
    val precipitation: Double? = null,
    @SerializedName("weather_code") val weatherCode: Int? = null,
    @SerializedName("wind_speed_10m") val windSpeedKmh: Double? = null
)

data class DailyWeatherResponse(
    val time: List<String> = emptyList(),
    @SerializedName("weather_code") val weatherCodes: List<Int?> = emptyList(),
    @SerializedName("temperature_2m_max") val maximumTemperaturesC: List<Double?> = emptyList(),
    @SerializedName("temperature_2m_min") val minimumTemperaturesC: List<Double?> = emptyList(),
    @SerializedName("precipitation_probability_max") val precipitationProbabilityMax: List<Int?> = emptyList()
)

data class CurrentWeather(
    val temperatureC: Double,
    val humidityPercent: Int?,
    val apparentTemperatureC: Double?,
    val isDay: Boolean,
    val precipitationMm: Double?,
    val weatherCode: Int,
    val windSpeedKmh: Double?
)

data class DailyWeather(
    val date: String,
    val weatherCode: Int,
    val maximumC: Double,
    val minimumC: Double,
    val precipitationProbability: Int?
)

data class WeatherSnapshot(
    val current: CurrentWeather,
    val days: List<DailyWeather>,
    val timezone: String
)
