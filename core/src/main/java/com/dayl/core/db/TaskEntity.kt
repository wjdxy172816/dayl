package com.dayl.core.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "download_task")
data class TaskEntity(
    @PrimaryKey val id: Long,
    val uri: String,
    val name: String,
    val type: String,
    val status: String,
    val totalBytes: Long = -1,
    val downloadedBytes: Long = 0,
    val speedBps: Long = 0,
    val etaSeconds: Long = 0,
    val etag: String? = null,
    val lastModified: String? = null,
    val filePath: String? = null,
    val errorCode: String? = null,
    val headersJson: String = "{}",
    val supportsRanges: Boolean = true,
    val filesJson: String = "",
    val selectedJson: String = "",
    val createdAt: Long,
    val updatedAt: Long
)