package com.example.segath.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThresholdsTest {

    @Test
    fun gasLevel_boundaries() {
        assertEquals(Level.NORMAL, gasLevel(200f))
        assertEquals(Level.WARNING, gasLevel(200.1f))
        assertEquals(Level.WARNING, gasLevel(300f))
        assertEquals(Level.CRITICAL, gasLevel(300.1f))
    }

    @Test
    fun temperatureLevel_boundaries() {
        assertEquals(Level.NORMAL, temperatureLevel(33f))
        assertEquals(Level.WARNING, temperatureLevel(33.1f))
        assertEquals(Level.WARNING, temperatureLevel(38f))
        assertEquals(Level.CRITICAL, temperatureLevel(38.1f))
    }

    @Test
    fun overallLevel_isWorstOfBoth() {
        assertEquals(Level.WARNING, overallLevel(SensorReading(250f, 20f, 1L)))
        assertEquals(Level.CRITICAL, overallLevel(SensorReading(100f, 40f, 1L)))
        assertEquals(Level.NORMAL, overallLevel(SensorReading(100f, 20f, 1L)))
    }

    @Test
    fun progress_isClampedForAbsurdValues() {
        assertEquals(1f, gasProgress(99999f), 0f)
        assertEquals(0f, gasProgress(-5f), 0f)
        assertEquals(0f, temperatureProgress(-10f), 0f)
        assertEquals(1f, temperatureProgress(500f), 0f)
        assertEquals(0.5f, gasProgress(250f), 0.0001f)
    }

    @Test
    fun celsiusToFahrenheit_matchesFormula() {
        assertEquals(32f, celsiusToFahrenheit(0f), 0.0001f)
        assertEquals(212f, celsiusToFahrenheit(100f), 0.0001f)
    }

    @Test
    fun isStale_after120s() {
        val reading = SensorReading(100f, 20f, 0L)
        assertFalse(isStale(reading, 120_000L))
        assertTrue(isStale(reading, 120_001L))
    }
}
