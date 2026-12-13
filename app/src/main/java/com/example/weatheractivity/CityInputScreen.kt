package com.example.weatheractivity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun CityInputScreen(
    error: WeatherError?,
    onClearError: () -> Unit,
    onCheck: (String) -> Unit,
    modifier: Modifier = Modifier,
    isOnline: Boolean = true
) {
    val context = LocalContext.current
    var city by rememberSaveable { mutableStateOf(CityStorage.load(context)) }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.title_weather), style = MaterialTheme.typography.headlineSmall)

        if (!isOnline) {
            OfflineBanner(stringResource(R.string.offline_search))
        }

        OutlinedTextField(
            value = city,
            onValueChange = {
                city = it
                if (error != null) onClearError()
            },
            label = { Text(stringResource(R.string.label_city)) },
            singleLine = true,
            isError = error != null,
            supportingText = error?.let { e ->
                { Text(stringResource(e.messageRes)) }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                onClearError()
                onCheck(city.trim())
            },
            enabled = city.isNotBlank() && isOnline,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.action_check_weather))
        }
    }
}