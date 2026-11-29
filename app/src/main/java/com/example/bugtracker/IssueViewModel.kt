package com.example.bugtracker

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class IssueViewModel(
    application: Application,
    private val repository: IssueRepository
) : AndroidViewModel(application) {

    // Observe locally stored issues
    val allIssues = repository.allIssues.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Create a new issue and schedule synchronisation
    fun insertIssue(issue: Issue) {
        viewModelScope.launch {
            repository.insertIssue(issue)
            IssueSyncScheduler.schedule(getApplication())
        }
    }

    // Update an existing issue and schedule synchronisation
    fun updateIssue(issue: Issue) {
        viewModelScope.launch {
            repository.updateIssue(issue)
            IssueSyncScheduler.schedule(getApplication())
        }
    }

    // Delete an issue and schedule synchronisation
    fun deleteIssue(issue: Issue) {
        viewModelScope.launch {
            repository.deleteIssue(issue)
            IssueSyncScheduler.schedule(getApplication())
        }
    }

    // Retrieve issues waiting for synchronisation
    fun getPendingIssues(
        onResult: (List<Issue>) -> Unit
    ) {
        viewModelScope.launch {
            val issues = repository.getPendingIssues()
            onResult(issues)
        }
    }

    // Mark an issue as successfully synchronised
    fun markIssueSynced(
        localId: Int,
        remoteId: Long
    ) {
        viewModelScope.launch {
            repository.markIssueSynced(
                localId = localId,
                remoteId = remoteId
            )
        }
    }

    // Permanently delete an issue after remote deletion succeeds
    fun permanentlyDeleteIssue(localId: Int) {
        viewModelScope.launch {
            repository.permanentlyDeleteIssue(localId)
        }
    }
}
