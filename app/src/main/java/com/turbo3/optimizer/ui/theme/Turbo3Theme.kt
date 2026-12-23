package com.turbo3.optimizer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val TurboBg = Color(0xFF060B12)
val TurboCard = Color(0x99131D2B)
val TurboGlassBorder = Color(0x33FFFFFF)
val TurboAccent = Color(0xFF28D7E8)
val TurboWarm = Color(0xFFFF8A3D)
val TurboText = Color(0xFFEAF2F8)
val TurboSubtext = Color(0xFF8DA0B5)

private val DarkScheme = darkColorScheme(
    primary = TurboAccent,
    secondary = TurboWarm,
    background = TurboBg,
    surface = TurboCard,
    onPrimary = Color(0xFF06131A),
    onSecondary = Color(0xFF1B0D04),
    onBackground = TurboText,
    onSurface = TurboText
)

@Composable
fun Turbo3Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
