package com.example.weatheractivity

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocationPermissionFlagTest {

    private val app = RuntimeEnvironment.getApplication()

    @Before
    fun resetFlag() {
        app.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun neverAsked_isNotAsked() {
        assertEquals(LocationPermissionState.NOT_ASKED, currentLocationPermissionState(app))
    }

    @Test
    fun afterDenial_isPermanent() {
        markLocationRequested(app)
        onLocationPermissionResult(app, granted = false)
        assertEquals(LocationPermissionState.DENIED_PERMANENTLY, currentLocationPermissionState(app))
    }

    @Test
    fun expiredOneTimeGrant_asksAgain() {
        markLocationRequested(app)
        onLocationPermissionResult(app, granted = true)   // zgoda była, potem wygasła
        assertEquals(LocationPermissionState.NOT_ASKED, currentLocationPermissionState(app))
    }

    @Test
    fun grantedPermission_isGranted() {
        shadowOf(app).grantPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        assertEquals(LocationPermissionState.GRANTED, currentLocationPermissionState(app))
    }

    @Test
    fun afterVisitingSettings_asksSystemAgain() {
        markLocationRequested(app)
        onLocationPermissionResult(app, granted = false)
        assertEquals(LocationPermissionState.DENIED_PERMANENTLY, currentLocationPermissionState(app))

        openAppSettings(app)                              // użytkownik poszedł do ustawień

        assertEquals(LocationPermissionState.NOT_ASKED, currentLocationPermissionState(app))
    }
}