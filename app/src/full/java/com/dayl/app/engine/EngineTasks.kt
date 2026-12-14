package com.dayl.app.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.os.Environment
import android.os.SystemClock
import android.util.Log
import com.dayl.app.export.MediaStoreExporter
import com.dayl.app.net.HttpClients
import com.dayl.app.service.DownloadService
import com.dayl.core.db.TaskEntity
import com.dayl.core.settings.AppSettings
import com.dayl.engine.api.SpeedMeter
import com.dayl.engine.api.TaskStatus
import com.dayl.engine.http.HttpStatusException
import com.dayl.engine.sniff.HlsDownloader
import com.dayl.engine.sniff.FfmpegMerger
import com.dayl.engine.sniff.SniffException
import com.dayl.engine.torrent.BtEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 完整版（full）的引擎任务实现。
 * 只存在于 `full` flavor 源码集，base 包不会编译、也不会打包 BT/嗅探依赖。
 */
object EngineTasks {

    const val torrentSupported = true
    const val sniffSupported = true

    private const val TAG = "EngineTasks"
    private var btEngine: BtEngine? = null
    private val torrents = ConcurrentHashMap<Long, BtEngine.Download>()

    private fun engine(): BtEngine = btEngine ?: BtEngine().also { btEngine = it }

    fun onDelete(id: Long) {
        torrents.remove(id)?.cancel()
    }

    fun applySelection(id: Long, selectedJson: String) {
        val selected = runCatching {
            val array = JSONArray(selectedJson)
            (0 until array.length()).map { array.getInt(it) }.toSet()
        }.getOrDefault(emptySet())
        torrents[id]?.applySelection(selected)
    }

    /** 把 m3u8/ts 等无法直接查看的文件转成 mp4，并尽力替换原文件。 */
    suspend fun convertToMp4(context: Context, task: TaskEntity): ConvertedFile? = withContext(Dispatchers.IO) {
        val current = task.filePath ?: return@withContext null
        Log.d(TAG, "convertToMp4 current=$current")
        val resolver = context.contentResolver
        val isContent = current.startsWith("content://")
        val uri = if (isContent) Uri.parse(current) else null
        val currentName = uri?.let { queryDisplayName(resolver, it) } ?: File(current).name

        val targetName = when {
            currentName.endsWith(".m3u8", true) || currentName.endsWith(".ts", true) ||
                currentName.endsWith(".m4s", true) || currentName.endsWith(".m4v", true) ->
                currentName.substringBeforeLast('.') + ".mp4"
            else -> currentName
        }

        val alreadyMp4 = currentName.endsWith(".mp4", true)
        Log.d(TAG, "convertToMp4 currentName=$currentName mp4=$alreadyMp4")
        val taskTargetName = if (task.name.endsWith(".m3u8", true) || task.name.endsWith(".ts", true)) {
            task.name.substringBeforeLast('.') + ".mp4"
        } else targetName

        if (alreadyMp4) {
            if (taskTargetName != currentName && uri != null) {
                runCatching {
                    resolver.update(
                        uri,
                        ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, taskTargetName) },
                        null,
                        null
                    )
                }
            }
            return@withContext ConvertedFile(taskTargetName, current)
        }

        val source = if (isContent) {
            val tmp = File(context.cacheDir, "convert_src_${System.currentTimeMillis()}.${currentName.substringAfterLast('.', "bin")}")
            resolver.openInputStream(uri!!)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                ?: return@withContext null
            tmp
        } else {
            File(current).takeIf { it.exists() } ?: return@withContext null
        }

        val out = File(context.cacheDir, taskTargetName)
        val ok = FfmpegMerger.toMp4(source, out)
        if (!ok) {
            source.delete()
            out.delete()
            return@withContext null
        }

        val exported = MediaStoreExporter.export(context, out)
        if (exported == null) {
            source.delete()
            out.delete()
            return@withContext null
        }

        if (isContent) runCatching { resolver.delete(uri!!, null, null) } else File(current).delete()
        source.delete()
        ConvertedFile(taskTargetName, exported)
    }

    private fun queryDisplayName(resolver: android.content.ContentResolver, uri: Uri): String? =
        runCatching {
            resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
    suspend fun runSniff(service: DownloadService, id: Long, task: TaskEntity, settings: AppSettings) {
        if (settings.wifiOnly && !service.isOnWifi()) {
            service.repository.updateStatus(id, TaskStatus.WAITING_NETWORK, null)
            return
        }

        try {
            service.repository.updateStatus(id, TaskStatus.DOWNLOADING, null)

            val headers: Map<String, String> = runCatching {
                val json = JSONObject(task.headersJson)
                buildMap { json.keys().forEach { key -> put(key, json.optString(key)) } }
            }.getOrDefault(emptyMap())

            Log.d(TAG, "sniff url=${task.uri.take(160)} headers=$headers")
            val dir = File(service.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: service.filesDir, "sniff/$id")
            val downloader = HlsDownloader(HttpClients.build(settings.proxy))
            val meter = SpeedMeter()
            var lastPersist = 0L
            var lastNotify = 0L
            var lastDownloaded = 0L
            var lastTotal = 0L

            val file = downloader.download(task.uri, headers, dir, onProgress = { downloaded, total ->
                val now = SystemClock.elapsedRealtime()
                lastDownloaded = downloaded
                lastTotal = total
                service.running[id] = downloaded to total
                meter.sample(now, downloaded)
                if (now - lastPersist > 1000) {
                    lastPersist = now
                    service.repository.updateProgress(
                        id, downloaded, total,
                        meter.speedBps(),
                        meter.etaSeconds(total - downloaded)
                    )
                }
                if (now - lastNotify > 1000) {
                    lastNotify = now
                    service.updateNotification()
                }
            }, onPhase = { phase ->
                if (phase == "MERGING") {
                    service.repository.updateProgress(id, lastDownloaded, lastTotal, 0, 0)
                    service.repository.updateStatus(id, TaskStatus.VERIFYING, null)
                }
            })

            service.repository.updateStatus(id, TaskStatus.VERIFYING, null)
            val size = file.length()
            val exported = MediaStoreExporter.export(service, file) ?: file.absolutePath
            service.repository.markCompleted(id, exported, size)
            service.updateNotification()
        } catch (cancel: CancellationException) {
            service.repository.updateStatus(id, TaskStatus.PAUSED, null)
            throw cancel
        } catch (e: SniffException) {
            Log.d(TAG, "sniff $id failed with ${e.code}")
            service.repository.updateStatus(id, TaskStatus.FAILED, e.code)
        } catch (e: java.io.IOException) {
            Log.d(TAG, "sniff $id network failure: ${e.javaClass.simpleName}: ${e.message}")
            service.repository.updateStatus(id, TaskStatus.FAILED, "NET_UNREACHABLE")
        } catch (e: Exception) {
            Log.e(TAG, "sniff $id failed", e)
            service.repository.updateStatus(id, TaskStatus.FAILED, "INTERNAL")
        }
    }

    suspend fun runTorrent(service: DownloadService, id: Long, task: TaskEntity, settings: AppSettings) {
        if (settings.wifiOnly && !service.isOnWifi()) {
            service.repository.updateStatus(id, TaskStatus.WAITING_NETWORK, null)
            return
        }

        var download: BtEngine.Download? = null
        try {
            service.repository.updateStatus(id, TaskStatus.DOWNLOADING, null)

            val dir = File(service.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: service.filesDir, "bt/$id")
            dir.mkdirs()

            val torrentBytes: ByteArray? = when {
                task.uri.startsWith("magnet:", ignoreCase = true) -> null
                task.uri.startsWith("file://") -> {
                    val path = Uri.parse(task.uri).path ?: throw IllegalStateException("bad file uri")
                    File(path).readBytes()
                }
                else -> {
                    val client = HttpClients.build(settings.proxy)
                    client.newCall(Request.Builder().url(task.uri).build()).execute().use { response ->
                        if (!response.isSuccessful) throw HttpStatusException(response.code)
                        response.body.bytes()
                    }
                }
            }

            val active = engine().open(task.uri, torrentBytes, dir)
                ?: throw IllegalStateException("TORRENT_NO_META")
            download = active
            torrents[id] = active

            val files = active.files()
            val filesJson = JSONArray().apply {
                files.forEach { (name, size) ->
                    put(JSONObject().put("name", name).put("size", size))
                }
            }.toString()
            service.repository.updateFiles(id, filesJson)

            val selected = runCatching {
                val array = JSONArray(task.selectedJson)
                (0 until array.length()).map { array.getInt(it) }.toSet()
            }.getOrDefault(emptySet())
            active.applySelection(selected)
            val initialTotal = active.wantedBytes().takeIf { it > 0 } ?: active.totalBytes
            service.repository.updateMeta(id, null, null, initialTotal)

            var lastPersist = 0L
            var lastNotify = 0L
            while (true) {
                delay(500)
                val now = SystemClock.elapsedRealtime()
                val total = active.wantedBytes().takeIf { it > 0 } ?: active.totalBytes
                val done = active.doneBytes()
                val speed = active.speedBps()
                val eta = if (speed > 0) (total - done).coerceAtLeast(0) / speed else 0
                service.running[id] = done to total

                if (now - lastPersist > 1000) {
                    lastPersist = now
                    service.repository.updateProgress(id, done, total, speed, eta)
                }
                if (now - lastNotify > 1000) {
                    lastNotify = now
                    service.updateNotification()
                }
                if (active.isFinished()) break
            }

            val finalWanted = active.wantedBytes().takeIf { it > 0 } ?: active.totalBytes
            service.repository.updateProgress(id, finalWanted, finalWanted, 0, 0)
            service.repository.updateStatus(id, TaskStatus.VERIFYING, null)
            val exported = MediaStoreExporter.exportDirectory(service, dir, active.name) ?: dir.absolutePath
            active.cancel()
            torrents.remove(id)
            service.repository.markCompleted(id, exported, active.totalBytes)
            service.updateNotification()
        } catch (cancel: CancellationException) {
            download?.pause()
            service.repository.updateStatus(id, TaskStatus.PAUSED, null)
            throw cancel
        } catch (status: HttpStatusException) {
            Log.d(TAG, "torrent $id failed with ${status.status}")
            service.repository.updateStatus(id, TaskStatus.FAILED, "HTTP_${status.status}")
        } catch (e: Exception) {
            Log.e(TAG, "torrent $id failed", e)
            service.repository.updateStatus(id, TaskStatus.FAILED, "TORRENT_FAILED")
        }
    }
}