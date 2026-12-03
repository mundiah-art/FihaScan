package com.fiha.docscan.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ScannedDocumentEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FihaScanDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao

    companion object {
        @Volatile
        private var INSTANCE: FihaScanDatabase? = null

        fun getInstance(context: Context): FihaScanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FihaScanDatabase::class.java,
                    "fihascan_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
