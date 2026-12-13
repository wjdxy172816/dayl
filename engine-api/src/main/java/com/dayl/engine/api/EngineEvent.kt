package com.dayl.engine.api

sealed interface EngineEvent {

    /** 探测结果：总大小与是否支持 Range。 */
    data class Meta(val totalBytes: Long, val supportsRanges: Boolean) : EngineEvent

    data class Progress(val downloadedBytes: Long, val totalBytes: Long) : EngineEvent

    data class Failed(val code: ErrorCode, val detail: String? = null) : EngineEvent

    data object Completed : EngineEvent
}