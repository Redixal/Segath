package com.example.segath.domain

data class SensorReading(
    val gasPpm: Float,
    val temperatureC: Float,
    val tsMillis: Long
)

enum class Level { NORMAL, WARNING, CRITICAL }

enum class AlertSeverity { CRITICAL, WARNING }

enum class AlertType { GAS, TEMPERATURE }

data class AlertItem(
    val id: String,
    val title: String,
    val description: String,
    val tsMillis: Long,
    val severity: AlertSeverity,
    val type: AlertType,
    val read: Boolean
)

data class NewAlert(
    val title: String,
    val description: String,
    val severity: AlertSeverity,
    val type: AlertType
)

data class UserSettings(
    val push: Boolean = true,
    val highTemp: Boolean = true,
    val celsius: Boolean = true
)

data class AuthUser(
    val uid: String,
    val email: String,
    val displayName: String?
)
