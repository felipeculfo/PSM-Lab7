package com.example.weatheractivity

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

private const val TAG = "WeatherDemo"

object WeatherWorkScheduler {
    const val UNIQUE_PERIODIC_NAME = "weather_periodic_refresh"

    private val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** KEEP: kolejne wywołania nie tworzą kolejnych zadań, zostaje jedno. */
    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<WeatherWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
        Log.d(TAG, "WORK periodic scheduled (KEEP) name=$UNIQUE_PERIODIC_NAME")
    }

    fun cancelPeriodic(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_PERIODIC_NAME)
        Log.d(TAG, "WORK periodic cancelled name=$UNIQUE_PERIODIC_NAME")
    }

    /** Jednorazowe uruchomienie do sprawdzenia wyniku w dzienniku (punkt 1 zadania). */
    fun runOnce(context: Context, simulateTempDelta: Double = 0.0) {
        val request = OneTimeWorkRequestBuilder<WeatherWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(WeatherWorker.KEY_SIMULATE_TEMP_DELTA to simulateTempDelta))
            .build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
        Log.d(TAG, "WORK one-time enqueued id=${request.id} simulateDelta=$simulateTempDelta")
    }

    /**
     * Uzgadnia pracę ze stanem: włączone i dozwolone => jest jedno zadanie,
     * w przeciwnym razie nie ma żadnego. Wołane przy starcie i wznowieniu aplikacji.
     */
    fun sync(context: Context) {
        val enabled = NotificationPrefs.isEnabled(context)
        val blocked = WeatherNotifications.blockedReason(context)
        when {
            enabled && blocked == null -> schedulePeriodic(context)
            else -> {
                if (enabled) {
                    Log.d(TAG, "WORK sync: notifications blocked ($blocked) -> switching off")
                    NotificationPrefs.setEnabled(context, false)
                }
                cancelPeriodic(context)
            }
        }
    }
}