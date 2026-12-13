package com.dayl.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.R
import com.dayl.app.ui.components.MiniButton
import com.dayl.app.ui.components.ProgressBar
import com.dayl.app.ui.screens.DetailScreen
import com.dayl.app.ui.screens.FilesScreen
import com.dayl.app.ui.screens.NewTaskScreen
import com.dayl.app.ui.screens.SettingsScreen
import com.dayl.app.ui.screens.SniffScreen
import com.dayl.app.ui.screens.TasksScreen
import com.dayl.app.ui.state.AppState
import com.dayl.app.ui.state.Scene
import com.dayl.app.ui.state.Screen
import com.dayl.app.ui.state.Tab
import com.dayl.core.ui.theme.DaylPalette
import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.TaskStatus
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun DaylApp() {
    val state = remember { AppState() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1800)
            if (state.scene == Scene.DEFAULT || state.scene == Scene.WEAK_NET || state.scene == Scene.RESTORE) {
                state.tasks = state.tasks.map { task ->
                    when (task.status) {
                        TaskStatus.DOWNLOADING -> {
                            val next = (task.progress + Random.nextInt(1, 4)).coerceAtMost(100)
                            if (next >= 100) {
                                task.copy(progress = 100, status = TaskStatus.VERIFYING, speedLabel = "", etaLabel = "校验中")
                            } else {
                                task.copy(
                                    progress = next,
                                    speedLabel = String.format("%.1f MB/s", 8 + Random.nextDouble() * 8),
                                    etaLabel = etaLabel(100 - next)
                                )
                            }
                        }
                        TaskStatus.VERIFYING ->
                            if (Random.nextBoolean()) task.copy(status = TaskStatus.COMPLETED, progress = 100, etaLabel = "") else task
                        else -> task
                    }
                }
            }
        }
    }

    LaunchedEffect(state.toast) {
        val current = state.toast ?: return@LaunchedEffect
        delay(2200)
        if (state.toast == current) state.toast = null
    }

    BackHandler(enabled = state.screen !is Screen.Home) {
        state.screen = Screen.Home
    }

    Box(Modifier.fillMaxSize().background(DaylPalette.Bg)) {
        Column(Modifier.fillMaxSize()) {
            DaylTopBar(state)
            Box(Modifier.weight(1f)) {
                when (val screen = state.screen) {
                    Screen.Home -> when (state.tab) {
                        Tab.TASKS -> TasksScreen(
                            state = state,
                            onOpenTask = { state.screen = Screen.Detail(it) },
                            onGoNew = { state.screen = Screen.NewTask },
                            onGoSniff = { state.screen = Screen.Sniff }
                        )
                        Tab.FILES -> FilesScreen(state)
                        Tab.SETTINGS -> SettingsScreen(state)
                    }
                    Screen.NewTask -> NewTaskScreen(state)
                    Screen.Sniff -> SniffScreen(state)
                    is Screen.Detail -> DetailScreen(state, screen.taskId)
                }
            }
            if (state.screen is Screen.Home) {
                DaylTabBar(state)
            }
        }

        AnimatedVisibility(
            visible = state.toast != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xF01A202C))
                    .padding(horizontal = 18.dp, vertical = 11.dp)
            ) {
                Text(state.toast.orEmpty(), fontSize = 12.5.sp, color = Color.White)
            }
        }

        state.pendingDelete?.let { task ->
            Scrim { state.pendingDelete = null }
            DeleteSheet(
                name = task.name,
                onCancel = { state.pendingDelete = null },
                onConfirm = { state.deleteTask(task.id); state.showToast("任务已删除") }
            )
        }

        if (state.showBtSheet) {
            Scrim { state.showBtSheet = false }
            BtEngineSheet(state, onClose = { state.showBtSheet = false })
        }
    }
}

private fun etaLabel(remainingPercent: Int): String {
    val secs = (remainingPercent * 1.5).toInt()
    return "%02d:%02d".format(secs / 60, secs % 60)
}

@Composable
private fun DaylTopBar(state: AppState) {
    val isSub = state.screen !is Screen.Home
    val title = when (state.screen) {
        Screen.NewTask -> "新建下载任务"
        Screen.Sniff -> "页面嗅探"
        is Screen.Detail -> "任务详情"
        Screen.Home -> "极速Download"
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(DaylPalette.Card)
            .statusBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isSub) {
                IconButton(R.drawable.ic_back) { state.screen = Screen.Home }
            } else {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Brush.linearGradient(listOf(DaylPalette.Brand, DaylPalette.Bt))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_down), contentDescription = null, modifier = Modifier.size(17.dp), tint = Color.White)
                }
            }
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = DaylPalette.Ink)
            Spacer(Modifier.weight(1f))
            IconButton(R.drawable.ic_shield) { state.showToast("合规提示：仅下载您有权获取的内容") }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(DaylPalette.Line2))
    }
}

@Composable
private fun IconButton(iconRes: Int, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(20.dp), tint = DaylPalette.Ink2)
    }
}

@Composable
private fun DaylTabBar(state: AppState) {
    Column(Modifier.fillMaxWidth().background(DaylPalette.Card)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(DaylPalette.Line))
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tab.entries.forEach { tab ->
                val selected = state.tab == tab
                val icon = when (tab) {
                    Tab.TASKS -> R.drawable.ic_down
                    Tab.FILES -> R.drawable.ic_folder
                    Tab.SETTINGS -> R.drawable.ic_set
                }
                Column(
                    Modifier
                        .weight(1f)
                        .clickable {
                            state.tab = tab
                            state.screen = Screen.Home
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        painterResource(icon),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = if (selected) DaylPalette.Brand else DaylPalette.Mute
                    )
                    Text(
                        tab.label,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) DaylPalette.Brand else DaylPalette.Mute
                    )
                }
            }
        }
    }
}

@Composable
private fun Scrim(onDismiss: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x800F141E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    )
}

@Composable
private fun BoxScope.DeleteSheet(name: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(DaylPalette.Card)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = 18.dp, vertical = 20.dp)
    ) {
        Text("删除这个任务？", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = DaylPalette.Ink)
        Spacer(Modifier.height(8.dp))
        Text(
            "「$name」将从任务列表移除，已下载的文件也会被清理。此操作不可撤销。",
            fontSize = 12.8.sp,
            color = DaylPalette.Sub,
            lineHeight = 21.sp
        )
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniButton("取消", onClick = onCancel)
            DangerConfirmButton("确认删除", onConfirm)
        }
    }
}

@Composable
private fun RowScope.DangerConfirmButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DaylPalette.Red)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun BoxScope.BtEngineSheet(state: AppState, onClose: () -> Unit) {
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { state.btProgress = 0 }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (state.btProgress < 100) {
            delay(120)
            state.btProgress = (state.btProgress + 9).coerceAtMost(100)
        }
        state.btReady = true
        delay(450)
        onClose()
        state.addTask(DownloadType.TORRENT, "种子任务_${Random.nextInt(100, 999)}.zip", "1.4 GB")
        state.showToast("BT 引擎就绪，已开始下载")
    }

    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(DaylPalette.Card)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = 18.dp, vertical = 20.dp)
    ) {
        Text("首次使用 BT / 磁力", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = DaylPalette.Ink)
        Spacer(Modifier.height(8.dp))
        Text(
            "BT 引擎作为扩展模块单独分发（约 12 MB）。首包保持纯下载管理器，降低审核风险。下载后即可解析种子与 magnet 链接。",
            fontSize = 12.8.sp,
            color = DaylPalette.Sub,
            lineHeight = 21.sp
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.btProgress < 100) "正在下载 BT 引擎模块…" else "引擎安装完成",
                fontSize = 11.5.sp,
                color = DaylPalette.Sub,
                modifier = Modifier.weight(1f)
            )
            Text("${state.btProgress}%", fontSize = 11.5.sp, color = DaylPalette.Sub)
        }
        Spacer(Modifier.height(8.dp))
        ProgressBar(state.btProgress, DaylPalette.Bt)
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniButton("稍后再说", onClick = onClose)
            if (!running) {
                PrimarySheetButton("下载并继续") { running = true }
            } else {
                MiniButton("下载中…", enabled = false) {}
            }
        }
    }
}

@Composable
private fun RowScope.PrimarySheetButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DaylPalette.Brand)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}