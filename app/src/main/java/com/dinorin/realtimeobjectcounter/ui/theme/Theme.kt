package com.dinorin.realtimeobjectcounter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF003A47),
    onPrimaryContainer = CyberCyan,
    secondary = TealAccent,
    onSecondary = Color(0xFF000000),
    background = DeepNavy,
    onBackground = Color.White,
    surface = SurfaceNavy,
    onSurface = Color.White,
    surfaceVariant = CardNavy,
    onSurfaceVariant = Color(0xFFB0BEC5),
    error = ErrorRed,
    onError = Color.White,
    outline = Color(0xFF2A3A50),
)

@Composable
fun RealtimeObjectCounterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = Typography,
        content = content
    )
}
