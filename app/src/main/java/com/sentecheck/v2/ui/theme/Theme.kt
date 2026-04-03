package com.sentecheck.v2.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary          = GreenPrimary,
    onPrimary        = Color.White,
    background       = GreenBackground,
    onBackground     = TextPrimary,
    surface          = GreenSurface,
    onSurface        = TextPrimary,
    surfaceVariant   = GreenSurfaceVar,
    onSurfaceVariant = TextSecondary,
    error            = ErrorLight,
    onError          = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary          = GreenPrimaryDark,
    onPrimary        = Color.Black,
    background       = DarkBackground,
    onBackground     = TextPrimaryDark,
    surface          = DarkSurface,
    onSurface        = TextPrimaryDark,
    surfaceVariant   = DarkSurfaceVar,
    onSurfaceVariant = TextSecondaryDark,
    error            = ErrorDark,
    onError          = Color.Black,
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
