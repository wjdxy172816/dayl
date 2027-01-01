package com.dayl.core.settings

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeStartupTest {

    @Test
    fun themeReadingsStartUnknownAndThenFollowStoredChanges() = runBlocking {
        val readings = flowOf(
            AppSettings(themeMode = ThemeMode.LIGHT),
            AppSettings(themeMode = ThemeMode.DARK)
        ).themeModeReadings().toList()

        assertEquals(listOf(null, ThemeMode.LIGHT, ThemeMode.DARK), readings)
    }
}
