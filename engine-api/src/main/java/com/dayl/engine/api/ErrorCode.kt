package com.dayl.engine.api

/** 类型化错误码，UI 文案一一对应，不展示 free-text 异常。 */
enum class ErrorCode {
    NET_UNREACHABLE,
    PROXY_FAILED,
    HTTP_401,
    HTTP_403,
    HTTP_404,
    RANGE_UNSUPPORTED,
    RESOURCE_CHANGED,
    DISK_FULL,
    CHECKSUM_MISMATCH,
    M3U8_ENCRYPTED_DRM,
    M3U8_LIVE,
    TORRENT_NO_META,
    TORRENT_NO_PEER,
    NOT_IMPLEMENTED,
    INTERNAL
}