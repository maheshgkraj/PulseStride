package com.maheshgkraj.pulsestride.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EmeraldPrimary = Color(0xFF10B981)
val CyanAccent = Color(0xFF06B6D4)
val AmberCardio = Color(0xFFF59E0B)
val CoralAlert = Color(0xFFF43F5E)
val SlateBackground = Color(0xFF0B1120)
val SlateSurface = Color(0xFF151F32)
val SlateSurfaceVariant = Color(0xFF1E293B)

private val PulseDarkColors = darkColorScheme(
    primary = EmeraldPrimary,
    secondary = CyanAccent,
    tertiary = AmberCardio,
    background = SlateBackground,
    surface = SlateSurface,
    surfaceVariant = SlateSurfaceVariant,
    onPrimary = Color(0xFF022C22),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8)
)

@Composable
fun PulseStrideTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PulseDarkColors,
        content = content
    )
}
