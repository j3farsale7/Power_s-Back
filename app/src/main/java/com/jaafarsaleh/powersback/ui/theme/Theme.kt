package com.jaafarsaleh.powersback.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val PanelColors = darkColorScheme(
    primary = LampAmber,
    onPrimary = Color.Black,
    secondary = LampRed,
    onSecondary = Color.White,
    tertiary = LampAmber,
    background = PanelBlack,
    onBackground = Bakelite,
    surface = PanelSurface,
    onSurface = Bakelite,
    surfaceVariant = PanelSurfaceHigh,
    onSurfaceVariant = BakeliteDim,
    surfaceContainer = PanelSurface,
    surfaceContainerHigh = PanelSurfaceHigh,
    surfaceContainerHighest = PanelSurfaceHigh,
    outline = PanelOutline,
    outlineVariant = PanelOutline,
    error = LampRed,
)

/** The app always uses its dark retro panel look, regardless of system theme. */
@Composable
fun PowersBackTheme(content: @Composable () -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    MaterialTheme(
        colorScheme = PanelColors,
        typography = if (rtl) ArabicTypography else Typography,
        content = content,
    )
}
