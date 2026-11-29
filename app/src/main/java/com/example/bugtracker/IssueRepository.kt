package com.example.bugtracker

import kotlinx.coroutines.flow.Flow

class IssueRepository(
    private val issueDao: IssueDao
) {

    // Observe all visible issues
    val allIssues: Flow<List<Issue>> =
        issueDao.getAllIssues()

    // Create a new issue locally
    suspend fun insertIssue(issue: Issue) {
        issueDao.insertIssue(
            issue.copy(
                remoteId = null,
                syncStatus = "PENDING_CREATE",
                isDeleted = false
            )
        )
    }

    // Update an existing issue locally
    suspend fun updateIssue(issue: Issue) {

        val updatedIssue = issue.copy(
            syncStatus = if (issue.remoteId == null) {
                "PENDING_CREATE"
            } else {
                "PENDING_UPDATE"
            }
        )

        issueDao.updateIssue(updatedIssue)
    }

    // Delete an issue using a soft-delete workflow
    suspend fun deleteIssue(issue: Issue) {

        if (issue.remoteId == null) {
            // This issue has never reached Supabase.
            // It can safely be removed locally.
            issueDao.deleteIssue(issue)
        } else {
            // Keep the record until Supabase confirms deletion.
            issueDao.markIssueForDeletion(issue.id)
        }
    }

    // Retrieve issues waiting for synchronisation
    suspend fun getPendingIssues(): List<Issue> {
        return issueDao.getPendingIssues()
    }

    // Mark an issue as synchronised with Supabase
    suspend fun markIssueSynced(
        localId: Int,
        remoteId: Long
    ) {
        issueDao.markIssueSynced(
            localId = localId,
            remoteId = remoteId
        )
    }

    // Permanently remove an issue after remote deletion succeeds
    suspend fun permanentlyDeleteIssue(localId: Int) {
        issueDao.permanentlyDeleteIssue(localId)
    }
}
