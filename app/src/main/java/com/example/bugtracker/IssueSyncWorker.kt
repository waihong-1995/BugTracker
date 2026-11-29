package com.example.bugtracker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.io.IOException
import retrofit2.HttpException

class IssueSyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val issueDao =
        IssueDatabase.getDatabase(context).issueDao()

    private val supabaseApi =
        SupabaseClient.api

    private val apiKey =
        SupabaseConfig.API_KEY

    override suspend fun doWork(): Result {

        return try {

            val pendingIssues = issueDao.getPendingIssues()

            for (issue in pendingIssues) {

                when (issue.syncStatus) {

                    "PENDING_CREATE" -> {
                        syncNewIssue(issue)
                    }

                    "PENDING_UPDATE" -> {
                        syncUpdatedIssue(issue)
                    }

                    "PENDING_DELETE" -> {
                        syncDeletedIssue(issue)
                    }
                }
            }

            Result.success()

        } catch (exception: IOException) {

            // Network failure: retry when connectivity is available.
            Result.retry()

        } catch (exception: HttpException) {

            if (exception.code() == 429 ||
                exception.code() >= 500
            ) {
                Result.retry()
            } else {
                Result.failure()
            }

        } catch (exception: Exception) {

            // Preserve pending records if an unexpected error occurs.
            Result.retry()
        }
    }

    private suspend fun syncNewIssue(issue: Issue) {

        val remoteIssue = SupabaseIssue(
            title = issue.title,
            description = issue.description,
            priority = issue.priority,
            status = issue.status,
            creationDate = issue.creationDate
        )

        val response = supabaseApi.createIssue(
            apiKey = apiKey,
            issue = remoteIssue
        )

        if (!response.isSuccessful) {
            throw HttpException(response)
        }

        val createdIssue = response.body()?.firstOrNull()
            ?: throw IOException("Supabase returned no created issue.")

        val remoteId = createdIssue.id
            ?: throw IOException("Supabase did not return an issue ID.")

        issueDao.markIssueSynced(
            localId = issue.id,
            remoteId = remoteId
        )
    }

    private suspend fun syncUpdatedIssue(issue: Issue) {

        val remoteId = issue.remoteId
            ?: throw IOException("Cannot update an issue without a remote ID.")

        val remoteIssue = SupabaseIssue(
            title = issue.title,
            description = issue.description,
            priority = issue.priority,
            status = issue.status,
            creationDate = issue.creationDate
        )

        val response = supabaseApi.updateIssue(
            apiKey = apiKey,
            idFilter = "eq.$remoteId",
            issue = remoteIssue
        )

        if (!response.isSuccessful) {
            throw HttpException(response)
        }

        issueDao.markIssueSynced(
            localId = issue.id,
            remoteId = remoteId
        )
    }

    private suspend fun syncDeletedIssue(issue: Issue) {

        val remoteId = issue.remoteId

        if (remoteId != null) {

            val response = supabaseApi.deleteIssue(
                apiKey = apiKey,
                idFilter = "eq.$remoteId"
            )

            if (!response.isSuccessful) {
                throw HttpException(response)
            }
        }

        // Only permanently remove the local record after
        // the remote deletion has succeeded.
        issueDao.permanentlyDeleteIssue(issue.id)
    }
}
