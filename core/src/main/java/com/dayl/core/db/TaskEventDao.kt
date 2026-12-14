package com.dayl.core.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface TaskEventDao {

    @Insert
    suspend fun insert(event: TaskEventEntity)

    @Query("SELECT * FROM task_event ORDER BY id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<TaskEventEntity>

    @Query("DELETE FROM task_event WHERE createdAt < :before")
    suspend fun deleteBefore(before: Long)
}