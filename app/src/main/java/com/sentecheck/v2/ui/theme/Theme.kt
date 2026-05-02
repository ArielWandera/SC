package com.sentecheck.v2.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Dynamic color disabled — enforces the gold palette on Android 12+ devices
// that would otherwise override it with wallpaper-based Material You colours.

private val DarkColorScheme = darkColorScheme(
    primary              = GoldAccent,
    onPrimary            = NearBlack,
    primaryContainer     = Color(0xFF332900),
    onPrimaryContainer   = GoldAccent,
    secondary            = GoldAccent.copy(alpha = 0.7f),
    onSecondary          = NearBlack,
    background           = NearBlack,
    onBackground         = TextPrimaryDark,
    surface              = DarkSurface,
    onSurface            = TextPrimaryDark,
    surfaceVariant       = DarkSurfaceRaised,
    onSurfaceVariant     = TextSecondaryDark,
    error                = NegativeRed,
    onError              = NearBlack,
    outline              = TextDisabledDark,
)

private val LightColorScheme = lightColorScheme(
    primary              = GoldAccentDark,
    onPrimary            = Color.White,
    primaryContainer     = Color(0xFFFFF3CC),
    onPrimaryContainer   = Color(0xFF3D2C00),
    secondary            = GoldAccentDark.copy(alpha = 0.8f),
    onSecondary          = Color.White,
    background           = LightBackground,
    onBackground         = TextPrimaryLight,
    surface              = LightSurface,
    onSurface            = TextPrimaryLight,
    surfaceVariant       = LightSurfaceVar,
    onSurfaceVariant     = TextSecondaryLight,
    error                = ErrorLight,
    onError              = Color.White,
    outline              = Color(0xFFCCCCC0),
)

@Composable
fun SenteCheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography  = Typography,
        content     = content
    )
}
