package com.dayl.core.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TaskEntity::class, SegmentEntity::class, TaskEventEntity::class],
    version = 6,
    exportSchema = false
)
abstract class DaylDatabase : RoomDatabase() {

    abstract fun downloadDao(): DownloadDao

    abstract fun eventDao(): TaskEventDao

    companion object {
        fun build(context: Context): DaylDatabase =
            Room.databaseBuilder(context, DaylDatabase::class.java, "dayl.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}