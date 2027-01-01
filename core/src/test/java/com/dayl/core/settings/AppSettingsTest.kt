package com.dayl.core.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class AppSettingsTest {

    @Test
    fun themeDefaultsToFollowSystem() {
        assertEquals(ThemeMode.SYSTEM, AppSettings().themeMode)
    }
}
