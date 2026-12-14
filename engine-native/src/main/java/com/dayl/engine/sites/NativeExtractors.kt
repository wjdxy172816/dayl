package com.dayl.engine.sites

object NativeExtractors {

    fun matches(url: String): Boolean =
        YouTubeExtractor.matches(url) || BilibiliExtractor.matches(url)

    /** 根据 URL 选择提取器；YouTube 用 Safari UA，B 站用 Chrome UA。 */
    suspend fun extract(
        rawUrl: String,
        proxyHost: String? = null,
        proxyPort: Int = 0
    ): Plan {
        return when {
            YouTubeExtractor.matches(rawUrl) -> {
                val client = NativeHttp.client(proxyHost, proxyPort, NativeConfig.SAFARI_UA)
                YouTubeExtractor.extract(client, rawUrl)
            }
            BilibiliExtractor.matches(rawUrl) -> {
                val client = NativeHttp.client(proxyHost, proxyPort, NativeConfig.CHROME_UA, http1Only = true)
                BilibiliExtractor.extract(client, rawUrl)
            }
            else -> throw SiteException("SITE_UNSUPPORTED", "不支持的站点")
        }
    }
}