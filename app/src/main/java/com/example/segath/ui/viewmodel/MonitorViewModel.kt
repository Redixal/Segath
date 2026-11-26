package com.example.segath.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.segath.data.AlertNotifier
import com.example.segath.data.AlertRepository
import com.example.segath.data.AuthRepository
import com.example.segath.data.DeviceRepository
import com.example.segath.data.SettingsRepository
import com.example.segath.data.UserFacingException
import com.example.segath.domain.AlertEvaluator
import com.example.segath.domain.Level
import com.example.segath.domain.SensorReading
import com.example.segath.domain.isStale
import com.example.segath.domain.isValidDeviceId
import com.example.segath.domain.isValidPairingCode
import com.example.segath.domain.overallLevel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MonitorUiState {
    data object Loading : MonitorUiState
    data object NoDevice : MonitorUiState
    data class Ready(
        val reading: SensorReading?,
        val history: List<SensorReading>,
        val stale: Boolean,
        val level: Level?
    ) : MonitorUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MonitorViewModel(
    private val auth: AuthRepository,
    private val devices: DeviceRepository,
    private val alerts: AlertRepository,
    private val settings: SettingsRepository,
    private val notifier: AlertNotifier,
    private val clock: () -> Long
) : ViewModel() {

    private data class Target(val uid: String, val deviceId: String)

    private val evaluator = AlertEvaluator()

    val state: StateFlow<MonitorUiState> = linkedDevice()
        .flatMapLatest { target ->
            if (target == null) flowOf(MonitorUiState.NoDevice) else ready(target.deviceId)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MonitorUiState.Loading)

    init {
        // Las alertas se evalúan mientras el ViewModel vive (app abierta o en segundo plano reciente).
        viewModelScope.launch {
            linkedDevice()
                .flatMapLatest { target -> if (target == null) emptyFlow() else evaluateAlerts(target) }
                .collect { }
        }
    }

    suspend fun link(id: String, code: String): Result<Unit> {
        val deviceId = id.trim()
        val pairingCode = code.trim()
        if (!isValidDeviceId(deviceId)) {
            return Result.failure(
                UserFacingException("ID de módulo no válido. Usa letras, números, guion o guion bajo (3 a 32 caracteres)")
            )
        }
        if (!isValidPairingCode(pairingCode)) {
            return Result.failure(UserFacingException("El código debe tener al menos 6 caracteres, sin espacios"))
        }
        val uid = auth.authState.first()?.uid
            ?: return Result.failure(UserFacingException("Tu sesión no es válida. Vuelve a iniciar sesión"))
        return devices.link(uid, deviceId, pairingCode)
    }

    private fun linkedDevice(): Flow<Target?> = auth.authState
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(null)
            } else {
                devices.observeLink(uid).map { deviceId -> deviceId?.let { Target(uid, it) } }
            }
        }

    private fun ready(deviceId: String): Flow<MonitorUiState> =
        combine(devices.observeLatest(deviceId), devices.observeRecent(deviceId), ticker()) { latest, history, now ->
            MonitorUiState.Ready(
                reading = latest,
                history = history,
                stale = latest?.let { isStale(it, now) } ?: false,
                level = latest?.let { overallLevel(it) }
            )
        }

    private fun ticker(): Flow<Long> = flow {
        while (true) {
            emit(clock())
            delay(TICK_MS)
        }
    }

    private fun evaluateAlerts(target: Target): Flow<Unit> = flow {
        // La línea base vive solo mientras dure esta sesión/módulo: al cambiar de usuario se reinicia.
        var previous: SensorReading? = null
        combine(devices.observeLatest(target.deviceId), settings.observe(target.uid)) { reading, userSettings ->
            reading to userSettings
        }.collect { (reading, userSettings) ->
            if (reading == null) return@collect
            val now = clock()
            if (!isStale(reading, now)) {
                evaluator.evaluate(previous, reading, userSettings.highTemp).forEach { alert ->
                    alerts.add(target.uid, alert, now)
                    if (userSettings.push) notifier.notify(alert.title, alert.description)
                }
            }
            previous = reading
        }
    }

    private companion object {
        const val TICK_MS = 15_000L
    }
}
