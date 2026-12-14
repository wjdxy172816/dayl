package com.dayl.app.engine

import com.dayl.app.service.DownloadService
import com.dayl.core.db.TaskEntity
import com.dayl.core.settings.AppSettings

/**
 * 轻量版（base）：不包含 BT / 网页嗅探引擎，也不打包对应依赖。
 */
object EngineTasks {

    const val torrentSupported = false
    const val sniffSupported = false

    fun onDelete(id: Long) = Unit

    fun applySelection(id: Long, selectedJson: String) = Unit

    suspend fun runTorrent(service: DownloadService, id: Long, task: TaskEntity, settings: AppSettings) = Unit

    suspend fun runSniff(service: DownloadService, id: Long, task: TaskEntity, settings: AppSettings) = Unit
}