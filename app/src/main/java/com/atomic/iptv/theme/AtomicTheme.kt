package com.atomic.iptv.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AtomicColors {
    val ObsidianBg = Color(0xFF040711)
    val SurfaceDark = Color(0xFF0C1222)
    val SurfaceElevated = Color(0xFF141E36)
    val PlasmaCyan = Color(0xFF22D3EE)
    val DeepCyan = Color(0xFF0284C7)
    val QuantumIndigo = Color(0xFF6366F1)
    val NebulaPurple = Color(0xFFA855F7)
    val EmeraldOk = Color(0xFF34D399)
    val RoseDanger = Color(0xFFFB7185)
    val CrimsonError = Color(0xFFFB7185)
    val AmberStar = Color(0xFFFBBF24)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val BorderGlow = Color(0x3822D3EE)
}

private val AtomicColorScheme = darkColorScheme(
    primary = AtomicColors.PlasmaCyan,
    secondary = AtomicColors.QuantumIndigo,
    tertiary = AtomicColors.NebulaPurple,
    background = AtomicColors.ObsidianBg,
    surface = AtomicColors.SurfaceDark,
    onPrimary = Color(0xFF020617),
    onBackground = AtomicColors.TextPrimary,
    onSurface = AtomicColors.TextPrimary
)

@Composable
fun AtomicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AtomicColorScheme,
        content = content
    )
}
