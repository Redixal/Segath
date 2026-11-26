package com.example.segath.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationTest {

    @Test
    fun deviceId_acceptsSimple() {
        assertTrue(isValidDeviceId("segath-01"))
        assertTrue(isValidDeviceId("A_b-9"))
    }

    @Test
    fun deviceId_rejectsIllegalChars() {
        listOf("", " ", "a b", "a/b", "a.b", "a#b", "a\$b", "a[b]", "ab", "a".repeat(33)).forEach {
            assertFalse("debería rechazar '$it'", isValidDeviceId(it))
        }
    }

    @Test
    fun email_and_password_rules() {
        assertTrue(isValidEmail("a@b.co"))
        assertFalse(isValidEmail("a@b"))
        assertFalse(isValidEmail(""))
        assertFalse(isValidPassword("12345"))
        assertTrue(isValidPassword("123456"))
    }

    @Test
    fun pairingCode_rules() {
        assertTrue(isValidPairingCode("abc123"))
        assertFalse(isValidPairingCode("abc12"))
        assertFalse(isValidPairingCode("abc 123"))
    }

    @Test
    fun authErrorMessage_mapsKnownCodes() {
        assertEquals("Correo o contraseña incorrectos", authErrorMessage("ERROR_INVALID_CREDENTIAL"))
        assertEquals("Correo o contraseña incorrectos", authErrorMessage("ERROR_USER_NOT_FOUND"))
        assertEquals("Ese correo ya está registrado", authErrorMessage("ERROR_EMAIL_ALREADY_IN_USE"))
        assertEquals("Sin conexión a internet", authErrorMessage("ERROR_NETWORK_REQUEST_FAILED"))
        val generic = "No se pudo completar la acción. Intenta de nuevo"
        assertEquals(generic, authErrorMessage(null))
        assertEquals(generic, authErrorMessage("ERROR_SOMETHING_NEW"))
    }
}
