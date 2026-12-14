package com.dayl.engine.sniff

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class M3u8ParserTest {

    @Test
    fun parsesMasterVariantsInOrder() {
        val text = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
            low/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2400000,RESOLUTION=1280x720
            high/index.m3u8
        """.trimIndent()
        val variants = M3u8Parser.parseMaster(text, "https://cdn.example.com/master.m3u8")
        assertEquals(2, variants.size)
        assertEquals("https://cdn.example.com/low/index.m3u8", variants[0].url)
        assertEquals(2400000L, variants[1].bandwidth)
        assertEquals("1280x720", variants[1].resolution)
    }

    @Test
    fun parsesVodPlaylist() {
        val text = """
            #EXTM3U
            #EXT-X-TARGETDURATION:10
            #EXT-X-MEDIA-SEQUENCE:5
            #EXTINF:9.5,
            seg0.ts
            #EXTINF:9.5,
            seg1.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        val playlist = M3u8Parser.parseMedia(text, "https://cdn.example.com/vod/index.m3u8")
        assertFalse(playlist.isLive)
        assertEquals(2, playlist.segments.size)
        assertEquals(5, playlist.segments[0].sequence)
        assertEquals("https://cdn.example.com/vod/seg1.ts", playlist.segments[1].url)
    }

    @Test
    fun detectsLivePlaylistWithoutEndList() {
        val text = """
            #EXTM3U
            #EXTINF:5,
            a.ts
        """.trimIndent()
        assertTrue(M3u8Parser.parseMedia(text, "https://x/y.m3u8").isLive)
    }

    @Test
    fun detectsAes128Key() {
        val text = """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="key.bin",IV=0x0123456789abcdef0123456789abcdef
            #EXTINF:5,
            a.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        val playlist = M3u8Parser.parseMedia(text, "https://x/y.m3u8")
        assertEquals("AES-128", playlist.key?.method)
        assertEquals("https://x/key.bin", playlist.key?.uri)
        assertEquals("0123456789abcdef0123456789abcdef", playlist.key?.ivHex)
    }

    @Test
    fun detectsDrmKeyFormats() {
        val text = """
            #EXTM3U
            #EXT-X-KEY:METHOD=SAMPLE-AES,URI="skd://key",KEYFORMAT="com.apple.streamingkeydelivery"
            #EXTINF:5,
            a.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        assertTrue(M3u8Parser.parseMedia(text, "https://x/y.m3u8").isDrm)
    }

    @Test
    fun detectsFmp4Map() {
        val text = """
            #EXTM3U
            #EXT-X-MAP:URI="init.mp4"
            #EXTINF:5,
            seg.m4s
            #EXT-X-ENDLIST
        """.trimIndent()
        val playlist = M3u8Parser.parseMedia(text, "https://x/y.m3u8")
        assertEquals("https://x/init.mp4", playlist.mapUri)
    }
}