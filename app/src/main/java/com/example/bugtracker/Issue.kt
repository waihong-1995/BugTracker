package com.example.bugtracker

data class Issue(
    val id: Int,
    val title: String,
    val description: String,
    val priority: String,
    val status: String,
    val creationDate: Long
)
