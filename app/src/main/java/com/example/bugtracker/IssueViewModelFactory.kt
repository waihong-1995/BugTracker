package com.example.bugtracker

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class IssueViewModelFactory(
    private val application: Application,
    private val repository: IssueRepository
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        if (modelClass.isAssignableFrom(IssueViewModel::class.java)) {

            @Suppress("UNCHECKED_CAST")
            return IssueViewModel(
                application,
                repository
            ) as T
        }

        throw IllegalArgumentException(
            "Unknown ViewModel class"
        )
    }
}
