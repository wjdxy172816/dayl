package com.dayl.app.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dayl.app.R
import com.dayl.app.ui.components.EmptyState
import com.dayl.app.ui.components.SectionHeader
import com.dayl.app.ui.components.TaskEntryAction
import com.dayl.app.ui.components.TaskEntryGroup
import com.dayl.app.ui.components.TaskCard
import com.dayl.app.ui.model.TaskUi
import com.dayl.engine.api.DownloadType
import com.dayl.core.ui.theme.DaylColors
import com.dayl.core.ui.theme.LocalDaylColors

internal fun taskEntryActions(
    colors: DaylColors,
    showTorrent: Boolean,
    showSniff: Boolean,
    onNew: () -> Unit,
    onImportTorrent: () -> Unit,
    onSniff: () -> Unit
): List<TaskEntryAction> = listOfNotNull(
    TaskEntryAction(R.drawable.ic_link, "粘贴链接", colors.Brand, colors.BrandLight, onNew),
    if (showTorrent) TaskEntryAction(R.drawable.ic_magnet, "导入种子", colors.Bt, colors.BtLight, onImportTorrent) else null,
    if (showSniff) TaskEntryAction(R.drawable.ic_eye, "嗅探页面", colors.Sniff, colors.SniffLight, onSniff) else null
)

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
    val colors = LocalDaylColors.current
    val active = tasks.filter { !it.isCompleted }
    val done = tasks.filter { it.isCompleted }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp)
    ) {
        item {
            TaskEntryGroup(
                actions = taskEntryActions(colors, showTorrent, showSniff, onNew, onImportTorrent, onSniff),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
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
