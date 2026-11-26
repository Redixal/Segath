package com.example.segath.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.segath.data.AuthRepository
import com.example.segath.data.DeviceRepository
import com.example.segath.data.SettingsRepository
import com.example.segath.domain.UserSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val auth: AuthRepository,
    private val devices: DeviceRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val uid = auth.authState.map { it?.uid }.distinctUntilChanged()

    val settings: StateFlow<UserSettings> = uid
        .flatMapLatest { id -> if (id == null) flowOf(UserSettings()) else settingsRepository.observe(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val deviceId: StateFlow<String?> = uid
        .flatMapLatest { id -> if (id == null) flowOf(null) else devices.observeLink(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun update(newSettings: UserSettings) {
        viewModelScope.launch {
            val id = auth.authState.first()?.uid ?: return@launch
            settingsRepository.update(id, newSettings)
        }
    }

    fun unlink() {
        viewModelScope.launch {
            val id = auth.authState.first()?.uid ?: return@launch
            devices.unlink(id)
        }
    }
}
