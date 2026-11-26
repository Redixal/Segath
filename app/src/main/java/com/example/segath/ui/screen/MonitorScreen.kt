package com.example.segath.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.segath.domain.SensorReading
import com.example.segath.domain.celsiusToFahrenheit
import com.example.segath.domain.gasProgress
import com.example.segath.domain.temperatureProgress
import com.example.segath.domain.formatRelativeTime
import com.example.segath.domain.gasLevel
import com.example.segath.domain.temperatureLevel
import com.example.segath.ui.components.SensorCard
import com.example.segath.ui.components.StatusHeroCard
import com.example.segath.ui.viewmodel.MonitorUiState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun MonitorScreen(
    state: MonitorUiState,
    celsius: Boolean,
    onLink: suspend (id: String, code: String) -> Result<Unit>
) {
    when (state) {
        MonitorUiState.Loading -> LoadingStateView("Conectando con tu módulo…")
        MonitorUiState.NoDevice -> LinkDeviceScreen(onLink = onLink)
        is MonitorUiState.Ready -> ReadyContent(state, celsius)
    }
}

@Composable
private fun ReadyContent(state: MonitorUiState.Ready, celsius: Boolean) {
    // Refresca el texto "hace X min" sin depender de que lleguen lecturas nuevas.
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(30_000L)
            value = System.currentTimeMillis()
        }
    }

    val reading: SensorReading? = state.reading
    val sorted = state.history.sortedBy { it.tsMillis }
    val lastUpdate = reading?.let { formatRelativeTime(it.tsMillis, now) } ?: ""

    val gasText = reading?.let { String.format(Locale.US, "%.0f ppm", it.gasPpm) } ?: "--"
    val tempValue = reading?.temperatureC?.let { if (celsius) it else celsiusToFahrenheit(it) }
    val tempText = tempValue?.let { String.format(Locale.US, "%.1f %s", it, if (celsius) "°C" else "°F") } ?: "--"

    val gasHistory = sorted.map { it.gasPpm }
    val tempHistory = sorted.map {
        val t = it.temperatureC
        if (celsius) t else celsiusToFahrenheit(t)
    }
    val tempRange = if (celsius) 0f..60f
    else celsiusToFahrenheit(0f)..celsiusToFahrenheit(60f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StatusHeroCard(level = state.level, stale = state.stale, lastUpdateText = lastUpdate)

        SensorCard(
            title = "Gas",
            icon = Icons.Default.Cloud,
            valueText = gasText,
            level = reading?.let { gasLevel(it.gasPpm) },
            progress = reading?.let { gasProgress(it.gasPpm) } ?: 0f,
            history = gasHistory,
            historyRange = 0f..1000f,
            dimmed = state.stale
        )

        SensorCard(
            title = "Temperatura",
            icon = Icons.Default.Thermostat,
            valueText = tempText,
            level = reading?.let { temperatureLevel(it.temperatureC) },
            progress = reading?.let { temperatureProgress(it.temperatureC) } ?: 0f,
            history = tempHistory,
            historyRange = tempRange,
            dimmed = state.stale
        )
    }
}
