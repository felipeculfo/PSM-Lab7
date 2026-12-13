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
    private var uiVisible = false            // czy ekran jest teraz widoczny (STARTED)
    private var tickerJob: Job? = null       // aktywne odliczanie, null = stoi
    private var tickerStartedAtMs = 0L
    private var remainingMs = autoRefreshIntervalMs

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

    /** source: "pull" (gest) albo "auto" (odliczanie) - tylko do logów. */
    fun refresh(source: String) {
        val current = _state.value as? WeatherUiState.Ready ?: return
        if (current.isRefreshing) {
            Log.d(TAG, "REFRESH ignored (already in progress) source=$source")
            return
        }
        cancelTicker()
        remainingMs = autoRefreshIntervalMs          // ręczne odświeżenie zeruje odliczanie
        _state.value = current.copy(isRefreshing = true, refreshError = null)
        Log.d(TAG, "REFRESH start source=$source")

        viewModelScope.launch {
            try {
                val data = fetch(city)
                _state.value = WeatherUiState.Ready(data)   // isRefreshing = false, bez błędu
                onSuccess(city)
                Log.d(TAG, "REFRESH ok source=$source")
            } catch (e: WeatherException) {
                // dane zostają, znika tylko wskaźnik, dochodzi komunikat
                val latest = _state.value as? WeatherUiState.Ready
                if (latest != null) {
                    _state.value = latest.copy(isRefreshing = false, refreshError = e.error)
                }
                Log.d(TAG, "REFRESH failed source=$source error=${e.error}")
            }
            startTicker()
        }
    }

    // --- sterowane z ekranu przez cykl życia ---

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

    private fun startTicker() {
        if (!uiVisible || tickerJob != null || _state.value !is WeatherUiState.Ready) return
        tickerStartedAtMs = nowMs()
        Log.d(TAG, "AUTO-REFRESH counting, next in ${remainingMs}ms")
        tickerJob = viewModelScope.launch {
            delay(remainingMs)
            tickerJob = null              // to odliczenie się skończyło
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