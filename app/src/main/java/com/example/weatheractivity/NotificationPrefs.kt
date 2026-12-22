package com.example.weatheractivity

import android.content.Context
import androidx.core.content.edit

object NotificationPrefs {
    private const val PREFS_NAME = "notification_prefs"
    private const val KEY_ENABLED = "alerts_enabled"
    private const val KEY_BASE_CITY = "baseline_city"
    private const val KEY_BASE_TEMP = "baseline_temp"
    private const val KEY_BASE_ICON = "baseline_icon"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) =
        prefs(context).edit { putBoolean(KEY_ENABLED, enabled) }

    /** Odczyt z ostatniego powiadomienia (albo pierwszy zapisany), z którym porównujemy kolejne. */
    fun loadBaseline(context: Context): WeatherSnapshot? {
        val p = prefs(context)
        val city = p.getString(KEY_BASE_CITY, null) ?: return null
        return WeatherSnapshot(
            city = city,
            tempC = p.getFloat(KEY_BASE_TEMP, 0f).toDouble(),
            iconCode = p.getString(KEY_BASE_ICON, "").orEmpty()
        )
    }

    fun saveBaseline(context: Context, snapshot: WeatherSnapshot) = prefs(context).edit {
        putString(KEY_BASE_CITY, snapshot.city)
        putFloat(KEY_BASE_TEMP, snapshot.tempC.toFloat())
        putString(KEY_BASE_ICON, snapshot.iconCode)
    }

    fun clearBaseline(context: Context) = prefs(context).edit {
        remove(KEY_BASE_CITY)
        remove(KEY_BASE_TEMP)
        remove(KEY_BASE_ICON)
    }
}