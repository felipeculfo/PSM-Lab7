package com.example.weatheractivity

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    city: String,
    onFailure: (WeatherError) -> Unit,
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier,
    isOnline: Boolean = true
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    SideEffect {
        Log.d("WeatherDemo", "WeatherScreen composed, state=${state::class.simpleName}")
    }

    // odliczanie biegnie tylko, gdy ekran jest widoczny (STARTED); w tle stoi
    LifecycleStartEffect(viewModel) {
        viewModel.resumeAutoRefresh()
        onStopOrDispose { viewModel.pauseAutoRefresh() }
    }
    // ViewModel musi wiedzieć o sieci, żeby blokować odświeżanie i wznawiać je po powrocie sieci
    LaunchedEffect(isOnline) { viewModel.onConnectivityChanged(isOnline) }

    // powrót na pierwszy ekran tylko po nieudanym PIERWSZYM pobraniu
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
            PullToRefreshBox(
                isRefreshing = s.isRefreshing,
                onRefresh = { viewModel.refresh("pull") },
                modifier = modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())   // gest wymaga przewijalnej treści
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isOnline) {
                        OfflineBanner(stringResource(R.string.offline_data))
                    }
                    s.refreshError?.let { error ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(
                                    stringResource(R.string.refresh_failed),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    stringResource(error.messageRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                    Text(d.city, style = MaterialTheme.typography.headlineMedium)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WeatherIcon(iconCode = d.iconCode, description = d.description)
                        Column {
                            Text(
                                String.format(Locale.getDefault(), "%.1f°C", d.temp),
                                style = MaterialTheme.typography.displayMedium
                            )
                            Text(d.description, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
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