package com.example.weatheractivity

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.SingletonImageLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class WeatherIconLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** Granice ikony i elementu pod nią w jednej chwili. */
    private data class Snapshot(val icon: DpRect, val below: DpRect)

    private val loadResult = AtomicReference<Boolean?>(null)

    @Before
    fun clearImageCaches() {
        // bez tego ikona z poprzedniego testu mogłaby być w cache i pojawić się natychmiast
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val loader = SingletonImageLoader.get(context)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
        loadResult.set(null)
    }

    /** size = null oznacza rozmiar dobierany dynamicznie przez WeatherIcon. */
    private fun showIcon(code: String, size: Dp? = null) {
        composeRule.setContent {
            Column {
                Text("above")
                WeatherIcon(
                    iconCode = code,
                    description = "test",
                    size = size,
                    modifier = Modifier.testTag("icon"),
                    onLoadResult = { loadResult.set(it) }
                )
                Text("below", modifier = Modifier.testTag("below"))
            }
        }
    }

    private fun snapshot() = Snapshot(
        icon = composeRule.onNodeWithTag("icon").getBoundsInRoot(),
        below = composeRule.onNodeWithTag("below").getBoundsInRoot()
    )

    private fun awaitLoadResult(): Boolean {
        composeRule.waitUntil(timeoutMillis = 15_000) { loadResult.get() != null }
        composeRule.waitForIdle()
        return loadResult.get()!!
    }

    @Test
    fun iconHasGivenSize_inPlaceholderState() {
        showIcon("", size = 96.dp)           // brak kodu: obrazek nigdy się nie pobierze
        val s = snapshot()
        assertEquals(96f, s.icon.width.value, 0.5f)
        assertEquals(96f, s.icon.height.value, 0.5f)
    }

    @Test
    fun iconSize_isChosenDynamicallyFromScreenWidth() {
        val config = InstrumentationRegistry.getInstrumentation()
            .targetContext.resources.configuration
        val expected = iconSizeDp(config.screenWidthDp).toFloat()

        showIcon("")                         // bez rozmiaru: liczony z szerokości ekranu
        val s = snapshot()
        assertEquals(expected, s.icon.width.value, 0.5f)
        assertEquals(expected, s.icon.height.value, 0.5f)
    }

    @Test
    fun layoutDoesNotJump_whenImageAppears() {
        showIcon("04n")
        val whileLoading = snapshot()        // płytka zastępcza
        assertTrue("ikona powinna się pobrać", awaitLoadResult())
        val afterLoaded = snapshot()         // prawdziwy obrazek

        assertEquals("ikona zmieniła położenie lub rozmiar", whileLoading.icon, afterLoaded.icon)
        assertEquals("element pod ikoną się przesunął", whileLoading.below, afterLoaded.below)
    }

    @Test
    fun layoutDoesNotJump_whenImageFails() {
        showIcon("ZZ")                       // nieistniejący kod: serwer odpowie 404
        val whileLoading = snapshot()
        assertFalse("ikona nie powinna się załadować", awaitLoadResult())
        val afterError = snapshot()

        assertEquals("ikona zmieniła położenie lub rozmiar", whileLoading.icon, afterError.icon)
        assertEquals("element pod ikoną się przesunął", whileLoading.below, afterError.below)
    }
}