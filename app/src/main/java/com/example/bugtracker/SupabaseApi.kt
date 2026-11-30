package com.example.bugtracker

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

interface SupabaseApi {

    @GET("issues")
    suspend fun getIssues(
        @Header("apikey") apiKey: String,
        @Query("select") select: String = "*"
    ): Response<List<SupabaseIssue>>

    @POST("issues")
    suspend fun createIssue(
        @Header("apikey") apiKey: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body issue: SupabaseIssue
    ): Response<List<SupabaseIssue>>

    @PATCH("issues")
    suspend fun updateIssue(
        @Header("apikey") apiKey: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Query("id") idFilter: String,
        @Body issue: SupabaseIssue
    ): Response<List<SupabaseIssue>>

    @DELETE("issues")
    suspend fun deleteIssue(
        @Header("apikey") apiKey: String,
        @Query("id") idFilter: String
    ): Response<Unit>
}
