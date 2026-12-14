package com.dayl.engine.sites

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

object BilibiliExtractor {

    fun matches(url: String): Boolean =
        url.contains("bilibili.com", true) || url.contains("b23.tv", true)

    suspend fun extract(client: OkHttpClient, rawUrl: String): Plan = withContext(Dispatchers.IO) {
        val finalUrl = followShort(client, rawUrl)
        val bvid = Regex("BV[0-9A-Za-z]{10}").find(finalUrl)?.value
        val aid = Regex("/av(\\d+)").find(finalUrl)?.groupValues?.getOrNull(1)
        val page = Regex("[?&]p=(\\d+)").find(finalUrl)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1

        if (bvid == null && aid == null) throw SiteException("SITE_BAD_URL", "无法识别 BV/av 号")

        // 先访问首页/视频页，拿到 buvid3 / b_nut 等 cookie，降低 412 风控概率
        warmUp(client, bvid, aid)

        val viewUrl = if (bvid != null) {
            "https://api.bilibili.com/x/web-interface/view?bvid=$bvid"
        } else {
            "https://api.bilibili.com/x/web-interface/view?aid=$aid"
        }

        val view = fetchJson(client, viewUrl, referer = "https://www.bilibili.com/")
        if (view.optInt("code") != 0) {
            throw SiteException("BILI_${view.optInt("code")}", view.optString("message").ifBlank { "B 站接口返回错误" })
        }

        val data = view.getJSONObject("data")
        val title = data.optString("title").ifBlank { bvid ?: "bilibili_$aid" }
        val cid = run {
            val pages = data.optJSONArray("pages")
            if (pages != null && pages.length() > 0) {
                val index = (page - 1).coerceIn(0, pages.length() - 1)
                pages.getJSONObject(index).optLong("cid")
            } else data.optLong("cid")
        }
        if (cid <= 0) throw SiteException("BILI_NO_CID", "未取到 cid")

        val playUrl = "https://api.bilibili.com/x/player/playurl" +
            "?bvid=${bvid ?: ""}&cid=$cid&qn=127&fnval=4048&fnver=0&fourk=1&platform=pc&high_quality=1"

        val playReferer = "https://www.bilibili.com/video/${bvid ?: "av$aid"}/"
        var play = fetchJson(client, playUrl, referer = playReferer)
        if (play.optInt("code") != 0) {
            throw SiteException("BILI_${play.optInt("code")}", play.optString("message").ifBlank { "播放地址获取失败" })
        }

        var d = play.getJSONObject("data")
        var dash = d.optJSONObject("dash")
        if (dash == null) {
            val retryUrl = playUrl.replace("fnval=4048", "fnval=16")
            if (retryUrl != playUrl) {
                val retry = runCatching { fetchJson(client, retryUrl, referer = playReferer) }.getOrNull()
                val retryData = retry?.optJSONObject("data")
                val retryDash = retryData?.optJSONObject("dash")
                if (retryDash != null) {
                    play = retry!!
                    d = retryData!!
                    dash = retryDash
                }
            }
        }
        val referer = "https://www.bilibili.com/"

        if (dash != null) {
            val video = pickVideo(dash)
            val audio = pickAudio(dash)
            if (video.isEmpty()) throw SiteException("BILI_NO_STREAM", "没有可用的视频轨")
            return@withContext Plan(
                site = "bilibili",
                title = title,
                kind = "pair",
                videoUrl = video.first(),
                videoUrls = video,
                audioUrl = audio.firstOrNull().orEmpty(),
                audioUrls = audio,
                referer = referer,
                userAgent = NativeConfig.CHROME_UA,
                cookies = WebViewCookieJar.cookieHeader("https://www.bilibili.com"),
                quality = "dash"
            )
        }

        val durl = d.optJSONArray("durl")
        if (durl != null && durl.length() > 0) {
            val parts = (0 until durl.length()).mapNotNull { durl.optJSONObject(it)?.optString("url") }
                .filter { it.isNotBlank() }
            if (parts.isEmpty()) throw SiteException("BILI_NO_STREAM", "durl 为空")
            return@withContext Plan(
                site = "bilibili",
                title = title,
                kind = if (parts.size == 1) "direct" else "parts",
                url = parts.first(),
                partUrls = parts,
                referer = referer,
                userAgent = NativeConfig.CHROME_UA,
                cookies = WebViewCookieJar.cookieHeader("https://www.bilibili.com")
            )
        }

        throw SiteException("BILI_NO_STREAM", "既没有 dash 也没有 durl，可能需要登录")
    }

    private fun pickVideo(dash: JSONObject): List<String> {
        val videos = dash.optJSONArray("video") ?: return emptyList()
        var best: JSONObject? = null
        var bestId = -1
        var bestCode = Int.MAX_VALUE
        for (i in 0 until videos.length()) {
            val item = videos.optJSONObject(i) ?: continue
            val id = item.optInt("id")
            val code = item.optInt("codecid")
            val codeRank = when (code) { 7 -> 0; 12 -> 1; 13 -> 2; else -> 3 }
            if (id > bestId || (id == bestId && codeRank < bestCode)) {
                bestId = id
                bestCode = codeRank
                best = item
            }
        }
        return best?.let { urlsOf(it) }.orEmpty()
    }

    private fun pickAudio(dash: JSONObject): List<String> {
        val audios = dash.optJSONArray("audio") ?: return emptyList()
        var best: JSONObject? = null
        var bestId = -1
        for (i in 0 until audios.length()) {
            val item = audios.optJSONObject(i) ?: continue
            val id = item.optInt("id")
            if (id > bestId) { bestId = id; best = item }
        }
        return best?.let { urlsOf(it) }.orEmpty()
    }

    /** 收集 baseUrl / base_url / backup_url，并把 bilivideo 直连域名排到前面，避开 PCDN 节点。 */
    private fun urlsOf(item: JSONObject): List<String> {
        val list = mutableListOf<String>()
        item.optString("baseUrl").takeIf { it.isNotBlank() }?.let { list.add(it) }
        item.optString("base_url").takeIf { it.isNotBlank() }?.let { list.add(it) }
        item.optJSONArray("backupUrl")?.let { array ->
            for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let { list.add(it) }
        }
        item.optJSONArray("backup_url")?.let { array ->
            for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let { list.add(it) }
        }
        return list.distinct().sortedByDescending { url ->
            when {
                url.contains("bilivideo.com") -> 3
                url.contains("bilivideo.cn") -> 2
                url.contains("mcdn") || url.contains("mountaintoys") || url.contains("szbdyd") -> 0
                else -> 1
            }
        }
    }

    private fun warmUp(client: OkHttpClient, bvid: String?, aid: String?) {
        runCatching {
            client.newCall(
                Request.Builder()
                    .url("https://www.bilibili.com/")
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .build()
            ).execute().close()

            val videoUrl = if (bvid != null) {
                "https://www.bilibili.com/video/$bvid/"
            } else {
                "https://www.bilibili.com/video/av$aid/"
            }
            client.newCall(
                Request.Builder()
                    .url(videoUrl)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .build()
            ).execute().close()
        }
    }

    private fun followShort(client: OkHttpClient, url: String): String {
        if (!url.contains("b23.tv", true)) return url
        val request = Request.Builder().url(url).build()
        return client.newCall(request).execute().use { it.request.url.toString() }
    }

    private fun getText(client: OkHttpClient, url: String, referer: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Referer", referer)
            .header("Origin", "https://www.bilibili.com")
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .build()
        return client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw SiteException("HTTP_${response.code}")
            text.ifBlank { throw SiteException("BILI_EMPTY", "空响应") }
        }
    }

    /** JSON 请求；遇到 412/429 或 B 站 -404/-412 风控码时重试一次。 */
    private suspend fun fetchJson(client: OkHttpClient, url: String, referer: String): JSONObject {
        var lastError: Exception? = null
        repeat(2) { attempt ->
            try {
                val obj = getJson(client, url, referer)
                val code = obj.optInt("code")
                if (code in setOf(-404, -412) && attempt == 0) {
                    delay(700)
                    return@repeat
                }
                return obj
            } catch (e: SiteException) {
                lastError = e
                val retryable = e.code == "HTTP_412" || e.code == "HTTP_429" || e.code.startsWith("HTTP_5")
                if (!retryable || attempt == 1) throw e
                delay(700)
            }
        }
        throw lastError ?: SiteException("BILI_EMPTY", "空响应")
    }

    private fun getJson(client: OkHttpClient, url: String, referer: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("Referer", referer)
            .header("Origin", "https://www.bilibili.com")
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .build()
        return client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw SiteException("HTTP_${response.code}")
            JSONObject(text.ifBlank { throw SiteException("BILI_EMPTY", "空响应") })
        }
    }
}