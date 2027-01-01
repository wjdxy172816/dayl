package com.dayl.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.dayl.core.settings.ThemeMode

internal fun daylColorScheme(colors: DaylColors, darkTheme: Boolean): ColorScheme {
    if (!darkTheme) {
        return lightColorScheme(
            primary = colors.Brand,
            onPrimary = colors.OnBrand,
            primaryContainer = colors.BrandLight,
            onPrimaryContainer = colors.Brand,
            secondary = colors.Bt,
            onSecondary = colors.OnBrand,
            secondaryContainer = colors.BtLight,
            tertiary = colors.Sniff,
            tertiaryContainer = colors.SniffLight,
            background = colors.Bg,
            onBackground = colors.Ink,
            surface = colors.Card,
            onSurface = colors.Ink,
            surfaceVariant = colors.Bg,
            onSurfaceVariant = colors.Sub,
            outline = colors.Line,
            outlineVariant = colors.Line2,
            error = colors.Red,
            errorContainer = colors.RedLight
        )
    }

    return darkColorScheme().copy(
        primary = colors.Brand,
        onPrimary = colors.OnBrand,
        primaryContainer = colors.BrandLight,
        onPrimaryContainer = colors.Brand,
        inversePrimary = colors.BrandDark,
        secondary = colors.Bt,
        onSecondary = colors.OnBrand,
        secondaryContainer = colors.BtLight,
        onSecondaryContainer = colors.Bt,
        tertiary = colors.Sniff,
        onTertiary = colors.OnBrand,
        tertiaryContainer = colors.SniffLight,
        onTertiaryContainer = colors.Sniff,
        background = colors.Bg,
        onBackground = colors.Ink,
        surface = colors.Card,
        onSurface = colors.Ink,
        surfaceVariant = colors.Bg,
        onSurfaceVariant = colors.Sub,
        surfaceTint = colors.Brand,
        inverseSurface = colors.Ink,
        inverseOnSurface = if (darkTheme) colors.Bg else colors.Card,
        error = colors.Red,
        onError = colors.OnDanger,
        errorContainer = colors.RedLight,
        onErrorContainer = colors.Red,
        outline = colors.Line,
        outlineVariant = colors.Line2,
        scrim = colors.Scrim,
        surfaceBright = colors.Control,
        surfaceDim = colors.Bg,
        surfaceContainerLowest = colors.Bg,
        surfaceContainerLow = colors.Card,
        surfaceContainer = colors.Card,
        surfaceContainerHigh = colors.Sheet,
        surfaceContainerHighest = colors.Sheet
    )
}

@Composable
fun DaylTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = themeMode.resolvesToDark(isSystemInDarkTheme())
    val colors = if (darkTheme) DarkDaylColors else LightDaylColors
    CompositionLocalProvider(
        LocalDaylColors provides colors,
        LocalContentColor provides colors.Ink
    ) {
        MaterialTheme(
            colorScheme = daylColorScheme(colors, darkTheme),
            typography = DaylTypography,
            content = content
        )
    }
}
