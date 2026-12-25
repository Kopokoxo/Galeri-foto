package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AccentPreset
import com.example.data.ThemeMode

private val KilatShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun KilatPicTheme(
    themeMode: ThemeMode = ThemeMode.AMOLED,
    accentPreset: AccentPreset = AccentPreset.TEAL,
    content: @Composable () -> Unit,
) {
    val accent = Color(accentPreset.colorHex)
    val onAccent = if (accentPreset == AccentPreset.AMBER || accentPreset == AccentPreset.EMERALD || accentPreset == AccentPreset.TEAL || accentPreset == AccentPreset.SKY) {
        Color(0xFF041412)
    } else {
        Color.White
    }

    val isDark = when (themeMode) {
        ThemeMode.AMOLED -> true
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        themeMode == ThemeMode.AMOLED || (themeMode == ThemeMode.SYSTEM && isDark) -> darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.18f),
            onPrimaryContainer = accent,
            secondary = AccentAmber,
            onSecondary = Color(0xFF1A1200),
            background = AmoledBlack,
            onBackground = DarkOnSurface,
            surface = AmoledSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = AmoledSurfaceHigh,
            onSurfaceVariant = DarkOnSurfaceMuted,
            outline = AmoledBorder,
            error = DangerRed,
            onError = Color.White,
        )
        isDark -> darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.20f),
            onPrimaryContainer = accent,
            secondary = AccentAmber,
            onSecondary = Color(0xFF1A1200),
            background = DarkBg,
            onBackground = DarkOnSurface,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceHigh,
            onSurfaceVariant = DarkOnSurfaceMuted,
            outline = Color(0xFF2B3547),
            error = DangerRed,
            onError = Color.White,
        )
        else -> lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.15f),
            onPrimaryContainer = Color(0xFF004D40),
            secondary = AccentAmber,
            onSecondary = Color(0xFF1A1200),
            background = LightBg,
            onBackground = LightOnSurface,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceHigh,
            onSurfaceVariant = LightOnSurfaceMuted,
            outline = Color(0xFFD5DDE8),
            error = DangerRed,
            onError = Color.White,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KilatTypography,
        shapes = KilatShapes,
        content = content,
    )
}
