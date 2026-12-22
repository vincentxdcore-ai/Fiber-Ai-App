package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ConversationEntity::class, MessageEntity::class, ArtifactEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FiberDatabase : RoomDatabase() {
    abstract fun fiberDao(): FiberDao

    companion object {
        @Volatile
        private var INSTANCE: FiberDatabase? = null

        fun getInstance(context: Context): FiberDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FiberDatabase::class.java,
                    "fiber_local.db"
                ).build().also { INSTANCE = it }
            }
    }
}
