package com.example.weatheractivity

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Locale

object WeatherNotifications {
    const val CHANNEL_ID = "weather_changes_channel"
    private const val NOTIFICATION_ID_TEST = 1001
    private const val NOTIFICATION_ID_CHANGE = 1002   // stały: nowe powiadomienie zastępuje poprzednie

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_weather_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_weather_desc)
        }
        manager.createNotificationChannel(channel)
    }

    sealed interface SendResult {
        data object Sent : SendResult
        data object AppDisabled : SendResult
        data object ChannelDisabled : SendResult
        data object MissingPermission : SendResult
    }

    /** null = można wysyłać powiadomienia. W przeciwnym razie powód blokady. */
    fun blockedReason(context: Context): SendResult? {
        ensureChannel(context)

        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return SendResult.AppDisabled
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = manager.getNotificationChannel(CHANNEL_ID)
            if (channel?.importance == NotificationManager.IMPORTANCE_NONE) {
                return SendResult.ChannelDisabled
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return SendResult.MissingPermission
        }
        return null
    }

    @SuppressLint("MissingPermission")   // zgodę sprawdza blockedReason tuż wyżej
    private fun post(context: Context, id: Int, title: String, text: String): SendResult {
        blockedReason(context)?.let { return it }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher) // najlepiej podmienić na własną ikonę monochromatyczną
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(id, notification)
            SendResult.Sent
        } catch (_: SecurityException) {
            SendResult.MissingPermission
        }
    }

    fun showTestNotification(context: Context, city: String): SendResult =
        post(
            context,
            NOTIFICATION_ID_TEST,
            context.getString(R.string.notification_test_title),
            context.getString(R.string.notification_test_body, city)
        )

    fun showWeatherChange(context: Context, data: WeatherData, change: WeatherChange): SendResult {
        val locale = Locale.getDefault()
        val temp = String.format(locale, "%.1f", data.temp)
        val reasons = buildList {
            if (change.temperatureNoticeable) {
                add(
                    context.getString(
                        R.string.notification_reason_temp,
                        String.format(locale, "%+.1f", change.tempDelta)
                    )
                )
            }
            if (change.conditionChanged) {
                add(context.getString(R.string.notification_reason_condition))
            }
        }
        val text = context.getString(R.string.notification_change_body, temp, data.description) +
                " " + reasons.joinToString(" ")

        return post(
            context,
            NOTIFICATION_ID_CHANGE,
            context.getString(R.string.notification_change_title, data.city),
            text
        )
    }
}