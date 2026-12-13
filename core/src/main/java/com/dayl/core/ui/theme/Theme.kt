package com.dayl.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = DaylPalette.Brand,
    onPrimary = DaylPalette.Card,
    primaryContainer = DaylPalette.BrandLight,
    onPrimaryContainer = DaylPalette.Brand,
    secondary = DaylPalette.Bt,
    onSecondary = DaylPalette.Card,
    secondaryContainer = DaylPalette.BtLight,
    tertiary = DaylPalette.Sniff,
    tertiaryContainer = DaylPalette.SniffLight,
    background = DaylPalette.Bg,
    onBackground = DaylPalette.Ink,
    surface = DaylPalette.Card,
    onSurface = DaylPalette.Ink,
    surfaceVariant = DaylPalette.Bg,
    onSurfaceVariant = DaylPalette.Sub,
    outline = DaylPalette.Line,
    outlineVariant = DaylPalette.Line2,
    error = DaylPalette.Red,
    errorContainer = DaylPalette.RedLight
)

private val DarkColors = darkColorScheme(
    primary = DaylPalette.BrandLight,
    onPrimary = DaylPalette.BrandDark,
    secondary = DaylPalette.BtLight,
    tertiary = DaylPalette.SniffLight,
    background = DaylPalette.Ink,
    onBackground = DaylPalette.Bg,
    surface = DaylPalette.Ink2,
    onSurface = DaylPalette.Bg,
    error = DaylPalette.RedLight
)

@Composable
fun DaylTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = DaylTypography,
        content = content
    )
}