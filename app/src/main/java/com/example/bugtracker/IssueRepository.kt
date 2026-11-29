package com.example.bugtracker

import kotlinx.coroutines.flow.Flow

class IssueRepository(
    private val issueDao: IssueDao
) {

    val allIssues: Flow<List<Issue>> =
        issueDao.getAllIssues()

    suspend fun insertIssue(issue: Issue) {
        issueDao.insertIssue(issue)
    }

    suspend fun updateIssue(issue: Issue) {
        issueDao.updateIssue(issue)
    }

    suspend fun deleteIssue(issue: Issue) {
        issueDao.deleteIssue(issue)
    }
}
