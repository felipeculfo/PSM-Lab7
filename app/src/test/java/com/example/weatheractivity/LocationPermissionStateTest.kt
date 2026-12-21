package com.example.weatheractivity

import org.junit.Assert.assertEquals
import org.junit.Test

class LocationPermissionStateTest {

    @Test
    fun neverAsked_isNotAsked() =
        assertEquals(LocationPermissionState.NOT_ASKED, classifyLocationPermission(false, false, false))

    @Test
    fun granted_isGranted() =
        assertEquals(LocationPermissionState.GRANTED, classifyLocationPermission(true, false, true))

    @Test
    fun deniedOnce_isDeniedOnce() =
        assertEquals(LocationPermissionState.DENIED_ONCE, classifyLocationPermission(false, true, true))

    @Test
    fun deniedPermanently_isDeniedPermanently() =
        assertEquals(LocationPermissionState.DENIED_PERMANENTLY, classifyLocationPermission(false, false, true))

    @Test
    fun grantedWinsOverEverything() =
        assertEquals(LocationPermissionState.GRANTED, classifyLocationPermission(true, true, true))
}