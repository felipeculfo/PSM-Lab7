package com.example.weatheractivity

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit

val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)
private const val PREFS_NAME = "weather_prefs"
private const val KEY_LOCATION_ASKED = "location_asked"

enum class LocationPermissionState {
    GRANTED,              // zgoda jest
    NOT_ASKED,            // jeszcze nie pytaliśmy
    DENIED_ONCE,          // odmowa, można zapytać drugi raz (po wyjaśnieniu)
    DENIED_PERMANENTLY    // odmowa trwała: tylko ustawienia
}

fun hasFineLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

fun hasCoarseLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

fun hasAnyLocationPermission(context: Context): Boolean =
    hasFineLocationPermission(context) || hasCoarseLocationPermission(context)

fun isApproximateLocationOnly(context: Context): Boolean =
    hasCoarseLocationPermission(context) && !hasFineLocationPermission(context)

/** Czysta logika: łatwa do przetestowania bez Androida. */
fun classifyLocationPermission(
    granted: Boolean,
    shouldShowRationale: Boolean,
    askedBefore: Boolean
): LocationPermissionState = when {
    granted -> LocationPermissionState.GRANTED
    shouldShowRationale -> LocationPermissionState.DENIED_ONCE
    askedBefore -> LocationPermissionState.DENIED_PERMANENTLY   // "nie pytano" i "trwale" różni tylko flaga
    else -> LocationPermissionState.NOT_ASKED
}

/** Wołane przed KAŻDYM użyciem funkcji, a nie raz przy starcie. */
fun currentLocationPermissionState(context: Context): LocationPermissionState {
    val granted = hasAnyLocationPermission(context)
    val activity = context.findActivity()
    val rationale = activity != null && LOCATION_PERMISSIONS.any { permission ->
        ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    }
    val asked = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_LOCATION_ASKED, false)

    val state = classifyLocationPermission(granted, rationale, asked)
    Log.d("WeatherDemo", "LOCATION permission state=$state (granted=$granted rationale=$rationale asked=$asked)")
    return state
}

/** Zapamiętujemy, że okno systemowe już było pokazane. Bez tego nie odróżnimy "trwale" od "nie pytano". */
fun markLocationRequested(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .edit {
        putBoolean(KEY_LOCATION_ASKED, true)
    }

/** Wynik okna systemowego. Po zgodzie zapominamy "pytano": gdy zgoda wygaśnie (np. "Only this time"), system zapyta ponownie. */
fun onLocationPermissionResult(context: Context, granted: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit {
            putBoolean(KEY_LOCATION_ASKED, !granted)
        }
}

fun onLocationPermissionsResult(context: Context, results: Map<String, Boolean>) {
    val anyGranted = results.values.any { it }
    Log.d("WeatherDemo", "LOCATION permissions result=$results anyGranted=$anyGranted")
    onLocationPermissionResult(context, anyGranted)
}

fun openAppSettings(context: Context) {
    // Po wizycie w ustawieniach nie wiemy, co użytkownik zmienił. "Ask every time" i "Don't allow"
    // wyglądają dla aplikacji tak samo, więc następne kliknięcie ma zapytać system od nowa.
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit {
            putBoolean(KEY_LOCATION_ASKED, false)
        }
    Log.d("WeatherDemo", "LOCATION asked flag cleared (opening settings)")

    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}