package com.dayl.core.db

import androidx.room.Entity

@Entity(tableName = "segment", primaryKeys = ["taskId", "index"])
data class SegmentEntity(
    val taskId: Long,
    val index: Int,
    val start: Long,
    val end: Long,
    val downloaded: Long
)