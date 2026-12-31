package com.amrreda.swiftgrab.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DownloadTaskEntity::class,
        DownloadSegmentEntity::class,
        BrowserBookmarkEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SwiftGrabDatabase : RoomDatabase() {

    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var INSTANCE: SwiftGrabDatabase? = null

        fun getInstance(context: Context): SwiftGrabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SwiftGrabDatabase::class.java,
                    "swiftgrab.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
