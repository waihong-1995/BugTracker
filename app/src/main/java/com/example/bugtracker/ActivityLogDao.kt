package com.example.bugtracker

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityLogDao {

    @Insert
    suspend fun insertLog(log: ActivityLog)

    @Query("""
        SELECT * FROM activity_logs
        ORDER BY timestamp DESC, id DESC
    """)
    fun getAllLogs(): Flow<List<ActivityLog>>
}
