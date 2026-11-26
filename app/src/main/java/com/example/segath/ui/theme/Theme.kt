package com.example.segath.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val SegathDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF06241C),
    primaryContainer = Color(0xFF1D4A3E),
    onPrimaryContainer = Color(0xFFBFEBDD),
    secondary = DarkPrimary,
    onSecondary = Color(0xFF06241C),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    error = StatusCriticalDark,
    onError = Color(0xFF3B0A06),
    outline = Color(0xFF3A4B48)
)

private val SegathLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8EBDF),
    onPrimaryContainer = Color(0xFF0A2F26),
    secondary = LightPrimary,
    onSecondary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMuted,
    error = StatusCriticalLight,
    onError = Color.White,
    outline = Color(0xFFB5C4BD)
)

@Composable
fun SegathTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalStatusPalette provides if (darkTheme) DarkStatusPalette else LightStatusPalette
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) SegathDarkColorScheme else SegathLightColorScheme,
            typography = Typography,
            content = content
        )
    }
}
