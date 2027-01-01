package com.dayl.app.ui.screens

import com.dayl.core.settings.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeModeLabelTest {

    @Test
    fun labelsExposeTheThreeUserFacingModesInOrder() {
        assertEquals(
            listOf("跟随系统", "日间", "夜间"),
            listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK).map(::themeModeLabel)
        )
    }
}
