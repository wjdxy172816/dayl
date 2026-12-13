package com.dayl.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dayl.app.R
import com.dayl.app.ui.components.BannerBox
import com.dayl.app.ui.components.BannerKind
import com.dayl.app.ui.components.EmptyState
import com.dayl.app.ui.components.EntryCard
import com.dayl.app.ui.components.SectionHeader
import com.dayl.app.ui.components.TaskCard
import com.dayl.app.ui.state.AppState
import com.dayl.app.ui.state.Scene
import com.dayl.app.ui.state.Screen
import com.dayl.core.ui.theme.DaylPalette

@Composable
fun TasksScreen(
    state: AppState,
    onOpenTask: (Long) -> Unit,
    onGoNew: () -> Unit,
    onGoSniff: () -> Unit
) {
    val active = state.tasks.filter { !it.isCompleted }
    val done = state.tasks.filter { it.isCompleted }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp)
    ) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                EntryCard(R.drawable.ic_link, "粘贴链接", DaylPalette.Brand, DaylPalette.BrandLight) { onGoNew() }
                EntryCard(R.drawable.ic_magnet, "导入种子", DaylPalette.Bt, DaylPalette.BtLight) { state.showBtSheet = true }
                EntryCard(R.drawable.ic_eye, "嗅探页面", DaylPalette.Sniff, DaylPalette.SniffLight) { onGoSniff() }
            }
        }

        if (state.scene == Scene.WEAK_NET) {
            item {
                BannerBox(BannerKind.WARN, "网络连接不稳定，下载速度可能受影响。已为你启用弱网续传策略。") { state.scene = Scene.DEFAULT }
            }
        }
        if (state.scene == Scene.DISK_FULL) {
            item {
                BannerBox(BannerKind.ERROR, "存储空间不足，部分任务已暂停。请清理空间后继续。") { state.scene = Scene.DEFAULT }
            }
        }
        if (state.scene == Scene.RESTORE) {
            item {
                BannerBox(BannerKind.INFO, "后台任务曾被系统清理，已为你恢复并校验续传。") { state.scene = Scene.DEFAULT }
            }
        }

        if (state.tasks.isEmpty()) {
            item {
                EmptyState(
                    iconRes = R.drawable.ic_down,
                    title = "还没有下载任务",
                    lines = "粘贴链接、导入种子或嗅探页面\n即可开始你的第一个下载",
                    actionText = "新建下载任务",
                    onAction = { state.screen = Screen.NewTask }
                )
            }
        } else {
            if (active.isNotEmpty()) {
                item { SectionHeader("下载中", active.size) }
                items(active, key = { it.id }) { task ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                        TaskCard(
                            task = task,
                            onOpen = { onOpenTask(task.id) },
                            onToggle = { state.toggleTask(task.id) },
                            onDelete = { state.pendingDelete = task }
                        )
                    }
                }
            }
            if (done.isNotEmpty()) {
                item {
                    Row(Modifier.padding(top = 12.dp)) { SectionHeader("已完成", done.size) }
                }
                items(done, key = { it.id }) { task ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                        TaskCard(
                            task = task,
                            onOpen = { onOpenTask(task.id) },
                            onToggle = { state.toggleTask(task.id) },
                            onDelete = { state.pendingDelete = task }
                        )
                    }
                }
            }
        }
    }
}