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
            syncStatus = CASE
                WHEN isDeleted = 1 OR syncStatus = 'PENDING_DELETE'
                    THEN 'PENDING_DELETE'
                WHEN title = :title
                    AND description = :description
                    AND priority = :priority
                    AND status = :status
                    AND creationDate = :creationDate
                    THEN 'SYNCED'
                ELSE 'PENDING_UPDATE'
            END
        WHERE id = :localId
    """)
    suspend fun markIssueSyncedIfUnchanged(
        localId: Int,
        remoteId: Long,
        title: String,
        description: String,
        priority: String,
        status: String,
        creationDate: Long
    )

    @Query("""
        UPDATE issues
        SET syncStatus = 'PENDING_UPDATE'
        WHERE id = :issueId
    """)
    suspend fun markIssueForUpdate(issueId: Int)
}
