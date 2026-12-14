package com.dayl.engine.sites

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

object YouTubeExtractor {

    private val ID_PATTERNS = listOf(
        Regex("(?:v=|/shorts/|youtu\\.be/|/embed/|/live/)([0-9A-Za-z_-]{11})")
    )

    fun matches(url: String): Boolean =
        url.contains("youtube.com", true) || url.contains("youtu.be", true)

    private fun videoId(url: String): String? =
        ID_PATTERNS.firstNotNullOfOrNull { it.find(url)?.groupValues?.getOrNull(1) }

    suspend fun extract(client: OkHttpClient, rawUrl: String): Plan = withContext(Dispatchers.IO) {
        val id = videoId(rawUrl) ?: throw SiteException("SITE_BAD_URL", "无法识别 YouTube 视频 ID")

        val pageRequest = Request.Builder()
            .url("https://www.youtube.com/watch?v=$id")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        val html = client.newCall(pageRequest).execute().use { response ->
            if (!response.isSuccessful) throw SiteException("HTTP_${response.code}")
            response.body?.string().orEmpty()
        }
        val visitor = Regex("\"visitorData\":\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
            ?: throw SiteException("YT_NO_VISITOR", "页面需要同意/被重定向")

        val body = """
            {"context":{"client":{"clientName":"${NativeConfig.YT_CLIENT_NAME}",
            "clientVersion":"${NativeConfig.YT_CLIENT_VERSION}",
            "deviceMake":"${NativeConfig.YT_DEVICE_MAKE}",
            "deviceModel":"${NativeConfig.YT_DEVICE_MODEL}",
            "userAgent":"${NativeConfig.SAFARI_UA}",
            "osName":"${NativeConfig.YT_OS_NAME}","osVersion":"${NativeConfig.YT_OS_VERSION}",
            "hl":"en","timeZone":"UTC","utcOffsetMinutes":0}},
            "videoId":"$id",
            "playbackContext":{"contentPlaybackContext":{"html5Preference":"HTML5_PREF_WANTS"}},
            "contentCheckOk":true,"racyCheckOk":true}
        """.trimIndent()

        val playerRequest = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("Content-Type", "application/json")
            .header("Origin", "https://www.youtube.com")
            .header("X-Youtube-Client-Name", NativeConfig.YT_CLIENT_ID)
            .header("X-Youtube-Client-Version", NativeConfig.YT_CLIENT_VERSION)
            .header("X-Goog-Visitor-Id", visitor)
            .build()

        val json = client.newCall(playerRequest).execute().use { response ->
            if (!response.isSuccessful) throw SiteException("HTTP_${response.code}")
            JSONObject(response.body?.string() ?: throw SiteException("YT_EMPTY", "空响应"))
        }

        val status = json.optJSONObject("playabilityStatus")
        val state = status?.optString("status").orEmpty()
        if (state != "OK") {
            val reason = status?.optString("reason").orEmpty()
            val code = when (state) {
                "LOGIN_REQUIRED" -> "YT_LOGIN_REQUIRED"
                "ERROR" -> "YT_ERROR"
                else -> "YT_$state"
            }
            throw SiteException(code, reason.ifBlank { "YouTube 返回 $state" })
        }

        val title = json.optJSONObject("videoDetails")?.optString("title").orEmpty().ifBlank { "youtube_$id" }
        val streaming = json.optJSONObject("streamingData") ?: throw SiteException("YT_NO_STREAM", "没有 streamingData")
        val hls = streaming.optString("hlsManifestUrl")

        val formats = streaming.optJSONArray("adaptiveFormats")

        var bestVideo = ""
        var bestVideoHeight = -1
        var bestVideoBitrate = -1L
        var bestAudio = ""
        var bestAudioBitrate = -1L

        for (i in 0 until formats.length()) {
            val item = formats.optJSONObject(i) ?: continue
            val url = item.optString("url")
            if (url.isBlank()) continue
            val mime = item.optString("mimeType")
            if (mime.startsWith("video/")) {
                val height = item.optInt("height")
                val bitrate = item.optLong("bitrate")
                if (height > bestVideoHeight || (height == bestVideoHeight && bitrate > bestVideoBitrate)) {
                    bestVideoHeight = height
                    bestVideoBitrate = bitrate
                    bestVideo = url
                }
            } else if (mime.startsWith("audio/")) {
                val bitrate = item.optLong("bitrate")
                if (bitrate > bestAudioBitrate) {
                    bestAudioBitrate = bitrate
                    bestAudio = url
                }
            }
        }

        // 优先用 adaptiveFormats：HLS 变体常常只有视频轨（无音轨），pair 更可靠
        if (bestVideo.isNotBlank()) {
            return@withContext Plan(
                site = "youtube",
                title = title,
                kind = if (bestAudio.isBlank()) "direct" else "pair",
                url = bestVideo,
                videoUrl = bestVideo,
                audioUrl = bestAudio,
                referer = "https://www.youtube.com/",
                userAgent = NativeConfig.SAFARI_UA
            )
        }

        if (bestVideo.isBlank() && hls.isBlank() && streaming.optString("serverAbrStreamingUrl").isNotBlank()) {
            throw SiteException("YT_SABR_ONLY", "YouTube 只返回了 SABR 流")
        }

        if (hls.isNotBlank()) {
            return@withContext Plan(
                site = "youtube",
                title = title,
                kind = "hls",
                url = hls,
                referer = "https://www.youtube.com/",
                userAgent = NativeConfig.SAFARI_UA
            )
        }

        throw SiteException("YT_NO_STREAM", "只返回了加密格式（signatureCipher），当前不支持")
    }
}