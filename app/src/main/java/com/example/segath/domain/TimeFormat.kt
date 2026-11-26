package com.example.segath.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 3_600_000L
private const val DAY_MS = 86_400_000L

fun formatRelativeTime(
    tsMillis: Long,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): String {
    val diff = nowMillis - tsMillis
    return when {
        diff < MINUTE_MS -> "Hace instantes"
        diff < HOUR_MS -> "Hace ${diff / MINUTE_MS} min"
        diff < DAY_MS -> "Hace ${diff / HOUR_MS} h"
        else -> SimpleDateFormat("dd/MM HH:mm", Locale("es")).apply {
            this.timeZone = timeZone
        }.format(Date(tsMillis))
    }
}
