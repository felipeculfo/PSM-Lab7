package com.example.weatheractivity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherChangeTest {

    private fun snap(temp: Double, icon: String) = WeatherSnapshot("Tarnów", temp, icon)

    @Test
    fun sameReading_noChange() =
        assertNull(detectNoticeableChange(snap(10.0, "04d"), snap(10.0, "04d")))

    @Test
    fun smallTemperatureDrift_isNotNoticeable() =
        assertNull(detectNoticeableChange(snap(10.0, "04d"), snap(12.9, "04d")))

    @Test
    fun temperatureAtThreshold_isNoticeable() {
        val change = detectNoticeableChange(snap(10.0, "04d"), snap(13.0, "04d"))
        assertNotNull(change)
        assertTrue(change!!.temperatureNoticeable)
        assertFalse(change.conditionChanged)
    }

    @Test
    fun temperatureDrop_isNoticeable_withNegativeDelta() {
        val change = detectNoticeableChange(snap(10.0, "04d"), snap(6.5, "04d"))
        assertNotNull(change)
        assertEquals(-3.5, change!!.tempDelta, 0.001)
    }

    @Test
    fun dayToNight_isNotAChange() =
        assertNull(detectNoticeableChange(snap(10.0, "04d"), snap(10.5, "04n")))

    @Test
    fun cloudVariants_areOneGroup() =
        assertNull(detectNoticeableChange(snap(10.0, "02d"), snap(10.0, "04d")))

    @Test
    fun clearToRain_isNoticeable() {
        val change = detectNoticeableChange(snap(10.0, "01d"), snap(10.0, "10d"))
        assertNotNull(change)
        assertTrue(change!!.conditionChanged)
        assertEquals(ConditionGroup.CLEAR, change.from)
        assertEquals(ConditionGroup.RAIN, change.to)
    }

    @Test
    fun missingIcons_doNotCountAsConditionChange() =
        assertNull(detectNoticeableChange(snap(10.0, ""), snap(10.0, "10d")))

    @Test
    fun groupMapping() {
        assertEquals(ConditionGroup.THUNDERSTORM, conditionGroup("11n"))
        assertEquals(ConditionGroup.SNOW, conditionGroup("13d"))
        assertEquals(ConditionGroup.MIST, conditionGroup("50d"))
        assertEquals(ConditionGroup.UNKNOWN, conditionGroup(""))
    }
}