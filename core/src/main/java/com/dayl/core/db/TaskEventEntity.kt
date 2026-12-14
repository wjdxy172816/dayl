package com.dayl.core.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 本地任务事件，用于诊断导出；不参与业务逻辑。 */
@Entity(tableName = "task_event", indices = [Index("taskId"), Index("createdAt")])
data class TaskEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val taskName: String,
    val kind: String,
    val code: String? = null,
    val message: String? = null,
    val createdAt: Long
)