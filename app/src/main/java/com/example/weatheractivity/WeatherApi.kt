package com.example.weatheractivity

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class WeatherData(
    val city: String,
    val description: String,
    val temp: Double,
    val feelsLike: Double,
    val humidity: Int,
    val pressure: Int,
    val windSpeed: Double
)

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Ready(val data: WeatherData) : WeatherUiState
    data class Failed(val message: String) : WeatherUiState
}

fun buildWeatherUrl(city: String): String {
    val q = URLEncoder.encode(city.trim(), "UTF-8") + ",pl"
    val lang = Locale.getDefault().language
    return "https://api.openweathermap.org/data/2.5/weather" +
            "?q=$q&appid=${BuildConfig.OPENWEATHER_API_KEY}&units=metric&lang=$lang"
}

suspend fun fetchWeatherJson(city: String): String = withContext(Dispatchers.IO) {
    val conn = URL(buildWeatherUrl(city)).openConnection() as HttpURLConnection
    try {
        conn.requestMethod = "GET"
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        Log.d("Weather", "HTTP $code: $body")
        body
    } finally {
        conn.disconnect()
    }
}

fun parseWeather(json: String): WeatherData {
    val root = JSONObject(json)
    val main = root.getJSONObject("main")
    val wind = root.getJSONObject("wind")
    val weather = root.getJSONArray("weather").getJSONObject(0)
    return WeatherData(
        city = root.getString("name"),
        description = weather.getString("description"),
        temp = main.getDouble("temp"),
        feelsLike = main.getDouble("feels_like"),
        humidity = main.getInt("humidity"),
        pressure = main.getInt("pressure"),
        windSpeed = wind.getDouble("speed")
    )
}