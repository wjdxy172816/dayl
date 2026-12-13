package com.dayl.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.R
import com.dayl.app.ui.components.EmptyState
import com.dayl.app.ui.model.TaskUi
import com.dayl.core.ui.theme.DaylPalette

@Composable
fun FilesScreen(tasks: List<TaskUi>, onOpen: (String) -> Unit) {
    val done = tasks.filter { it.isCompleted }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Text("最近完成", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Sub)
        Spacer(Modifier.height(9.dp))

        if (done.isEmpty()) {
            EmptyState(
                iconRes = R.drawable.ic_folder,
                title = "暂无已下载文件",
                lines = "完成的任务会出现在这里"
            )
        } else {
            done.forEach { task ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DaylPalette.Card)
                        .border(1.dp, DaylPalette.Line, RoundedCornerShape(12.dp))
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(DaylPalette.GreenLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(R.drawable.ic_file), contentDescription = null, modifier = Modifier.size(20.dp), tint = DaylPalette.Green)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(task.name, fontSize = 12.8.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${task.sizeLabel} · 已完成", fontSize = 11.sp, color = DaylPalette.Sub)
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, DaylPalette.Line, RoundedCornerShape(8.dp))
                            .clickable { onOpen(task.name) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text("打开", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Ink2)
                    }
                }
                Spacer(Modifier.height(9.dp))
            }
        }
    }
}