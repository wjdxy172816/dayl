package com.dayl.app.ui.screens

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URI

/**
 * 页面静态扫描：把下载脚本里那套「从 HTML / iframe / 已发生的资源请求里找媒体地址」搬到 App。
 * 只做地址发现，不做下载。
 */
object PageScanner {

    private val MEDIA_URL = Regex(
        """(?:https?:)?//[^\s"'<>\\]+?\.(m3u8|mpd|mp4|webm|mov|m4v|flv|ts|mkv)(?:\?[^\s"'<>\\]*)?""",
        RegexOption.IGNORE_CASE
    )

    private val IFRAME_SRC = Regex(
        """<iframe[^>]*?(?:src|data-src)\s*=\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )

    /** 返回扫描到的媒体/播放器地址（已去重、已补全成绝对地址）。 */
    fun extract(jsResult: String?, baseUrl: String): List<String> {
        val decoded = runCatching {
            JSONTokener(jsResult ?: return emptyList()).nextValue() as? String
        }.getOrNull() ?: return emptyList()
        val root = runCatching { JSONObject(decoded) }.getOrNull() ?: return emptyList()

        val html = root.optString("html")
        val perf = root.optJSONArray("perf") ?: JSONArray()
        val iframes = root.optJSONArray("iframes") ?: JSONArray()

        val found = LinkedHashSet<String>()

        MEDIA_URL.findAll(html).forEach { match ->
            found += normalize(match.value, baseUrl) ?: return@forEach
        }
        for (i in 0 until iframes.length()) {
            normalize(iframes.optString(i), baseUrl)?.let { found += it }
        }
        for (i in 0 until perf.length()) {
            val url = perf.optString(i)
            if (isMediaUrl(url)) normalize(url, baseUrl)?.let { found += it }
        }

        return found.toList()
    }

    private fun isMediaUrl(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return path.endsWith(".m3u8") || path.endsWith(".mpd") || path.endsWith(".mp4") ||
            path.endsWith(".webm") || path.endsWith(".m4v") || path.endsWith(".mkv")
    }

    private fun normalize(raw: String, baseUrl: String): String? {
        if (raw.isBlank()) return null
        val value = raw.trim().replace("\\/", "/")
        if (value.startsWith("data:") || value.startsWith("javascript:") || value.startsWith("blob:")) return null
        return runCatching { URI(baseUrl).resolve(value).toString() }.getOrNull()
    }
}