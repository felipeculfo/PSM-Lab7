package com.example.weatheractivity

import android.util.Log
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

@Composable
fun WeatherIcon(
    iconCode: String,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp? = null,                          // null = dobierz dynamicznie
    onLoadResult: (loaded: Boolean) -> Unit = {}
) {
    // 1. rozmiar w dp z szerokości ekranu
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val iconSize = size ?: iconSizeDp(screenWidthDp).dp

    // 2. wariant obrazka z liczby fizycznych pikseli
    val targetPx = with(LocalDensity.current) { iconSize.roundToPx() }
    val url = iconUrl(iconCode, iconScaleFor(targetPx))

    val color = MaterialTheme.colorScheme.surfaceVariant
    val neutral = remember(color) { ColorPainter(color) }

    AsyncImage(
        model = url,
        contentDescription = description,
        placeholder = neutral,
        error = neutral,
        fallback = neutral,
        onSuccess = {
            Log.d("WeatherDemo", "ICON ok url=$url size=$iconSize (${targetPx}px)")
            onLoadResult(true)
        },
        onError = { state ->
            Log.d("WeatherDemo", "ICON failed url=$url: ${state.result.throwable}")
            onLoadResult(false)
        },
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(iconSize)                    // rozmiar znany przed pobraniem: bez skoku układu
            .clip(RoundedCornerShape(16.dp))
    )
}