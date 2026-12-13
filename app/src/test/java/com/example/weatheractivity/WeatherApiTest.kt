package com.example.weatheractivity

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Properties
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString

class WeatherApiTest {

    private val sampleJson = """
        {
          "weather": [ { "main": "Clouds", "description": "zachmurzenie małe" } ],
          "main": { "temp": 17.2, "feels_like": 16.8, "pressure": 1013, "humidity": 62 },
          "wind": { "speed": 3.6, "deg": 240 },
          "name": "Tarnów",
          "cod": 200
        }
    """.trimIndent()

    @Test
    fun response_deserializesFromSampleJson() {
        val r = weatherJson.decodeFromString<WeatherResponse>(sampleJson).toWeatherData()
        assertEquals("Tarnów", r.city)
        assertEquals("zachmurzenie małe", r.description)
        assertEquals(17.2, r.temp, 0.001)
        assertEquals(62, r.humidity)
        assertEquals(1013, r.pressure)
        assertEquals(3.6, r.windSpeed, 0.001)
    }

    @Test
    fun response_ignoresUnknownKeys() {
        // sampleJson zawiera pola, których nie opisaliśmy: "cod", "weather.main", "wind.deg"
        weatherJson.decodeFromString<WeatherResponse>(sampleJson)   // nie może rzucić wyjątku
    }

    @Test
    fun response_missingField_throwsSerializationException() {
        try {
            weatherJson.decodeFromString<WeatherResponse>("""{"cod":"404","message":"city not found"}""")
            fail("Oczekiwano SerializationException")
        } catch (_: SerializationException) {
            // ok
        }
    }

    @Test
    fun iconUrl_buildsHttpsUrl() {
        assertEquals("https://openweathermap.org/img/wn/04n@4x.png", iconUrl("04n"))
    }

    @Test
    fun iconUrl_blankCode_isNull() {
        assertNull(iconUrl(""))
    }

    @Test
    fun response_readsIconCode() {
        val json = """
        {"weather":[{"description":"zachmurzenie duże","icon":"04n"}],
         "main":{"temp":-0.2,"feels_like":-3.4,"pressure":1036,"humidity":94},
         "wind":{"speed":2.68},"name":"Tarnów"}
    """.trimIndent()
        assertEquals("04n", weatherJson.decodeFromString<WeatherResponse>(json).toWeatherData().iconCode)
    }

    @Test
    fun iconSizeDp_scalesWithScreenWidth_withinBounds() {
        assertEquals(90, iconSizeDp(360))    // 25% z 360
        assertEquals(64, iconSizeDp(200))    // dolna granica
        assertEquals(128, iconSizeDp(800))   // górna granica
    }

    @Test
    fun iconScaleFor_choosesVariantByPixels() {
        assertEquals("2x", iconScaleFor(100))
        assertEquals("2x", iconScaleFor(150))
        assertEquals("4x", iconScaleFor(151))
        assertEquals("4x", iconScaleFor(264))
    }
    // ---------- Zadanie 1 ----------

//    @Test
//    fun parseWeather_readsAllFieldsFromCorrectLevels() {
//        val d = parseWeather(sampleJson)
//        assertEquals("Tarnów", d.city)
//        assertEquals("zachmurzenie małe", d.description)   // element tablicy
//        assertEquals(17.2, d.temp, 0.001)
//        assertEquals(16.8, d.feelsLike, 0.001)
//        assertEquals(1013, d.pressure)
//        assertEquals(62, d.humidity)
//        assertEquals(3.6, d.windSpeed, 0.001)
//    }
//
//    @Test
//    fun parseWeather_errorBodyThrowsJsonException() {
//        // taki JSON zwraca serwer przy 404/401: bez pól main, wind, weather
//        try {
//            parseWeather("""{"cod":"404","message":"city not found"}""")
//            fail("Oczekiwano JSONException")
//        } catch (_: JSONException) {
//            // ok
//        }
//    }

//    @Test
//    fun buildWeatherUrl_usesHttpsNotHttp() {
//        val url = buildWeatherUrl("Tarnów")
//        assertTrue(url.startsWith("https://"))
//        assertFalse(url.startsWith("http://"))
//    }
//
//    @Test
//    fun buildWeatherUrl_encodesCityName() {
//        val url = buildWeatherUrl("Zielona Góra")
//        assertFalse("spacja w adresie", url.contains(" "))
//        assertFalse("surowe ó w adresie", url.contains("ó"))
//        assertTrue(url.contains("Zielona"))
//        assertTrue(url.contains("%C3%B3"))   // ó zakodowane w UTF-8
//    }
//
//    @Test
//    fun buildWeatherUrl_containsRequiredParameters() {
//        val url = buildWeatherUrl("Tarnów")
//        assertTrue(url.contains("q="))
//        assertTrue(url.contains("appid="))
//        assertTrue(url.contains("units=metric"))
//        assertTrue(url.contains("lang="))
//    }

    @Test
    fun apiKeyIsNotInAnySourceFile() {
        val props = File("../local.properties")
        assumeTrue("brak local.properties", props.exists())
        val key = Properties().apply { props.inputStream().use { load(it) } }
            .getProperty("OPENWEATHER_API_KEY", "")
        assumeTrue("klucz pusty", key.isNotBlank())

        val offenders = File("src/main").walkTopDown()
            .filter { it.isFile && it.readText().contains(key) }
            .map { it.path }
            .toList()
        assertTrue("Klucz API znaleziony w: $offenders", offenders.isEmpty())
    }

    // ---------- Zadanie 2 ----------

    @Test
    fun errorForHttpCode_mapsEachCase() {
        assertEquals(WeatherError.CITY_NOT_FOUND, errorForHttpCode(404))
        assertEquals(WeatherError.API_KEY, errorForHttpCode(401))
        assertEquals(WeatherError.UNEXPECTED, errorForHttpCode(500))
        assertEquals(WeatherError.UNEXPECTED, errorForHttpCode(429))
        assertNull(errorForHttpCode(200))
    }

    @Test
    fun everyErrorHasItsOwnMessage() {
        val messages = WeatherError.entries.map { it.messageRes }
        assertEquals("komunikaty muszą być różne", messages.size, messages.toSet().size)
    }

    @Test
    fun cityNotFoundAndNoNetworkHaveDifferentMessages() {
        assertNotEquals(
            WeatherError.CITY_NOT_FOUND.messageRes,
            WeatherError.NO_NETWORK.messageRes
        )
    }
}