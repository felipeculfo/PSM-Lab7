package com.example.weatheractivity

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    private val artificialDelayMs: Long = 0L
) : ViewModel() {

    private val _state = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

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
            } catch (e: WeatherException) {
                _state.value = WeatherUiState.Failed(e.error)
            }
        }
    }

    override fun onCleared() {
        Log.d(TAG, "ViewModel CLEARED id=${System.identityHashCode(this)} city=$city")
    }
}