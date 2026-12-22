package com.example.weatheractivity

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable

@Serializable
data object CityInputKey : NavKey

@Serializable
data class WeatherKey(
    val city: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val isApproximateLocation: Boolean = false
) : NavKey

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(
            "WeatherDemo",
            "Activity onCreate instance=${System.identityHashCode(this)} recreated=${savedInstanceState != null}"
        )
        // Odświeża nazwę/opis kanału po zmianie języka systemu (PL/EN)
        WeatherNotifications.ensureChannel(this)
        WeatherWorkScheduler.sync(applicationContext)

        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AppNavigation(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }

    override fun onDestroy() {
        Log.d(
            "WeatherDemo",
            "Activity onDestroy instance=${System.identityHashCode(this)} changingConfigurations=$isChangingConfigurations"
        )
        super.onDestroy()
    }
}

private const val DEMO_DELAY_MS = 0L

// 5 minut. Do demonstracji w logach ustaw np. 20_000L, potem przywróć.
private const val REFRESH_INTERVAL_MS = 5 * 60_000L

@Composable
fun AppNavigation(modifier: Modifier = Modifier) {
    val appContext = LocalContext.current.applicationContext
    val backStack = rememberNavBackStack(CityInputKey)
    var cityError: WeatherError? by rememberSaveable { mutableStateOf(null) }
    var notificationStatus: String? by rememberSaveable { mutableStateOf(null) }

    // jedno oddzwonienie na całą widoczność aplikacji; w tle jest wyrejestrowane
    val networkMonitor = remember { NetworkMonitor(appContext) }
    val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle(
        initialValue = networkMonitor.isOnlineNow()
    )

    val currentCityForTest = ((backStack.lastOrNull() as? WeatherKey)?.city
        ?: CityStorage.load(appContext)).ifBlank { "Warsaw" }

    fun dispatchTestNotification() {
        when (val result = WeatherNotifications.showTestNotification(appContext, currentCityForTest)) {
            WeatherNotifications.SendResult.Sent -> {
                notificationStatus = null
                Log.d("WeatherDemo", "NOTIF test sent city=$currentCityForTest")
            }
            WeatherNotifications.SendResult.AppDisabled -> {
                notificationStatus = appContext.getString(R.string.notification_disabled)
                Log.d("WeatherDemo", "NOTIF disabled app")
            }
            WeatherNotifications.SendResult.ChannelDisabled -> {
                notificationStatus = appContext.getString(R.string.notification_channel_disabled)
                Log.d("WeatherDemo", "NOTIF disabled channel")
            }
            WeatherNotifications.SendResult.MissingPermission -> {
                notificationStatus = appContext.getString(R.string.notification_permission_needed)
                Log.d("WeatherDemo", "NOTIF permission missing")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        Log.d("WeatherDemo", "NOTIF permission result granted=$granted")
        if (granted) {
            dispatchTestNotification()
        } else {
            notificationStatus = appContext.getString(R.string.notification_permission_needed)
        }
    }

    fun onTriggerTestNotification() {
        WeatherNotifications.ensureChannel(appContext)
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED

        if (needsPermission) {
            Log.d("WeatherDemo", "NOTIF launching permission dialog")
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            dispatchTestNotification()
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<CityInputKey> {
                Column(
                    modifier = modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CityInputScreen(
                        error = cityError,
                        onClearError = { cityError = null },
                        onCheck = { city ->
                            // jeden ekran przy dwóch szybkich kliknięciach, nic bez sieci
                            if (isOnline && backStack.lastOrNull() is CityInputKey) {
                                backStack.add(WeatherKey(city = city))
                            }
                        },
                        modifier = Modifier.weight(1f, fill = false),
                        isOnline = isOnline
                    )
                    WeatherAlertsSwitch(modifier = Modifier.padding(horizontal = 16.dp))
                    Button(
                        onClick = ::onTriggerTestNotification,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(stringResource(R.string.notification_test_action))
                    }
                    notificationStatus?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
            entry<WeatherKey> { key ->
                val query = if (key.lat != null && key.lon != null) {
                    WeatherQuery.ByCoords(
                        lat = key.lat,
                        lon = key.lon,
                        isApproximate = key.isApproximateLocation
                    )
                } else {
                    WeatherQuery.ByCity(key.city)
                }

                val vm: WeatherViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            WeatherViewModel(
                                query = query,
                                onSuccess = { resolvedCity -> CityStorage.save(appContext, resolvedCity) },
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