package com.example.bugtracker

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface IssueDao {

    // Insert a new issue into the local database
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIssue(issue: Issue)

    // Retrieve visible issues, excluding deleted records
    @Query("""
        SELECT * FROM issues
        WHERE isDeleted = 0
        ORDER BY creationDate DESC
    """)
    fun getAllIssues(): Flow<List<Issue>>

    // Update an existing issue
    @Update
    suspend fun updateIssue(issue: Issue)

    // Physically delete an issue from the local database
    @Delete
    suspend fun deleteIssue(issue: Issue)

    // Retrieve all issues that still need synchronisation
    @Query("""
        SELECT * FROM issues
        WHERE syncStatus != 'SYNCED'
        ORDER BY creationDate ASC
    """)
    suspend fun getPendingIssues(): List<Issue>

    // Mark an issue as waiting for remote deletion
    @Query("""
        UPDATE issues
        SET isDeleted = 1,
            syncStatus = 'PENDING_DELETE'
        WHERE id = :issueId
    """)
    suspend fun markIssueForDeletion(issueId: Int)

    // Physically remove a local issue after remote deletion succeeds
    @Query("""
        DELETE FROM issues
        WHERE id = :issueId
    """)
    suspend fun permanentlyDeleteIssue(issueId: Int)

    // Record the remote ID after successful upload
    @Query("""
        UPDATE issues
        SET remoteId = :remoteId,
            syncStatus = 'SYNCED'
        WHERE id = :localId
    """)
    suspend fun markIssueSynced(
        localId: Int,
        remoteId: Long
    )

    // Mark an existing issue as waiting for an update
    @Query("""
        UPDATE issues
        SET syncStatus = 'PENDING_UPDATE'
        WHERE id = :issueId
    """)
    suspend fun markIssueForUpdate(issueId: Int)
}
