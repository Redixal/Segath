package com.example.segath.data

import com.example.segath.domain.SensorReading

/** Convierte el mapa crudo de Firebase en una lectura; cualquier dato dudoso devuelve null. */
fun parseReading(raw: Map<String, Any?>?): SensorReading? {
    if (raw == null) return null
    val gas = (raw["gasPpm"] as? Number)?.toFloat() ?: return null
    val temp = (raw["temperatureC"] as? Number)?.toFloat() ?: return null
    val ts = (raw["ts"] as? Number)?.toLong() ?: return null
    if (!gas.isFinite() || !temp.isFinite()) return null
    if (ts <= 0L) return null
    return SensorReading(gasPpm = gas, temperatureC = temp, tsMillis = ts)
}
