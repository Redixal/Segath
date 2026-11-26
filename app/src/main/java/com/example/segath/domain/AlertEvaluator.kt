package com.example.segath.domain

import java.util.Locale

/**
 * Detecta subidas de nivel entre dos lecturas consecutivas.
 * Sin lectura previa no hay alerta: solo fija la línea base.
 */
class AlertEvaluator {

    fun evaluate(
        previous: SensorReading?,
        current: SensorReading,
        highTempEnabled: Boolean
    ): List<NewAlert> {
        if (previous == null) return emptyList()

        val alerts = mutableListOf<NewAlert>()

        val gasNow = gasLevel(current.gasPpm)
        if (gasNow > gasLevel(previous.gasPpm)) {
            val value = String.format(Locale.US, "%.0f ppm", current.gasPpm)
            alerts += if (gasNow == Level.CRITICAL) {
                NewAlert(
                    title = "¡Fuga de gas detectada!",
                    description = "Concentración crítica de gas: $value.",
                    severity = AlertSeverity.CRITICAL,
                    type = AlertType.GAS
                )
            } else {
                NewAlert(
                    title = "Gas elevado",
                    description = "Concentración de gas: $value.",
                    severity = AlertSeverity.WARNING,
                    type = AlertType.GAS
                )
            }
        }

        val tempNow = temperatureLevel(current.temperatureC)
        if (highTempEnabled && tempNow > temperatureLevel(previous.temperatureC)) {
            val value = String.format(Locale.US, "%.1f °C", current.temperatureC)
            alerts += if (tempNow == Level.CRITICAL) {
                NewAlert(
                    title = "¡Temperatura extrema!",
                    description = "Calor peligroso detectado: $value.",
                    severity = AlertSeverity.CRITICAL,
                    type = AlertType.TEMPERATURE
                )
            } else {
                NewAlert(
                    title = "Temperatura elevada",
                    description = "Temperatura: $value.",
                    severity = AlertSeverity.WARNING,
                    type = AlertType.TEMPERATURE
                )
            }
        }

        return alerts
    }
}
