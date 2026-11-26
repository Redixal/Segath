package com.example.segath.domain

object Thresholds {
    const val GAS_WARNING = 900f
    const val GAS_CRITICAL = 950f
    const val TEMP_WARNING = 33f
    const val TEMP_CRITICAL = 38f
    const val STALE_AFTER_MS = 120_000L

    const val GAS_PROGRESS_MAX = 1000f
    const val TEMP_PROGRESS_MAX = 60f
}

fun gasLevel(ppm: Float): Level = when {
    ppm > Thresholds.GAS_CRITICAL -> Level.CRITICAL
    ppm > Thresholds.GAS_WARNING -> Level.WARNING
    else -> Level.NORMAL
}

fun temperatureLevel(c: Float): Level = when {
    c > Thresholds.TEMP_CRITICAL -> Level.CRITICAL
    c > Thresholds.TEMP_WARNING -> Level.WARNING
    else -> Level.NORMAL
}

fun overallLevel(r: SensorReading): Level {
    val gas = gasLevel(r.gasPpm)
    val temp = temperatureLevel(r.temperatureC)
    return if (gas >= temp) gas else temp
}

fun gasProgress(ppm: Float): Float =
    if (ppm.isNaN()) 0f else (ppm / Thresholds.GAS_PROGRESS_MAX).coerceIn(0f, 1f)

fun temperatureProgress(c: Float): Float =
    if (c.isNaN()) 0f else (c / Thresholds.TEMP_PROGRESS_MAX).coerceIn(0f, 1f)

fun celsiusToFahrenheit(c: Float): Float = c * 9f / 5f + 32f

fun isStale(reading: SensorReading, nowMillis: Long): Boolean =
    nowMillis - reading.tsMillis > Thresholds.STALE_AFTER_MS
