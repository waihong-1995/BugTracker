package com.example.bugtracker

import com.google.gson.annotations.SerializedName

data class SupabaseIssue(

    @SerializedName("id")
    val id: Long? = null,

    @SerializedName("title")
    val title: String,

    @SerializedName("description")
    val description: String,

    @SerializedName("priority")
    val priority: String,

    @SerializedName("status")
    val status: String,

    @SerializedName("creation_date")
    val creationDate: Long
)
