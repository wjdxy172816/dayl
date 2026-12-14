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
import com.dayl.core.settings.ProxyType
import com.dayl.engine.api.RateLimiter
import com.dayl.engine.api.SpeedMeter
import com.dayl.engine.api.TaskStatus
import com.dayl.engine.http.HttpStatusException
import com.dayl.engine.sites.NativeExtractors
import com.dayl.engine.sites.SiteException
import com.dayl.engine.sniff.HlsDownloader
import com.dayl.engine.sniff.FfmpegMerger
import com.dayl.engine.sniff.SniffException
import com.dayl.engine.torrent.BtEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    const val nativeSupported = true
    const val torrentSupported = true
    const val sniffSupported = true

    private const val TAG = "EngineTasks"
    private var btEngine: BtEngine? = null
    private val torrents = ConcurrentHashMap<Long, BtEngine.Download>()

    private fun engine(): BtEngine = btEngine ?: BtEngine().also { btEngine = it }

    private suspend fun logEvent(service: DownloadService, id: Long, task: TaskEntity, kind: String, code: String? = null) {
        runCatching { service.repository.logEvent(id, task.name, kind, code) }
    }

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
    suspend fun runNative(service: DownloadService, id: Long, task: TaskEntity, settings: AppSettings) {
        if (settings.wifiOnly && !service.isOnWifi()) {
            service.repository.updateStatus(id, TaskStatus.WAITING_NETWORK, null)
            return
        }

        try {
            service.repository.updateStatus(id, TaskStatus.PARSING, null)

            val proxy = settings.proxy
            val proxyHost = proxy.host.takeIf { proxy.usable }
            val proxyPort = if (proxy.usable) proxy.port else 0
            val plan = NativeExtractors.extract(task.uri, proxyHost, proxyPort)
            Log.d(TAG, "native plan site=${plan.site} kind=${plan.kind} quality=${plan.quality} title=${plan.title}")
            service.repository.updateName(id, plan.title)
            service.repository.updateStatus(id, TaskStatus.DOWNLOADING, null)

            val dir = File(service.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: service.filesDir, "native/$id")
            dir.mkdirs()
            val client = HttpClients.build(settings.proxy)
            val nativeLimiter = if (settings.downloadLimitKb > 0) RateLimiter(settings.downloadLimitKb * 1024L) else null
            val headers = buildMap {
                put("Referer", plan.referer)
                put("User-Agent", plan.userAgent)
                when (plan.site) {
                    "bilibili" -> put("Origin", "https://www.bilibili.com")
                    "youtube" -> put("Origin", "https://www.youtube.com")
                }
                if (plan.cookies.isNotBlank()) put("Cookie", plan.cookies)
            }
            val output = File(dir, "${safeTitle(plan.title)}.mp4")

            when (plan.kind) {
                "hls" -> {
                    val downloader = HlsDownloader(
                        client,
                        rateLimiter = if (settings.downloadLimitKb > 0) RateLimiter(settings.downloadLimitKb * 1024L) else null
                    )
                    val merged = downloader.download(
                        url = plan.url,
                        headers = headers,
                        dir = dir,
                        onProgress = { downloaded, total ->
                            reportProgress(service, id, downloaded, total)
                        }
                    )
                    if (output.exists()) output.delete()
                    if (!merged.renameTo(output)) {
                        merged.copyTo(output, overwrite = true)
                        merged.delete()
                    }
                }

                "pair" -> {
                    val video = File(dir, "video.m4s")
                    val audio = File(dir, "audio.m4s")
                    downloadFirst(
                        service, id, client,
                        plan.videoUrls.ifEmpty { listOf(plan.videoUrl) }, headers, video, nativeLimiter
                    )
                    if (plan.audioUrl.isNotBlank()) {
                        downloadFirst(
                            service, id, client,
                            plan.audioUrls.ifEmpty { listOf(plan.audioUrl) }, headers, audio, nativeLimiter
                        )
                    }
                    val ok = if (plan.audioUrl.isNotBlank()) {
                        FfmpegMerger.mergePair(video, audio, output)
                    } else {
                        FfmpegMerger.toMp4(video, output)
                    }
                    video.delete()
                    audio.delete()
                    File(video.path + ".done").delete()
                    File(audio.path + ".done").delete()
                    if (!ok) throw SiteException("MERGE_FAILED", "音视频合并失败")
                }

                "parts" -> {
                    val parts = plan.partUrls.mapIndexed { index, url ->
                        File(dir, "part_$index.mp4").also { part ->
                            downloadFile(service, id, client, url, headers, part, nativeLimiter)
                        }
                    }
                    val ok = FfmpegMerger.mergeTs(parts, dir, output)
                    parts.forEach {
                        it.delete()
                        File(it.path + ".done").delete()
                    }
                    if (!ok) throw SiteException("MERGE_FAILED", "分段合并失败")
                }

                else -> {
                    val url = plan.url.ifBlank { plan.videoUrl }
                    if (url.isBlank()) throw SiteException("SITE_NO_STREAM", "没有可下载地址")
                    downloadFile(service, id, client, url, headers, output, nativeLimiter)
                }
            }

            if (!output.exists() || output.length() <= 0) {
                throw SiteException("SITE_NO_STREAM", "没有产出文件")
            }
            service.repository.updateStatus(id, TaskStatus.VERIFYING, null)
            val size = output.length()
            val exported = MediaStoreExporter.export(service, output) ?: output.absolutePath
            File(output.path + ".done").delete()
            service.repository.markCompleted(id, exported, size)
            logEvent(service, id, task, "COMPLETE")
            service.updateNotification()
        } catch (cancel: CancellationException) {
            service.repository.updateStatus(id, TaskStatus.PAUSED, null)
            throw cancel
        } catch (e: SiteException) {
            Log.d(TAG, "native $id failed with ${e.code}: ${e.message}")
            service.repository.updateStatus(id, TaskStatus.FAILED, e.code)
            logEvent(service, id, task, "FAIL", e.code)
        } catch (e: java.io.IOException) {
            Log.d(TAG, "native $id network failure: ${e.message}")
            service.repository.updateStatus(id, TaskStatus.FAILED, "NET_UNREACHABLE")
            logEvent(service, id, task, "FAIL", "NET_UNREACHABLE")
        } catch (e: Exception) {
            Log.e(TAG, "native $id failed", e)
            service.repository.updateStatus(id, TaskStatus.FAILED, "INTERNAL")
            logEvent(service, id, task, "FAIL", "INTERNAL")
        }
    }

    private suspend fun downloadFirst(
        service: DownloadService,
        id: Long,
        client: okhttp3.OkHttpClient,
        urls: List<String>,
        headers: Map<String, String>,
        target: File,
        limiter: RateLimiter? = null
    ) {
        var lastError: Exception? = null
        val candidates = urls.filter { it.isNotBlank() }
        candidates.forEach { url ->
            try {
                downloadFile(service, id, client, url, headers, target, limiter)
                return
            } catch (e: Exception) {
                lastError = e
                target.delete()
            }
        }
        // 一轮候选都失败（常见于 PCDN 节点抖动），隔一会儿再试第一个
        if (candidates.isNotEmpty()) {
            delay(800)
            try {
                downloadFile(service, id, client, candidates.first(), headers, target, limiter)
                return
            } catch (e: Exception) {
                lastError = e
                target.delete()
            }
        }
        throw lastError ?: SiteException("SITE_NO_STREAM", "没有可下载地址")
    }

    private val fileLocks = ConcurrentHashMap<String, Mutex>()

    private suspend fun downloadFile(
        service: DownloadService,
        id: Long,
        client: okhttp3.OkHttpClient,
        url: String,
        headers: Map<String, String>,
        target: File,
        limiter: RateLimiter? = null
    ) {
        val lock = fileLocks.getOrPut(target.absolutePath) { Mutex() }
        lock.withLock {
            downloadFileLocked(service, id, client, url, headers, target, limiter)
        }
    }

    private suspend fun downloadFileLocked(
        service: DownloadService,
        id: Long,
        client: okhttp3.OkHttpClient,
        url: String,
        headers: Map<String, String>,
        target: File,
        limiter: RateLimiter? = null
    ) {
        val part = File(target.path + ".part")
        val doneMarker = File(target.path + ".done")
        // 只有带完成标记的最终文件才可信；旧版本/半成品直接重下
        if (target.exists() && doneMarker.exists()) return
        if (target.exists()) target.delete()
        if (!target.exists()) doneMarker.delete()

        var existing = if (part.exists()) part.length() else 0L
        if (existing > 0) {
            Log.d(TAG, "native media resume ${target.name} from $existing")
            service.running[id] = existing to -1L
            service.repository.updateProgress(id, existing, -1, 0, 0)
        }

        while (true) {
            val builder = Request.Builder().url(url).apply {
                headers.forEach { (key, value) -> header(key, value) }
                header("Accept-Encoding", "identity")
                if (existing > 0) header("Range", "bytes=$existing-")
            }
            val response = client.newCall(builder.build()).execute()
            try {
                if (response.code == 416 && existing > 0) {
                    // 本地 .part 比远端还长，只能重来
                    part.delete()
                    existing = 0
                    continue
                }
                if (!response.isSuccessful) throw SiteException("HTTP_${response.code}")

                val body = response.body ?: throw SiteException("SITE_NO_STREAM", "空响应")
                val append = response.code == 206 && existing > 0
                if (response.code == 206) {
                    val contentRange = response.header("Content-Range")
                    val start = contentRange?.substringAfter("bytes ")?.substringBefore('-')?.toLongOrNull()
                    if (start != null && start != existing) {
                        // 区间起点对不上，丢弃本地进度重来
                        part.delete()
                        existing = 0
                        continue
                    }
                } else if (existing > 0) {
                    // 服务器忽略了 Range，返回 200：从头写
                    part.delete()
                    existing = 0
                }

                val total = contentRangeTotal(response.header("Content-Range"))
                    ?: body.contentLength().takeIf { it > 0 }?.plus(existing)
                    ?: -1L

                var done = existing
                var lastEmit = 0L
                java.io.FileOutputStream(part, append).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            limiter?.acquire(read)
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastEmit > 700) {
                                lastEmit = now
                                reportProgress(service, id, done, total)
                            }
                        }
                    }
                }
                if (total > 0 && part.length() != total) {
                    throw java.io.IOException("native media incomplete: ${part.length()}/$total")
                }
                target.delete()
                if (!part.renameTo(target)) {
                    target.writeBytes(part.readBytes())
                    part.delete()
                }
                doneMarker.writeText("ok")
                reportProgress(service, id, total.takeIf { it > 0 } ?: done, total.takeIf { it > 0 } ?: done)
                return
            } finally {
                response.close()
            }
        }
    }

    private fun contentRangeTotal(header: String?): Long? =
        header?.substringAfter('/', "")?.toLongOrNull()

    private suspend fun reportProgress(service: DownloadService, id: Long, downloaded: Long, total: Long) {
        service.running[id] = downloaded to total
        val now = SystemClock.elapsedRealtime()
        val last = lastProgress[id] ?: 0L
        if (now - last > 900) {
            lastProgress[id] = now
            service.repository.updateProgress(id, downloaded, total, 0, 0)
            service.updateNotification()
        }
    }

    private val lastProgress = ConcurrentHashMap<Long, Long>()

    private fun safeTitle(title: String): String {
        val cleaned = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return cleaned.take(80).ifBlank { "video_${System.currentTimeMillis()}" }
    }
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
            val downloader = HlsDownloader(
                HttpClients.build(settings.proxy),
                rateLimiter = if (settings.downloadLimitKb > 0) RateLimiter(settings.downloadLimitKb * 1024L) else null
            )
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
            logEvent(service, id, task, "COMPLETE")
            service.updateNotification()
        } catch (cancel: CancellationException) {
            service.repository.updateStatus(id, TaskStatus.PAUSED, null)
            throw cancel
        } catch (e: SniffException) {
            Log.d(TAG, "sniff $id failed with ${e.code}")
            service.repository.updateStatus(id, TaskStatus.FAILED, e.code)
            logEvent(service, id, task, "FAIL", e.code)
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

            engine().setRateLimit(settings.downloadLimitKb, settings.downloadLimitKb)
            val btProxy = settings.proxy
            if (btProxy.usable) {
                val type = when (btProxy.type) {
                    ProxyType.HTTP -> if (btProxy.username.isNotBlank()) 4 else 3
                    ProxyType.SOCKS5 -> if (btProxy.username.isNotBlank()) 5 else 2
                }
                engine().setProxy(type, btProxy.host, btProxy.port, btProxy.username, btProxy.password)
            } else {
                engine().setProxy(0, "", 0, "", "")
            }
            val active = engine().open(task.uri, torrentBytes, dir)
                ?: throw IllegalStateException("TORRENT_NO_META")
            if (!service.hasEnoughSpace(active.totalBytes)) {
                active.cancel()
                service.repository.updateStatus(id, TaskStatus.FAILED, "DISK_FULL")
                return
            }
            download = active
            torrents[id] = active

            val files = active.files()
            fun buildFilesJson(): String {
                val progress = active.fileProgress()
                return JSONArray().apply {
                    files.forEachIndexed { index, pair ->
                        val done = progress.getOrElse(index) { 0L }.coerceIn(0L, pair.second)
                        put(JSONObject().put("name", pair.first).put("size", pair.second).put("done", done))
                    }
                }.toString()
            }
            service.repository.updateFiles(id, buildFilesJson())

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
                    service.repository.updateFiles(id, buildFilesJson())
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
            logEvent(service, id, task, "COMPLETE")
            service.updateNotification()
        } catch (cancel: CancellationException) {
            download?.pause()
            service.repository.updateStatus(id, TaskStatus.PAUSED, null)
            throw cancel
        } catch (status: HttpStatusException) {
            Log.d(TAG, "torrent $id failed with ${status.status}")
            service.repository.updateStatus(id, TaskStatus.FAILED, "HTTP_${status.status}")
            logEvent(service, id, task, "FAIL", "HTTP_${status.status}")
        } catch (e: Exception) {
            Log.e(TAG, "torrent $id failed", e)
            service.repository.updateStatus(id, TaskStatus.FAILED, "TORRENT_FAILED")
            logEvent(service, id, task, "FAIL", "TORRENT_FAILED")
        }
    }
}