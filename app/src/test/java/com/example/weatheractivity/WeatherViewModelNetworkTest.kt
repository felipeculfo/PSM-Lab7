package com.example.weatheractivity

import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherViewModelNetworkTest {

    private val fakeData = WeatherData(
        city = "Tarnów", description = "zachmurzenie małe",
        temp = 17.2, feelsLike = 16.8, humidity = 62, pressure = 1013, windSpeed = 3.6
    )

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun refresh_isBlockedWhenOffline_andAllowedAfterReconnect() {
        var calls = 0
        val vm = WeatherViewModel(city = "Tarnów", fetch = { calls++; fakeData })
        idle()
        assertEquals(1, calls)                       // pierwsze pobranie

        vm.onConnectivityChanged(false)
        vm.refresh("pull")
        idle()
        assertEquals("offline: bez zapytania", 1, calls)

        vm.onConnectivityChanged(true)
        vm.refresh("pull")
        idle()
        assertEquals(2, calls)
    }

    @Test
    fun failedRefresh_isRetriedAutomatically_whenNetworkReturns() {
        var calls = 0
        val vm = WeatherViewModel(
            city = "Tarnów",
            fetch = {
                calls++
                if (calls == 2) throw WeatherException(WeatherError.NO_NETWORK) else fakeData
            }
        )
        idle()
        vm.refresh("pull")                           // drugie wywołanie: błąd
        idle()
        assertEquals(WeatherError.NO_NETWORK, (vm.state.value as WeatherUiState.Ready).refreshError)

        vm.onConnectivityChanged(false)
        vm.onConnectivityChanged(true)               // sieć wraca: ponowienie bez gestu
        idle()

        assertEquals(3, calls)
        assertNull((vm.state.value as WeatherUiState.Ready).refreshError)
    }

    @Test
    fun dataStaysVisible_whenOffline() {
        val vm = WeatherViewModel(city = "Tarnów", fetch = { fakeData })
        idle()
        vm.onConnectivityChanged(false)
        val state = vm.state.value as WeatherUiState.Ready
        assertEquals("Tarnów", state.data.city)
    }
}