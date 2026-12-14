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
import com.dayl.app.ui.components.EmptyState
import com.dayl.app.ui.components.EntryCard
import com.dayl.app.ui.components.SectionHeader
import com.dayl.app.ui.components.TaskCard
import com.dayl.app.ui.model.TaskUi
import com.dayl.engine.api.DownloadType
import com.dayl.core.ui.theme.DaylPalette

@Composable
fun TasksScreen(
    tasks: List<TaskUi>,
    onOpenTask: (Long) -> Unit,
    onToggle: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onOpenFile: (Long) -> Unit,
    onOpenFiles: (TaskUi) -> Unit,
    onNew: () -> Unit,
    onImportTorrent: () -> Unit,
    onSniff: () -> Unit,
    showTorrent: Boolean = true,
    showSniff: Boolean = true
) {
    val active = tasks.filter { !it.isCompleted }
    val done = tasks.filter { it.isCompleted }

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
                EntryCard(R.drawable.ic_link, "粘贴链接", DaylPalette.Brand, DaylPalette.BrandLight) { onNew() }
                if (showTorrent) EntryCard(R.drawable.ic_magnet, "导入种子", DaylPalette.Bt, DaylPalette.BtLight) { onImportTorrent() }
                if (showSniff) EntryCard(R.drawable.ic_eye, "嗅探页面", DaylPalette.Sniff, DaylPalette.SniffLight) { onSniff() }
            }
        }

        if (tasks.isEmpty()) {
            item {
                EmptyState(
                    iconRes = R.drawable.ic_down,
                    title = "还没有下载任务",
                    lines = "粘贴链接、导入种子或嗅探页面\n即可开始你的第一个下载",
                    actionText = "新建下载任务",
                    onAction = onNew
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
                            onOpenFile = { onOpenFile(task.id) },
                        onOpenFiles = if (task.type == DownloadType.TORRENT && task.torrentFiles.isNotEmpty()) {
                            { onOpenFiles(task) }
                        } else null,
                            onToggle = { onToggle(task.id) },
                            onDelete = { onDelete(task.id) }
                        )
                    }
                }
            }
            if (done.isNotEmpty()) {
                item { Row(Modifier.padding(top = 12.dp)) { SectionHeader("已完成", done.size) } }
                items(done, key = { it.id }) { task ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                        TaskCard(
                            task = task,
                            onOpen = { onOpenTask(task.id) },
                            onOpenFile = { onOpenFile(task.id) },
                        onOpenFiles = if (task.type == DownloadType.TORRENT && task.torrentFiles.isNotEmpty()) {
                            { onOpenFiles(task) }
                        } else null,
                            onToggle = { onToggle(task.id) },
                            onDelete = { onDelete(task.id) }
                        )
                    }
                }
            }
        }
    }
}