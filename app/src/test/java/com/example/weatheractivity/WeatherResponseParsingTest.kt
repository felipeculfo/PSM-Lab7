package com.example.weatheractivity

import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherResponseParsingTest {

    /** Czyta plik z src/test/resources; kodowanie podane jawnie, bo są polskie litery. */
    private fun readResource(name: String): String {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream(name)) {
            "Brak pliku $name w app/src/test/resources"
        }
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    /** Ten sam obiekt Json i ta sama konwersja, których używa aplikacja (Retrofit). */
    private fun parse(text: String): WeatherData =
        weatherJson.decodeFromString<WeatherResponse>(text).toWeatherData()

    /** Dopisuje pola, których model nie zna: na górnym poziomie i w dwóch zagnieżdżeniach. */
    private fun addUnknownFields(json: String): String = json
        .replaceFirst(Regex("""^\s*\{"""), """{"brandNewTopLevel":{"nested":[1,2,3]},""")
        .replaceFirst(Regex(""""main"\s*:\s*\{"""), """"main":{"newMetric":42,""")
        .replaceFirst(Regex(""""weather"\s*:\s*\[\s*\{"""), """"weather":[{"newFlag":true,""")

    // ---------- punkt 2: zapisana odpowiedź daje spodziewane wartości ----------

    @Test
    fun recordedResponse_isParsedToExpectedValues() {
        val data = parse(readResource("weather_tarnow.json"))

        assertEquals("Tarnów", data.city)
        assertEquals("zachmurzenie duże", data.description)
        assertEquals(-0.2, data.temp, 0.001)
        assertEquals(-3.44, data.feelsLike, 0.001)
        assertEquals(94, data.humidity)
        assertEquals(1036, data.pressure)
        assertEquals(2.68, data.windSpeed, 0.001)
        assertEquals("04n", data.iconCode)
    }

    // ---------- punkt 3: dodatkowe, nieznane pole nie zmienia wyniku ----------

    @Test
    fun responseWithUnknownFields_isParsedUnchanged() {
        val original = readResource("weather_tarnow.json")
        val withExtras = addUnknownFields(original)

        // zabezpieczenie: test nie może przejść tylko dlatego, że nic nie dopisano
        assertNotEquals(original, withExtras)
        assertTrue(withExtras.contains("brandNewTopLevel"))
        assertTrue(withExtras.contains("newMetric"))
        assertTrue(withExtras.contains("newFlag"))

        assertEquals(parse(original), parse(withExtras))
    }
}