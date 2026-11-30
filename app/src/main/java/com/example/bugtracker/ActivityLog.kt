package com.example.bugtracker

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "activity_logs")
data class ActivityLog(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val eventType: String,

    val message: String,

    val issueId: Int? = null,

    val timestamp: Long = System.currentTimeMillis()
)
