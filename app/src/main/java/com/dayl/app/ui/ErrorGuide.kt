package com.dayl.app.ui

/**
 * 错误码 -> 用户可读文案与操作建议。
 * 只做展示层聚合，不改变任务状态。
 */
object ErrorGuide {

    data class Guidance(val title: String, val hint: String? = null)

    fun of(code: String?): Guidance = when {
        code.isNullOrBlank() -> Guidance("下载失败", "点击重试")
        else -> explicit(code) ?: fallback(code)
    }

    private fun explicit(code: String): Guidance? = when (code) {
        "NET_UNREACHABLE" -> Guidance(
            "网络不可达",
            "检查网络连接：YouTube 需要开 VPN；B 站需要关 VPN/代理"
        )
        "PROXY_FAILED" -> Guidance("代理不可用", "到「设置 → 代理」检查地址和端口")
        "HTTP_401", "HTTP_403" -> Guidance("无权限访问", "链接可能需要登录，或已过期")
        "HTTP_404" -> Guidance("资源不存在", "链接可能已失效")
        "HTTP_412" -> Guidance("B 站风控（412）", "关闭 VPN/代理后重试")
        "HTTP_429" -> Guidance("请求过于频繁", "稍后再试")
        "RESOURCE_CHANGED" -> Guidance("远端文件已变化", "点击重试会重新下载")
        "TOTAL_UNKNOWN" -> Guidance("服务器未返回大小", "已支持流式下载，可重试")
        "DISK_FULL" -> Guidance("磁盘空间不足", "清理下载目录后重试")
        "UNSUPPORTED" -> Guidance("轻量版不支持该功能", "安装完整版再试")
        "CONVERT_FAILED" -> Guidance("转换失败", "文件可能损坏或编码不受支持")
        "TORRENT_FAILED" -> Guidance("种子下载失败", "检查网络；磁力需要 tracker 或 DHT")
        "TORRENT_NO_META" -> Guidance("未获取到种子元数据", "稍后重试，或换一个种子")
        "MERGE_FAILED" -> Guidance("合并失败", "分片不完整或编码不支持")
        "M3U8_DRM" -> Guidance("受 DRM 保护", "该视频无法下载")
        "M3U8_LIVE" -> Guidance("直播流暂不支持", "等直播结束再试")
        "M3U8_FMP4" -> Guidance("分片格式暂不支持", "换一个清晰度或站点再试")
        "M3U8_EMPTY" -> Guidance("播放列表为空", "换一个链接或稍后重试")
        "SITE_BAD_URL" -> Guidance("无法识别该站点链接", "确认是视频页面链接")
        "SITE_UNSUPPORTED" -> Guidance("暂不支持的站点", "目前支持 YouTube、哔哩哔哩")
        "SITE_NO_STREAM" -> Guidance("没有可用流", "可能需要登录，或资源已失效")
        "YT_NO_VISITOR" -> Guidance(
            "YouTube 页面被重定向",
            "确认 VPN 可用；更换节点后重试"
        )
        "YT_LOGIN_REQUIRED" -> Guidance(
            "YouTube 需要登录",
            "年龄/地区限制视频无法下载"
        )
        "YT_SABR_ONLY" -> Guidance(
            "YouTube 只返回 SABR 流",
            "当前不支持该流，换一个视频试试"
        )
        "YT_NO_STREAM" -> Guidance("YouTube 没有可用流", "可能被限制，换视频或稍后重试")
        "YT_ERROR", "YT_EMPTY" -> Guidance("YouTube 返回异常", "稍后重试")
        "BILI_-404" -> Guidance("B 站拒绝访问", "关闭 VPN/代理（B 站需直连）后重试")
        "BILI_-412" -> Guidance("B 站风控（412）", "关闭 VPN/代理后重试")
        "BILI_NO_STREAM" -> Guidance("B 站没有可用流", "可能需要登录；仅支持匿名可访问的流")
        "BILI_NO_CID" -> Guidance("B 站未取到 cid", "换一个分 P 或链接重试")
        else -> null
    }

    private fun fallback(code: String): Guidance = when {
        code.startsWith("BILI_") -> Guidance(
            "B 站接口错误（${code.removePrefix("BILI_")}）",
            "检查网络出口：B 站需要直连，关闭 VPN/代理"
        )
        code.startsWith("YT_") -> Guidance("YouTube 解析失败", "检查 VPN，或换一个视频重试")
        code.startsWith("HTTP_") -> Guidance(
            "HTTP ${code.removePrefix("HTTP_")}",
            "服务器拒绝了请求，稍后重试"
        )
        else -> Guidance("下载失败", "点击重试")
    }
}