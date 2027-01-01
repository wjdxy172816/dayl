package com.dayl.core.ui.theme

import androidx.compose.material3.lightColorScheme
import kotlin.test.Test
import kotlin.test.assertEquals

class DaylThemeMappingTest {

    @Test
    fun darkMaterialSchemeUsesDarkPaletteForControlsAndContainers() {
        val scheme = daylColorScheme(DarkDaylColors, darkTheme = true)
        assertEquals(DarkDaylColors.Brand, scheme.primary)
        assertEquals(DarkDaylColors.OnBrand, scheme.onPrimary)
        assertEquals(DarkDaylColors.BrandLight, scheme.primaryContainer)
        assertEquals(DarkDaylColors.Brand, scheme.onPrimaryContainer)
        assertEquals(DarkDaylColors.Bt, scheme.secondary)
        assertEquals(DarkDaylColors.OnBrand, scheme.onSecondary)
        assertEquals(DarkDaylColors.BtLight, scheme.secondaryContainer)
        assertEquals(DarkDaylColors.Bt, scheme.onSecondaryContainer)
        assertEquals(DarkDaylColors.Sniff, scheme.tertiary)
        assertEquals(DarkDaylColors.OnBrand, scheme.onTertiary)
        assertEquals(DarkDaylColors.SniffLight, scheme.tertiaryContainer)
        assertEquals(DarkDaylColors.Sniff, scheme.onTertiaryContainer)
        assertEquals(DarkDaylColors.Bg, scheme.background)
        assertEquals(DarkDaylColors.Ink, scheme.onBackground)
        assertEquals(DarkDaylColors.Card, scheme.surface)
        assertEquals(DarkDaylColors.Ink, scheme.onSurface)
        assertEquals(DarkDaylColors.Bg, scheme.surfaceVariant)
        assertEquals(DarkDaylColors.Sub, scheme.onSurfaceVariant)
        assertEquals(DarkDaylColors.Red, scheme.error)
        assertEquals(DarkDaylColors.OnDanger, scheme.onError)
        assertEquals(DarkDaylColors.RedLight, scheme.errorContainer)
        assertEquals(DarkDaylColors.Red, scheme.onErrorContainer)
        assertEquals(DarkDaylColors.Line, scheme.outline)
        assertEquals(DarkDaylColors.Line2, scheme.outlineVariant)
        assertEquals(DarkDaylColors.Scrim, scheme.scrim)
    }

    @Test
    fun materialSurfaceContainersKeepTheDialogOnTheRaisedSheetLayer() {
        val dark = daylColorScheme(DarkDaylColors, darkTheme = true)
        assertEquals(DarkDaylColors.Bg, dark.surfaceContainerLowest)
        assertEquals(DarkDaylColors.Card, dark.surfaceContainerLow)
        assertEquals(DarkDaylColors.Card, dark.surfaceContainer)
        assertEquals(DarkDaylColors.Sheet, dark.surfaceContainerHigh)
        assertEquals(DarkDaylColors.Sheet, dark.surfaceContainerHighest)
    }

    @Test
    fun lightMaterialSchemeKeepsCurrentDayColors() {
        val scheme = daylColorScheme(LightDaylColors, darkTheme = false)
        assertEquals(LightDaylColors.Brand, scheme.primary)
        assertEquals(LightDaylColors.OnBrand, scheme.onPrimary)
        assertEquals(LightDaylColors.Card, scheme.surface)
        assertEquals(LightDaylColors.Ink, scheme.onSurface)
    }

    @Test
    fun lightMaterialSchemeKeepsOldMaterialSurfaceDefaults() {
        val actual = daylColorScheme(LightDaylColors, darkTheme = false)
        val previousDefaults = lightColorScheme(
            primary = LightDaylColors.Brand,
            onPrimary = LightDaylColors.OnBrand,
            primaryContainer = LightDaylColors.BrandLight,
            onPrimaryContainer = LightDaylColors.Brand,
            secondary = LightDaylColors.Bt,
            onSecondary = LightDaylColors.OnBrand,
            secondaryContainer = LightDaylColors.BtLight,
            tertiary = LightDaylColors.Sniff,
            tertiaryContainer = LightDaylColors.SniffLight,
            background = LightDaylColors.Bg,
            onBackground = LightDaylColors.Ink,
            surface = LightDaylColors.Card,
            onSurface = LightDaylColors.Ink,
            surfaceVariant = LightDaylColors.Bg,
            onSurfaceVariant = LightDaylColors.Sub,
            outline = LightDaylColors.Line,
            outlineVariant = LightDaylColors.Line2,
            error = LightDaylColors.Red,
            errorContainer = LightDaylColors.RedLight
        )

        assertEquals(previousDefaults.surfaceTint, actual.surfaceTint)
        assertEquals(previousDefaults.surfaceContainerLowest, actual.surfaceContainerLowest)
        assertEquals(previousDefaults.surfaceContainerLow, actual.surfaceContainerLow)
        assertEquals(previousDefaults.surfaceContainer, actual.surfaceContainer)
        assertEquals(previousDefaults.surfaceContainerHigh, actual.surfaceContainerHigh)
        assertEquals(previousDefaults.surfaceContainerHighest, actual.surfaceContainerHighest)
        assertEquals(previousDefaults.surfaceDim, actual.surfaceDim)
        assertEquals(previousDefaults.surfaceBright, actual.surfaceBright)
        assertEquals(previousDefaults.inverseSurface, actual.inverseSurface)
        assertEquals(previousDefaults.inverseOnSurface, actual.inverseOnSurface)
        assertEquals(previousDefaults.inversePrimary, actual.inversePrimary)
        assertEquals(previousDefaults.scrim, actual.scrim)
        assertEquals(previousDefaults.onSecondaryContainer, actual.onSecondaryContainer)
        assertEquals(previousDefaults.onTertiary, actual.onTertiary)
        assertEquals(previousDefaults.onTertiaryContainer, actual.onTertiaryContainer)
        assertEquals(previousDefaults.onError, actual.onError)
        assertEquals(previousDefaults.onErrorContainer, actual.onErrorContainer)
    }
}
