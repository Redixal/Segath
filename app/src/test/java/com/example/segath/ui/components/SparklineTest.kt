package com.example.segath.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SparklineTest {

    @Test
    fun normalizeSeries_scalesToUnit() {
        assertEquals(listOf(0f, 0.5f, 1f), normalizeSeries(listOf(0f, 5f, 10f), 0f, 10f))
    }

    @Test
    fun normalizeSeries_clampsOutOfRange() {
        assertEquals(listOf(0f, 1f), normalizeSeries(listOf(-5f, 15f), 0f, 10f))
    }

    @Test
    fun normalizeSeries_emptyAndFlat() {
        assertTrue(normalizeSeries(emptyList(), 0f, 10f).isEmpty())
        assertEquals(listOf(0.5f, 0.5f), normalizeSeries(listOf(3f, 7f), 5f, 5f))
    }
}
