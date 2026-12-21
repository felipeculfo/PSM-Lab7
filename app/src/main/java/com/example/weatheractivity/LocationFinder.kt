package com.example.weatheractivity

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "WeatherDemo"

/** Wołane wyłącznie po sprawdzeniu zgody, stąd wyciszenie ostrzeżenia lintu. */
@SuppressLint("MissingPermission")
private suspend fun coordinatesFromFused(context: Context): Pair<Double, Double>? =
    suspendCancellableCoroutine { cont ->
        val tokenSource = CancellationTokenSource()
        cont.invokeOnCancellation { tokenSource.cancel() }
        try {
            LocationServices.getFusedLocationProviderClient(context.applicationContext)
                .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.token)
                .addOnSuccessListener { location ->
                    cont.resume(location?.let { it.latitude to it.longitude })
                }
                .addOnFailureListener { cont.resume(null) }
        } catch (e: SecurityException) {
            cont.resume(null)
        }
    }

/** Zapas dla urządzeń bez usług Google Play (np. część emulatorów). */
@SuppressLint("MissingPermission")
private suspend fun coordinatesFromLocationManager(context: Context): Pair<Double, Double>? =
    suspendCancellableCoroutine { cont ->
        val manager = context.getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        if (provider == null) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        val signal = CancellationSignal()
        cont.invokeOnCancellation { signal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(
                manager, provider, signal, ContextCompat.getMainExecutor(context)
            ) { location -> cont.resume(location?.let { it.latitude to it.longitude }) }
        } catch (e: SecurityException) {
            cont.resume(null)
        }
    }

/** Nazwa najbliższej miejscowości albo null, gdy się nie udało. Współrzędnych nie logujemy. */
suspend fun findCityNearby(context: Context): String? {
    val coordinates = withTimeoutOrNull(10_000.milliseconds) {
        coordinatesFromFused(context) ?: coordinatesFromLocationManager(context)
    }
    if (coordinates == null) {
        Log.d(TAG, "LOCATION unavailable (brak współrzędnych albo przekroczony czas)")
        return null
    }
    return try {
        fetchCityForLocation(coordinates.first, coordinates.second)
            .also { Log.d(TAG, "LOCATION resolved city=$it") }
    } catch (e: WeatherException) {
        Log.d(TAG, "LOCATION lookup failed error=${e.error}")
        null
    }
}