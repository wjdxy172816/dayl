package com.dayl.engine.http

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import com.dayl.engine.api.RateLimiter
import com.dayl.engine.api.RetryPolicy
import com.dayl.engine.api.TaskPolicy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.withPermit

data class ProbeResult(
    val totalBytes: Long,
    val supportsRanges: Boolean,
    val etag: String?,
    val lastModified: String?
) {
    val strongEtag: String? get() = etag?.takeIf { !it.startsWith("W/") }
}

data class SegmentPlan(
    val index: Int,
    val start: Long,
    val end: Long,
    val downloaded: Long = 0
) {
    val length: Long get() = end - start + 1
    val remaining: Long get() = length - downloaded
}

sealed interface DownloadEvent {
    data class Progress(val downloaded: Long, val total: Long) : DownloadEvent
    data class SegmentProgress(val index: Int, val downloaded: Long) : DownloadEvent
    data class Completed(val total: Long) : DownloadEvent
    data class Failed(val code: String, val message: String?) : DownloadEvent
}

class ResourceChangedException : IOException("远端资源已变化")

/** 响应区间与请求不一致，或实际字节数不足。 */
class SegmentTruncatedException : IOException("分片不完整")

class HttpStatusException(val status: Int, val retryAfterSeconds: Long? = null) : IOException("HTTP $status")

/**
 * HTTP/HTTPS 分片下载。
 *
 * 设计要点：
 * - 探测优先 HEAD，失败降级 `GET Range: bytes=0-0`（大量 CDN 不支持 HEAD）。
 * - 每片独立 RandomAccessFile 句柄，避免多协程共用 seek 指针串数据。
 * - 强 ETag 走 `If-Range`；弱 ETag 不参与校验，回退到 Last-Modified。
 * - 分片完成时 `force(true)`，保证断电后锚点与数据一致。
 */
class HttpDownloader(
    private val client: OkHttpClient = defaultClient(),
    private val maxConcurrentSegments: Int = 4,
    private val policy: TaskPolicy = TaskPolicy.Default
) {

    suspend fun probe(url: String): ProbeResult = withContext(Dispatchers.IO) {
        val head = runCatching {
            client.newCall(Request.Builder().url(url).head().build()).execute()
        }.getOrNull()

        head?.use { resp ->
            val length = resp.header("Content-Length")?.toLongOrNull()
            val supports = resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
            if (resp.isSuccessful && length != null && supports) {
                return@withContext ProbeResult(length, true, resp.header("ETag"), resp.header("Last-Modified"))
            }
        }

        val range = client.newCall(
            Request.Builder().url(url).header("Range", "bytes=0-0").build()
        ).execute()

        range.use { resp ->
            if (resp.code == 401 || resp.code == 403 || resp.code == 404 || resp.code == 410) {
                throw HttpStatusException(resp.code)
            }
            val contentRange = resp.header("Content-Range")
            val total = contentRange?.substringAfter('/', "-1")?.toLongOrNull() ?: -1L
            ProbeResult(
                totalBytes = total,
                supportsRanges = resp.code == 206 && total > 0,
                etag = resp.header("ETag"),
                lastModified = resp.header("Last-Modified")
            )
        }
    }

    fun download(
        url: String,
        file: File,
        total: Long,
        etag: String?,
        lastModified: String?,
        segments: List<SegmentPlan>
    ) = channelFlow {
        file.parentFile?.mkdirs()
        RandomAccessFile(file, "rw").use { it.setLength(total) }

        val counts = LongArray(segments.size) { segments[it].downloaded }
        val rateLimiter = if (policy.rateLimitBytesPerSec > 0) RateLimiter(policy.rateLimitBytesPerSec) else null
        val semaphore = Semaphore(maxConcurrentSegments)
        val ticker = launch {
            while (isActive) {
                delay(500)
                trySend(DownloadEvent.Progress(counts.sum(), total))
                segments.indices.forEach { i ->
                    trySend(DownloadEvent.SegmentProgress(segments[i].index, counts[i]))
                }
            }
        }

        try {
            kotlinx.coroutines.coroutineScope {
                segments.forEachIndexed { i, segment ->
                    launch(Dispatchers.IO) {
                        semaphore.withPermit {
                            downloadSegment(url, file, segment, etag, lastModified, counts, i, rateLimiter)
                        }
                    }
                }
            }
            trySend(DownloadEvent.Progress(total, total))
            trySend(DownloadEvent.Completed(total))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Throwable) {
            trySend(DownloadEvent.Failed(codeOf(e), e.message))
        } finally {
            ticker.cancel()
        }
    }

    /**
     * 服务器不返回 Content-Length 时的流式下载（chunked / 未知大小）。
     * 不支持断点续传：每次从头写，进度 total 以 -1 表示未知。
     */
    fun downloadStream(url: String, file: File) = channelFlow {
        file.parentFile?.mkdirs()
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    401, 403, 404, 410 -> throw HttpStatusException(response.code)
                }
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body ?: throw IOException("响应体为空")
                val declared = body.contentLength()
                var done = 0L
                var lastEmit = 0L
                val rateLimiter = if (policy.rateLimitBytesPerSec > 0) RateLimiter(policy.rateLimitBytesPerSec) else null
                val buffer = ByteArray(64 * 1024)

                file.outputStream().use { output ->
                    body.byteStream().use { input ->
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            rateLimiter?.acquire(read)
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 400) {
                                lastEmit = now
                                trySend(DownloadEvent.Progress(done, if (declared > 0) declared else -1))
                            }
                        }
                    }
                }

                trySend(DownloadEvent.Progress(done, if (declared > 0) declared else done))
                trySend(DownloadEvent.Completed(done))
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Throwable) {
            trySend(DownloadEvent.Failed(codeOf(e), e.message))
        }
    }
    private suspend fun downloadSegment(
        url: String,
        file: File,
        segment: SegmentPlan,
        etag: String?,
        lastModified: String?,
        counts: LongArray,
        index: Int,
        rateLimiter: RateLimiter?
    ) {
        var attempt = 0
        while (true) {
            attempt++
            try {
                downloadSegmentOnce(url, file, segment, etag, lastModified, counts, index, rateLimiter)
                return
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                val retryable = when (e) {
                    is SegmentTruncatedException -> true
                    is HttpStatusException -> e.status == 429 || e.status >= 500
                    is IOException -> true
                    else -> false
                }
                if (!retryable || !policy.retry.shouldRetry(attempt)) throw e
                val retryAfter = (e as? HttpStatusException)?.retryAfterSeconds
                delay(policy.retry.delayFor(attempt, retryAfter))
            }
        }
    }

    private suspend fun downloadSegmentOnce(
        url: String,
        file: File,
        segment: SegmentPlan,
        etag: String?,
        lastModified: String?,
        counts: LongArray,
        index: Int,
        rateLimiter: RateLimiter?
    ) {
        val from = segment.start + counts[index]
        if (from > segment.end) return

        val validator = etag?.takeIf { !it.startsWith("W/") } ?: lastModified
        val request = Request.Builder()
            .url(url)
            .header("Range", "bytes=$from-${segment.end}")
            .apply { if (validator != null) header("If-Range", validator) }
            .build()

        val host = runCatching { java.net.URI(url).host }.getOrNull() ?: url
        hostLimiter(host, policy.maxConnectionsPerHost).withPermit {
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(from)
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    206 -> {
                        val contentRange = response.header("Content-Range")
                        if (contentRange != null && !rangeMatches(contentRange, from, segment.end)) {
                            throw SegmentTruncatedException()
                        }
                    }
                    200 -> throw ResourceChangedException()
                    416 -> return
                    else -> throw HttpStatusException(
                        response.code,
                        response.header("Retry-After")?.trim()?.toLongOrNull()
                    )
                }
                val body = response.body ?: throw IOException("响应体为空")
                val before = counts[index]
                body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        raf.write(buffer, 0, read)
                        counts[index] += read.toLong()
                        rateLimiter?.acquire(read)
                    }
                }
                val expected = segment.end - from + 1
                if (counts[index] - before != expected) throw SegmentTruncatedException()
                raf.channel.force(true)
            }
        }
        }
    }

    private fun codeOf(e: Throwable): String = when {
        e is SegmentTruncatedException -> "SEGMENT_TRUNCATED"
        e is ResourceChangedException -> "RESOURCE_CHANGED"
        e is HttpStatusException -> "HTTP_${e.status}"
        e.message?.contains("HTTP 401") == true -> "HTTP_401"
        e.message?.contains("HTTP 403") == true -> "HTTP_403"
        e.message?.contains("HTTP 404") == true -> "HTTP_404"
        e is IOException -> "NET_UNREACHABLE"
        else -> "INTERNAL"
    }

    companion object {
        private val hostLimits = ConcurrentHashMap<String, kotlinx.coroutines.sync.Semaphore>()

        private fun hostLimiter(host: String, limit: Int): kotlinx.coroutines.sync.Semaphore =
            hostLimits.getOrPut(host) { kotlinx.coroutines.sync.Semaphore(limit.coerceAtLeast(1)) }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        private fun rangeMatches(header: String, from: Long, to: Long): Boolean {
            val match = Regex("bytes\\s+(\\d+)-(\\d+)/").find(header) ?: return false
            val start = match.groupValues[1].toLongOrNull() ?: return false
            val end = match.groupValues[2].toLongOrNull() ?: return false
            return start == from && end == to
        }

        fun planSegments(total: Long, maxSegments: Int = 4): List<SegmentPlan> {
            if (total <= 0) return emptyList()
            if (total <= 8L * 1024 * 1024) {
                return listOf(SegmentPlan(0, 0, total - 1))
            }
            val adaptive = when {
                total < 32L * 1024 * 1024 -> 3
                total < 128L * 1024 * 1024 -> 4
                total < 512L * 1024 * 1024 -> 5
                else -> 6
            }
            val count = adaptive.coerceAtMost(maxSegments.coerceIn(1, 6))
            val chunk = (total + count - 1) / count
            return (0 until count).mapNotNull { i ->
                val start = i * chunk
                val end = minOf(total - 1, start + chunk - 1)
                if (start <= end) SegmentPlan(i, start, end) else null
            }
        }
    }
}