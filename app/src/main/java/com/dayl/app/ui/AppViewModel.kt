package com.dayl.app.ui

import android.app.Application
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dayl.app.DaylApplication
import com.dayl.app.export.DiagnosticsExporter
import com.dayl.app.service.DownloadService
import com.dayl.app.ui.model.TaskUi
import com.dayl.app.ui.model.TorrentFileUi
import org.json.JSONArray
import org.json.JSONObject
import com.dayl.core.settings.AppSettings
import com.dayl.core.settings.ProxySettings
import com.dayl.core.settings.ThemeMode
import com.dayl.core.settings.themeModeReadings
import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.LinkDetector
import com.dayl.engine.api.TaskStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as DaylApplication).container
    private val repository = container.repository
    private val settingsRepository = container.settings

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val themeMode: StateFlow<ThemeMode?> = settingsRepository.settings
        .themeModeReadings()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val tasks: StateFlow<List<TaskUi>> = repository.observeTasks()
        .map { list -> list.map { it.toUi() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            if (!DownloadService.alive) repository.markInterrupted()
            runCatching { refreshCompletedSizes() }
        }
    }

    private suspend fun refreshCompletedSizes() {
        val resolver = getApplication<Application>().contentResolver
        repository.observeTasks().first()
            .filter { it.status == TaskStatus.COMPLETED.name && !it.filePath.isNullOrBlank() }
            .forEach { task ->
                val path = task.filePath ?: return@forEach
                if (!path.startsWith("content://")) return@forEach
                val size = runCatching {
                    resolver.query(Uri.parse(path), arrayOf(MediaStore.Downloads.SIZE), null, null, null)?.use {
                        if (it.moveToFirst()) it.getLong(0) else -1L
                    }
                }.getOrNull() ?: -1L
                if (size > 0 && size != task.totalBytes) repository.updateTotalBytes(task.id, size)
            }
    }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun showMessage(text: String) { _message.value = text }
    fun clearMessage() { _message.value = null }

    fun setWifiOnly(value: Boolean) {
        viewModelScope.launch { settingsRepository.setWifiOnly(value) }
    }

    fun setBackgroundResume(value: Boolean) {
        viewModelScope.launch { settingsRepository.setBackgroundResume(value) }
    }

    fun exportDiagnostics() {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val current = settingsRepository.settings.first()
            val events = repository.recentEvents(300)
            val path = DiagnosticsExporter.export(app, current, events)
            withContext(Dispatchers.Main) {
                showMessage(if (path != null) "诊断已导出到 $path" else "诊断导出失败")
            }
        }
    }

    fun setDownloadLimitKb(value: Int) {
        viewModelScope.launch { settingsRepository.setDownloadLimitKb(value) }
    }

    fun setThemeMode(value: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(value) }
    }

    fun setMaxConcurrent(value: Int) {
        viewModelScope.launch { settingsRepository.setMaxConcurrent(value) }
    }

    fun saveProxy(proxy: ProxySettings) {
        viewModelScope.launch { settingsRepository.setProxy(proxy) }
        showMessage("代理设置已保存")
    }

    fun createTask(raw: String): Boolean {
        val uri = raw.trim()
        if (uri.isEmpty()) { showMessage("请先粘贴下载链接"); return false }
        val type = LinkDetector.detect(uri)
        if (type == null) { showMessage("无法识别的链接格式"); return false }


        viewModelScope.launch {
            val name = if (type == DownloadType.NATIVE) {
                uri.substringBefore('?').substringAfterLast('/').ifBlank { uri.substringAfter("//") }
            } else if (uri.startsWith("magnet:", ignoreCase = true)) {
                val hash = Regex("btih:([0-9a-zA-Z]+)").find(uri)?.groupValues?.getOrNull(1)
                "磁力任务_" + (hash?.take(8) ?: System.currentTimeMillis().toString().takeLast(6))
            } else {
                uri.substringBefore('#').substringBefore('?').substringAfterLast('/').ifBlank { "下载任务" }
            }
            val id = repository.createTask(uri, name, type)
            start(DownloadService.ACTION_START, id)
            showMessage("已加入下载队列")
        }
        return true
    }

    fun createSniffTask(url: String, headersJson: String) {
        viewModelScope.launch {
            val name = url.substringBefore('?').substringAfterLast('/').ifBlank { "视频任务" }
            val id = repository.createTask(url, name, DownloadType.SNIFF, headersJson)
            start(DownloadService.ACTION_START, id)
            showMessage("已加入视频下载队列")
        }
    }

    fun createTorrentTask(filePath: String, displayName: String) {
        viewModelScope.launch {
            val id = repository.createTask("file://$filePath", displayName, DownloadType.TORRENT)
            start(DownloadService.ACTION_START, id)
            showMessage("已导入种子，开始解析")
        }
    }

    fun pause(id: Long) = start(DownloadService.ACTION_PAUSE, id)

    fun resume(id: Long) = start(DownloadService.ACTION_RESUME, id)

    fun delete(id: Long) = start(DownloadService.ACTION_DELETE, id)

    fun convertToMp4(id: Long) {
        start(DownloadService.ACTION_CONVERT_MP4, id)
        showMessage("正在转换为 MP4…")
    }

    fun updateSelection(id: Long, selected: Set<Int>) {
        viewModelScope.launch {
            repository.updateSelection(id, JSONArray(selected.sorted()).toString())
            start(DownloadService.ACTION_APPLY_SELECTION, id)
            showMessage("文件选择已生效")
        }
    }

    /** 关闭"后台续传"时，App 退到后台立即暂停所有活跃任务。 */
    fun pauseAllActive() {
        tasks.value.filter {
            it.status in setOf(TaskStatus.DOWNLOADING, TaskStatus.PARSING, TaskStatus.VERIFYING)
        }.forEach { pause(it.id) }
    }

    private fun start(action: String, id: Long) {
        val context = getApplication<Application>()
        val intent = DownloadService.intent(context, action, id)
        if (action == DownloadService.ACTION_START || action == DownloadService.ACTION_RESUME) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    private fun com.dayl.core.db.TaskEntity.toUi(): TaskUi {
        val total = totalBytes
        val completed = status == TaskStatus.COMPLETED.name
        val progress = when {
            completed -> 100
            total > 0 -> ((downloadedBytes * 100) / total).toInt().coerceIn(0, 100)
            else -> 0
        }
        val selected = runCatching {
            val array = JSONArray(selectedJson)
            (0 until array.length()).map { array.getInt(it) }.toSet()
        }.getOrDefault(emptySet())
        val torrentFiles = runCatching {
            val array = JSONArray(filesJson)
            (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                TorrentFileUi(item.optString("name"), item.optLong("size"), item.optLong("done"))
            }
        }.getOrDefault(emptyList()).let { files ->
            // 老任务没有 done 字段：已完成且未做文件筛选时视为全部完成
            if (completed && files.none { it.downloaded > 0 } && selected.isEmpty()) {
                files.map { it.copy(downloaded = it.size) }
            } else {
                files
            }
        }
        return TaskUi(
            id = id,
            type = runCatching { DownloadType.valueOf(type) }.getOrDefault(DownloadType.HTTP),
            name = name,
            sizeLabel = if (total > 0) formatBytes(total) else "—",
            downloadedLabel = formatBytes(if (completed) maxOf(downloadedBytes, total) else downloadedBytes),
            progress = progress,
            speedLabel = if (speedBps > 0) formatSpeed(speedBps) else "",
            etaLabel = if (etaSeconds > 0) formatEta(etaSeconds) else "",
            status = runCatching { TaskStatus.valueOf(status) }.getOrDefault(TaskStatus.WAITING),
            errorLabel = errorCode,
            filePath = filePath,
            sizeUnknown = totalBytes < 0,
            torrentFiles = torrentFiles,
            selectedFiles = selected
        )
    }

    private fun formatSpeed(bps: Long): String = when {
        bps >= 1024L * 1024 -> String.format("%.1f MB/s", bps / 1024.0 / 1024)
        bps >= 1024 -> String.format("%.1f KB/s", bps / 1024.0)
        else -> "$bps B/s"
    }

    private fun formatEta(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024 * 1024 -> String.format("%.1f GB", bytes / 1024.0 / 1024 / 1024)
        bytes >= 1024L * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024)
        bytes >= 1024 -> String.format("%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}
