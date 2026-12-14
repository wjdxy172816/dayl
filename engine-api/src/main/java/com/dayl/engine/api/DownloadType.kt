package com.dayl.engine.api

/** 三类下载引擎，新增类型时同步扩展 [LinkDetector] 与调度层路由。 */
enum class DownloadType {
    HTTP,
    TORRENT,
    SNIFF,
    NATIVE
}