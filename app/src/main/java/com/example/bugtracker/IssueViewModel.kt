package com.example.bugtracker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class IssueViewModel(
    private val repository: IssueRepository
) : ViewModel() {

    val allIssues = repository.allIssues.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun insertIssue(issue: Issue) {
        viewModelScope.launch {
            repository.insertIssue(issue)
        }
    }

    fun updateIssue(issue: Issue) {
        viewModelScope.launch {
            repository.updateIssue(issue)
        }
    }

    fun deleteIssue(issue: Issue) {
        viewModelScope.launch {
            repository.deleteIssue(issue)
        }
    }
}
