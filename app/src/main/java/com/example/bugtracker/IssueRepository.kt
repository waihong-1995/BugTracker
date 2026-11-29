package com.example.bugtracker

import kotlinx.coroutines.flow.Flow

class IssueRepository(
    private val issueDao: IssueDao,
    private val activityLogDao: ActivityLogDao
) {

    val allIssues: Flow<List<Issue>> =
        issueDao.getAllIssues()

    val allLogs: Flow<List<ActivityLog>> =
        activityLogDao.getAllLogs()

    private suspend fun recordEvent(
        eventType: String,
        message: String,
        issueId: Int? = null
    ) {
        activityLogDao.insertLog(
            ActivityLog(
                eventType = eventType,
                message = message,
                issueId = issueId
            )
        )
    }

    suspend fun insertIssue(issue: Issue) {

        val newIssue = issue.copy(
            remoteId = null,
            syncStatus = "PENDING_CREATE",
            isDeleted = false
        )

        val generatedId = issueDao.insertIssue(newIssue)

        recordEvent(
            eventType = "ISSUE_CREATED",
            message = "Issue created locally: ${issue.title}",
            issueId = generatedId.toInt()
        )
    }

    suspend fun updateIssue(issue: Issue) {

        val updatedIssue = issue.copy(
            syncStatus = if (issue.remoteId == null) {
                "PENDING_CREATE"
            } else {
                "PENDING_UPDATE"
            }
        )

        issueDao.updateIssue(updatedIssue)

        recordEvent(
            eventType = "ISSUE_UPDATED",
            message = "Issue updated locally: ${issue.title}",
            issueId = issue.id
        )
    }

    suspend fun deleteIssue(issue: Issue) {

        if (issue.remoteId == null) {

            issueDao.deleteIssue(issue)

            recordEvent(
                eventType = "ISSUE_DELETED",
                message = "Issue deleted locally: ${issue.title}",
                issueId = issue.id
            )

        } else {

            issueDao.markIssueForDeletion(issue.id)

            recordEvent(
                eventType = "ISSUE_DELETE_PENDING",
                message = "Issue marked for remote deletion: ${issue.title}",
                issueId = issue.id
            )
        }
    }

    suspend fun getPendingIssues(): List<Issue> {
        return issueDao.getPendingIssues()
    }

    suspend fun markIssueSynced(
        localId: Int,
        remoteId: Long
    ) {
        issueDao.markIssueSynced(
            localId = localId,
            remoteId = remoteId
        )
    }

    suspend fun permanentlyDeleteIssue(localId: Int) {
        issueDao.permanentlyDeleteIssue(localId)
    }
}
