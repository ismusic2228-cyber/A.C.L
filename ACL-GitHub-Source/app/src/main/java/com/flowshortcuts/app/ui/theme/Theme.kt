package com.flowshortcuts.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = Color(0xFF0E296B),
    secondary = Color(0xFF6366F1),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E6FF),
    onSecondaryContainer = Color(0xFF1F1D63),
    background = Color(0xFFE7EEFF),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xB8FFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0x99EDF2FF),
    onSurfaceVariant = Color(0xFF475569),
    error = Color(0xFFDC2626)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0A1D4D),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF2E296B),
    onSecondaryContainer = Color(0xFFE0E7FF),
    background = Color(0xFF070B14),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0x991A2236),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0x88242F49),
    onSurfaceVariant = Color(0xFFCBD5E1),
    error = Color(0xFFF87171)
)

val ShortcutPalette: List<Long> = listOf(
    0xFF2563EB,
    0xFF6366F1,
    0xFF8B5CF6,
    0xFFEC4899,
    0xFFEF4444,
    0xFFF97316,
    0xFFF59E0B,
    0xFF10B981,
    0xFF14B8A6,
    0xFF0EA5E9,
    0xFF475569
)

@Composable
fun FlowShortcutsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
