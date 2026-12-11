package com.example.weatheractivity

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import android.util.Log

@Serializable
data object CityInputKey : NavKey

@Serializable
data class WeatherKey(val city: String) : NavKey

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d("WeatherDemo", "Activity onCreate instance=${System.identityHashCode(this)} recreated=${savedInstanceState != null}")
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AppNavigation(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
    override fun onDestroy() {
        Log.d("WeatherDemo", "Activity onDestroy instance=${System.identityHashCode(this)} changingConfigurations=$isChangingConfigurations")
        super.onDestroy()
    }
}

@Composable
fun AppNavigation(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val backStack = rememberNavBackStack(CityInputKey)
    var cityError: WeatherError? by rememberSaveable { mutableStateOf(null) }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<CityInputKey> {
                CityInputScreen(
                    error = cityError,
                    onClearError = { cityError = null },
                    onCheck = { city ->
                        // ochrona przed dwoma szybkimi kliknięciami: jeden ekran
                        if (backStack.lastOrNull() is CityInputKey) {
                            backStack.add(WeatherKey(city))
                        }
                    },
                    modifier = modifier
                )
            }
            entry<WeatherKey> { key ->
                WeatherScreen(
                    city = key.city,
                    onSuccess = { city -> CityStorage.save(context, city) },
                    onFailure = { error ->
                        cityError = error
                        if (backStack.lastOrNull() is WeatherKey) {
                            backStack.removeLastOrNull()
                        }
                    },
                    modifier = modifier
                )
            }
        }
    )
}