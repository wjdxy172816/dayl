package com.dayl.core.repo

import com.dayl.core.db.DownloadDao
import com.dayl.core.db.TaskEventDao
import com.dayl.core.db.TaskEventEntity
import com.dayl.core.db.SegmentEntity
import com.dayl.core.db.TaskEntity
import com.dayl.engine.api.DownloadType
import com.dayl.engine.api.TaskStatus
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class DownloadRepository(private val dao: DownloadDao, private val eventDao: TaskEventDao) {

    fun observeTasks(): Flow<List<TaskEntity>> = dao.observeTasks()

    suspend fun getTask(id: Long): TaskEntity? = dao.getTask(id)

    suspend fun tasksByStatus(status: TaskStatus): List<TaskEntity> = dao.tasksByStatus(status.name)

    suspend fun logEvent(taskId: Long, taskName: String, kind: String, code: String? = null, message: String? = null) {
        runCatching {
            eventDao.insert(
                TaskEventEntity(
                    taskId = taskId,
                    taskName = taskName,
                    kind = kind,
                    code = code,
                    message = message,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun recentEvents(limit: Int = 200): List<TaskEventEntity> = eventDao.recent(limit)

    suspend fun clearOldEvents(keepDays: Int = 7) {
        eventDao.deleteBefore(System.currentTimeMillis() - keepDays * 24L * 3600 * 1000)
    }

    suspend fun createTask(uri: String, name: String, type: DownloadType, headersJson: String = "{}"): Long {
        val id = stableId(uri)
        val now = System.currentTimeMillis()
        dao.upsertTask(
            TaskEntity(
                id = id,
                uri = uri,
                name = name,
                type = type.name,
                status = TaskStatus.WAITING.name,
                headersJson = headersJson,
                createdAt = now,
                updatedAt = now
            )
        )
        return id
    }

    suspend fun updateProgress(id: Long, downloaded: Long, total: Long, speedBps: Long, etaSeconds: Long) =
        dao.updateProgress(id, downloaded, total, speedBps, etaSeconds, System.currentTimeMillis())

    suspend fun updateStatus(id: Long, status: TaskStatus, error: String?) =
        dao.updateStatus(id, status.name, error, System.currentTimeMillis())

    suspend fun markCompleted(id: Long, path: String, total: Long) =
        dao.markCompleted(id, path, total, System.currentTimeMillis())

    suspend fun updateMeta(id: Long, etag: String?, lastModified: String?, total: Long, supportsRanges: Boolean = true) =
        dao.updateMeta(id, etag, lastModified, total, supportsRanges, System.currentTimeMillis())

    suspend fun updateFiles(id: Long, filesJson: String) =
        dao.updateFiles(id, filesJson, System.currentTimeMillis())

    suspend fun updateSelection(id: Long, selectedJson: String) =
        dao.updateSelection(id, selectedJson, System.currentTimeMillis())

    suspend fun updateFileInfo(id: Long, name: String, path: String) =
        dao.updateFileInfo(id, name, path, System.currentTimeMillis())

    suspend fun updateTotalBytes(id: Long, total: Long) =
        dao.updateTotalBytes(id, total, System.currentTimeMillis())

    suspend fun updateName(id: Long, name: String) =
        dao.updateName(id, name, System.currentTimeMillis())

    suspend fun markInterrupted() = dao.markInterrupted()

    suspend fun getSegments(id: Long): List<SegmentEntity> = dao.getSegments(id)

    suspend fun saveSegments(id: Long, segments: List<SegmentEntity>) {
        dao.deleteSegments(id)
        dao.upsertSegments(segments)
    }

    suspend fun updateSegment(id: Long, index: Int, downloaded: Long) =
        dao.updateSegment(id, index, downloaded)

    suspend fun delete(id: Long) {
        dao.deleteSegments(id)
        dao.deleteTask(id)
    }

    companion object {
        /** 同一 URI 重复创建时复用任务，避免列表里出现两条一样的任务。 */
        fun stableId(uri: String): Long =
            UUID.nameUUIDFromBytes(uri.toByteArray()).mostSignificantBits and Long.MAX_VALUE
    }
}