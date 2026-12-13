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
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator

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

private const val DEMO_DELAY_MS = 4L
// 5 minut. Do demonstracji w logach ustaw np. 20_000L, potem przywróć.
private const val REFRESH_INTERVAL_MS = 5 * 60_000L
@Composable
fun AppNavigation(modifier: Modifier = Modifier) {
    val appContext = LocalContext.current.applicationContext
    val backStack = rememberNavBackStack(CityInputKey)
    var cityError: WeatherError? by rememberSaveable { mutableStateOf(null) }

    // jedno oddzwonienie na całą widoczność aplikacji; w tle jest wyrejestrowane
    val networkMonitor = remember { NetworkMonitor(appContext) }
    val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle(
        initialValue = networkMonitor.isOnlineNow()
    )

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<CityInputKey> {
                CityInputScreen(
                    error = cityError,
                    onClearError = { cityError = null },
                    onCheck = { city ->
                        // jeden ekran przy dwóch szybkich kliknięciach, nic bez sieci
                        if (isOnline && backStack.lastOrNull() is CityInputKey) {
                            backStack.add(WeatherKey(city))
                        }
                    },
                    modifier = modifier,
                    isOnline = isOnline
                )
            }
            entry<WeatherKey> { key ->
                val vm: WeatherViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            WeatherViewModel(
                                city = key.city,
                                onSuccess = { CityStorage.save(appContext, it) },
                                artificialDelayMs = DEMO_DELAY_MS,
                                autoRefreshIntervalMs = REFRESH_INTERVAL_MS
                            )
                        }
                    }
                )
                WeatherScreen(
                    city = key.city,
                    onFailure = { error ->
                        cityError = error
                        if (backStack.lastOrNull() is WeatherKey) {
                            backStack.removeLastOrNull()
                        }
                    },
                    viewModel = vm,
                    modifier = modifier,
                    isOnline = isOnline
                )
            }
        }
    )
}