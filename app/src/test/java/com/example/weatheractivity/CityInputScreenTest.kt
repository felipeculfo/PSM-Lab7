package com.example.weatheractivity

import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.app.Application
import android.provider.Settings
import org.robolectric.Shadows.shadowOf
import org.junit.Assert.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CityInputScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val checkLabel get() = context.getString(R.string.action_check_weather)

    @Before
    fun clearStorage() {
        context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun emptyField_buttonIsDisabled() {
        composeRule.setContent {
            CityInputScreen(error = null, onClearError = {}, onCheck = {})
        }
        composeRule.onNodeWithText(checkLabel).assertIsNotEnabled()
    }

    @Test
    fun typingCity_enablesButton() {
        composeRule.setContent {
            CityInputScreen(error = null, onClearError = {}, onCheck = {})
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("Tarnów")
        composeRule.onNodeWithText(checkLabel).assertIsEnabled()
    }

    @Test
    fun clickingButton_passesTrimmedCity() {
        var received: String? = null
        composeRule.setContent {
            CityInputScreen(error = null, onClearError = {}, onCheck = { received = it })
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("  Zielona Góra ")
        composeRule.onNodeWithText(checkLabel).performClick()
        assertEquals("Zielona Góra", received)
    }

    @Test
    fun error_isShownNextToTextField() {
        composeRule.setContent {
            CityInputScreen(
                error = WeatherError.CITY_NOT_FOUND,
                onClearError = {},
                onCheck = {}
            )
        }
        composeRule
            .onNodeWithText(context.getString(R.string.error_city_not_found))
            .assertExists()
    }

    @Test
    fun noError_noMessageShown() {
        composeRule.setContent {
            CityInputScreen(error = null, onClearError = {}, onCheck = {})
        }
        composeRule
            .onNodeWithText(context.getString(R.string.error_city_not_found))
            .assertDoesNotExist()
    }

    @Test
    fun typing_clearsError() {
        var cleared = false
        composeRule.setContent {
            CityInputScreen(
                error = WeatherError.NO_NETWORK,
                onClearError = { cleared = true },
                onCheck = {}
            )
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("a")
        assertEquals(true, cleared)
    }

    @Test
    fun savedCity_prefillsTheField() {
        CityStorage.save(context, "Tarnów")
        composeRule.setContent {
            CityInputScreen(error = null, onClearError = {}, onCheck = {})
        }
        composeRule.onNodeWithText("Tarnów").assertExists()
        composeRule.onNodeWithText(checkLabel).assertIsEnabled()
    }

    @Test
    fun noSavedCity_fieldStartsEmpty() {
        var received: String? = null
        composeRule.setContent {
            CityInputScreen(error = null, onClearError = {}, onCheck = { received = it })
        }
        composeRule.onNodeWithText(checkLabel).assertIsNotEnabled()
        assertNull(received)
    }
    @Test
    fun startup_showsNoPermissionDialog() {
        composeRule.setContent {
            CityInputScreen(error = null, onClearError = {}, onCheck = {})
        }
        composeRule.onNodeWithText(context.getString(R.string.location_rationale_title)).assertDoesNotExist()
    }

    @Test
    fun deniedOnce_clickExplainsBeforeAskingAgain() {
        composeRule.setContent {
            CityInputScreen(
                error = null, onClearError = {}, onCheck = {},
                permissionStateProvider = { LocationPermissionState.DENIED_ONCE }
            )
        }
        composeRule.onNodeWithText(context.getString(R.string.action_use_location)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.location_rationale_title)).assertExists()
    }

    @Test
    fun deniedPermanently_clickOpensSettings_withoutRationaleDialog() {
        composeRule.setContent {
            CityInputScreen(
                error = null, onClearError = {}, onCheck = {},
                permissionStateProvider = { LocationPermissionState.DENIED_PERMANENTLY }
            )
        }
        composeRule.onNodeWithText(context.getString(R.string.action_use_location)).performClick()

        val started = shadowOf(context as Application).nextStartedActivity
        assertNotNull("powinno otworzyć ustawienia", started)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
        composeRule.onNodeWithText(context.getString(R.string.location_rationale_title)).assertDoesNotExist()
    }

    @Test
    fun manualCity_stillWorksAfterDenial() {
        var received: String? = null
        composeRule.setContent {
            CityInputScreen(
                error = null, onClearError = {}, onCheck = { received = it },
                permissionStateProvider = { LocationPermissionState.DENIED_PERMANENTLY }
            )
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("Tarnów")
        composeRule.onNodeWithText(checkLabel).performClick()
        assertEquals("Tarnów", received)
    }
}