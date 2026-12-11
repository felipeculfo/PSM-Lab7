package com.example.weatheractivity

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

@Composable
fun WeatherScreen(
    city: String,
    onFailure: (WeatherError) -> Unit,
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    SideEffect {
        Log.d("WeatherDemo", "WeatherScreen composed, state=${state::class.simpleName}")
    }

    LaunchedEffect(state) {
        val s = state
        if (s is WeatherUiState.Failed) onFailure(s.error)
    }

    when (val s = state) {
        WeatherUiState.Loading -> Column(
            modifier = modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
            Text(stringResource(R.string.loading_weather, city))
        }

        is WeatherUiState.Failed -> Box(modifier.fillMaxSize())

        is WeatherUiState.Ready -> {
            val d = s.data
            Column(
                modifier = modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(d.city, style = MaterialTheme.typography.headlineMedium)
                Text(d.description, style = MaterialTheme.typography.bodyMedium)
                Text(
                    String.format(Locale.getDefault(), "%.1f°C", d.temp),
                    style = MaterialTheme.typography.displayMedium
                )
                WeatherRow(
                    stringResource(R.string.label_feels_like),
                    String.format(Locale.getDefault(), "%.1f°C", d.feelsLike)
                )
                WeatherRow(stringResource(R.string.label_humidity), "${d.humidity}%")
                WeatherRow(stringResource(R.string.label_pressure), "${d.pressure} hPa")
                WeatherRow(stringResource(R.string.label_wind), "${d.windSpeed} m/s")
            }
        }
    }
}

@Composable
private fun WeatherRow(label: String, value: String) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label)
            Text(value)
        }
    }
}