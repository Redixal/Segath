package com.example.segath.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertEvaluatorTest {

    private val evaluator = AlertEvaluator()

    private fun reading(gas: Float, temp: Float, ts: Long = 1L) = SensorReading(gas, temp, ts)

    @Test
    fun firstReading_createsNoAlert() {
        val alerts = evaluator.evaluate(null, reading(400f, 50f), highTempEnabled = true)
        assertTrue(alerts.isEmpty())
    }

    @Test
    fun gasRisingToWarning_createsOneWarningGasAlert() {
        val alerts = evaluator.evaluate(reading(100f, 20f), reading(250f, 20f, 2L), highTempEnabled = true)
        assertEquals(1, alerts.size)
        assertEquals(AlertType.GAS, alerts[0].type)
        assertEquals(AlertSeverity.WARNING, alerts[0].severity)
        assertTrue(alerts[0].description.contains("250"))
    }

    @Test
    fun gasRisingWarningToCritical_createsCriticalAlert() {
        val alerts = evaluator.evaluate(reading(250f, 20f), reading(350f, 20f, 2L), highTempEnabled = true)
        assertEquals(1, alerts.size)
        assertEquals(AlertSeverity.CRITICAL, alerts[0].severity)
        assertEquals(AlertType.GAS, alerts[0].type)
    }

    @Test
    fun sameLevelAgain_createsNoAlert() {
        val same = reading(250f, 20f)
        assertTrue(evaluator.evaluate(same, same, highTempEnabled = true).isEmpty())
        assertTrue(evaluator.evaluate(same, reading(270f, 20f, 2L), highTempEnabled = true).isEmpty())
    }

    @Test
    fun levelFalling_createsNoAlert() {
        val alerts = evaluator.evaluate(reading(350f, 40f), reading(100f, 20f, 2L), highTempEnabled = true)
        assertTrue(alerts.isEmpty())
    }

    @Test
    fun temperatureAlert_suppressedWhenHighTempDisabled() {
        val previous = reading(100f, 20f)
        val current = reading(250f, 40f, 2L)
        val alerts = evaluator.evaluate(previous, current, highTempEnabled = false)
        assertEquals(1, alerts.size)
        assertEquals(AlertType.GAS, alerts[0].type)
    }

    @Test
    fun gasAndTempBothRise_createsTwoAlerts() {
        val alerts = evaluator.evaluate(reading(100f, 20f), reading(250f, 40f, 2L), highTempEnabled = true)
        assertEquals(2, alerts.size)
        assertEquals(setOf(AlertType.GAS, AlertType.TEMPERATURE), alerts.map { it.type }.toSet())
    }
}
