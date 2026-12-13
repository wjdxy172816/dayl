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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.ui.components.InfoRow
import com.dayl.app.ui.components.ProgressBar
import com.dayl.app.ui.components.barTint
import com.dayl.app.ui.components.statusVisual
import com.dayl.app.ui.components.typeVisual
import com.dayl.app.ui.state.AppState
import com.dayl.app.ui.state.Screen
import com.dayl.core.ui.theme.DaylPalette
import com.dayl.engine.api.TaskStatus

@Composable
fun DetailScreen(state: AppState, taskId: Long) {
    val task = state.tasks.firstOrNull { it.id == taskId }

    LaunchedEffect(task) {
        if (task == null) state.screen = Screen.Home
    }
    if (task == null) return

    val status = statusVisual(task.status)
    val type = typeVisual(task.type)

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DaylPalette.Card)
                .border(1.dp, DaylPalette.Line, RoundedCornerShape(14.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${task.progress}%",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = DaylPalette.Brand
            )
            Text("${status.label} · ${type.label}", fontSize = 11.5.sp, color = DaylPalette.Sub)
            Spacer(Modifier.height(14.dp))
            ProgressBar(task.progress, barTint(task.status), height = 8.dp)
        }

        Spacer(Modifier.height(14.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(DaylPalette.Card)
                .border(1.dp, DaylPalette.Line, RoundedCornerShape(13.dp))
        ) {
            InfoRow("文件名", task.name)
            RowDivider()
            InfoRow("总大小", task.sizeLabel)
            RowDivider()
            InfoRow("实时速度", task.speedLabel.ifBlank { "—" })
            RowDivider()
            InfoRow("剩余时间", task.etaLabel.ifBlank { "—" })
            RowDivider()
            InfoRow("保存位置", "/Download")
        }

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            val (label, action) = when (task.status) {
                TaskStatus.DOWNLOADING -> "暂停" to { state.toggleTask(task.id) }
                TaskStatus.COMPLETED -> "打开" to { state.showToast("已打开文件预览") }
                else -> "继续" to { state.toggleTask(task.id) }
            }
            ActionButton(label, primary = true, onClick = action)
            ActionButton("删除任务", primary = false, danger = true) { state.pendingDelete = task }
        }
    }
}

@Composable
private fun RowScope.ActionButton(text: String, primary: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    val fg = if (primary) DaylPalette.Card else if (danger) DaylPalette.Red else DaylPalette.Ink2
    Box(
        Modifier
            .weight(1f)
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (primary) DaylPalette.Brand else DaylPalette.Card)
            .border(1.dp, if (primary) DaylPalette.Brand else if (danger) DaylPalette.Red else DaylPalette.Line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(DaylPalette.Line2))
}