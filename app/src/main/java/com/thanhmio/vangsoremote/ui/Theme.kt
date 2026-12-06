package com.thanhmio.vangsoremote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0E1116)
val SurfaceDark = Color(0xFF171C24)
val CardDark = Color(0xFF1E2530)
val AccentBlue = Color(0xFF38BDF8)
val AccentAmber = Color(0xFFF59E0B)
val AccentGreen = Color(0xFF22C55E)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF1F5F9)
val TextMuted = Color(0xFF94A3B8)

private val StudioColorScheme = darkColorScheme(
    primary = AccentBlue,
    secondary = AccentAmber,
    background = BgDark,
    surface = SurfaceDark,
    surfaceVariant = CardDark,
    onPrimary = Color.Black,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    error = AccentRed
)

@Composable
fun VangSoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = StudioColorScheme, content = content)
}
