package com.example.weatheractivity

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class WeatherIconTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** Czeka (do 15 s) na wynik ładowania ikony i zwraca true, jeśli się udało. */
    private fun loadIcon(code: String): Boolean {
        val result = AtomicReference<Boolean?>(null)
        composeRule.setContent {
            WeatherIcon(
                iconCode = code,
                description = "test",
                onLoadResult = { result.set(it) }
            )
        }
        composeRule.waitUntil(timeoutMillis = 15_000) { result.get() != null }
        return result.get()!!
    }

    @Test
    fun realIcon_isDownloadedFromNetwork() {
        assertTrue("ikona 04n powinna się pobrać", loadIcon("04n"))
    }

    @Test
    fun nonexistentIcon_endsInErrorState() {
        assertFalse("nieistniejący kod nie może się załadować", loadIcon("ZZ"))
    }
}