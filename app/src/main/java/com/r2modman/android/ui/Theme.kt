package com.r2modman.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ModmanColors = darkColorScheme(
    primary = Color(0xFF7CD992),
    onPrimary = Color(0xFF06210E),
    secondary = Color(0xFF8DB6F5),
    onSecondary = Color(0xFF0A1B33),
    tertiary = Color(0xFFE8B86B),
    background = Color(0xFF0E1016),
    onBackground = Color(0xFFE7E9F0),
    surface = Color(0xFF141822),
    onSurface = Color(0xFFE7E9F0),
    surfaceVariant = Color(0xFF1E2430),
    onSurfaceVariant = Color(0xFFA9B2C4),
    outline = Color(0xFF39424F),
    error = Color(0xFFF27C7C),
)

@Composable
fun ModmanTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ModmanColors, content = content)
}
