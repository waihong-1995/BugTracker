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

    val allIssues = repository.allIssues.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allLogs = repository.allLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun insertIssue(issue: Issue) {
        viewModelScope.launch {
            repository.insertIssue(issue)
            IssueSyncScheduler.schedule(getApplication())
        }
    }

    fun updateIssue(issue: Issue) {
        viewModelScope.launch {
            repository.updateIssue(issue)
            IssueSyncScheduler.schedule(getApplication())
        }
    }

    fun deleteIssue(issue: Issue) {
        viewModelScope.launch {
            repository.deleteIssue(issue)
            IssueSyncScheduler.schedule(getApplication())
        }
    }

    fun getPendingIssues(onResult: (List<Issue>) -> Unit) {
        viewModelScope.launch {
            val issues = repository.getPendingIssues()
            onResult(issues)
        }
    }

    fun markIssueSynced(localId: Int, remoteId: Long) {
        viewModelScope.launch {
            repository.markIssueSynced(localId, remoteId)
        }
    }

    fun permanentlyDeleteIssue(localId: Int) {
        viewModelScope.launch {
            repository.permanentlyDeleteIssue(localId)
        }
    }
}
