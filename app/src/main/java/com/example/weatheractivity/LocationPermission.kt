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

const val LOCATION_PERMISSION = Manifest.permission.ACCESS_COARSE_LOCATION

private const val PREFS_NAME = "weather_prefs"
private const val KEY_LOCATION_ASKED = "location_asked"

enum class LocationPermissionState {
    GRANTED,              // zgoda jest
    NOT_ASKED,            // jeszcze nie pytaliśmy
    DENIED_ONCE,          // odmowa, można zapytać drugi raz (po wyjaśnieniu)
    DENIED_PERMANENTLY    // odmowa trwała: tylko ustawienia
}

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
    val granted = ContextCompat.checkSelfPermission(context, LOCATION_PERMISSION) ==
            PackageManager.PERMISSION_GRANTED
    val activity = context.findActivity()
    val rationale = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, LOCATION_PERMISSION)
    val asked = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_LOCATION_ASKED, false)

    val state = classifyLocationPermission(granted, rationale, asked)
    Log.d("WeatherDemo", "LOCATION permission state=$state (granted=$granted rationale=$rationale asked=$asked)")
    return state
}

/** Zapamiętujemy, że okno systemowe już było pokazane. Bez tego nie odróżnimy "trwale" od "nie pytano". */
fun markLocationRequested(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_LOCATION_ASKED, true)
        .apply()
}

/** Wynik okna systemowego. Po zgodzie zapominamy "pytano": gdy zgoda wygaśnie (np. "Only this time"), system zapyta ponownie. */
fun onLocationPermissionResult(context: Context, granted: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_LOCATION_ASKED, !granted)
        .apply()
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