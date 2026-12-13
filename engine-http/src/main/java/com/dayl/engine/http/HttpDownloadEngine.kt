package com.dayl.engine.http

import com.dayl.engine.api.DownloadEngine
import com.dayl.engine.api.DownloadTask
import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.EngineEvent
import com.dayl.engine.api.ErrorCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * HTTP / HTTPS 分片下载引擎（M1 实现）。
 *
 * 当前为骨架：接口已对齐，实现留待 M1：
 *  1. HEAD 探测，失败降级 GET Range: bytes=0-0
 *  2. 按大小切 1~6 片，RandomAccessFile 定点写
 *  3. 强 ETag + If-Range 续传，关键节点 fsync
 *  4. SHA-256 流式校验
 *  5. 代理透传（HTTP / SOCKS5），失败快速结束
 */
class HttpDownloadEngine : DownloadEngine {

    override val type: DownloadType = DownloadType.HTTP

    override fun supports(uri: String): Boolean =
        uri.startsWith("http://", ignoreCase = true) ||
            uri.startsWith("https://", ignoreCase = true)

    override fun start(task: DownloadTask): Flow<EngineEvent> = flow {
        emit(EngineEvent.Failed(ErrorCode.NOT_IMPLEMENTED, "M1 待实现"))
    }

    override suspend fun pause(taskId: String) = Unit

    override suspend fun resume(taskId: String) = Unit

    override suspend fun cancel(taskId: String) = Unit
}