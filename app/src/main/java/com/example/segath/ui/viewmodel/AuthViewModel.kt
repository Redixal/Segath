package com.example.segath.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.segath.data.AuthRepository
import com.example.segath.domain.isValidEmail
import com.example.segath.domain.isValidPassword
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val resetSent: Boolean = false
)

class AuthViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun signIn(email: String, password: String) {
        if (!isValidEmail(email)) return fail("Escribe un correo válido")
        if (password.isEmpty()) return fail("Escribe tu contraseña")
        launchCall { auth.signIn(email, password) }
    }

    fun register(name: String, email: String, password: String) {
        if (name.isBlank()) return fail("Escribe tu nombre")
        if (!isValidEmail(email)) return fail("Escribe un correo válido")
        if (!isValidPassword(password)) return fail("La contraseña debe tener al menos 6 caracteres")
        launchCall { auth.register(name, email, password) }
    }

    fun signInWithGoogle(idToken: String) {
        launchCall { auth.signInWithGoogleIdToken(idToken) }
    }

    fun sendReset(email: String) {
        if (!isValidEmail(email)) return fail("Escribe un correo válido")
        launchCall(onSuccess = { _state.update { it.copy(resetSent = true) } }) { auth.sendPasswordReset(email) }
    }

    fun showError(message: String) = fail(message)

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    /** Vuelve al estado inicial (sin error ni aviso de correo enviado). */
    fun clearAll() {
        _state.value = AuthUiState()
    }

    private fun fail(message: String) {
        _state.update { it.copy(loading = false, error = message) }
    }

    private fun launchCall(onSuccess: () -> Unit = {}, call: suspend () -> Result<Unit>) {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            call()
                .onSuccess {
                    _state.update { it.copy(loading = false) }
                    onSuccess()
                }
                .onFailure { e -> fail(e.message ?: "No se pudo completar la acción. Intenta de nuevo") }
        }
    }
}
