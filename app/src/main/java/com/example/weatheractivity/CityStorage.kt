package com.example.weatheractivity

import android.content.Context

object CityStorage {
    private const val PREFS_NAME = "weather_prefs"
    private const val KEY_LAST_CITY = "last_city"

    fun load(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_CITY, "")
            .orEmpty()

    fun save(context: Context, city: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_CITY, city)
            .apply()   // zapis w tle; commit() blokowałby wątek
    }
}