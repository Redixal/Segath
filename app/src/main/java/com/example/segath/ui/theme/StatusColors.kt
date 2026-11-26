package com.example.segath.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.segath.domain.Level

@Immutable
data class StatusPalette(
    val safe: Color,
    val warning: Color,
    val critical: Color
)

val DarkStatusPalette = StatusPalette(StatusSafeDark, StatusWarningDark, StatusCriticalDark)
val LightStatusPalette = StatusPalette(StatusSafeLight, StatusWarningLight, StatusCriticalLight)

val LocalStatusPalette = staticCompositionLocalOf { DarkStatusPalette }

/** Color de un nivel de seguridad; sin dato (null) usa el gris del tema. */
@Composable
fun Level?.statusColor(): Color {
    val palette = LocalStatusPalette.current
    return when (this) {
        Level.NORMAL -> palette.safe
        Level.WARNING -> palette.warning
        Level.CRITICAL -> palette.critical
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}
