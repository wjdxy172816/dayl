package com.dayl.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.R
import com.dayl.app.ui.components.InfoRow
import com.dayl.app.ui.components.ProgressBar
import com.dayl.app.ui.components.barTint
import com.dayl.app.ui.components.statusVisual
import com.dayl.app.ui.components.typeVisual
import com.dayl.app.ui.ErrorGuide
import com.dayl.app.ui.model.TaskUi
import com.dayl.core.ui.theme.LocalDaylColors
import com.dayl.engine.api.TaskStatus

@Composable
fun DetailScreen(
    task: TaskUi?,
    onToggle: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onSaveSelection: (Set<Int>) -> Unit,
    onOpenFile: () -> Unit,
    onOpenFiles: (() -> Unit)? = null
) {
    if (task == null) return

    val colors = LocalDaylColors.current
    val status = statusVisual(task.status, colors)
    val type = typeVisual(task.type, colors)
    var showFiles by remember { mutableStateOf(false) }

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.Card)
                .border(1.dp, colors.Line, RoundedCornerShape(14.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${task.progress}%",
                style = TextStyle(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.Brand
            )
            Text("${status.label} · ${type.label}", fontSize = 11.5.sp, color = colors.Sub)
            if (task.status == TaskStatus.FAILED) {
                val guidance = ErrorGuide.of(task.errorLabel)
                Text(
                    guidance.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.Red,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
                guidance.hint?.let {
                    Text(
                        it,
                        fontSize = 11.sp,
                        color = colors.Sub,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            ProgressBar(task.progress, barTint(task.status, colors), height = 8.dp)
        }

        Spacer(Modifier.height(14.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(colors.Card)
                .border(1.dp, colors.Line, RoundedCornerShape(13.dp))
        ) {
            InfoRow("文件名", task.name)
            RowDivider()
            InfoRow("总大小", task.sizeLabel)
            RowDivider()
            InfoRow("已下载", task.downloadedLabel.ifBlank { "0 B" })
            RowDivider()
            InfoRow("实时速度", task.speedLabel.ifBlank { "—" })
            RowDivider()
            InfoRow("剩余时间", task.etaLabel.ifBlank { "—" })
            RowDivider()
            InfoRow("保存位置", "应用下载目录")
        }

        if (task.torrentFiles.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.Card)
                    .border(1.dp, colors.Line, RoundedCornerShape(13.dp))
                    .clickable { showFiles = true }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("文件选择", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.Ink2)
                Spacer(Modifier.weight(1f))
                Text(
                    if (task.selectedFiles.isEmpty()) "全部 ${task.torrentFiles.size} 个"
                    else "${task.selectedFiles.size} / ${task.torrentFiles.size} 个",
                    fontSize = 11.5.sp,
                    color = colors.Sub
                )
                Icon(
                    painterResource(R.drawable.ic_arrow),
                    contentDescription = null,
                    modifier = Modifier.padding(start = 6.dp).size(16.dp),
                    tint = colors.Mute
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            val (label, action) = when (task.status) {
                TaskStatus.DOWNLOADING, TaskStatus.PARSING -> "暂停" to { onToggle(task.id) }
                TaskStatus.COMPLETED -> "打开" to onOpenFile
                else -> "继续" to { onToggle(task.id) }
            }
            ActionButton(label, primary = true, onClick = action)
            ActionButton("删除任务", primary = false, danger = true) { onDelete(task.id) }
        }

        if (onOpenFiles != null && task.torrentFiles.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onOpenFiles, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "查看每个文件的进度（${task.torrentFiles.size} 个）",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.Brand
                )
            }
        }
    }

    if (showFiles) {
        val initial = remember(task.id, task.selectedFiles) {
            task.selectedFiles.ifEmpty { task.torrentFiles.indices.toSet() }
        }
        var selected by remember(task.id, task.selectedFiles) { mutableStateOf(initial) }

        AlertDialog(
            onDismissRequest = { showFiles = false },
            title = { Text("选择要下载的文件") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    task.torrentFiles.forEachIndexed { index, file ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (index in selected) selected - index else selected + index
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = index in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + index else selected - index
                                }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    file.name,
                                    fontSize = 12.5.sp,
                                    color = colors.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(formatSize(file.size), fontSize = 11.sp, color = colors.Sub)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (selected.isEmpty()) return@TextButton
                    onSaveSelection(selected)
                    showFiles = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showFiles = false }) { Text("取消") } }
        )
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> String.format("%.1f GB", bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024)
    bytes >= 1024 -> String.format("%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
private fun RowScope.ActionButton(text: String, primary: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    val colors = LocalDaylColors.current
    val fg = if (primary) colors.OnBrand else if (danger) colors.Red else colors.Ink2
    Box(
        Modifier
            .weight(1f)
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (primary) colors.Brand else colors.Control)
            .border(1.dp, if (primary) colors.Brand else if (danger) colors.Red else colors.Line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(LocalDaylColors.current.Line2))
}
