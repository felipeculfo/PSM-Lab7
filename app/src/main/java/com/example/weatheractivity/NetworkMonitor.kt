package com.example.weatheractivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach

private const val TAG = "WeatherDemo"

/** true tylko wtedy, gdy system POTWIERDZIŁ dostęp do internetu, a nie tylko połączył się z siecią. */
private fun NetworkCapabilities?.hasValidatedInternet(): Boolean =
    this != null &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

class NetworkMonitor(context: Context) {

    private val connectivityManager: ConnectivityManager =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    fun isOnlineNow(): Boolean {
        val caps = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
        return caps.hasValidatedInternet()
    }

    /** Zimny strumień: oddzwonienie jest zarejestrowane tylko wtedy, gdy ktoś zbiera. */
    val isOnline: Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                Log.d(TAG, "NETWORK onAvailable (jeszcze niepotwierdzona)")
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val validated = caps.hasValidatedInternet()
                Log.d(TAG, "NETWORK onCapabilitiesChanged validated=$validated")
                trySend(validated)
            }

            override fun onLost(network: Network) {
                Log.d(TAG, "NETWORK onLost")
                trySend(false)
            }
        }

        val initial = isOnlineNow()
        Log.d(TAG, "NETWORK callback registered, initial online=$initial")
        trySend(initial)
        connectivityManager.registerDefaultNetworkCallback(callback)

        awaitClose {
            connectivityManager.unregisterNetworkCallback(callback)
            Log.d(TAG, "NETWORK callback unregistered")
        }
    }
        .distinctUntilChanged()
        .onEach { Log.d(TAG, "NETWORK -> online=$it") }
}