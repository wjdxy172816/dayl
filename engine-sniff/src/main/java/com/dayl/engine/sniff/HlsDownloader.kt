package com.dayl.engine.sniff

import android.media.MediaCodec
import android.util.Log
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import com.dayl.engine.api.RateLimiter
import com.dayl.engine.api.RetryPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * HLS 下载与合并：
 * 1. 拉取 m3u8（master 时挑最高码率）；
 * 2. 并发下载分片，可选 AES-128 解密；
 * 3. 顺序拼接为 TS；
 * 4. MediaExtractor + MediaMuxer 无重编码封装为 MP4（不依赖 ffmpeg）。
 *
 * 明确不支持：DRM（SAMPLE-AES / Widevine / FairPlay）、直播、fMP4（EXT-X-MAP）。
 */
class HlsDownloader(
    private val client: OkHttpClient,
    private val maxConcurrentSegments: Int = 4,
    private val rateLimiter: RateLimiter? = null,
    private val retryPolicy: RetryPolicy = RetryPolicy()
) {

    suspend fun download(
        url: String,
        headers: Map<String, String>,
        dir: File,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onPhase: suspend (phase: String) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        dir.mkdirs()

        var playlistText = fetchTextRetry(url, headers)
        var mediaUrl = url

        if (M3u8Parser.isMaster(playlistText)) {
            val variants = M3u8Parser.parseMaster(playlistText, url)
                .sortedByDescending { it.bandwidth }
            val best = variants.firstOrNull() ?: throw SniffException("M3U8_EMPTY")
            mediaUrl = best.url
            playlistText = fetchTextRetry(mediaUrl, headers)
        }

        val playlist = M3u8Parser.parseMedia(playlistText, mediaUrl)
        when {
            playlist.isDrm -> throw SniffException("M3U8_DRM")
            playlist.isLive -> throw SniffException("M3U8_LIVE")
            playlist.segments.isEmpty() -> throw SniffException("M3U8_EMPTY")
        }

        val doneSequences = prepareResume(dir, playlistText, playlist.segments.map { it.sequence }.toSet())
        val keyBytes = playlist.key?.let { downloadKey(it.uri, headers) }
        val fmp4 = playlist.mapUri != null
        val initFile: File? = playlist.mapUri?.let { mapUrl ->
            val file = File(dir, "init.mp4")
            val tmp = File(dir, "init.mp4.tmp")
            tmp.writeBytes(fetchBytesRetry(mapUrl, headers))
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) {
                file.writeBytes(tmp.readBytes())
                tmp.delete()
            }
            file
        }
        val total = playlist.segments.size
        val downloadedBytes = java.util.concurrent.atomic.AtomicLong(0)
        val doneCounter = java.util.concurrent.atomic.AtomicInteger(0)
        val doneLock = Any()
        val semaphore = Semaphore(maxConcurrentSegments)

        val parts = coroutineScope {
            playlist.segments.map { segment ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val file = File(dir, "seg_${segment.sequence}.ts")
                        val reusable = doneSequences.contains(segment.sequence) && file.exists() && file.length() > 0
                        if (reusable) {
                            val bytesSoFar = downloadedBytes.addAndGet(file.length())
                            val done = doneCounter.incrementAndGet()
                            val estimatedTotal = if (done > 0) bytesSoFar / done * total else 0L
                            onProgress(bytesSoFar, estimatedTotal)
                            return@withPermit file
                        }

                        val bytes = fetchBytesRetry(segment.url, headers)
                        val decrypted = if (keyBytes != null && playlist.key != null) {
                            decrypt(bytes, keyBytes, playlist.key.ivHex, segment.sequence)
                        } else {
                            bytes
                        }
                        val tmp = File(dir, "seg_${segment.sequence}.ts.tmp")
                        tmp.writeBytes(decrypted)
                        if (file.exists()) file.delete()
                        if (!tmp.renameTo(file)) {
                            file.writeBytes(decrypted)
                            tmp.delete()
                        }
                        synchronized(doneLock) {
                            File(dir, "done.txt").appendText("${segment.sequence}\n")
                        }
                        rateLimiter?.acquire(decrypted.size)
                        val bytesSoFar = downloadedBytes.addAndGet(decrypted.size.toLong())
                        val done = doneCounter.incrementAndGet()
                        val estimatedTotal = if (done > 0) bytesSoFar / done * total else 0L
                        onProgress(bytesSoFar, estimatedTotal)
                        file
                    }
                }
            }.awaitAll()
        }

        onPhase("MERGING")

        val output = File(dir, "${safeName(url)}.mp4")
        var ok = false

        if (fmp4) {
            val merged = File(dir, "merged.mp4")
            merged.outputStream().use { out ->
                initFile?.inputStream()?.use { it.copyTo(out) }
                parts.forEach { part -> part.inputStream().use { it.copyTo(out) } }
            }
            ok = FfmpegMerger.remux(merged, output)
            if (!ok && merged.renameTo(output)) ok = true
            if (merged.exists()) merged.delete()
        } else {
            ok = FfmpegMerger.mergeTs(parts, dir, output)
            if (!ok) {
                val merged = File(dir, "merged.ts")
                merged.outputStream().use { out ->
                    parts.forEach { part -> part.inputStream().use { it.copyTo(out) } }
                }
                ok = runCatching { muxTs(merged, output) }.isSuccess
                if (merged.exists()) merged.delete()
            }
        }

        if (!ok) throw SniffException("MERGE_FAILED")
        initFile?.delete()
        parts.forEach { it.delete() }
        File(dir, "done.txt").delete()
        File(dir, "playlist.m3u8").delete()
        output
    }

    /**
     * 恢复前校验播放列表：
     * - 与上次一致 → 复用 done.txt 里记录且文件存在的分片；
     * - 变化 → 清空旧分片，整体重来（避免拼错）。
     */
    private fun prepareResume(dir: File, playlistText: String, currentSequences: Set<Int>): Set<Int> {
        val marker = File(dir, "playlist.m3u8")
        val previous = if (marker.exists()) runCatching { marker.readText() }.getOrNull() else null
        if (previous != null && previous != playlistText) {
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith("seg_") || file.name == "done.txt" || file.name == "init.mp4") {
                    file.delete()
                }
            }
        }
        if (previous != playlistText) {
            val tmp = File(dir, "playlist.m3u8.tmp")
            tmp.writeText(playlistText)
            if (marker.exists()) marker.delete()
            if (!tmp.renameTo(marker)) {
                marker.writeText(playlistText)
                tmp.delete()
            }
        }
        val done = File(dir, "done.txt")
        if (!done.exists()) return emptySet()
        return runCatching {
            done.readLines().mapNotNull { it.trim().toIntOrNull() }.filter { it in currentSequences }.toSet()
        }.getOrDefault(emptySet())
    }

    private suspend fun fetchTextRetry(url: String, headers: Map<String, String>): String =
        retry(url) { fetchText(url, headers) }

    private suspend fun fetchBytesRetry(url: String, headers: Map<String, String>): ByteArray =
        retry(url) { fetchBytes(url, headers) }

    private suspend fun <T> retry(url: String, block: () -> T): T {
        var attempt = 0
        while (true) {
            attempt++
            try {
                return block()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val code = (e as? SniffException)?.code
                val retryable = e is java.io.IOException ||
                    code == "HTTP_429" || code?.startsWith("HTTP_5") == true
                if (!retryable || !retryPolicy.shouldRetry(attempt)) throw e
                delay(retryPolicy.delayFor(attempt))
            }
        }
    }

    private fun fetchText(url: String, headers: Map<String, String>): String {
        val request = Request.Builder().url(url).apply {
            headers.forEach { (k, v) -> header(k, v) }
        }.build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw SniffException("HTTP_${response.code}")
            return response.body?.string() ?: throw SniffException("M3U8_EMPTY")
        }
    }

    private fun fetchBytes(url: String, headers: Map<String, String>): ByteArray {
        val request = Request.Builder().url(url).apply {
            headers.forEach { (k, v) -> header(k, v) }
        }.build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw SniffException("HTTP_${response.code}")
            return response.body?.bytes() ?: throw IOException("empty body")
        }
    }

    private suspend fun downloadKey(url: String, headers: Map<String, String>): ByteArray {
        if (url.isBlank()) throw SniffException("M3U8_KEY_MISSING")
        return fetchBytesRetry(url, headers)
    }

    private fun decrypt(data: ByteArray, key: ByteArray, ivHex: String?, sequence: Int): ByteArray {
        val iv = if (ivHex != null && ivHex.length == 32) {
            ByteArray(16) { ivHex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        } else {
            ByteBuffer.allocate(16).putLong(0L).putLong(sequence.toLong()).array()
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }

    private fun muxTs(input: File, output: File) {
        val extractor = MediaExtractor()
        val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            extractor.setDataSource(input.absolutePath)
            val trackMap = IntArray(extractor.trackCount) { -1 }
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    trackMap[i] = muxer.addTrack(format)
                }
            }
            if (trackMap.all { it < 0 }) throw SniffException("MUX_NO_TRACK")

            muxer.start()
            val buffer = ByteBuffer.allocateDirect(4 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            for (i in 0 until extractor.trackCount) {
                if (trackMap[i] < 0) continue
                extractor.selectTrack(i)
                extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                while (true) {
                    buffer.clear()
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    info.set(0, size, extractor.sampleTime, extractor.sampleFlags)
                    muxer.writeSampleData(trackMap[i], buffer, info)
                    extractor.advance()
                }
                extractor.unselectTrack(i)
            }
        } catch (e: SniffException) {
            throw e
        } catch (e: Exception) {
            throw SniffException("MUX_FAILED", e.message)
        } finally {
            runCatching { muxer.stop() }
            runCatching { muxer.release() }
            runCatching { extractor.release() }
        }
    }

    private fun safeName(url: String): String {
        val base = url.substringBefore('?').substringAfterLast('/').ifBlank { "video" }
        val hash = MessageDigest.getInstance("MD5").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(6)
        return "${base.substringBeforeLast('.')}_$hash"
    }
}