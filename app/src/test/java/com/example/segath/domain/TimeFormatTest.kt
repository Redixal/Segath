package com.example.segath.domain

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val base = 1_700_000_000_000L // 2023-11-14 22:13:20 UTC

    @Test
    fun lessThanMinute() {
        assertEquals("Hace instantes", formatRelativeTime(base, base + 59_000L, utc))
    }

    @Test
    fun minutes() {
        assertEquals("Hace 5 min", formatRelativeTime(base, base + 5 * 60_000L, utc))
    }

    @Test
    fun hours() {
        assertEquals("Hace 2 h", formatRelativeTime(base, base + 2 * 3_600_000L, utc))
    }

    @Test
    fun olderThanADay_usesDateAndTime() {
        assertEquals("14/11 22:13", formatRelativeTime(base, base + 2 * 86_400_000L, utc))
    }

    @Test
    fun futureTimestamp_isTreatedAsNow() {
        assertEquals("Hace instantes", formatRelativeTime(base + 10_000L, base, utc))
    }
}
