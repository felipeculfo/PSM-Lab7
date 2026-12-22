package com.example.weatheractivity

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherWorkTest {

    private val app = RuntimeEnvironment.getApplication()

    private fun data(temp: Double, icon: String = "10d") = WeatherData(
        city = "Tarnów", description = "deszcz", temp = temp, feelsLike = temp,
        humidity = 80, pressure = 1000, windSpeed = 2.0, iconCode = icon
    )

    @Before
    fun setUp() {
        listOf("weather_prefs", "notification_prefs").forEach {
            app.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
        }
        CityStorage.save(app, "Tarnów")
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    @After
    fun tearDown() {
        WeatherWorkerHooks.fetch = { city -> fetchWeather(city) }
    }

    private fun runWorker(): ListenableWorker.Result = runBlocking {
        TestListenableWorkerBuilder<WeatherWorker>(app).build().doWork()
    }

    private fun notificationCount(): Int =
        shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.size

    private fun uniqueWork(): List<WorkInfo> =
        WorkManager.getInstance(app).getWorkInfosForUniqueWork(WeatherWorkScheduler.UNIQUE_PERIODIC_NAME).get()

    // ---------- wynik "spróbuj ponownie" ----------

    @Test
    fun networkError_returnsRetry() {
        WeatherWorkerHooks.fetch = { throw WeatherException(WeatherError.NO_NETWORK) }
        assertEquals(ListenableWorker.Result.retry(), runWorker())
    }

    @Test
    fun apiKeyError_returnsFailure() {
        WeatherWorkerHooks.fetch = { throw WeatherException(WeatherError.API_KEY) }
        assertEquals(ListenableWorker.Result.failure(), runWorker())
    }

    // ---------- powiadomienie tylko przy zauważalnej zmianie ----------

    @Test
    fun firstRun_setsBaseline_withoutNotification() {
        WeatherWorkerHooks.fetch = { data(10.0) }
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertEquals(0, notificationCount())
        assertNotNull(NotificationPrefs.loadBaseline(app))
    }

    @Test
    fun smallChange_doesNotNotify() {
        NotificationPrefs.saveBaseline(app, WeatherSnapshot("Tarnów", 10.0, "10d"))
        WeatherWorkerHooks.fetch = { data(11.0) }
        runWorker()
        assertEquals(0, notificationCount())
    }

    @Test
    fun noticeableChange_notifiesOnce_andMovesBaseline() {
        NotificationPrefs.saveBaseline(app, WeatherSnapshot("Tarnów", 10.0, "10d"))
        WeatherWorkerHooks.fetch = { data(15.0) }
        runWorker()
        assertEquals(1, notificationCount())
        assertEquals(15.0, NotificationPrefs.loadBaseline(app)!!.tempC, 0.01)

        runWorker()                                   // to samo pobranie: już bez powiadomienia
        assertEquals(1, notificationCount())
    }

    // ---------- praca cykliczna: jedna, odwoływana ----------

    @Test
    fun schedulingManyTimes_keepsSinglePeriodicWork() {
        repeat(3) { WeatherWorkScheduler.schedulePeriodic(app) }
        assertEquals(1, uniqueWork().size)
    }

    @Test
    fun cancel_removesPeriodicWork() {
        WeatherWorkScheduler.schedulePeriodic(app)
        WeatherWorkScheduler.cancelPeriodic(app)
        assertTrue(uniqueWork().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun sync_cancelsWork_whenNotificationsGetBlocked() {
        NotificationPrefs.setEnabled(app, true)
        WeatherWorkScheduler.sync(app)
        assertEquals(1, uniqueWork().size)

        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)   // użytkownik wyłącza powiadomienia
        WeatherWorkScheduler.sync(app)

        assertTrue(uniqueWork().all { it.state == WorkInfo.State.CANCELLED })
        assertFalse(NotificationPrefs.isEnabled(app))
    }
}