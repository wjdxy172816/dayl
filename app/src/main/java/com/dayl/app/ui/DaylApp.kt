package com.dayl.app.ui

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayl.app.BuildConfig
import android.widget.Toast
import com.dayl.app.R
import com.dayl.app.util.OpenResult
import com.dayl.app.util.ZipExtractor
import com.dayl.app.util.TaskOpener
import com.dayl.app.ui.components.MiniButton
import com.dayl.app.ui.model.TaskUi
import com.dayl.app.ui.screens.DetailScreen
import com.dayl.app.ui.screens.FilesScreen
import com.dayl.app.ui.screens.ImagePreviewScreen
import com.dayl.app.ui.screens.NewTaskScreen
import com.dayl.app.ui.screens.SettingsScreen
import com.dayl.app.ui.SniffRoute
import com.dayl.app.ui.screens.TasksScreen
import com.dayl.app.ui.screens.TorrentFilesScreen
import com.dayl.core.ui.theme.LocalDaylColors
import com.dayl.engine.api.TaskStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val ROUTE_HOME = "home"
private const val ROUTE_NEW = "new"
private const val ROUTE_SNIFF = "sniff"
private const val ROUTE_DETAIL = "detail"
private const val ROUTE_TORRENT_FILES = "torrent_files"

@Composable
fun DaylApp(
    viewModel: AppViewModel,
    onImagePreviewVisibilityChange: (Boolean) -> Unit = {}
) {
    val tasks by viewModel.tasks.collectAsState()
    val message by viewModel.message.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var route by rememberSaveable { mutableStateOf(ROUTE_HOME) }
    var detailId by rememberSaveable { mutableLongStateOf(0L) }
    var torrentFilesId by rememberSaveable { mutableLongStateOf(0L) }
    var torrentFilesFromDetail by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TaskUi?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val torrentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            runCatching {
                val name = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) cursor.getString(index) else null
                    } else null
                } ?: "imported_${System.currentTimeMillis()}.torrent"

                val dir = File(context.filesDir, "torrents").apply { mkdirs() }
                val target = File(dir, name)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                viewModel.createTorrentTask(target.absolutePath, name.removeSuffix(".torrent"))
            }.onFailure { viewModel.showMessage("种子导入失败") }
        }
    }
    var pendingOpen by remember { mutableStateOf<TaskUi?>(null) }
    var previewImage by remember { mutableStateOf<String?>(null) }
    var pendingFileDelete by remember { mutableStateOf<TaskUi?>(null) }
    SideEffect { onImagePreviewVisibilityChange(previewImage != null) }
    val openFile: (TaskUi) -> Unit = { task -> pendingOpen = task }
    val pickTorrent = {
        torrentPicker.launch(arrayOf("application/x-bittorrent", "application/octet-stream"))
    }


    LaunchedEffect(message) {
        if (message != null) {
            delay(2200)
            viewModel.clearMessage()
        }
    }

    BackHandler(enabled = route != ROUTE_HOME) { route = ROUTE_HOME }

    fun toast(text: String) = viewModel.showMessage(text)

    fun toggle(id: Long) {
        val task = tasks.firstOrNull { it.id == id } ?: return
        if (task.status == TaskStatus.DOWNLOADING) viewModel.pause(id) else viewModel.resume(id)
    }

    val colors = LocalDaylColors.current

    Box(Modifier.fillMaxSize().background(colors.Bg)) {
        Column(Modifier.fillMaxSize()) {
            DaylTopBar(
                route = route,
                onBack = {
                    route = when {
                        route != ROUTE_TORRENT_FILES -> ROUTE_HOME
                        torrentFilesFromDetail -> ROUTE_DETAIL
                        else -> ROUTE_HOME
                    }
                },
                onCompliance = { toast("合规提示：仅下载您有权获取的内容") }
            )

            Box(Modifier.weight(1f)) {
                when (route) {
                    ROUTE_HOME -> when (tab) {
                        0 -> TasksScreen(
                            tasks = tasks,
                            onOpenTask = { detailId = it; route = ROUTE_DETAIL },
                            onToggle = ::toggle,
                            onDelete = { id -> pendingDelete = tasks.firstOrNull { it.id == id } },
                            onNew = { route = ROUTE_NEW },
                            onImportTorrent = pickTorrent,
                            onSniff = { route = ROUTE_SNIFF },
                            showTorrent = BuildConfig.FEATURE_TORRENT,
                            showSniff = BuildConfig.FEATURE_SNIFF,
                            onOpenFile = { id -> tasks.firstOrNull { it.id == id }?.let(openFile) },
                            onOpenFiles = { task ->
                                torrentFilesId = task.id
                                torrentFilesFromDetail = false
                                route = ROUTE_TORRENT_FILES
                            }
                        )
                        1 -> FilesScreen(
                    tasks = tasks,
                    onOpen = { task ->
                        val result = TaskOpener.open(context, task.filePath)
                        if (result == OpenResult.MISSING) toast("文件不存在或已被清理")
                    },
                    onConvert = { viewModel.convertToMp4(it) },
                    onLongPress = { pendingFileDelete = it }
                )
                        else -> SettingsScreen(
                            settings = settings,
                            onWifiChange = viewModel::setWifiOnly,
                            onResumeChange = viewModel::setBackgroundResume,
                            onMaxConcurrent = viewModel::setMaxConcurrent,
                            onSaveProxy = viewModel::saveProxy,
                            onThemeModeChange = viewModel::setThemeMode,
                        onDownloadLimit = viewModel::setDownloadLimitKb,
                        onExportDiagnostics = viewModel::exportDiagnostics,
                            onMessage = ::toast
                        )
                    }
                    ROUTE_NEW -> NewTaskScreen(
                        onStart = { link ->
                            val ok = viewModel.createTask(link)
                            if (ok) {
                                route = ROUTE_HOME
                                tab = 0
                            }
                            ok
                        },
                        onSniff = { route = ROUTE_SNIFF },
                        onImportTorrent = pickTorrent,
                        showTorrent = BuildConfig.FEATURE_TORRENT,
                        showSniff = BuildConfig.FEATURE_SNIFF,
                        onMessage = ::toast
                    )
                    ROUTE_SNIFF -> SniffRoute(
                        onDownload = { url, headers ->
                            viewModel.createSniffTask(url, headers)
                            route = ROUTE_HOME
                            tab = 0
                        },
                        onMessage = ::toast
                    )
                    ROUTE_DETAIL -> DetailScreen(
                        task = tasks.firstOrNull { it.id == detailId },
                        onToggle = ::toggle,
                        onDelete = { id -> pendingDelete = tasks.firstOrNull { it.id == id } },
                        onSaveSelection = { selected -> viewModel.updateSelection(detailId, selected) },
                        onOpenFile = { tasks.firstOrNull { it.id == detailId }?.let(openFile) },
                        onOpenFiles = {
                            torrentFilesId = detailId
                            torrentFilesFromDetail = true
                            route = ROUTE_TORRENT_FILES
                        }
                    )
                    ROUTE_TORRENT_FILES -> TorrentFilesScreen(
                        task = tasks.firstOrNull { it.id == torrentFilesId },
                        onBack = { route = if (torrentFilesFromDetail) ROUTE_DETAIL else ROUTE_HOME }
                    )
                }
            }

            if (route == ROUTE_HOME) {
                DaylTabBar(tab) { tab = it }
            }
        }

        AnimatedVisibility(
            visible = message != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.ToastBg)
                    .padding(horizontal = 18.dp, vertical = 11.dp)
            ) {
                Text(message.orEmpty(), fontSize = 12.5.sp, color = colors.ToastInk)
            }
        }

        pendingOpen?.let { task ->
            val isZip = task.name.endsWith(".zip", ignoreCase = true)
            val isImage = task.name.lowercase().let {
                it.endsWith(".png") || it.endsWith(".jpg") || it.endsWith(".jpeg") ||
                    it.endsWith(".gif") || it.endsWith(".webp") || it.endsWith(".bmp")
            }
            AlertDialog(
                onDismissRequest = { pendingOpen = null },
                title = { Text("打开方式") },
                text = { Text(task.name, fontSize = 13.sp, color = colors.Ink2) },
                confirmButton = {
                    TextButton(onClick = {
                        val result = TaskOpener.open(context, task.filePath)
                        pendingOpen = null
                        if (result == OpenResult.MISSING) toast("文件不存在或已被清理")
                    }) { Text("用其他应用打开") }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (isImage) {
                            TextButton(onClick = {
                                previewImage = task.filePath
                                pendingOpen = null
                            }) { Text("预览图片") }
                        }
                        if (isZip) {
                            TextButton(onClick = {
                                val path = task.filePath
                                pendingOpen = null
                                scope.launch(Dispatchers.IO) {
                                    val result = ZipExtractor.extract(context, path)
                                    withContext(Dispatchers.Main) {
                                        if (result == null) toast("解压失败") else
                                            toast("已解压 ${result.files} 个文件到 ${result.target}")
                                    }
                                }
                            }) { Text("解压到下载目录") }
                        }
                        TextButton(onClick = { pendingOpen = null }) { Text("取消") }
                    }
                }
            )
        }
        pendingFileDelete?.let { task ->
            val absolute = TaskOpener.absolutePath(context, task.filePath)
            AlertDialog(
                onDismissRequest = { pendingFileDelete = null },
                title = { Text("删除文件？") },
                text = {
                    Column(Modifier.fillMaxWidth()) {
                        Text(task.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.Ink)
                        Spacer(Modifier.height(6.dp))
                        Text("路径：$absolute", fontSize = 11.5.sp, color = colors.Sub)
                        Spacer(Modifier.height(4.dp))
                        Text("删除后文件将从下载目录移除，此操作不可撤销。", fontSize = 11.5.sp, color = colors.Sub)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.delete(task.id)
                        pendingFileDelete = null
                        toast("已删除")
                    }) { Text("删除", color = colors.Red) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingFileDelete = null }) { Text("取消") }
                }
            )
        }

        previewImage?.let { path ->
            ImagePreviewScreen(path = path, onClose = { previewImage = null })
        }

        pendingDelete?.let { task ->
            Scrim { pendingDelete = null }
            DeleteSheet(
                name = task.name,
                onCancel = { pendingDelete = null },
                onConfirm = {
                    viewModel.delete(task.id)
                    pendingDelete = null
                    toast("任务已删除")
                }
            )
        }
    }
}

@Composable
private fun DaylTopBar(route: String, onBack: () -> Unit, onCompliance: () -> Unit) {
    val colors = LocalDaylColors.current
    val title = when (route) {
        ROUTE_NEW -> "新建下载任务"
        ROUTE_SNIFF -> "页面嗅探"
        ROUTE_DETAIL -> "任务详情"
        ROUTE_TORRENT_FILES -> "种子文件"
        else -> "极速Download"
    }
    val isSub = route != ROUTE_HOME

    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.Bar)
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
                IconButton(R.drawable.ic_back, onBack)
            } else {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Brush.linearGradient(listOf(colors.LogoStart, colors.LogoEnd))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_down), contentDescription = null, modifier = Modifier.size(17.dp), tint = colors.OnLogo)
                }
            }
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = colors.Ink)
            Spacer(Modifier.weight(1f))
            IconButton(R.drawable.ic_shield, onCompliance)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.Line2))
    }
}

@Composable
private fun IconButton(iconRes: Int, onClick: () -> Unit) {
    val colors = LocalDaylColors.current
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(20.dp), tint = colors.Ink2)
    }
}

@Composable
private fun DaylTabBar(selected: Int, onSelect: (Int) -> Unit) {
    val colors = LocalDaylColors.current
    val labels = listOf("任务", "我的文件", "设置")
    val icons = listOf(R.drawable.ic_down, R.drawable.ic_folder, R.drawable.ic_set)

    Column(Modifier.fillMaxWidth().background(colors.Bar)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.Line))
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEachIndexed { index, label ->
                val active = selected == index
                Column(
                    Modifier
                        .weight(1f)
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        painterResource(icons[index]),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = if (active) colors.Brand else colors.Mute
                    )
                    Text(
                        label,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) colors.Brand else colors.Mute
                    )
                }
            }
        }
    }
}

@Composable
private fun Scrim(onDismiss: () -> Unit) {
    val colors = LocalDaylColors.current
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.Scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    )
}

@Composable
private fun BoxScope.DeleteSheet(name: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val colors = LocalDaylColors.current
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(colors.Sheet)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = 18.dp, vertical = 20.dp)
    ) {
        Text("删除这个任务？", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.Ink)
        Spacer(Modifier.height(8.dp))
        Text(
            "「$name」将从任务列表移除，已下载的文件也会被清理。此操作不可撤销。",
            fontSize = 12.8.sp,
            color = colors.Sub,
            lineHeight = 21.sp
        )
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniButton(
                "取消",
                modifier = Modifier.height(DeleteDialogButtonHeight),
                onClick = onCancel
            )
            DangerConfirmButton("确认删除", onConfirm)
        }
    }
}

private val DeleteDialogButtonHeight = 44.dp

@Composable
private fun RowScope.DangerConfirmButton(text: String, onClick: () -> Unit) {
    val colors = LocalDaylColors.current
    Box(
        Modifier
            .weight(1f)
            .height(DeleteDialogButtonHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.Red)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.OnDanger)
    }
}
