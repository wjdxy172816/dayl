package com.dayl.core.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeModeTest {

    @Test
    fun systemModeFollowsSystemAppearance() {
        assertFalse(ThemeMode.SYSTEM.resolvesToDark(systemDarkTheme = false))
        assertTrue(ThemeMode.SYSTEM.resolvesToDark(systemDarkTheme = true))
    }

    @Test
    fun lightModeStaysLightRegardlessOfSystemAppearance() {
        assertFalse(ThemeMode.LIGHT.resolvesToDark(systemDarkTheme = false))
        assertFalse(ThemeMode.LIGHT.resolvesToDark(systemDarkTheme = true))
    }

    @Test
    fun darkModeStaysDarkRegardlessOfSystemAppearance() {
        assertTrue(ThemeMode.DARK.resolvesToDark(systemDarkTheme = false))
        assertTrue(ThemeMode.DARK.resolvesToDark(systemDarkTheme = true))
    }

    @Test
    fun storedModeNamesRoundTrip() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("SYSTEM"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStored("LIGHT"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStored("DARK"))
    }

    @Test
    fun missingOrUnknownStoredModeFallsBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("AUTO"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("night"))
    }
}
