package com.example.bugtracker

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "issues")
data class Issue(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val title: String,

    val description: String,

    val priority: String,

    val status: String,

    val creationDate: Long,

    val remoteId: Long? = null,

    @ColumnInfo(defaultValue = "'PENDING_CREATE'")
    val syncStatus: String = "PENDING_CREATE",

    @ColumnInfo(defaultValue = "0")
    val isDeleted: Boolean = false
)
