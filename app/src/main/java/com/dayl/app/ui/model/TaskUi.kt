package com.dayl.app.ui.model

import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.TaskStatus

/** 展示层任务模型；由仓储实体映射，进度以字节为准。 */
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
    val errorLabel: String? = null,
    val filePath: String? = null,
    val sizeUnknown: Boolean = false,
    val torrentFiles: List<TorrentFileUi> = emptyList(),
    val selectedFiles: Set<Int> = emptySet()
) {
    val isCompleted: Boolean get() = status == TaskStatus.COMPLETED
}

data class TorrentFileUi(val name: String, val size: Long, val downloaded: Long = 0) {
    val progress: Int get() = if (size <= 0) 0 else ((downloaded.coerceAtMost(size) * 100) / size).toInt()
}