package com.dayl.engine.sites

/**
 * 站点提取结果，与下载器解耦。
 * kind:
 *  - hls     : url 是 HLS 主播放列表
 *  - pair    : videoUrl + audioUrl 两条独立轨道
 *  - direct  : url 是单个可播放文件
 *  - parts   : 多段地址，按顺序拼接
 */
data class Plan(
    val site: String,
    val title: String,
    val kind: String,
    val url: String = "",
    val videoUrl: String = "",
    val audioUrl: String = "",
    val videoUrls: List<String> = emptyList(),
    val audioUrls: List<String> = emptyList(),
    val partUrls: List<String> = emptyList(),
    val referer: String,
    val userAgent: String,
    val cookies: String = "",
    val ext: String = "mp4",
    val quality: String = ""
)

class SiteException(val code: String, message: String? = null) : Exception(message ?: code)