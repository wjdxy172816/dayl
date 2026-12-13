package com.dayl.engine.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinkDetectorTest {

    @Test
    fun magnetIsTorrent() {
        assertEquals(DownloadType.TORRENT, LinkDetector.detect("magnet:?xt=urn:btih:deadbeef"))
    }

    @Test
    fun torrentUrlIsTorrent() {
        assertEquals(
            DownloadType.TORRENT,
            LinkDetector.detect("https://example.com/a/b/file.torrent?token=1")
        )
    }

    @Test
    fun hlsUrlIsSniff() {
        assertEquals(
            DownloadType.SNIFF,
            LinkDetector.detect("https://cdn.example.com/live/index.m3u8")
        )
    }

    @Test
    fun plainHttpIsHttp() {
        assertEquals(
            DownloadType.HTTP,
            LinkDetector.detect("https://example.com/files/movie.mp4")
        )
    }

    @Test
    fun garbageIsNull() {
        assertNull(LinkDetector.detect("   "))
        assertNull(LinkDetector.detect("ftp://example.com/a.zip"))
    }
}