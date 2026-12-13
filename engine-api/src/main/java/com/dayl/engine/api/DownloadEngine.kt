package com.dayl.engine.api

import kotlinx.coroutines.flow.Flow

/**
 * 三类引擎的唯一对外契约。调度层只依赖本接口，不依赖具体实现。
 */
interface DownloadEngine {

    val type: DownloadType

    /** 快速判断该引擎是否能处理这个 URI（不发网络请求）。 */
    fun supports(uri: String): Boolean

    /** 启动或续传，进度通过 Flow 上报；取消通过协程取消完成。 */
    fun start(task: DownloadTask): Flow<EngineEvent>

    suspend fun pause(taskId: String)

    suspend fun resume(taskId: String)

    suspend fun cancel(taskId: String)
}