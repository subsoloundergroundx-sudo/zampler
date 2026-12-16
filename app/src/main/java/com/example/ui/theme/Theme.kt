package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RetroDarkColorScheme = darkColorScheme(
    primary = PastelPink,
    onPrimary = Color.Black,
    secondary = PastelMint,
    onSecondary = Color.Black,
    tertiary = PastelBlue,
    onTertiary = Color.Black,
    background = RetroDarkBg,
    onBackground = RetroTextPrimary,
    surface = RetroPanelBg,
    onSurface = RetroTextPrimary,
    surfaceVariant = RetroGlassSurface,
    onSurfaceVariant = RetroTextSecondary,
    outline = RetroBorder,
    error = RetroRecordRed
)

@Composable
fun PadSamplerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RetroDarkColorScheme,
        typography = Typography,
        content = content
    )
}
