package com.bremspace.bremdraw.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioBg = Color(0xFF111216)
val StudioSurface = Color(0xFF1B1D24)
val StudioSurfaceElevated = Color(0xFF252832)
val StudioBorder = Color(0xFF333745)
val StudioAccent = Color(0xFF4DA3FF)
val StudioText = Color(0xFFF2F4F8)
val StudioTextMuted = Color(0xFF9BA3B4)

private val DarkPalette = darkColorScheme(
    primary = StudioAccent,
    onPrimary = Color(0xFF0A1422),
    background = StudioBg,
    onBackground = StudioText,
    surface = StudioSurface,
    onSurface = StudioText,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = StudioTextMuted,
    outline = StudioBorder,
)

@Composable
fun BremDrawTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content,
    )
}
