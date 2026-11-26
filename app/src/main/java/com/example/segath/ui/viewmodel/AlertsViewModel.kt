package com.example.segath.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.segath.data.AlertRepository
import com.example.segath.data.AuthRepository
import com.example.segath.domain.AlertItem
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
class AlertsViewModel(
    private val auth: AuthRepository,
    private val alertRepository: AlertRepository
) : ViewModel() {

    val alerts: StateFlow<List<AlertItem>> = auth.authState
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) flowOf(emptyList()) else alertRepository.observe(uid)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val unreadCount: StateFlow<Int> = alerts
        .map { list -> list.count { !it.read } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    fun markAllRead() {
        viewModelScope.launch {
            val uid = auth.authState.first()?.uid ?: return@launch
            val unreadIds = alerts.value.filter { !it.read }.map { it.id }
            alertRepository.markRead(uid, unreadIds)
        }
    }

    fun clear() {
        viewModelScope.launch {
            val uid = auth.authState.first()?.uid ?: return@launch
            alertRepository.clear(uid)
        }
    }
}
