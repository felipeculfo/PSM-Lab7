package com.example.weatheractivity

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.intArrayOf


@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val fakeData = WeatherData(
        city = "Tarnów",
        description = "zachmurzenie małe",
        temp = 17.2,
        feelsLike = 16.8,
        humidity = 62,
        pressure = 1013,
        windSpeed = 3.6
    )

    @Test
    fun whileWaiting_loadingMessageIsShown() {
        val never = CompletableDeferred<WeatherData>()   // nigdy nie kończy się sukcesem
        composeRule.setContent {
            WeatherScreen(
                city = "Tarnów",
                onSuccess = {},
                onFailure = {},
                fetch = { never.await() }
            )
        }
        composeRule
            .onNodeWithText(context.getString(R.string.loading_weather, "Tarnów"))
            .assertExists()
    }

    @Test
    fun success_showsDataAndReportsCity() {
        var saved: String? = null
        composeRule.setContent {
            WeatherScreen(
                city = "Tarnów",
                onSuccess = { saved = it },
                onFailure = {},
                fetch = { fakeData }
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tarnów").assertExists()
        composeRule.onNodeWithText("zachmurzenie małe").assertExists()
        composeRule.onNodeWithText("62%").assertExists()
        composeRule.onNodeWithText("1013 hPa").assertExists()
        composeRule.onNodeWithText("3.6 m/s").assertExists()
        assertEquals("Tarnów", saved)
    }

    @Test
    fun cityNotFound_reportsFailure_andDoesNotSaveCity() {
        var error: WeatherError? = null
        var saved: String? = null
        composeRule.setContent {
            WeatherScreen(
                city = "Tarnoww",
                onSuccess = { saved = it },
                onFailure = { error = it },
                fetch = { throw WeatherException(WeatherError.CITY_NOT_FOUND) }
            )
        }
        composeRule.waitForIdle()
        assertEquals(WeatherError.CITY_NOT_FOUND, error)
        assertNull("literówka nie może zostać zapamiętana", saved)
    }

    @Test
    fun noNetwork_reportsDifferentErrorThanCityNotFound() {
        var error: WeatherError? = null
        composeRule.setContent {
            WeatherScreen(
                city = "Tarnów",
                onSuccess = {},
                onFailure = { error = it },
                fetch = { throw WeatherException(WeatherError.NO_NETWORK) }
            )
        }
        composeRule.waitForIdle()
        assertEquals(WeatherError.NO_NETWORK, error)
    }

    @Test
    fun apiKeyRejected_reportsApiKeyError() {
        var error: WeatherError? = null
        composeRule.setContent {
            WeatherScreen(
                city = "Tarnów",
                onSuccess = {},
                onFailure = { error = it },
                fetch = { throw WeatherException(WeatherError.API_KEY) }
            )
        }
        composeRule.waitForIdle()
        assertEquals(WeatherError.API_KEY, error)
    }
}