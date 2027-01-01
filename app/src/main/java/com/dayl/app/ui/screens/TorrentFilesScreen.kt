package com.dayl.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.ui.model.TaskUi
import com.dayl.app.ui.model.TorrentFileUi
import com.dayl.core.ui.theme.LocalDaylColors

/** 种子任务次级页：整体进度 + 每个文件进度。 */
@Composable
fun TorrentFilesScreen(task: TaskUi?, onBack: () -> Unit) {
    val colors = LocalDaylColors.current
    if (task == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("任务不存在", fontSize = 13.sp, color = colors.Sub)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        item { SummaryCard(task) }
        if (task.torrentFiles.isEmpty()) {
            item {
                Text("还没有解析到文件列表", fontSize = 12.sp, color = colors.Sub)
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("全部文件（${task.torrentFiles.size}）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.Ink2)
                    Spacer(Modifier.weight(1f))
                    if (task.selectedFiles.isNotEmpty()) {
                        Text("已筛选 ${task.selectedFiles.size} 个", fontSize = 11.sp, color = colors.Sub)
                    }
                }
            }
            itemsIndexed(task.torrentFiles, key = { index, _ -> index }) { index, file ->
                val selected = task.selectedFiles.isEmpty() || index in task.selectedFiles
                FileCard(file, selected)
            }
        }
    }
}

@Composable
private fun SummaryCard(task: TaskUi) {
    val colors = LocalDaylColors.current
    val tint = if (task.isCompleted) colors.Green else colors.Brand
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.Card)
            .border(1.dp, colors.Line, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Text(
            task.name,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = colors.Ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("整体进度", fontSize = 11.5.sp, color = colors.Sub)
            Spacer(Modifier.weight(1f))
            Text("${task.progress}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.Ink2)
        }
        Spacer(Modifier.height(6.dp))
        MiniProgress(task.progress, tint)
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${task.downloadedLabel} / ${task.sizeLabel}",
                fontSize = 11.sp,
                color = colors.Sub
            )
            Spacer(Modifier.weight(1f))
            val extra = buildString {
                if (task.speedLabel.isNotBlank()) append(task.speedLabel)
                if (task.etaLabel.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append("剩余 ${task.etaLabel}")
                }
            }
            if (extra.isNotBlank()) Text(extra, fontSize = 11.sp, color = colors.Sub)
        }
    }
}

@Composable
private fun FileCard(file: TorrentFileUi, selected: Boolean) {
    val colors = LocalDaylColors.current
    val tint = when {
        !selected -> colors.Line
        file.progress >= 100 -> colors.Green
        else -> colors.Brand
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.Card)
            .border(1.dp, colors.Line, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                file.name,
                modifier = Modifier.weight(1f),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) colors.Ink else colors.Sub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Text("${file.progress}%", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.Ink2)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${formatBytes(file.downloaded)} / ${formatBytes(file.size)}",
                fontSize = 10.5.sp,
                color = colors.Sub
            )
            Spacer(Modifier.weight(1f))
            if (!selected) Text("未选择", fontSize = 10.5.sp, color = colors.Mute)
        }
        Spacer(Modifier.height(5.dp))
        MiniProgress(file.progress, tint)
    }
}

@Composable
private fun MiniProgress(progress: Int, tint: Color) {
    val colors = LocalDaylColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(colors.Line2)
    ) {
        val fraction = (progress.coerceIn(0, 100)) / 100f
        if (fraction > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(tint)
            )
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> "0 B"
    bytes >= 1024L * 1024 * 1024 -> String.format("%.2f GB", bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024)
    bytes >= 1024 -> String.format("%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
