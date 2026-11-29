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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIssue(issue: Issue): Long

    @Query("""
        SELECT * FROM issues
        WHERE isDeleted = 0
        ORDER BY creationDate DESC
    """)
    fun getAllIssues(): Flow<List<Issue>>

    @Update
    suspend fun updateIssue(issue: Issue)

    @Delete
    suspend fun deleteIssue(issue: Issue)

    @Query("""
        SELECT * FROM issues
        WHERE syncStatus != 'SYNCED'
        ORDER BY creationDate ASC
    """)
    suspend fun getPendingIssues(): List<Issue>

    @Query("""
        SELECT * FROM issues
        WHERE syncStatus = 'SYNCED'
        AND isDeleted = 0
    """)
    suspend fun getSyncedIssues(): List<Issue>

    @Query("""
        SELECT * FROM issues
        WHERE remoteId = :remoteId
        LIMIT 1
    """)
    suspend fun getIssueByRemoteId(remoteId: Long): Issue?

    @Query("""
        UPDATE issues
        SET isDeleted = 1,
            syncStatus = 'PENDING_DELETE'
        WHERE id = :issueId
    """)
    suspend fun markIssueForDeletion(issueId: Int)

    @Query("""
        DELETE FROM issues
        WHERE id = :issueId
    """)
    suspend fun permanentlyDeleteIssue(issueId: Int)

    @Query("""
        DELETE FROM issues
        WHERE remoteId = :remoteId
    """)
    suspend fun deleteIssueByRemoteId(remoteId: Long)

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

    @Query("""
        UPDATE issues
        SET syncStatus = 'PENDING_UPDATE'
        WHERE id = :issueId
    """)
    suspend fun markIssueForUpdate(issueId: Int)
}
