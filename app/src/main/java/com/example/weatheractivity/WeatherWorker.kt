package com.example.weatheractivity

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.util.Locale

private const val TAG = "WeatherDemo"

/** Szew do testów: pozwala podstawić fałszywe pobieranie zamiast sieci. */
object WeatherWorkerHooks {
    @Volatile
    var fetch: suspend (String) -> WeatherData = { city -> fetchWeather(city) }
}

class WeatherWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        Log.d(TAG, "WORKER start id=$id attempt=$runAttemptCount")

        // 1. Powiadomienia wyłączone (w systemie): nie ma po co pracować, odwołujemy pracę cykliczną
        val blocked = WeatherNotifications.blockedReason(context)
        if (blocked != null) {
            Log.d(TAG, "WORKER notifications blocked ($blocked) -> cancelling periodic work")
            NotificationPrefs.setEnabled(context, false)
            WeatherWorkScheduler.cancelPeriodic(context)
            return Result.success()
        }

        // 2. Miasto do obserwowania: ostatnie, dla którego zapytanie się powiodło
        val city = CityStorage.load(context)
        if (city.isBlank()) {
            Log.d(TAG, "WORKER no city to watch yet")
            return Result.success()
        }

        // 3. Pobranie: błąd przejściowy = "spróbuj ponownie", bez własnego ponawiania
        val data = try {
            WeatherWorkerHooks.fetch(city)
        } catch (e: WeatherException) {
            Log.d(TAG, "WORKER fetch failed error=${e.error}")
            return when (e.error) {
                WeatherError.NO_NETWORK, WeatherError.UNEXPECTED -> Result.retry()
                WeatherError.API_KEY, WeatherError.CITY_NOT_FOUND -> Result.failure()
            }
        }

        // 4. Porównanie z odczytem z ostatniego powiadomienia
        val simulatedDelta = inputData.getDouble(KEY_SIMULATE_TEMP_DELTA, 0.0)
        if (simulatedDelta != 0.0) Log.d(TAG, "WORKER simulated temperature delta=$simulatedDelta")
        val current = WeatherSnapshot(data.city, data.temp + simulatedDelta, data.iconCode)

        val previous = NotificationPrefs.loadBaseline(context)
        if (previous == null || previous.city != current.city) {
            if (simulatedDelta == 0.0) NotificationPrefs.saveBaseline(context, current)
            Log.d(TAG, "WORKER baseline set city=${current.city} temp=${current.tempC} -> no notification")
            return Result.success()
        }

        val change = detectNoticeableChange(previous, current)
        if (change == null) {
            Log.d(
                TAG,
                "WORKER no noticeable change (temp ${fmt(current.tempC - previous.tempC)}) -> no notification"
            )
            return Result.success()
        }

        // 5. Zauważalna zmiana: powiadomienie, a nowy odczyt staje się punktem odniesienia
        val result = WeatherNotifications.showWeatherChange(
            context,
            data.copy(temp = current.tempC),
            change
        )
        Log.d(
            TAG,
            "WORKER noticeable change (temp ${fmt(change.tempDelta)}, condition=${change.conditionChanged}) " +
                    "-> notification result=$result"
        )
        if (result == WeatherNotifications.SendResult.Sent && simulatedDelta == 0.0) {
            NotificationPrefs.saveBaseline(context, current)
        }
        return Result.success()
    }

    private fun fmt(value: Double) = String.format(Locale.ROOT, "%+.1f", value)

    companion object {
        const val KEY_SIMULATE_TEMP_DELTA = "simulate_temp_delta"   // tylko do demonstracji
    }
}