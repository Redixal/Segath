package com.example.segath.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.segath.data.AuthRepository
import com.example.segath.data.LocalPrefs
import com.example.segath.domain.AuthUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val auth: AuthRepository,
    private val prefs: LocalPrefs
) : ViewModel() {

    val user: StateFlow<AuthUser?> = auth.authState
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _sessionReady = MutableStateFlow(false)

    /** Falso hasta que Firebase informa si hay sesión guardada; evita mostrar el login por un instante. */
    val sessionReady: StateFlow<Boolean> = _sessionReady.asStateFlow()

    private val _onboardingSeen = MutableStateFlow(prefs.onboardingSeen)
    val onboardingSeen: StateFlow<Boolean> = _onboardingSeen.asStateFlow()

    private val _darkMode = MutableStateFlow(prefs.darkMode)
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    init {
        viewModelScope.launch {
            auth.authState.first()
            _sessionReady.value = true
        }
    }

    fun finishOnboarding() {
        prefs.onboardingSeen = true
        _onboardingSeen.value = true
    }

    fun setDarkMode(enabled: Boolean) {
        prefs.darkMode = enabled
        _darkMode.value = enabled
    }

    fun signOut() {
        auth.signOut()
    }
}
