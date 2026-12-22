package com.example.weatheractivity

import kotlin.math.abs

const val TEMP_CHANGE_THRESHOLD_C = 3.0

data class WeatherSnapshot(
    val city: String,
    val tempC: Double,
    val iconCode: String
)

enum class ConditionGroup { CLEAR, CLOUDS, RAIN, THUNDERSTORM, SNOW, MIST, UNKNOWN }

/** Grupa z kodu ikony OpenWeather BEZ litery d/n, żeby zmierzch nie liczył się jako zmiana. */
fun conditionGroup(iconCode: String): ConditionGroup = when (iconCode.take(2)) {
    "01" -> ConditionGroup.CLEAR
    "02", "03", "04" -> ConditionGroup.CLOUDS
    "09", "10" -> ConditionGroup.RAIN
    "11" -> ConditionGroup.THUNDERSTORM
    "13" -> ConditionGroup.SNOW
    "50" -> ConditionGroup.MIST
    else -> ConditionGroup.UNKNOWN
}

data class WeatherChange(
    val tempDelta: Double,
    val temperatureNoticeable: Boolean,
    val conditionChanged: Boolean,
    val from: ConditionGroup,
    val to: ConditionGroup
)

/** null = zmiana nieznaczna, nie powiadamiamy. */
fun detectNoticeableChange(
    previous: WeatherSnapshot,
    current: WeatherSnapshot,
    tempThreshold: Double = TEMP_CHANGE_THRESHOLD_C
): WeatherChange? {
    val delta = current.tempC - previous.tempC
    val temperatureNoticeable = abs(delta) >= tempThreshold
    val from = conditionGroup(previous.iconCode)
    val to = conditionGroup(current.iconCode)
    val conditionChanged = from != to &&
            from != ConditionGroup.UNKNOWN && to != ConditionGroup.UNKNOWN

    return if (temperatureNoticeable || conditionChanged) {
        WeatherChange(delta, temperatureNoticeable, conditionChanged, from, to)
    } else {
        null
    }
}