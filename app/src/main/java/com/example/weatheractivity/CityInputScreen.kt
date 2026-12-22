package com.example.weatheractivity

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.content.Context
import android.util.Log
import kotlinx.coroutines.launch

@Composable
fun CityInputScreen(
    error: WeatherError?,
    onClearError: () -> Unit,
    onCheck: (String) -> Unit,
    modifier: Modifier = Modifier,
    isOnline: Boolean = true,
    permissionStateProvider: (Context) -> LocationPermissionState = ::currentLocationPermissionState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var city by rememberSaveable { mutableStateOf(CityStorage.load(context)) }

    // komunikat o lokalizacji (id zasobu), przeżywa obrót
    var locationMessage by rememberSaveable { mutableStateOf<Int?>(null) }
    var findingLocation by remember { mutableStateOf(false) }
    var showRationale by rememberSaveable { mutableStateOf(false) }

    fun useLocation() {
        scope.launch {
            findingLocation = true
            locationMessage = null
            val found = findCityNearby(context)
            findingLocation = false
            if (found != null) {
                city = found
                onClearError()
            } else {
                locationMessage = R.string.location_unavailable
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onLocationPermissionsResult(context, results)
        val granted = results.values.any { it }
        Log.d("WeatherDemo", "LOCATION permissions result=$results granted=$granted")
        if (granted) useLocation() else locationMessage = R.string.location_denied
    }

    fun requestPermission() {
        markLocationRequested(context)
        Log.d("WeatherDemo", "LOCATION launching system dialog")
        permissionLauncher.launch(LOCATION_PERMISSIONS)
    }

    fun onLocationClick() {
        if (findingLocation) return
        locationMessage = null
        when (permissionStateProvider(context)) {
            LocationPermissionState.GRANTED -> useLocation()
            LocationPermissionState.NOT_ASKED -> requestPermission()
            LocationPermissionState.DENIED_ONCE -> {
                Log.d("WeatherDemo", "LOCATION showing rationale dialog")
                showRationale = true
            }
            LocationPermissionState.DENIED_PERMANENTLY -> {
                Log.d("WeatherDemo", "LOCATION opening app settings (no system dialog)")
                Toast.makeText(context, R.string.location_denied_permanently, Toast.LENGTH_LONG).show()
                openAppSettings(context)
            }
        }
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text(stringResource(R.string.location_rationale_title)) },
            text = { Text(stringResource(R.string.location_rationale_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    requestPermission()
                }) { Text(stringResource(R.string.action_continue)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRationale = false
                    locationMessage = R.string.location_denied
                }) { Text(stringResource(R.string.action_not_now)) }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.title_weather), style = MaterialTheme.typography.headlineSmall)

        if (!isOnline) {
            OfflineBanner(stringResource(R.string.offline_search))
        }

        OutlinedTextField(
            value = city,
            onValueChange = {
                city = it
                if (error != null) onClearError()
            },
            label = { Text(stringResource(R.string.label_city)) },
            singleLine = true,
            isError = error != null,
            supportingText = error?.let { e ->
                { Text(stringResource(e.messageRes)) }
            },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedButton(
            onClick = { onLocationClick() },
            enabled = isOnline && !findingLocation,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                stringResource(
                    if (findingLocation) R.string.location_finding else R.string.action_use_location
                )
            )
        }

        locationMessage?.let { messageRes ->
            Text(
                stringResource(messageRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Button(
            onClick = {
                onClearError()
                onCheck(city.trim())
            },
            enabled = city.isNotBlank() && isOnline,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.action_check_weather))
        }
    }
}