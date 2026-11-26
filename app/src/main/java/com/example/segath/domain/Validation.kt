package com.example.segath.domain

private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$")
private val DEVICE_ID_REGEX = Regex("^[A-Za-z0-9_-]{3,32}$")

fun isValidEmail(s: String): Boolean = EMAIL_REGEX.matches(s.trim())

fun isValidPassword(s: String): Boolean = s.length >= 6

fun isValidDeviceId(s: String): Boolean = DEVICE_ID_REGEX.matches(s)

fun isValidPairingCode(s: String): Boolean =
    s.length in 6..64 && s.none { it.isWhitespace() }

fun authErrorMessage(code: String?): String = when (code) {
    "ERROR_INVALID_CREDENTIAL",
    "ERROR_USER_NOT_FOUND",
    "ERROR_WRONG_PASSWORD",
    "ERROR_INVALID_EMAIL" -> "Correo o contraseña incorrectos"
    "ERROR_EMAIL_ALREADY_IN_USE" -> "Ese correo ya está registrado"
    "ERROR_NETWORK_REQUEST_FAILED" -> "Sin conexión a internet"
    "ERROR_WEAK_PASSWORD" -> "La contraseña es demasiado débil"
    "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Espera unos minutos"
    else -> "No se pudo completar la acción. Intenta de nuevo"
}
