package com.dayl.app.ui.model

import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.TaskStatus

/** 展示层任务模型；M1 接入 Room 后由实体映射。 */
data class TaskUi(
    val id: Long,
    val type: DownloadType,
    val name: String,
    val sizeLabel: String,
    val progress: Int,
    val speedLabel: String = "",
    val etaLabel: String = "",
    val status: TaskStatus = TaskStatus.WAITING
) {
    val isCompleted: Boolean get() = status == TaskStatus.COMPLETED
}