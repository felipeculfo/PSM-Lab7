package com.example.weatheractivity

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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

    /** fetch i onSuccess są teraz parametrami ViewModelu, nie ekranu. */
    private fun createViewModel(
        city: String = "Tarnów",
        onSuccess: (String) -> Unit = {},
        fetch: suspend (String) -> WeatherData
    ) = WeatherViewModel(city = city, fetch = fetch, onSuccess = onSuccess)

    @Test
    fun whileWaiting_loadingMessageIsShown() {
        val never = CompletableDeferred<WeatherData>()   // nigdy nie kończy się sukcesem
        val viewModel = createViewModel(fetch = { never.await() })

        composeRule.setContent {
            WeatherScreen(city = "Tarnów", onFailure = {}, viewModel = viewModel)
        }
        composeRule
            .onNodeWithText(context.getString(R.string.loading_weather, "Tarnów"))
            .assertExists()
    }

    @Test
    fun success_showsDataAndReportsCity() {
        var saved: String? = null
        val viewModel = createViewModel(onSuccess = { saved = it }, fetch = { fakeData })

        composeRule.setContent {
            WeatherScreen(city = "Tarnów", onFailure = {}, viewModel = viewModel)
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
        val viewModel = createViewModel(
            city = "Tarnoww",
            onSuccess = { saved = it },
            fetch = { throw WeatherException(WeatherError.CITY_NOT_FOUND) }
        )

        composeRule.setContent {
            WeatherScreen(city = "Tarnoww", onFailure = { error = it }, viewModel = viewModel)
        }
        composeRule.waitForIdle()
        assertEquals(WeatherError.CITY_NOT_FOUND, error)
        assertNull("literówka nie może zostać zapamiętana", saved)
    }

    @Test
    fun noNetwork_reportsDifferentErrorThanCityNotFound() {
        var error: WeatherError? = null
        val viewModel = createViewModel(
            fetch = { throw WeatherException(WeatherError.NO_NETWORK) }
        )

        composeRule.setContent {
            WeatherScreen(city = "Tarnów", onFailure = { error = it }, viewModel = viewModel)
        }
        composeRule.waitForIdle()
        assertEquals(WeatherError.NO_NETWORK, error)
    }

    @Test
    fun apiKeyRejected_reportsApiKeyError() {
        var error: WeatherError? = null
        val viewModel = createViewModel(
            fetch = { throw WeatherException(WeatherError.API_KEY) }
        )

        composeRule.setContent {
            WeatherScreen(city = "Tarnów", onFailure = { error = it }, viewModel = viewModel)
        }
        composeRule.waitForIdle()
        assertEquals(WeatherError.API_KEY, error)
    }

    @Test
    fun failedRefresh_keepsData_showsMessage_andDoesNotLeaveScreen() {
        var failureReported = false
        var calls = 0
        val viewModel = createViewModel(
            fetch = {
                calls++
                if (calls == 1) fakeData else throw WeatherException(WeatherError.NO_NETWORK)
            }
        )

        composeRule.setContent {
            WeatherScreen(city = "Tarnów", onFailure = { failureReported = true }, viewModel = viewModel)
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { viewModel.refresh("test") }   // drugie wywołanie fetch rzuca błąd
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Tarnów").assertExists()                       // dane zostały
        composeRule.onNodeWithText("62%").assertExists()
        composeRule.onNodeWithText(context.getString(R.string.refresh_failed)).assertExists()
        composeRule.onNodeWithText(context.getString(WeatherError.NO_NETWORK.messageRes)).assertExists()
        assertEquals("nieudane odświeżenie nie może zdejmować ekranu", false, failureReported)
        assertEquals(2, calls)
    }

    @Test
    fun icon_hasContentDescriptionWithConditions() {
        val viewModel = createViewModel(fetch = { fakeData })

        composeRule.setContent {
            WeatherScreen(city = "Tarnów", onFailure = {}, viewModel = viewModel)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("zachmurzenie małe").assertExists()
    }
}