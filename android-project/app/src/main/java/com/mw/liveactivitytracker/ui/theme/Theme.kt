package com.mw.liveactivitytracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.mw.liveactivitytracker.data.model.ThemeMode

data class MwExtendedColors(
    val glassSurface: Color,
    val glassBorder: Color,
    val subtleSurface: Color,
    val textMuted: Color
)

val LocalMwColors = staticCompositionLocalOf {
    MwExtendedColors(
        glassSurface = DarkSurface,
        glassBorder = DarkBorder,
        subtleSurface = DarkSurfaceElevated,
        textMuted = DarkTextSecondary
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryPurple,
    onPrimary = Color.White,
    secondary = ElectricBlue,
    onSecondary = Color.White,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = SemanticDanger
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryPurple,
    onPrimary = Color.White,
    secondary = ElectricBlue,
    onSecondary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = SemanticDanger
)

@Composable
fun MwLiveActivityTrackerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extended = if (useDark) {
        MwExtendedColors(
            glassSurface = Color(0xCC141624),
            glassBorder = Color(0x28FFFFFF),
            subtleSurface = DarkSurfaceElevated,
            textMuted = DarkTextSecondary
        )
    } else {
        MwExtendedColors(
            glassSurface = Color(0xE6FFFFFF),
            glassBorder = Color(0x180F172A),
            subtleSurface = LightSurfaceElevated,
            textMuted = LightTextSecondary
        )
    }

    CompositionLocalProvider(LocalMwColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MwTypography,
            content = content
        )
    }
}
