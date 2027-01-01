package com.dayl.app.ui.screens

import com.dayl.core.ui.theme.DarkDaylColors
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskEntryActionsTest {

    @Test
    fun fullFlavorActionsUseDarkCapabilityColorsInOrder() {
        val actions = taskEntryActions(
            colors = DarkDaylColors,
            showTorrent = true,
            showSniff = true,
            onNew = {},
            onImportTorrent = {},
            onSniff = {}
        )

        assertEquals(listOf("粘贴链接", "导入种子", "嗅探页面"), actions.map { it.label })
        assertEquals(
            listOf(DarkDaylColors.Brand, DarkDaylColors.Bt, DarkDaylColors.Sniff),
            actions.map { it.fg }
        )
        assertEquals(
            listOf(DarkDaylColors.BrandLight, DarkDaylColors.BtLight, DarkDaylColors.SniffLight),
            actions.map { it.bg }
        )
    }

    @Test
    fun baseFlavorOnlyBuildsTheDirectLinkAction() {
        val actions = taskEntryActions(
            colors = DarkDaylColors,
            showTorrent = false,
            showSniff = false,
            onNew = {},
            onImportTorrent = {},
            onSniff = {}
        )

        assertEquals(listOf("粘贴链接"), actions.map { it.label })
        assertEquals(DarkDaylColors.Brand, actions.single().fg)
    }
}
