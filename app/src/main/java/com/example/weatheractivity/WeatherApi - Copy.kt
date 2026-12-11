//package com.example.weatheractivity
//
//import android.util.Log
//import androidx.annotation.StringRes
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.withContext
//import org.json.JSONException
//import org.json.JSONObject
//import java.io.IOException
//import java.net.HttpURLConnection
//import java.net.URL
//import java.net.URLEncoder
//import java.util.Locale
//
//data class WeatherData(
//    val city: String,
//    val description: String,
//    val temp: Double,
//    val feelsLike: Double,
//    val humidity: Int,
//    val pressure: Int,
//    val windSpeed: Double
//)
//
///** Co mogło pójść nie tak. Jeden przypadek = jeden komunikat. */
//enum class WeatherError(@StringRes val messageRes: Int) {
//    CITY_NOT_FOUND(R.string.error_city_not_found),   // HTTP 404
//    NO_NETWORK(R.string.error_no_network),           // IOException (brak sieci, timeout)
//    API_KEY(R.string.error_api_key),                 // HTTP 401
//    UNEXPECTED(R.string.error_unexpected)            // inny kod albo zły kształt JSON-a
//}
//
//class WeatherException(val error: WeatherError) : Exception(error.name)
//
//sealed interface WeatherUiState {
//    data object Loading : WeatherUiState
//    data class Ready(val data: WeatherData) : WeatherUiState
//    data class Failed(val error: WeatherError) : WeatherUiState
//}
//
///** null = kod poprawny (2xx). */
//fun errorForHttpCode(code: Int): WeatherError? = when {
//    code == 404 -> WeatherError.CITY_NOT_FOUND
//    code == 401 -> WeatherError.API_KEY
//    code !in 200..299 -> WeatherError.UNEXPECTED
//    else -> null
//}
//
//fun buildWeatherUrl(city: String): String {
//    val q = URLEncoder.encode(city.trim(), "UTF-8")
//    val lang = if (Locale.getDefault().language == "pl") "pl" else "en"
//    return "https://api.openweathermap.org/data/2.5/weather" +
//            "?q=$q&appid=${BuildConfig.OPENWEATHER_API_KEY}&units=metric&lang=$lang"
//}
//
//suspend fun fetchWeather(city: String): WeatherData = withContext(Dispatchers.IO) {
//    val conn = URL(buildWeatherUrl(city)).openConnection() as HttpURLConnection
//    try {
//        conn.requestMethod = "GET"
//        conn.connectTimeout = 10_000
//        conn.readTimeout = 10_000
//
//        val code = conn.responseCode
//        Log.d("Weather", "HTTP $code")
//        errorForHttpCode(code)?.let { throw WeatherException(it) }
//
//        val body = conn.inputStream.bufferedReader().use { it.readText() }
//        Log.d("Weather", body)
//        parseWeather(body)
//    } catch (e: WeatherException) {
//        throw e
//    } catch (e: IOException) {
//        Log.d("Weather", "IOException: ${e.javaClass.simpleName}")
//        throw WeatherException(WeatherError.NO_NETWORK)
//    } catch (e: JSONException) {
//        Log.d("Weather", "JSONException: ${e.message}")
//        throw WeatherException(WeatherError.UNEXPECTED)
//    } finally {
//        conn.disconnect()
//    }
//}
//
//fun parseWeather(json: String): WeatherData {
//    val root = JSONObject(json)
//    val main = root.getJSONObject("main")
//    val wind = root.getJSONObject("wind")
//    val weather = root.getJSONArray("weather").getJSONObject(0)
//    return WeatherData(
//        city = root.getString("name"),
//        description = weather.getString("description"),
//        temp = main.getDouble("temp"),
//        feelsLike = main.getDouble("feels_like"),
//        humidity = main.getInt("humidity"),
//        pressure = main.getInt("pressure"),
//        windSpeed = wind.getDouble("speed")
//    )
//}