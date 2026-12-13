package com.dayl.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import com.dayl.app.DaylApplication
import com.dayl.app.MainActivity
import com.dayl.app.R
import com.dayl.core.db.SegmentEntity
import com.dayl.core.db.TaskEntity
import com.dayl.app.export.MediaStoreExporter
import com.dayl.core.repo.DownloadRepository
import com.dayl.engine.api.SpeedMeter
import com.dayl.engine.api.TaskStatus
import com.dayl.engine.http.DownloadEvent
import com.dayl.engine.http.HttpDownloader
import com.dayl.engine.http.HttpStatusException
import com.dayl.engine.http.SegmentPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<Long, Job>()
    private val running = ConcurrentHashMap<Long, Pair<Long, Long>>()
    private val semaphore = Semaphore(3)

    private lateinit var repository: DownloadRepository
    private lateinit var downloader: HttpDownloader

    override fun onCreate() {
        super.onCreate()
        alive = true
        val container = (application as DaylApplication).container
        repository = container.repository
        downloader = container.downloader
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
        when (intent?.action) {
            ACTION_START, ACTION_RESUME -> {
                if (id <= 0) return START_NOT_STICKY
                startForegroundIfNeeded()
                launchTask(id)
            }
            ACTION_PAUSE -> {
                pauseTask(id)
                stopIfIdle()
            }
            ACTION_DELETE -> {
                deleteTask(id)
                stopIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private fun launchTask(id: Long) {
        if (jobs[id]?.isActive == true) return
        val job = scope.launch {
            semaphore.withPermit { runTask(id) }
        }
        jobs[id] = job
        job.invokeOnCompletion {
            jobs.remove(id)
            running.remove(id)
            updateNotification()
            stopIfIdle()
        }
    }

    private fun pauseTask(id: Long) {
        jobs[id]?.cancel()
        jobs.remove(id)
        scope.launch {
            repository.updateStatus(id, TaskStatus.PAUSED, null)
        }
    }

    private fun deleteTask(id: Long) {
        jobs[id]?.cancel()
        jobs.remove(id)
        scope.launch {
            repository.getTask(id)?.filePath?.let { File(it).delete() }
            repository.delete(id)
            updateNotification()
        }
    }

    private suspend fun runTask(id: Long) {
        val task = repository.getTask(id) ?: return
        if (task.status == TaskStatus.COMPLETED.name) return

        try {
            val probe = downloader.probe(task.uri)
            if (probe.totalBytes <= 0) {
                repository.updateStatus(id, TaskStatus.FAILED, "TOTAL_UNKNOWN")
                return
            }

            val file = task.filePath?.let { File(it) } ?: defaultFile(task)
            val changed = task.etag != null && probe.etag != null && task.etag != probe.etag
            var segments = if (changed) emptyList() else repository.getSegments(id)

            if (changed) {
                file.delete()
                repository.saveSegments(id, emptyList())
            }

            if (segments.isEmpty()) {
                segments = HttpDownloader.planSegments(probe.totalBytes).map { plan ->
                    SegmentEntity(id, plan.index, plan.start, plan.end, 0)
                }
                repository.saveSegments(id, segments)
            }

            repository.updateMeta(id, probe.etag ?: task.etag, probe.lastModified ?: task.lastModified, probe.totalBytes)
            repository.updateStatus(id, TaskStatus.DOWNLOADING, null)

            val plans = segments.map { it.toPlan() }
            val latest = segments.associate { it.index to it.downloaded }.toMutableMap()
            var lastPersist = 0L
            var lastNotify = 0L
            val meter = SpeedMeter()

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

            val exportedPath = MediaStoreExporter.export(this@DownloadService, file) ?: file.absolutePath
            repository.markCompleted(id, exportedPath, probe.totalBytes)
            updateNotification()
        } catch (cancel: CancellationException) {
            repository.updateStatus(id, TaskStatus.PAUSED, null)
            throw cancel
        } catch (status: HttpStatusException) {
            Log.d(TAG, "task $id failed with ${status.status}")
            repository.updateStatus(id, TaskStatus.FAILED, "HTTP_${status.status}")
        } catch (failure: DownloadFailure) {
            Log.d(TAG, "task $id failed with ${failure.code}")
            repository.updateStatus(id, TaskStatus.FAILED, failure.code)
        } catch (e: Exception) {
            Log.e(TAG, "task $id failed", e)
            repository.updateStatus(id, TaskStatus.FAILED, "INTERNAL")
        }
    }

    private fun SegmentEntity.toPlan() = SegmentPlan(index, start, end, downloaded)

    private class DownloadFailure(val code: String) : Exception(code)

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
        if (jobs.isEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                stopForeground(true)
            }
            stopSelf()
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager != null && jobs.isNotEmpty()) {
            manager.notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val active = running.entries.firstOrNull()
        val (downloaded, total) = active?.value ?: (0L to 0L)
        val percent = if (total > 0) ((downloaded * 100) / total).toInt() else 0

        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_down)
            .setContentTitle(if (jobs.isEmpty()) "极速Download" else "正在下载")
            .setContentText(if (total > 0) "$percent% · ${formatBytes(downloaded)} / ${formatBytes(total)}" else "准备中…")
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, total <= 0)

        return builder.build()
    }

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
        scope.cancel()
        super.onDestroy()
    }

    companion object {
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

        fun intent(context: Context, action: String, taskId: Long): Intent =
            Intent(context, DownloadService::class.java).setAction(action).putExtra(EXTRA_TASK_ID, taskId)
    }
}