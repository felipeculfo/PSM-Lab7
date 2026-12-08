package com.example.weatheractivity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun WeatherScreen(city: String, modifier: Modifier = Modifier) {
    var state: WeatherUiState by remember { mutableStateOf(WeatherUiState.Loading) }

    LaunchedEffect(city) {
        state = try {
            WeatherUiState.Ready(parseWeather(fetchWeatherJson(city)))
        } catch (e: Exception) {
            WeatherUiState.Failed(e.message ?: "błąd")
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (val s = state) {
            WeatherUiState.Loading -> Text("Ładowanie… ($city)")
            is WeatherUiState.Failed -> Text("Błąd: ${s.message}")
            is WeatherUiState.Ready -> {
                val d = s.data
                Text(d.city, style = MaterialTheme.typography.headlineMedium)
                Text(d.description, style = MaterialTheme.typography.bodyMedium)
                Text(
                    String.format(Locale.getDefault(), "%.1f°C", d.temp),
                    style = MaterialTheme.typography.displayMedium
                )
                WeatherRow("Odczuwalna", String.format(Locale.getDefault(), "%.1f°C", d.feelsLike))
                WeatherRow("Wilgotność", "${d.humidity}%")
                WeatherRow("Ciśnienie", "${d.pressure} hPa")
                WeatherRow("Wiatr", "${d.windSpeed} m/s")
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