package com.dayl.app.ui.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dayl.app.ui.model.TaskUi
import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.TaskStatus

enum class Scene(val label: String) {
    DEFAULT("完整任务态"),
    EMPTY("空状态"),
    WEAK_NET("弱网"),
    DISK_FULL("磁盘满"),
    RESTORE("后台恢复"),
    BT_ENGINE("BT 按需加载")
}

enum class Tab(val label: String) { TASKS("任务"), FILES("我的文件"), SETTINGS("设置") }

sealed interface Screen {
    data object Home : Screen
    data object NewTask : Screen
    data object Sniff : Screen
    data class Detail(val taskId: Long) : Screen
}

private fun demoTasks(): List<TaskUi> = listOf(
    TaskUi(1, DownloadType.HTTP, "ubuntu-24.04-desktop-amd64.iso", "5.8 GB", 68, "12.4 MB/s", "02:31", TaskStatus.DOWNLOADING),
    TaskUi(2, DownloadType.TORRENT, "开源课程合集（2024）.zip", "3.2 GB", 100, status = TaskStatus.COMPLETED),
    TaskUi(3, DownloadType.SNIFF, "公开课_第03讲_数据结构.mp4", "486 MB", 0, etaLabel = "等待中", status = TaskStatus.WAITING),
    TaskUi(4, DownloadType.HTTP, "design-assets-v2.rar", "1.1 GB", 42, etaLabel = "已暂停", status = TaskStatus.PAUSED),
    TaskUi(5, DownloadType.SNIFF, "演唱会现场_1080p.m4v", "—", 35, etaLabel = "分片丢失", status = TaskStatus.FAILED),
    TaskUi(6, DownloadType.TORRENT, "数据集_part01.parquet", "820 MB", 96, etaLabel = "校验中", status = TaskStatus.VERIFYING)
)

class AppState {
    var tab by mutableStateOf(Tab.TASKS)
    var screen by mutableStateOf<Screen>(Screen.Home)
    var tasks by mutableStateOf(demoTasks())
    var scene by mutableStateOf(Scene.DEFAULT)
    var btReady by mutableStateOf(false)
    var showBtSheet by mutableStateOf(false)
    var btProgress by mutableIntStateOf(0)
    var pendingDelete by mutableStateOf<TaskUi?>(null)
    var toast by mutableStateOf<String?>(null)
    var wifiOnly by mutableStateOf(true)
    var backgroundResume by mutableStateOf(true)
    var maxConcurrent by mutableIntStateOf(3)

    fun applyScene(scene: Scene) {
        this.scene = scene
        tasks = when (scene) {
            Scene.EMPTY -> emptyList()
            Scene.DISK_FULL -> listOf(
                demoTasks().first().copy(status = TaskStatus.PAUSED, speedLabel = "", etaLabel = "磁盘空间不足", progress = 68)
            )
            else -> demoTasks()
        }
        showBtSheet = scene == Scene.BT_ENGINE
    }

    fun toggleTask(id: Long) {
        tasks = tasks.map { task ->
            if (task.id != id) task else when (task.status) {
                TaskStatus.DOWNLOADING -> task.copy(status = TaskStatus.PAUSED, speedLabel = "", etaLabel = "已暂停")
                else -> task.copy(status = TaskStatus.DOWNLOADING, speedLabel = "8.6 MB/s", etaLabel = "04:12")
            }
        }
    }

    fun deleteTask(id: Long) {
        tasks = tasks.filterNot { it.id == id }
        pendingDelete = null
    }

    fun addTask(type: DownloadType, name: String, size: String) {
        val nextId = (tasks.maxOfOrNull { it.id } ?: 0L) + 1
        tasks = listOf(
            TaskUi(nextId, type, name, size, 0, "连接中…", "00:30", TaskStatus.DOWNLOADING)
        ) + tasks
    }

    fun showToast(message: String) { toast = message }
}