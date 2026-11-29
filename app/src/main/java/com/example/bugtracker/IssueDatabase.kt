package com.example.bugtracker

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Issue::class],
    version = 2,
    exportSchema = false
)
abstract class IssueDatabase : RoomDatabase() {

    abstract fun issueDao(): IssueDao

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

        fun getDatabase(context: Context): IssueDatabase {

            return INSTANCE ?: synchronized(this) {

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    IssueDatabase::class.java,
                    "bug_tracker_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}
