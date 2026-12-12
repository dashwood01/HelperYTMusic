package com.dashwood.helperforytmusic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.dashwood.helperforytmusic.R

val Orange = Color(0xFFFF8A00)
val Ok = Color(0xFF4ADE80)
val Warn = Color(0xFFF87171)
val Muted = Color(0xFF8A8A8A)

/** JetBrains Mono, used only for technical/diagnostic values. */
val Mono = FontFamily(Font(R.font.jetbrains_mono))

private val colors = darkColorScheme(
    primary = Orange,
    onPrimary = Color.Black,
    secondary = Orange,
    secondaryContainer = Color(0xFF3A2610),
    onSecondaryContainer = Orange,
    background = Color.Black,
    onBackground = Color(0xFFF2F2F2),
    surface = Color.Black,
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF151515),
    onSurfaceVariant = Color(0xFFB5B5B5),
    surfaceContainer = Color(0xFF111111),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF222222),
    outline = Color(0xFF2E2E2E),
    outlineVariant = Color(0xFF242424),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors, content = content)
