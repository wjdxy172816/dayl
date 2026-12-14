package com.dayl.core.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM download_task ORDER BY createdAt DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM download_task WHERE id = :id")
    suspend fun getTask(id: Long): TaskEntity?

    @Query("SELECT * FROM download_task WHERE status = :status")
    suspend fun tasksByStatus(status: String): List<TaskEntity>

    @Upsert
    suspend fun upsertTask(task: TaskEntity)

    @Query("UPDATE download_task SET downloadedBytes = :downloaded, totalBytes = :total, speedBps = :speed, etaSeconds = :eta, updatedAt = :ts WHERE id = :id")
    suspend fun updateProgress(id: Long, downloaded: Long, total: Long, speed: Long, eta: Long, ts: Long)

    @Query("UPDATE download_task SET status = :status, errorCode = :error, speedBps = 0, etaSeconds = 0, updatedAt = :ts WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, error: String?, ts: Long)

    @Query("UPDATE download_task SET filePath = :path, totalBytes = :total, downloadedBytes = :total, status = 'COMPLETED', speedBps = 0, etaSeconds = 0, updatedAt = :ts WHERE id = :id")
    suspend fun markCompleted(id: Long, path: String, total: Long, ts: Long)

    @Query("UPDATE download_task SET etag = :etag, lastModified = :lastModified, totalBytes = :total, supportsRanges = :supportsRanges, updatedAt = :ts WHERE id = :id")
    suspend fun updateMeta(id: Long, etag: String?, lastModified: String?, total: Long, supportsRanges: Boolean, ts: Long)

    @Query("UPDATE download_task SET filesJson = :files, updatedAt = :ts WHERE id = :id")
    suspend fun updateFiles(id: Long, files: String, ts: Long)

    @Query("UPDATE download_task SET selectedJson = :selected, updatedAt = :ts WHERE id = :id")
    suspend fun updateSelection(id: Long, selected: String, ts: Long)

    @Query("UPDATE download_task SET name = :name, filePath = :path, updatedAt = :ts WHERE id = :id")
    suspend fun updateFileInfo(id: Long, name: String, path: String, ts: Long)

    @Query("UPDATE download_task SET totalBytes = :total, updatedAt = :ts WHERE id = :id")
    suspend fun updateTotalBytes(id: Long, total: Long, ts: Long)

    @Query("UPDATE download_task SET name = :name, updatedAt = :ts WHERE id = :id")
    suspend fun updateName(id: Long, name: String, ts: Long)

    @Query("UPDATE download_task SET status = 'PAUSED', speedBps = 0 WHERE status IN ('WAITING', 'DOWNLOADING', 'VERIFYING')")
    suspend fun markInterrupted()

    @Query("DELETE FROM download_task WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("SELECT * FROM segment WHERE taskId = :taskId ORDER BY `index`")
    suspend fun getSegments(taskId: Long): List<SegmentEntity>

    @Upsert
    suspend fun upsertSegments(segments: List<SegmentEntity>)

    @Query("UPDATE segment SET downloaded = :downloaded WHERE taskId = :taskId AND `index` = :index")
    suspend fun updateSegment(taskId: Long, index: Int, downloaded: Long)

    @Query("DELETE FROM segment WHERE taskId = :taskId")
    suspend fun deleteSegments(taskId: Long)
}