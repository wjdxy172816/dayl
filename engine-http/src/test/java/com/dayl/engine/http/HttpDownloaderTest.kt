package com.dayl.engine.http

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.nio.file.Files

class HttpDownloaderTest {

    private fun server(payload: ByteArray, onRange: (String) -> Unit = {}): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/file") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range")
            if ("HEAD".equals(exchange.requestMethod, ignoreCase = true)) {
                exchange.sendResponseHeaders(405, -1)
                exchange.close()
                return@createContext
            }
            if (range != null) onRange(range)
            val start = range?.substringAfter("bytes=")?.substringBefore('-')?.toLongOrNull() ?: 0L
            val end = range?.substringAfter('-')?.toLongOrNull() ?: (payload.size - 1L)
            val body = payload.copyOfRange(start.toInt(), (end + 1).toInt())
            exchange.responseHeaders.add("Content-Range", "bytes $start-$end/${payload.size}")
            exchange.responseHeaders.add("ETag", "\"v1\"")
            exchange.sendResponseHeaders(206, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        return server
    }

    @Test
    fun probeFallsBackToRangeWhenHeadUnsupported() = runBlocking {
        val payload = ByteArray(4096) { it.toByte() }
        val http = server(payload)
        try {
            val downloader = HttpDownloader()
            val probe = downloader.probe("http://127.0.0.1:${http.address.port}/file")
            assertEquals(4096L, probe.totalBytes)
            assertTrue(probe.supportsRanges)
            assertEquals("\"v1\"", probe.etag)
        } finally {
            http.stop(0)
        }
    }

    @Test
    fun downloadWritesAllBytesAndCompletes() = runBlocking {
        val payload = ByteArray(64 * 1024) { (it % 251).toByte() }
        val http = server(payload)
        val file = Files.createTempFile("dayl", ".bin").toFile()
        try {
            val downloader = HttpDownloader()
            val events = downloader.download(
                url = "http://127.0.0.1:${http.address.port}/file",
                file = file,
                total = payload.size.toLong(),
                etag = "\"v1\"",
                lastModified = null,
                segments = HttpDownloader.planSegments(payload.size.toLong())
            ).toList()

            assertEquals(payload.size.toLong(), file.length())
            assertTrue(events.any { it is DownloadEvent.Completed })
            assertTrue(payload.contentEquals(file.readBytes()))
        } finally {
            http.stop(0)
            file.delete()
        }
    }

    @Test
    fun resumeRequestsRemainingRange() = runBlocking {
        val payload = ByteArray(2048) { it.toByte() }
        var seenRange: String? = null
        val http = server(payload) { seenRange = it }
        val file = Files.createTempFile("dayl-resume", ".bin").toFile()
        try {
            val downloader = HttpDownloader()
            downloader.download(
                url = "http://127.0.0.1:${http.address.port}/file",
                file = file,
                total = payload.size.toLong(),
                etag = "\"v1\"",
                lastModified = null,
                segments = listOf(SegmentPlan(0, 0, payload.size - 1L, downloaded = 400))
            ).toList()

            assertEquals("bytes=400-2047", seenRange)
            assertEquals(payload.size.toLong(), file.length())
        } finally {
            http.stop(0)
            file.delete()
        }
    }

    @Test
    fun wrongContentRangeFailsWithSegmentTruncated() = runBlocking {
        val payload = ByteArray(4096) { it.toByte() }
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/bad") { exchange ->
            if ("HEAD".equals(exchange.requestMethod, ignoreCase = true)) {
                exchange.sendResponseHeaders(405, -1)
                exchange.close()
                return@createContext
            }
            val range = exchange.requestHeaders.getFirst("Range")
            val start = range?.substringAfter("bytes=")?.substringBefore('-')?.toLongOrNull() ?: 0L
            val end = range?.substringAfter('-')?.toLongOrNull() ?: (payload.size - 1L)
            val body = payload.copyOfRange(start.toInt(), (end + 1).toInt())
            // 故意返回错误区间
            exchange.responseHeaders.add("Content-Range", "bytes 0-0/${payload.size}")
            exchange.sendResponseHeaders(206, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        http.start()

        val file = Files.createTempFile("dayl-badrange", ".bin").toFile()
        try {
            val events = HttpDownloader().download(
                url = "http://127.0.0.1:${http.address.port}/bad",
                file = file,
                total = payload.size.toLong(),
                etag = null,
                lastModified = null,
                segments = listOf(SegmentPlan(0, 0, payload.size - 1L))
            ).toList()

            val failure = events.filterIsInstance<DownloadEvent.Failed>().firstOrNull()
            assertTrue("应返回失败事件", failure != null)
            assertEquals("SEGMENT_TRUNCATED", failure!!.code)
        } finally {
            http.stop(0)
            file.delete()
        }
    }

    @Test
    fun truncatedBodyFailsInsteadOfCompleting() = runBlocking {
        val payload = ByteArray(4096) { it.toByte() }
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/short") { exchange ->
            if ("HEAD".equals(exchange.requestMethod, ignoreCase = true)) {
                exchange.sendResponseHeaders(405, -1)
                exchange.close()
                return@createContext
            }
            val range = exchange.requestHeaders.getFirst("Range")
            val start = range?.substringAfter("bytes=")?.substringBefore('-')?.toLongOrNull() ?: 0L
            val end = range?.substringAfter('-')?.toLongOrNull() ?: (payload.size - 1L)
            val body = payload.copyOfRange(start.toInt(), (end + 1).toInt())
            exchange.responseHeaders.add("Content-Range", "bytes $start-$end/${payload.size}")
            // 声明完整长度，但只写一半就关闭
            exchange.sendResponseHeaders(206, body.size.toLong())
            exchange.responseBody.use { it.write(body, 0, body.size / 2) }
        }
        http.start()

        val file = Files.createTempFile("dayl-short", ".bin").toFile()
        try {
            val events = HttpDownloader().download(
                url = "http://127.0.0.1:${http.address.port}/short",
                file = file,
                total = payload.size.toLong(),
                etag = null,
                lastModified = null,
                segments = listOf(SegmentPlan(0, 0, payload.size - 1L))
            ).toList()

            assertTrue("截断响应必须失败", events.any { it is DownloadEvent.Failed })
            assertTrue("不能产生 Completed 事件", events.none { it is DownloadEvent.Completed })
        } finally {
            http.stop(0)
            file.delete()
        }
    }

    @Test
    fun retriesOn429ThenSucceeds() = runBlocking {
        val payload = ByteArray(4096) { it.toByte() }
        var attempts = 0
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/retry") { exchange ->
            if ("HEAD".equals(exchange.requestMethod, ignoreCase = true)) {
                exchange.sendResponseHeaders(405, -1)
                exchange.close()
                return@createContext
            }
            attempts++
            if (attempts == 1) {
                exchange.responseHeaders.add("Retry-After", "0")
                exchange.sendResponseHeaders(429, -1)
                exchange.close()
                return@createContext
            }
            val range = exchange.requestHeaders.getFirst("Range")
            val start = range?.substringAfter("bytes=")?.substringBefore('-')?.toLongOrNull() ?: 0L
            val end = range?.substringAfter('-')?.toLongOrNull() ?: (payload.size - 1L)
            val body = payload.copyOfRange(start.toInt(), (end + 1).toInt())
            exchange.responseHeaders.add("Content-Range", "bytes $start-$end/${payload.size}")
            exchange.sendResponseHeaders(206, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        http.start()

        val file = Files.createTempFile("dayl-retry", ".bin").toFile()
        try {
            val events = HttpDownloader().download(
                url = "http://127.0.0.1:${http.address.port}/retry",
                file = file,
                total = payload.size.toLong(),
                etag = null,
                lastModified = null,
                segments = listOf(SegmentPlan(0, 0, payload.size - 1L))
            ).toList()

            assertTrue("429 后应重试成功", events.any { it is DownloadEvent.Completed })
            assertTrue(payload.contentEquals(file.readBytes()))
        } finally {
            http.stop(0)
            file.delete()
        }
    }

    @Test
    fun givesUpAfterRetriesOn503() = runBlocking {
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/down") { exchange ->
            if ("HEAD".equals(exchange.requestMethod, ignoreCase = true)) {
                exchange.sendResponseHeaders(405, -1)
                exchange.close()
                return@createContext
            }
            exchange.sendResponseHeaders(503, -1)
            exchange.close()
        }
        http.start()

        val file = Files.createTempFile("dayl-503", ".bin").toFile()
        try {
            val events = HttpDownloader().download(
                url = "http://127.0.0.1:${http.address.port}/down",
                file = file,
                total = 4096,
                etag = null,
                lastModified = null,
                segments = listOf(SegmentPlan(0, 0, 4095))
            ).toList()

            val failure = events.filterIsInstance<DownloadEvent.Failed>().firstOrNull()
            assertTrue("应失败", failure != null)
            assertEquals("HTTP_503", failure!!.code)
        } finally {
            http.stop(0)
            file.delete()
        }
    }
}