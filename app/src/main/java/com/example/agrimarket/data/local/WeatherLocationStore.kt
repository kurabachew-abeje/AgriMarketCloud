package com.example.agrimarket.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.agrimarket.data.weather.WeatherPlace
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.weatherDataStore by preferencesDataStore(name = "agrimarket_weather")

class WeatherLocationStore(context: Context) {
    private val dataStore = context.applicationContext.weatherDataStore
    private val nameKey = stringPreferencesKey("location_name")
    private val countryKey = stringPreferencesKey("location_country")
    private val admin1Key = stringPreferencesKey("location_admin1")
    private val latitudeKey = stringPreferencesKey("location_latitude")
    private val longitudeKey = stringPreferencesKey("location_longitude")
    private val timezoneKey = stringPreferencesKey("location_timezone")

    val lastLocation: Flow<WeatherPlace?> = dataStore.data.map { preferences ->
        val name = preferences[nameKey] ?: return@map null
        val latitude = preferences[latitudeKey]?.toDoubleOrNull() ?: return@map null
        val longitude = preferences[longitudeKey]?.toDoubleOrNull() ?: return@map null
        WeatherPlace(
            name = name,
            country = preferences[countryKey].orEmpty(),
            admin1 = preferences[admin1Key].orEmpty(),
            latitude = latitude,
            longitude = longitude,
            timezone = preferences[timezoneKey].orEmpty()
        )
    }

    suspend fun save(place: WeatherPlace) {
        dataStore.edit { preferences ->
            preferences[nameKey] = place.name
            preferences[countryKey] = place.country
            preferences[admin1Key] = place.admin1
            preferences[latitudeKey] = place.latitude.toString()
            preferences[longitudeKey] = place.longitude.toString()
            preferences[timezoneKey] = place.timezone
        }
    }
}
