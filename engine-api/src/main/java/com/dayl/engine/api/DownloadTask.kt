package com.dayl.engine.api

data class DownloadTask(
    val id: String,
    val uri: String,
    val name: String,
    val type: DownloadType,
    val status: TaskStatus,
    val totalBytes: Long = -1,
    val downloadedBytes: Long = 0,
    val etag: String? = null,
    val lastModified: String? = null,
    val saveUri: String? = null,
    val error: ErrorCode? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
) {
    val progress: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}