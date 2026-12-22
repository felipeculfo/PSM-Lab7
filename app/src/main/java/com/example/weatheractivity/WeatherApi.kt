package com.example.weatheractivity

import android.util.Log
import androidx.annotation.StringRes
import kotlinx.serialization.SerialName
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

// ---------- model domenowy (bez zmian, używa go interfejs użytkownika) ----------

data class WeatherData(
    val city: String,
    val description: String,
    val temp: Double,
    val feelsLike: Double,
    val humidity: Int,
    val pressure: Int,
    val windSpeed: Double,
    val iconCode: String = ""
)

enum class WeatherError(@StringRes val messageRes: Int) {
    CITY_NOT_FOUND(R.string.error_city_not_found),   // HTTP 404
    NO_NETWORK(R.string.error_no_network),           // IOException
    API_KEY(R.string.error_api_key),                 // HTTP 401
    UNEXPECTED(R.string.error_unexpected)            // inny kod albo zły kształt odpowiedzi
}

class WeatherException(val error: WeatherError) : Exception(error.name)

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Ready(
        val data: WeatherData,
        val isRefreshing: Boolean = false,
        val refreshError: WeatherError? = null
    ) : WeatherUiState
    data class Failed(val error: WeatherError) : WeatherUiState
}

/** null = kod poprawny (2xx). */
fun errorForHttpCode(code: Int): WeatherError? = when {
    code == 404 -> WeatherError.CITY_NOT_FOUND
    code == 401 -> WeatherError.API_KEY
    code !in 200..299 -> WeatherError.UNEXPECTED
    else -> null
}

/** null, gdy serwer nie podał kodu ikony. */
fun iconUrl(code: String, scale: String = "4x"): String? =
    if (code.isBlank()) null
    else "https://openweathermap.org/img/wn/$code@$scale.png"


/** Rozmiar ikony w dp z szerokości ekranu: 25%, ale w granicach 64..128. */
fun iconSizeDp(screenWidthDp: Int): Int = (screenWidthDp * 0.25).toInt().coerceIn(64, 128)

/** Wariant obrazka dobrany do liczby pikseli, które ikona zajmie (@2x ma 100 px, @4x 200 px). */
fun iconScaleFor(targetPx: Int): String = if (targetPx <= 150) "2x" else "4x"
// ---------- odpowiedź serwera: tylko potrzebne pola ----------

@Serializable
data class WeatherResponse(
    val weather: List<WeatherDescription>,
    val main: MainInfo,
    val wind: WindInfo,
    val name: String
)

@Serializable
data class WeatherDescription(
    val description: String,
    val icon: String = ""
)

@Serializable
data class MainInfo(
    val temp: Double,
    @SerialName("feels_like") val feelsLike: Double,
    val pressure: Int,
    val humidity: Int
)

@Serializable
data class WindInfo(val speed: Double)

fun WeatherResponse.toWeatherData() = WeatherData(
    city = name,
    description = weather.firstOrNull()?.description.orEmpty(),
    temp = main.temp,
    feelsLike = main.feelsLike,
    humidity = main.humidity,
    pressure = main.pressure,
    windSpeed = wind.speed,
    iconCode = weather.firstOrNull()?.icon.orEmpty()
)

// ---------- Retrofit ----------

interface WeatherService {
    @GET("data/2.5/weather")
    suspend fun getWeather(
        @Query("q") city: String,
        @Query("appid") apiKey: String,
        @Query("units") units: String,
        @Query("lang") lang: String
    ): WeatherResponse

    @GET("data/2.5/weather")
    suspend fun getWeatherByCoords(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("appid") apiKey: String,
        @Query("units") units: String,
        @Query("lang") lang: String
    ): WeatherResponse
}

val weatherJson = Json { ignoreUnknownKeys = true }

object WeatherClient {
    val service: WeatherService by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl("https://api.openweathermap.org/")   // https i ukośnik na końcu
            .client(client)
            .addConverterFactory(
                weatherJson.asConverterFactory("application/json; charset=UTF-8".toMediaType())
            )
            .build()
            .create(WeatherService::class.java)
    }
}

private val requestCounter = AtomicInteger(0)
private val lastRequestAtMs = AtomicLong(0L)
suspend fun fetchWeather(city: String): WeatherData {
    val n = requestCounter.incrementAndGet()
    val now = System.currentTimeMillis()
    val prev = lastRequestAtMs.getAndSet(now)
    val gap = if (prev == 0L) "first request" else "+${(now - prev) / 1000}s since previous"
    Log.d("WeatherDemo", "HTTP REQUEST #$n city=$city ($gap)")

    val lang = if (Locale.getDefault().language == "pl") "pl" else "en"
    try {
        val response = WeatherClient.service.getWeather(
            city = city.trim(),
            apiKey = BuildConfig.OPENWEATHER_API_KEY,
            units = "metric",
            lang = lang
        )
        return response.toWeatherData()
    } catch (e: HttpException) {
        Log.d("Weather", "HTTP ${e.code()}")
        throw WeatherException(errorForHttpCode(e.code()) ?: WeatherError.UNEXPECTED)
    } catch (e: IOException) {
        Log.d("Weather", "IOException: ${e.javaClass.simpleName}")
        throw WeatherException(WeatherError.NO_NETWORK)
    } catch (e: SerializationException) {
        Log.d("Weather", "SerializationException: ${e.message}")
        throw WeatherException(WeatherError.UNEXPECTED)
    }
}

suspend fun fetchCityForLocation(lat: Double, lon: Double): String {
    val lang = if (Locale.getDefault().language == "pl") "pl" else "en"
    try {
        return WeatherClient.service.getWeatherByCoords(
            lat = lat,
            lon = lon,
            apiKey = BuildConfig.OPENWEATHER_API_KEY,
            units = "metric",
            lang = lang
        ).name
    } catch (e: HttpException) {
        throw WeatherException(errorForHttpCode(e.code()) ?: WeatherError.UNEXPECTED)
    } catch (e: IOException) {
        throw WeatherException(WeatherError.NO_NETWORK)
    } catch (e: SerializationException) {
        throw WeatherException(WeatherError.UNEXPECTED)
    }
}
suspend fun fetchWeatherByCoords(lat: Double, lon: Double): WeatherData {
    val n = requestCounter.incrementAndGet()
    val now = System.currentTimeMillis()
    val prev = lastRequestAtMs.getAndSet(now)
    val gap = if (prev == 0L) "first request" else "+${(now - prev) / 1000}s since previous"
    Log.d("WeatherDemo", "HTTP REQUEST #$n lat=$lat lon=$lon ($gap)")

    val lang = if (Locale.getDefault().language == "pl") "pl" else "en"
    try {
        val response = WeatherClient.service.getWeatherByCoords(
            lat = lat,
            lon = lon,
            apiKey = BuildConfig.OPENWEATHER_API_KEY,
            units = "metric",
            lang = lang
        )
        return response.toWeatherData()
    } catch (e: HttpException) {
        Log.d("Weather", "HTTP ${e.code()}")
        throw WeatherException(errorForHttpCode(e.code()) ?: WeatherError.UNEXPECTED)
    } catch (e: IOException) {
        Log.d("Weather", "IOException: ${e.javaClass.simpleName}")
        throw WeatherException(WeatherError.NO_NETWORK)
    } catch (e: SerializationException) {
        Log.d("Weather", "SerializationException: ${e.message}")
        throw WeatherException(WeatherError.UNEXPECTED)
    }
}