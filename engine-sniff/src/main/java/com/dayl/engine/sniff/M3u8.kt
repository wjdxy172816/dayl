package com.dayl.engine.sniff

import java.net.URI

data class Variant(val url: String, val bandwidth: Long, val resolution: String?)

data class SegmentRef(val url: String, val sequence: Int)

data class KeyInfo(val method: String, val uri: String, val ivHex: String?)

data class MediaPlaylist(
    val segments: List<SegmentRef>,
    val key: KeyInfo?,
    val isLive: Boolean,
    val isDrm: Boolean,
    val mapUri: String?
)

class SniffException(val code: String, message: String? = null) : Exception(message ?: code)

object M3u8Parser {

    fun isMaster(text: String): Boolean = text.contains("#EXT-X-STREAM-INF")

    fun parseMaster(text: String, baseUrl: String): List<Variant> {
        val variants = mutableListOf<Variant>()
        var bandwidth = 0L
        var resolution: String? = null
        var pending = false

        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-STREAM-INF:") -> {
                    val attrs = parseAttributes(line.removePrefix("#EXT-X-STREAM-INF:"))
                    bandwidth = attrs["BANDWIDTH"]?.toLongOrNull() ?: 0L
                    resolution = attrs["RESOLUTION"]
                    pending = true
                }
                pending && line.isNotEmpty() && !line.startsWith("#") -> {
                    variants += Variant(resolve(baseUrl, line), bandwidth, resolution)
                    pending = false
                }
            }
        }
        return variants
    }

    fun parseMedia(text: String, baseUrl: String): MediaPlaylist {
        val segments = mutableListOf<SegmentRef>()
        var key: KeyInfo? = null
        var isDrm = false
        var mapUri: String? = null
        var hasEndList = false
        var vod = false
        var mediaSequence: Int? = null

        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") ->
                    mediaSequence = line.substringAfter(':').trim().toIntOrNull()

                line.startsWith("#EXT-X-PLAYLIST-TYPE:") ->
                    vod = line.substringAfter(':').trim().equals("VOD", ignoreCase = true)

                line.startsWith("#EXT-X-MAP:") -> {
                    val attrs = parseAttributes(line.removePrefix("#EXT-X-MAP:"))
                    val uri = attrs["URI"]
                    if (uri != null) mapUri = resolve(baseUrl, uri)
                }

                line.startsWith("#EXT-X-KEY:") -> {
                    val attrs = parseAttributes(line.removePrefix("#EXT-X-KEY:"))
                    val method = attrs["METHOD"] ?: "NONE"
                    val keyFormat = attrs["KEYFORMAT"]
                    if (method.equals("SAMPLE-AES", true) ||
                        (keyFormat != null && (keyFormat.contains("widevine", true) || keyFormat.contains("fairplay", true)))
                    ) {
                        isDrm = true
                    } else if (method.equals("AES-128", true)) {
                        key = KeyInfo(
                            method = method,
                            uri = resolve(baseUrl, attrs["URI"] ?: ""),
                            ivHex = attrs["IV"]?.removePrefix("0x")?.removePrefix("0X")
                        )
                    }
                }

                line == "#EXT-X-ENDLIST" -> hasEndList = true

                line.isNotEmpty() && !line.startsWith("#") -> {
                    val sequence = (mediaSequence ?: 0) + segments.size
                    segments += SegmentRef(resolve(baseUrl, line), sequence)
                }
            }
        }

        val isLive = !hasEndList && !vod
        return MediaPlaylist(segments, key, isLive, isDrm, mapUri)
    }

    private fun resolve(base: String, ref: String): String =
        runCatching { URI(base).resolve(ref).toString() }.getOrDefault(ref)

    private fun parseAttributes(input: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        var i = 0
        while (i < input.length) {
            val eq = input.indexOf('=', i)
            if (eq < 0) break
            val key = input.substring(i, eq).trim().trimStart(',')
            val value: String
            i = eq + 1
            if (i < input.length && input[i] == '"') {
                val end = input.indexOf('"', i + 1)
                value = if (end < 0) input.substring(i + 1) else input.substring(i + 1, end)
                i = if (end < 0) input.length else end + 1
            } else {
                var end = input.indexOf(',', i)
                if (end < 0) end = input.length
                value = input.substring(i, end).trim()
                i = end
            }
            result[key] = value
        }
        return result
    }
}