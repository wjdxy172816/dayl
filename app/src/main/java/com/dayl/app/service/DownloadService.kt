package com.dayl.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.net.Uri
import android.os.Environment
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import com.dayl.app.DaylApplication
import com.dayl.app.MainActivity
import com.dayl.app.R
import com.dayl.app.engine.EngineTasks
import com.dayl.app.export.MediaStoreExporter
import com.dayl.app.net.HttpClients
import com.dayl.app.net.NetworkMonitor
import com.dayl.core.db.SegmentEntity
import com.dayl.core.db.TaskEntity
import com.dayl.core.repo.DownloadRepository
import com.dayl.core.settings.AppSettings
import com.dayl.core.settings.SettingsRepository
import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.TaskPolicy
import com.dayl.engine.api.SpeedMeter
import com.dayl.engine.api.TaskStatus
import com.dayl.engine.http.DownloadEvent
import com.dayl.engine.http.HttpDownloader
import com.dayl.engine.http.HttpStatusException
import com.dayl.engine.http.ProbeResult
import com.dayl.engine.http.SegmentPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CoroutineStart
import java.util.PriorityQueue
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<Long, Job>()
    internal val running = ConcurrentHashMap<Long, Pair<Long, Long>>()

    internal lateinit var repository: DownloadRepository
    private lateinit var settingsRepository: SettingsRepository
    private data class PendingTask(val id: Long, val priority: Int, val seq: Long)

    private val pending = PriorityQueue<PendingTask>(
        compareByDescending<PendingTask> { it.priority }.thenBy { it.seq }
    )
    private val pendingIds = mutableSetOf<Long>()
    private val cancelling = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()
    private val taskLocks = ConcurrentHashMap<Long, Mutex>()
    private val schedulerMutex = Mutex()
    private var activeCount = 0
    private var activeLimit = 3
    private var seqCounter = 0L

    private var currentTaskId: Long = -1
    private var currentTaskName: String = ""

    private lateinit var networkMonitor: NetworkMonitor
    @Volatile private var networkPaused = false

    override fun onCreate() {
        super.onCreate()
        alive = true
        val container = (application as DaylApplication).container
        repository = container.repository
        settingsRepository = container.settings
        networkMonitor = NetworkMonitor(this).apply {
            onLost = { scope.launch { pauseForNetworkLoss() } }
            onAvailable = { scope.launch { resumeAfterNetwork() } }
            start()
        }
        scope.launch {
            settingsRepository.settings.collect { settings ->
                schedulerMutex.withLock { activeLimit = settings.maxConcurrent }
                dispatch()
            }
        }
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
        when (intent?.action) {
            ACTION_START, ACTION_RESUME -> {
                if (id <= 0) return START_NOT_STICKY
                startForegroundIfNeeded()
                launchTask(id, PRIORITY_MANUAL)
            }
            ACTION_PAUSE -> {
                pauseTask(id)
                stopIfIdle()
            }
            ACTION_DELETE -> {
                startForegroundIfNeeded()
                deleteTask(id)
            }
            ACTION_CONVERT_MP4 -> {
                if (id <= 0) return START_NOT_STICKY
                startForegroundIfNeeded()
                convertTask(id)
            }
            ACTION_APPLY_SELECTION -> applySelection(id)
        }
        return START_NOT_STICKY
    }

    private fun launchTask(id: Long, priority: Int = PRIORITY_NORMAL) {
        // 正在取消的任务允许排队等它结束；正常运行时只忽略重复启动
        if (jobs[id]?.isActive == true && id !in cancelling) return
        scope.launch {
            val settings = settingsRepository.settings.first()
            schedulerMutex.withLock {
                if (jobs[id]?.isActive == true) return@withLock
                if (!pendingIds.add(id)) return@withLock
                activeLimit = settings.maxConcurrent
                pending.add(PendingTask(id, priority, seqCounter++))
            }
            dispatch()
        }
    }

    private suspend fun dispatch() {
        while (true) {
            val next = schedulerMutex.withLock {
                if (activeCount >= activeLimit) return@withLock null
                val item = pending.poll() ?: return@withLock null
                pendingIds.remove(item.id)
                activeCount++
                item
            } ?: return
            startJob(next.id)
        }
    }

    private fun startJob(id: Long) {
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val settings = settingsRepository.settings.first()
            try {
                runTask(id, settings)
            } finally {
                schedulerMutex.withLock { activeCount = (activeCount - 1).coerceAtLeast(0) }
                dispatch()
            }
        }
        jobs[id] = job
        job.invokeOnCompletion {
            jobs.remove(id)
            cancelling.remove(id)
            running.remove(id)
            if (currentTaskId == id) {
                currentTaskId = -1
                currentTaskName = ""
            }
            scope.launch {
                if (networkPaused) {
                    val current = repository.getTask(id)
                    if (current != null && current.status in setOf(TaskStatus.PAUSED.name, TaskStatus.FAILED.name)) {
                        Log.d(TAG, "network lost, task $id -> WAITING_NETWORK")
                        repository.updateStatus(id, TaskStatus.WAITING_NETWORK, null)
                    }
                }
                updateNotification()
                stopIfIdleNow()
            }
        }
        job.start()
    }

    private fun pauseTask(id: Long) {
        logEvent(id, "PAUSE")
        // 不立即移出 jobs：等协程真正结束，避免暂停后马上继续导致同一任务并发跑两份
        cancelling.add(id)
        jobs[id]?.cancel()
        scope.launch {
            schedulerMutex.withLock {
                pendingIds.remove(id)
                pending.removeAll { it.id == id }
            }
            if (jobs[id]?.isActive != true) {
                repository.updateStatus(id, TaskStatus.PAUSED, null)
            }
        }
    }

    private fun convertTask(id: Long) {
        scope.launch {
            val task = repository.getTask(id) ?: return@launch
            Log.d(TAG, "convert task $id name=${task.name} path=${task.filePath}")
            repository.updateStatus(id, TaskStatus.VERIFYING, null)
            logEvent(id, "CONVERT_START")
            val result = runCatching { EngineTasks.convertToMp4(this@DownloadService, task) }
                .onFailure { Log.w(TAG, "convert failed", it) }
                .getOrNull()
            Log.d(TAG, "convert result: ${result?.name} ${result?.path}")
            if (result == null) {
                repository.updateStatus(id, TaskStatus.FAILED, "CONVERT_FAILED")
                logEvent(id, "CONVERT_FAIL", "CONVERT_FAILED")
            } else {
                repository.updateFileInfo(id, result.name, result.path)
                logEvent(id, "CONVERT_OK")
                repository.markCompleted(id, result.path, task.totalBytes.coerceAtLeast(0))
            }
            updateNotification()
            stopIfIdle()
        }
    }

    private fun applySelection(id: Long) {
        scope.launch {
            val task = repository.getTask(id) ?: return@launch
            EngineTasks.applySelection(id, task.selectedJson)
        }
    }

    private fun deleteTask(id: Long) {
        logEvent(id, "DELETE")
        cancelling.add(id)
        jobs[id]?.cancel()
        EngineTasks.onDelete(id)
        scope.launch {
            repository.getTask(id)?.filePath?.let { path ->
                if (path.startsWith("content://")) {
                    runCatching { contentResolver.delete(Uri.parse(path), null, null) }
                } else {
                    File(path).deleteRecursively()
                    File("$path.part").delete()
                }
            }
            File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir, "bt/$id").deleteRecursively()
            runCatching { repository.delete(id) }
                .onFailure { Log.w(TAG, "delete task $id failed", it) }
            updateNotification()
            stopIfIdle()
        }
    }

    private suspend fun runTask(id: Long, settings: AppSettings) {
        // 同一任务串行执行：暂停/继续竞态时旧协程结束后新协程才能进入
        val lock = taskLocks.getOrPut(id) { Mutex() }
        lock.withLock { runTaskLocked(id, settings) }
    }

    private suspend fun runTaskLocked(id: Long, settings: AppSettings) {
        val task = repository.getTask(id) ?: return
        if (task.status == TaskStatus.COMPLETED.name) return
        logEvent(id, "START")
        if (!networkMonitor.available) {
            repository.updateStatus(id, TaskStatus.WAITING_NETWORK, null)
            logEvent(id, "WAIT_NETWORK", "NETWORK_LOST")
            return
        }

        currentTaskId = id
        currentTaskName = task.name

        if (task.type == DownloadType.TORRENT.name) {
            if (!EngineTasks.torrentSupported) {
                repository.updateStatus(id, TaskStatus.FAILED, "UNSUPPORTED")
            } else {
                EngineTasks.runTorrent(this, id, task, settings)
            }
            return
        }
        if (task.type == DownloadType.NATIVE.name) {
            if (!EngineTasks.nativeSupported) {
                repository.updateStatus(id, TaskStatus.FAILED, "UNSUPPORTED")
            } else {
                EngineTasks.runNative(this, id, task, settings)
            }
            return
        }
        if (task.type == DownloadType.SNIFF.name) {
            if (!EngineTasks.sniffSupported) {
                repository.updateStatus(id, TaskStatus.FAILED, "UNSUPPORTED")
            } else {
                EngineTasks.runSniff(this, id, task, settings)
            }
            return
        }

        if (settings.wifiOnly && !isOnWifi()) {
            repository.updateStatus(id, TaskStatus.WAITING_NETWORK, null)
            return
        }

        try {
            val policy = TaskPolicy.Default.copy(rateLimitBytesPerSec = settings.downloadLimitKb * 1024L)
            val downloader = HttpDownloader(HttpClients.build(settings.proxy), policy = policy)

            val finalFile = task.filePath?.takeIf { !it.startsWith("content://") }?.let { File(it) }
                ?: defaultFile(task)
            val file = File(finalFile.path + ".part")

            // 任务表已有 probe 结果且分片/临时文件都在时，恢复不再重新探测
            val savedSegments = repository.getSegments(id)
            val canResume = savedSegments.isNotEmpty() && file.exists() &&
                task.totalBytes > 0 && task.supportsRanges
            val probe = if (canResume) {
                Log.d(TAG, "resume task $id without probe")
                ProbeResult(task.totalBytes, true, task.etag, task.lastModified)
            } else {
                downloader.probe(task.uri)
            }

            if (probe.totalBytes <= 0) {
                runStreamingDownload(id, task, downloader, probe)
                return
            }

            if (!hasEnoughSpace(probe.totalBytes)) {
                repository.updateStatus(id, TaskStatus.FAILED, "DISK_FULL")
                return
            }

            val changed = !canResume && task.etag != null && probe.etag != null && task.etag != probe.etag
            var segments = if (canResume) savedSegments else repository.getSegments(id)

            if (changed) {
                file.delete()
                finalFile.delete()
                repository.saveSegments(id, emptyList())
            } else if (segments.isEmpty()) {
                // 新任务：清掉同名残留
                file.delete()
                finalFile.delete()
            } else if (!file.exists() && finalFile.exists()) {
                // 兼容旧版本直接写最终文件的情况
                finalFile.renameTo(file)
            }

            if (segments.isEmpty()) {
                segments = HttpDownloader.planSegments(probe.totalBytes).map { plan ->
                    SegmentEntity(id, plan.index, plan.start, plan.end, 0)
                }
                repository.saveSegments(id, segments)
            }

            repository.updateMeta(id, probe.etag ?: task.etag, probe.lastModified ?: task.lastModified, probe.totalBytes, probe.supportsRanges)
            repository.updateStatus(id, TaskStatus.DOWNLOADING, null)

            val plans = segments.map { it.toPlan() }
            val latest = segments.associate { it.index to it.downloaded }.toMutableMap()
            val meter = SpeedMeter()
            var lastPersist = 0L
            var lastNotify = 0L

            downloader.download(
                url = task.uri,
                file = file,
                total = probe.totalBytes,
                etag = probe.etag ?: task.etag,
                lastModified = probe.lastModified ?: task.lastModified,
                segments = plans
            ).collect { event ->
                when (event) {
                    is DownloadEvent.Progress -> {
                        running[id] = event.downloaded to event.total
                        val now = SystemClock.elapsedRealtime()

                        meter.sample(now, event.downloaded)
                        val speed = meter.speedBps()
                        val eta = meter.etaSeconds(event.total - event.downloaded)

                        if (now - lastPersist > 1000) {
                            lastPersist = now
                            repository.updateProgress(id, event.downloaded, event.total, speed, eta)
                            latest.forEach { (index, downloaded) ->
                                repository.updateSegment(id, index, downloaded)
                            }
                        }
                        if (now - lastNotify > 1000) {
                            lastNotify = now
                            updateNotification()
                        }
                    }
                    is DownloadEvent.SegmentProgress -> latest[event.index] = event.downloaded
                    is DownloadEvent.Completed -> Unit
                    is DownloadEvent.Failed -> throw DownloadFailure(event.code)
                }
            }

            finalFile.delete()
            if (!file.renameTo(finalFile)) {
                file.copyTo(finalFile, overwrite = true)
                file.delete()
            }
            val exportedPath = MediaStoreExporter.export(this@DownloadService, finalFile) ?: finalFile.absolutePath
            repository.markCompleted(id, exportedPath, probe.totalBytes)
            logEvent(id, "COMPLETE")
            updateNotification()
        } catch (cancel: CancellationException) {
            repository.updateStatus(id, TaskStatus.PAUSED, null)
            throw cancel
        } catch (status: HttpStatusException) {
            Log.d(TAG, "task $id failed with ${status.status}")
            repository.updateStatus(id, TaskStatus.FAILED, "HTTP_${status.status}")
            logEvent(id, "FAIL", "HTTP_${status.status}")
        } catch (failure: DownloadFailure) {
            Log.d(TAG, "task $id failed with ${failure.code}")
            repository.updateStatus(id, TaskStatus.FAILED, failure.code)
            logEvent(id, "FAIL", failure.code)
        } catch (e: java.io.IOException) {
            Log.d(TAG, "task $id failed network: ${e.message}")
            repository.updateStatus(id, TaskStatus.FAILED, "NET_UNREACHABLE")
            logEvent(id, "FAIL", "NET_UNREACHABLE")
        } catch (e: Exception) {
            Log.e(TAG, "task $id failed", e)
            repository.updateStatus(id, TaskStatus.FAILED, "INTERNAL")
            logEvent(id, "FAIL", "INTERNAL", e.message)
        }
    }

    private fun SegmentEntity.toPlan() = SegmentPlan(index, start, end, downloaded)

    private suspend fun runStreamingDownload(
        id: Long,
        task: TaskEntity,
        downloader: HttpDownloader,
        probe: ProbeResult
    ) {
        val finalFile = defaultFile(task)
        finalFile.parentFile?.mkdirs()
        val file = File(finalFile.path + ".part")
        file.delete()

        repository.updateMeta(id, probe.etag ?: task.etag, probe.lastModified ?: task.lastModified, -1)
        repository.updateStatus(id, TaskStatus.DOWNLOADING, null)

        val meter = SpeedMeter()
        var lastPersist = 0L
        var lastNotify = 0L

        downloader.downloadStream(task.uri, file).collect { event ->
            when (event) {
                is DownloadEvent.Progress -> {
                    running[id] = event.downloaded to event.total
                    val now = SystemClock.elapsedRealtime()
                    meter.sample(now, event.downloaded)
                    if (now - lastPersist > 1000) {
                        lastPersist = now
                        repository.updateProgress(id, event.downloaded, -1, meter.speedBps(), 0)
                    }
                    if (now - lastNotify > 1000) {
                        lastNotify = now
                        updateNotification()
                    }
                }
                is DownloadEvent.SegmentProgress -> Unit
                is DownloadEvent.Completed -> Unit
                is DownloadEvent.Failed -> throw DownloadFailure(event.code)
            }
        }

        finalFile.delete()
        if (!file.renameTo(finalFile)) {
            file.copyTo(finalFile, overwrite = true)
            file.delete()
        }
        val size = finalFile.length()
        val exportedPath = MediaStoreExporter.export(this, finalFile) ?: finalFile.absolutePath
        repository.markCompleted(id, exportedPath, size)
        logEvent(id, "COMPLETE")
        updateNotification()
    }
    private class DownloadFailure(val code: String) : Exception(code)

    internal fun isOnWifi(): Boolean =
        if (::networkMonitor.isInitialized) networkMonitor.onWifi else {
            val manager = getSystemService(ConnectivityManager::class.java) ?: return false
            val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }

    private fun logEvent(id: Long, kind: String, code: String? = null, message: String? = null) {
        scope.launch {
            val task = repository.getTask(id)
            repository.logEvent(id, task?.name ?: "unknown", kind, code, message)
        }
    }

    internal fun hasEnoughSpace(required: Long): Boolean {
        if (required <= 0) return true
        val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
        val stat = android.os.StatFs(dir.absolutePath)
        val need = required + required / 20 + 50L * 1024 * 1024
        return stat.availableBytes > need
    }

    private fun defaultFile(task: TaskEntity): File {
        val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
        val safe = task.name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").take(120)
        return File(dir, safe)
    }

    private fun startForegroundIfNeeded() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopIfIdle() {
        scope.launch { stopIfIdleNow() }
    }

    private suspend fun stopIfIdleNow() {
        if (jobs.isNotEmpty()) return
        // 有等待网络的任务时保持服务存活，网络恢复后才能自动续传
        val waiting = runCatching {
            repository.tasksByStatus(TaskStatus.WAITING_NETWORK).isNotEmpty()
        }.getOrDefault(false)
        if (waiting) {
            Log.d(TAG, "stopIfIdle: waiting tasks, keep service")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            stopForeground(true)
        }
        stopSelf()
    }
    internal fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager != null && jobs.isNotEmpty()) {
            manager.notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val active = currentTaskId > 0
        val (downloaded, total) = running[currentTaskId] ?: (0L to 0L)
        val percent = if (total > 0) ((downloaded * 100) / total).toInt() else 0

        val pending = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_down)
            .setContentTitle(if (active) "正在下载" else "极速Download")
            .setContentText(
                if (active) "$currentTaskName · $percent% ${formatBytes(downloaded)} / ${formatBytes(total)}"
                else "准备中…"
            )
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, total <= 0)

        if (active && total > 0) {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_pause),
                    "暂停",
                    commandIntent(ACTION_PAUSE, currentTaskId, 1)
                ).build()
            )
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_trash),
                    "取消",
                    commandIntent(ACTION_DELETE, currentTaskId, 2)
                ).build()
            )
        }

        return builder.build()
    }

    private fun commandIntent(action: String, id: Long, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            intent(this, action, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024 * 1024 -> String.format("%.1f GB", bytes / 1024.0 / 1024 / 1024)
        bytes >= 1024L * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024)
        bytes >= 1024 -> String.format("%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(CHANNEL_ID, "下载任务", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        alive = false
        runCatching { networkMonitor.stop() }
        scope.cancel()
        super.onDestroy()
    }

    private fun pauseForNetworkLoss() {
        Log.d(TAG, "network lost, pausing ${jobs.size} task(s)")
        networkPaused = true
        jobs.keys.toList().forEach { id -> jobs[id]?.cancel() }
    }

    private suspend fun resumeAfterNetwork() {
        Log.d(TAG, "network available, resume check")
        networkPaused = false
        val settings = settingsRepository.settings.first()
        repository.tasksByStatus(TaskStatus.WAITING_NETWORK).forEach { task ->
            if (!settings.wifiOnly || isOnWifi()) launchTask(task.id, PRIORITY_AUTO)
        }
    }

    companion object {
        private const val PRIORITY_MANUAL = 20
        private const val PRIORITY_NORMAL = 10
        private const val PRIORITY_AUTO = 5
        /** 供 ViewModel 判断进程里是否还有下载服务。进程死亡后自动为 false。 */
        @Volatile
        var alive: Boolean = false

        private const val TAG = "DownloadService"
        const val CHANNEL_ID = "dayl-download"
        const val NOTIFICATION_ID = 1001
        const val EXTRA_TASK_ID = "task_id"
        const val ACTION_START = "com.dayl.app.action.START"
        const val ACTION_RESUME = "com.dayl.app.action.RESUME"
        const val ACTION_PAUSE = "com.dayl.app.action.PAUSE"
        const val ACTION_DELETE = "com.dayl.app.action.DELETE"
        const val ACTION_APPLY_SELECTION = "com.dayl.app.action.APPLY_SELECTION"
        const val ACTION_CONVERT_MP4 = "com.dayl.app.action.CONVERT_MP4"

        fun intent(context: Context, action: String, taskId: Long): Intent =
            Intent(context, DownloadService::class.java).setAction(action).putExtra(EXTRA_TASK_ID, taskId)
    }
}