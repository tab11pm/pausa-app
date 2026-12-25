@file:OptIn(ExperimentalMaterial3Api::class)

package com.tabek.mindfulpause.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

// Shared light and glass for the pause and statistics scenes.
val Midnight = Color(0xFF080A14)
val CardInk = Color(0xFF04050A)
val Iris = Color(0xFF8275FF)
val Ice = Color(0xFFC4D6FF)
val Lagoon = Color(0xFF57E5D2)
val Mist = Color(0xFFBCC2D7)

val Background = Midnight
val SurfaceGlass = Color(0xFF131625)
val SurfaceElevated = Color(0xFF20253C)
val Accent = Color(0xFFBDB6FF)
val AccentDeep = Color(0xFF5B50BC)
val TextPrimary = Color(0xFFF5F6FF)
val TextMuted = Color(0xFFA8AFC9)
val Divider = Color(0xFF2A3045)

private val buttonRipple = RippleConfiguration(color = Iris)
private val focusRipple = RippleConfiguration(
    color = Iris,
    rippleAlpha = RippleAlpha(draggedAlpha = .12f, focusedAlpha = .22f, hoveredAlpha = .1f, pressedAlpha = 0f),
)

// Animated controls supply their own touch feedback. Keep keyboard and pointer highlights.
@Composable
internal fun WithoutPressRipple(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRippleConfiguration provides focusRipple, content = content)
}

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Midnight,
    secondary = Lagoon,
    onSecondary = Midnight,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = TextPrimary,
    background = Background,
    onBackground = TextPrimary,
    surface = SurfaceGlass,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextMuted,
    outline = TextMuted,
    outlineVariant = Divider,
    surfaceTint = Iris,
)

@Composable
fun MindfulPauseTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // App is dark-only by design.
    MaterialTheme(
        colorScheme = DarkColors,
        typography = Typography(),
    ) {
        CompositionLocalProvider(LocalRippleConfiguration provides buttonRipple, content = content)
    }
}
