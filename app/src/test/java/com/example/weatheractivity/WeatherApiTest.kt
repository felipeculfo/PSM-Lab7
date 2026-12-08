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

    // ---------- Zadanie 1 ----------

    @Test
    fun parseWeather_readsAllFieldsFromCorrectLevels() {
        val d = parseWeather(sampleJson)
        assertEquals("Tarnów", d.city)
        assertEquals("zachmurzenie małe", d.description)   // element tablicy
        assertEquals(17.2, d.temp, 0.001)
        assertEquals(16.8, d.feelsLike, 0.001)
        assertEquals(1013, d.pressure)
        assertEquals(62, d.humidity)
        assertEquals(3.6, d.windSpeed, 0.001)
    }

    @Test
    fun parseWeather_errorBodyThrowsJsonException() {
        // taki JSON zwraca serwer przy 404/401: bez pól main, wind, weather
        try {
            parseWeather("""{"cod":"404","message":"city not found"}""")
            fail("Oczekiwano JSONException")
        } catch (_: JSONException) {
            // ok
        }
    }

    @Test
    fun buildWeatherUrl_usesHttpsNotHttp() {
        val url = buildWeatherUrl("Tarnów")
        assertTrue(url.startsWith("https://"))
        assertFalse(url.startsWith("http://"))
    }

    @Test
    fun buildWeatherUrl_encodesCityName() {
        val url = buildWeatherUrl("Zielona Góra")
        assertFalse("spacja w adresie", url.contains(" "))
        assertFalse("surowe ó w adresie", url.contains("ó"))
        assertTrue(url.contains("Zielona"))
        assertTrue(url.contains("%C3%B3"))   // ó zakodowane w UTF-8
    }

    @Test
    fun buildWeatherUrl_containsRequiredParameters() {
        val url = buildWeatherUrl("Tarnów")
        assertTrue(url.contains("q="))
        assertTrue(url.contains("appid="))
        assertTrue(url.contains("units=metric"))
        assertTrue(url.contains("lang="))
    }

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