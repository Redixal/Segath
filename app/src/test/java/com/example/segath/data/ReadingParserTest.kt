package com.example.segath.data

import com.example.segath.domain.SensorReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingParserTest {

    private fun map(
        gas: Any? = 120.5,
        temp: Any? = 28.4,
        ts: Any? = 1000L
    ): Map<String, Any?> = mapOf("gasPpm" to gas, "temperatureC" to temp, "ts" to ts)

    @Test
    fun parses_validMap() {
        assertEquals(SensorReading(120.5f, 28.4f, 1000L), parseReading(map()))
    }

    @Test
    fun parses_numbersOfAnyNumericType() {
        assertEquals(SensorReading(120f, 28f, 5L), parseReading(map(gas = 120L, temp = 28, ts = 5.0)))
    }

    @Test
    fun returns_null_for_null_map() {
        assertNull(parseReading(null))
    }

    @Test
    fun returns_null_when_field_missing() {
        assertNull(parseReading(mapOf("temperatureC" to 20.0, "ts" to 1L)))
        assertNull(parseReading(mapOf("gasPpm" to 20.0, "ts" to 1L)))
        assertNull(parseReading(mapOf("gasPpm" to 20.0, "temperatureC" to 20.0)))
    }

    @Test
    fun returns_null_when_not_numeric() {
        assertNull(parseReading(map(gas = "abc")))
        assertNull(parseReading(map(temp = "x")))
        assertNull(parseReading(map(ts = "1000")))
        assertNull(parseReading(map(gas = null)))
    }

    @Test
    fun returns_null_for_nan_or_infinite() {
        assertNull(parseReading(map(gas = Double.NaN)))
        assertNull(parseReading(map(temp = Double.POSITIVE_INFINITY)))
    }

    @Test
    fun returns_null_when_ts_not_positive() {
        assertNull(parseReading(map(ts = 0L)))
        assertNull(parseReading(map(ts = -5L)))
    }
}
