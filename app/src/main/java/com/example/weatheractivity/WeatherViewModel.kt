package com.example.weatheractivity

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "WeatherDemo"

class WeatherViewModel(
    private val city: String,
    private val fetch: suspend (String) -> WeatherData = ::fetchWeather,
    private val onSuccess: (String) -> Unit = {},
    private val artificialDelayMs: Long = 0L,
    private val autoRefreshIntervalMs: Long = 5 * 60_000L
) : ViewModel() {

    private val _state = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    // --- odliczanie do automatycznego odświeżenia ---
    private var uiVisible = false
    private var tickerJob: Job? = null
    private var tickerStartedAtMs = 0L
    private var remainingMs = autoRefreshIntervalMs

    // --- stan sieci (podawany z ekranu) ---
    private var online = true
    private var refreshMissed = false        // odliczanie wypadło, gdy nie było sieci

    init {
        Log.d(TAG, "ViewModel CREATED id=${System.identityHashCode(this)} city=$city")
        load()
    }

    private fun load() {
        viewModelScope.launch {
            try {
                if (artificialDelayMs > 0) delay(artificialDelayMs)
                val data = fetch(city)
                _state.value = WeatherUiState.Ready(data)
                onSuccess(city)
                startTicker()
            } catch (e: WeatherException) {
                _state.value = WeatherUiState.Failed(e.error)
            }
        }
    }

    /** source: "pull", "auto" albo "network" - tylko do logów. */
    fun refresh(source: String) {
        val current = _state.value as? WeatherUiState.Ready ?: return
        if (!online) {
            Log.d(TAG, "REFRESH blocked (offline) source=$source")
            return
        }
        if (current.isRefreshing) {
            Log.d(TAG, "REFRESH ignored (already in progress) source=$source")
            return
        }
        cancelTicker()
        remainingMs = autoRefreshIntervalMs
        _state.value = current.copy(isRefreshing = true, refreshError = null)
        Log.d(TAG, "REFRESH start source=$source")

        viewModelScope.launch {
            try {
                val data = fetch(city)
                _state.value = WeatherUiState.Ready(data)
                onSuccess(city)
                Log.d(TAG, "REFRESH ok source=$source")
            } catch (e: WeatherException) {
                val latest = _state.value as? WeatherUiState.Ready
                if (latest != null) {
                    _state.value = latest.copy(isRefreshing = false, refreshError = e.error)
                }
                Log.d(TAG, "REFRESH failed source=$source error=${e.error}")
            }
            startTicker()
        }
    }

    // --- sterowane z ekranu: cykl życia ---

    fun resumeAutoRefresh() {
        uiVisible = true
        startTicker()
    }

    fun pauseAutoRefresh() {
        uiVisible = false
        val job = tickerJob ?: return
        remainingMs = (remainingMs - (nowMs() - tickerStartedAtMs)).coerceAtLeast(0L)
        job.cancel()
        tickerJob = null
        Log.d(TAG, "AUTO-REFRESH paused, remaining=${remainingMs}ms")
    }

    // --- sterowane z ekranu: sieć ---

    fun onConnectivityChanged(isOnline: Boolean) {
        if (online == isOnline) return
        online = isOnline
        Log.d(TAG, "CONNECTIVITY online=$isOnline")
        if (!isOnline) return                // odliczanie biegnie dalej, ale wypadnięcie zostanie pominięte

        val current = _state.value as? WeatherUiState.Ready
        if (current != null && (refreshMissed || current.refreshError != null)) {
            refreshMissed = false
            refresh("network")               // sieć wróciła: odśwież sam, bez gestu
        } else {
            startTicker()
        }
    }

    private fun startTicker() {
        if (!uiVisible || tickerJob != null || _state.value !is WeatherUiState.Ready) return
        tickerStartedAtMs = nowMs()
        Log.d(TAG, "AUTO-REFRESH counting, next in ${remainingMs}ms")
        tickerJob = viewModelScope.launch {
            delay(remainingMs)
            tickerJob = null
            if (!online) {
                refreshMissed = true
                remainingMs = autoRefreshIntervalMs
                Log.d(TAG, "AUTO-REFRESH skipped (offline), will refresh after reconnect")
                return@launch
            }
            refresh("auto")
        }
    }

    private fun cancelTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000

    override fun onCleared() {
        Log.d(TAG, "ViewModel CLEARED id=${System.identityHashCode(this)} city=$city")
    }
}