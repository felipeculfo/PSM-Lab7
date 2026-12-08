package com.example.weatheractivity

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.intArrayOf

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CityStorageTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clear() {
        context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun load_returnsEmptyWhenNothingSaved() {
        assertEquals("", CityStorage.load(context))
    }

    @Test
    fun save_thenLoad_returnsSavedCity() {
        CityStorage.save(context, "Tarnów")
        assertEquals("Tarnów", CityStorage.load(context))
    }

    @Test
    fun save_overwritesPreviousCity() {
        CityStorage.save(context, "Tarnów")
        CityStorage.save(context, "Chicago")
        assertEquals("Chicago", CityStorage.load(context))
    }
}