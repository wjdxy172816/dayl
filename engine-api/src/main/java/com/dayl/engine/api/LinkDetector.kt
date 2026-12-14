package com.dayl.engine.api

/**
 * 链接类型识别。只做字符串判断，不发网络请求。
 *
 * 注意：.torrent 的 Content-Type 需要网络探测才能确认，
 * 这里只覆盖"URL 以 .torrent 结尾"的常见情况，其余走 HTTP 引擎后由服务端 MIME 兜底。
 */
object LinkDetector {

    fun detect(raw: String): DownloadType? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        val lower = value.lowercase()

        return when {
            lower.startsWith("magnet:") -> DownloadType.TORRENT

            lower.startsWith("http://") || lower.startsWith("https://") -> {
                val path = lower.substringBefore('#').substringBefore('?')
                when {
                    path.endsWith(".torrent") -> DownloadType.TORRENT
                    path.endsWith(".m3u8") || path.endsWith(".mpd") -> DownloadType.SNIFF
                    lower.contains("youtube.com") || lower.contains("youtu.be") ||
                        lower.contains("bilibili.com") || lower.contains("b23.tv") -> DownloadType.NATIVE
                    else -> DownloadType.HTTP
                }
            }

            else -> null
        }
    }
}