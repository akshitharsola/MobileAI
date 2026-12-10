package com.akshitharsola.mobileai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF002026),
    primaryContainer = Color(0xFF004F58),
    onPrimaryContainer = Color(0xFFB4F8FF),
    secondary = Color(0xFF9C7CFF),
    onSecondary = Color(0xFF1A0052),
    secondaryContainer = Color(0xFF33206B),
    onSecondaryContainer = Color(0xFFEADDFF),
    background = Color(0xFF0D1117),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF161B22),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF21262D),
    onSurfaceVariant = Color(0xFF9DA7B3),
    outline = Color(0xFF30363D),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3B0000),
)

@Composable
fun MobileAITheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content,
    )
}
