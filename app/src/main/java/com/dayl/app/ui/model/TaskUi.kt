package com.dayl.app.ui.model

import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.TaskStatus

/** 展示层任务模型；由仓库实体映射，进度以字节为准。 */
data class TaskUi(
    val id: Long,
    val type: DownloadType,
    val name: String,
    val sizeLabel: String,
    val downloadedLabel: String = "",
    val progress: Int,
    val speedLabel: String = "",
    val etaLabel: String = "",
    val status: TaskStatus = TaskStatus.WAITING,
    val errorLabel: String? = null
) {
    val isCompleted: Boolean get() = status == TaskStatus.COMPLETED
}