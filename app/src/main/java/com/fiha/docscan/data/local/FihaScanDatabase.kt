package com.fiha.docscan.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ScannedDocumentEntity::class],
    version = 3,
    exportSchema = false
)
abstract class FihaScanDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao

    companion object {
        @Volatile
        private var INSTANCE: FihaScanDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE scanned_documents ADD COLUMN fileSizeBytes INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE scanned_documents ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE scanned_documents ADD COLUMN category TEXT NOT NULL DEFAULT 'Umum'"
                )
                db.execSQL(
                    "ALTER TABLE scanned_documents ADD COLUMN extractedText TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE scanned_documents ADD COLUMN isPasswordProtected INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): FihaScanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FihaScanDatabase::class.java,
                    "fihascan_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
