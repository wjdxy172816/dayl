package com.dayl.app.ui.components

import com.dayl.core.ui.theme.DarkDaylColors
import com.dayl.core.ui.theme.LightDaylColors
import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.TaskStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeVisualsTest {

    @Test
    fun downloadTypeVisualsUseCurrentPalette() {
        assertEquals(DarkDaylColors.Brand, typeVisual(DownloadType.HTTP, DarkDaylColors).fg)
        assertEquals(DarkDaylColors.BrandLight, typeVisual(DownloadType.HTTP, DarkDaylColors).bg)
        assertEquals(DarkDaylColors.Bt, typeVisual(DownloadType.TORRENT, DarkDaylColors).fg)
        assertEquals(DarkDaylColors.BtLight, typeVisual(DownloadType.TORRENT, DarkDaylColors).bg)
        assertEquals(DarkDaylColors.Sniff, typeVisual(DownloadType.SNIFF, DarkDaylColors).fg)
        assertEquals(DarkDaylColors.SniffLight, typeVisual(DownloadType.SNIFF, DarkDaylColors).bg)
        assertEquals(DarkDaylColors.Sniff, typeVisual(DownloadType.NATIVE, DarkDaylColors).fg)
        assertEquals(DarkDaylColors.SniffLight, typeVisual(DownloadType.NATIVE, DarkDaylColors).bg)
        assertEquals(LightDaylColors.Brand, typeVisual(DownloadType.HTTP, LightDaylColors).fg)
    }

    @Test
    fun taskStatusVisualsUseCurrentPalette() {
        assertStatus(TaskStatus.WAITING, DarkDaylColors.Sub, DarkDaylColors.NeutralBg)
        assertStatus(TaskStatus.WAITING_NETWORK, DarkDaylColors.Sub, DarkDaylColors.NeutralBg)
        assertStatus(TaskStatus.PARSING, DarkDaylColors.Brand, DarkDaylColors.BrandLight)
        assertStatus(TaskStatus.DOWNLOADING, DarkDaylColors.Brand, DarkDaylColors.BrandLight)
        assertStatus(TaskStatus.PAUSED, DarkDaylColors.Amber, DarkDaylColors.AmberLight)
        assertStatus(TaskStatus.VERIFYING, DarkDaylColors.Bt, DarkDaylColors.BtLight)
        assertStatus(TaskStatus.COMPLETED, DarkDaylColors.Green, DarkDaylColors.GreenLight)
        assertStatus(TaskStatus.FAILED, DarkDaylColors.Red, DarkDaylColors.RedLight)
    }

    @Test
    fun progressColorsUseCurrentPalette() {
        assertEquals(DarkDaylColors.Brand, barTint(TaskStatus.DOWNLOADING, DarkDaylColors))
        assertEquals(DarkDaylColors.Bt, barTint(TaskStatus.VERIFYING, DarkDaylColors))
        assertEquals(DarkDaylColors.Red, barTint(TaskStatus.FAILED, DarkDaylColors))
        assertEquals(DarkDaylColors.GreenBright, barTint(TaskStatus.COMPLETED, DarkDaylColors))
        assertEquals(LightDaylColors.Brand, barTint(TaskStatus.DOWNLOADING, LightDaylColors))
    }

    private fun assertStatus(status: TaskStatus, fg: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color) {
        val visual = statusVisual(status, DarkDaylColors)
        assertEquals(fg, visual.fg)
        assertEquals(bg, visual.bg)
    }
}
