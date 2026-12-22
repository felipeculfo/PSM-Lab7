package com.example.weatheractivity

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

@Composable
fun WeatherAlertsSwitch(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var enabled by rememberSaveable { mutableStateOf(NotificationPrefs.isEnabled(context)) }
    var messageRes by rememberSaveable { mutableStateOf<Int?>(null) }

    // po powrocie z ustawień systemowych: uzgodnij pracę i przełącznik ze stanem systemu
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        WeatherWorkScheduler.sync(context)
        enabled = NotificationPrefs.isEnabled(context)
    }

    fun turnOn() {
        NotificationPrefs.setEnabled(context, true)
        WeatherWorkScheduler.schedulePeriodic(context)
        enabled = true
        messageRes = null
    }

    fun turnOff() {
        NotificationPrefs.setEnabled(context, false)
        NotificationPrefs.clearBaseline(context)       // po ponownym włączeniu zaczynamy od świeżego odczytu
        WeatherWorkScheduler.cancelPeriodic(context)
        enabled = false
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        Log.d("WeatherDemo", "NOTIF permission result (alerts switch) granted=$granted")
        if (granted) {
            turnOn()
        } else {
            messageRes = R.string.notification_permission_needed
            turnOff()
        }
    }

    fun onToggle(wanted: Boolean) {
        if (!wanted) {
            turnOff()
            return
        }
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            Log.d("WeatherDemo", "NOTIF launching permission dialog (alerts switch)")
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        when (WeatherNotifications.blockedReason(context)) {
            null -> turnOn()
            WeatherNotifications.SendResult.ChannelDisabled ->
                messageRes = R.string.notification_channel_disabled
            else -> messageRes = R.string.notification_disabled
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.alerts_switch_label),
                style = MaterialTheme.typography.bodyLarge
            )
            Switch(checked = enabled, onCheckedChange = { onToggle(it) })
        }

        if (enabled) {
            Text(
                stringResource(R.string.alerts_monitoring_city, CityStorage.load(context).ifBlank { "–" }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        messageRes?.let { res ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(res),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { openNotificationSettings(context) }) {
                    Text(stringResource(R.string.action_open_settings))
                }
            }
        }

        // narzędzia demonstracyjne: tylko w wersji debug
        if (BuildConfig.DEBUG) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { WeatherWorkScheduler.runOnce(context) }) {
                    Text("Worker once")
                }
                OutlinedButton(onClick = { WeatherWorkScheduler.runOnce(context, simulateTempDelta = 5.0) }) {
                    Text("Worker once +5°C")
                }
            }
        }
    }
}