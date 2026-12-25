package com.reelagent.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgObsidian = Color(0xFF090A10)
val SurfaceCard = Color(0xFF131522)
val SurfaceElevated = Color(0xFF1B1E30)
val BorderSubtle = Color(0xFF282C45)
val AccentViolet = Color(0xFF7C5CFF)
val AccentCyan = Color(0xFF22D3EE)
val AccentEmerald = Color(0xFF34D399)
val AccentAmber = Color(0xFFFBBF24)
val AccentRose = Color(0xFFFB7185)
val TextPrimary = Color(0xFFF5F6FF)
val TextSecondary = Color(0xFF9EA4C1)

private val ReelDarkColorScheme = darkColorScheme(
    primary = AccentViolet,
    onPrimary = Color.White,
    secondary = AccentCyan,
    onSecondary = Color(0xFF041A21),
    tertiary = AccentEmerald,
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = AccentRose,
    onError = Color.White
)

@Composable
fun ReelAgentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ReelDarkColorScheme,
        content = content
    )
}
