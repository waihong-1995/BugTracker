package com.example.bugtracker

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Issue::class,
        ActivityLog::class
    ],
    version = 3,
    exportSchema = false
)
abstract class IssueDatabase : RoomDatabase() {

    abstract fun issueDao(): IssueDao

    abstract fun activityLogDao(): ActivityLogDao

    companion object {

        @Volatile
        private var INSTANCE: IssueDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL(
                    """
                    ALTER TABLE issues
                    ADD COLUMN remoteId INTEGER
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    ALTER TABLE issues
                    ADD COLUMN syncStatus TEXT NOT NULL
                    DEFAULT 'PENDING_CREATE'
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    ALTER TABLE issues
                    ADD COLUMN isDeleted INTEGER NOT NULL
                    DEFAULT 0
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS activity_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventType TEXT NOT NULL,
                        message TEXT NOT NULL,
                        issueId INTEGER,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): IssueDatabase {

            return INSTANCE ?: synchronized(this) {

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    IssueDatabase::class.java,
                    "bug_tracker_database"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3
                    )
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}
