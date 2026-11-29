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

    private val database =
        IssueDatabase.getDatabase(context)

    private val issueDao =
        database.issueDao()

    private val activityLogDao =
        database.activityLogDao()

    private val supabaseApi =
        SupabaseClient.api

    private val apiKey =
        SupabaseConfig.API_KEY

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

    override suspend fun doWork(): Result {

        var currentIssue: Issue? = null

        try {

            if (runAttemptCount > 0) {
                recordEvent(
                    eventType = "SYNC_RETRY",
                    message = "Sync retry attempt $runAttemptCount started."
                )
            } else {
                recordEvent(
                    eventType = "SYNC_STARTED",
                    message = "Synchronisation started."
                )
            }

            val pendingIssues = issueDao.getPendingIssues()

            if (pendingIssues.isEmpty()) {
                return Result.success()
            }

            for (issue in pendingIssues) {

                currentIssue = issue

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

            recordEvent(
                eventType = "SYNC_COMPLETED",
                message = "Synchronisation completed. Processed ${pendingIssues.size} issue(s)."
            )

            return Result.success()

        } catch (exception: IOException) {

            recordFailure(
                currentIssue,
                exception.message ?: "Network connection unavailable."
            )

            return Result.retry()

        } catch (exception: HttpException) {

            val message =
                "Supabase returned HTTP ${exception.code()}."

            if (exception.code() == 429 ||
                exception.code() >= 500
            ) {

                recordFailure(currentIssue, message)

                return Result.retry()

            } else {

                recordEvent(
                    eventType = "SYNC_FAILED",
                    message = "$message Check the API key, permissions or request data.",
                    issueId = currentIssue?.id
                )

                return Result.failure()
            }

        } catch (exception: Exception) {

            recordFailure(
                currentIssue,
                exception.message ?: "Unexpected synchronisation error."
            )

            return Result.retry()
        }
    }

    private suspend fun recordFailure(
        issue: Issue?,
        reason: String
    ) {

        recordEvent(
            eventType = "SYNC_FAILED",
            message = "Synchronisation failed: $reason",
            issueId = issue?.id
        )

        recordEvent(
            eventType = "SYNC_RETRY",
            message = "Retry attempt ${runAttemptCount + 1} scheduled.",
            issueId = issue?.id
        )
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

        recordEvent(
            eventType = "SYNC_CREATED",
            message = "Issue uploaded to Supabase: ${issue.title}",
            issueId = issue.id
        )
    }

    private suspend fun syncUpdatedIssue(issue: Issue) {

        val remoteId = issue.remoteId
            ?: throw IOException(
                "Cannot update an issue without a remote ID."
            )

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

        recordEvent(
            eventType = "SYNC_UPDATED",
            message = "Issue updated in Supabase: ${issue.title}",
            issueId = issue.id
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

        issueDao.permanentlyDeleteIssue(issue.id)

        recordEvent(
            eventType = "SYNC_DELETED",
            message = "Issue deleted from Supabase: ${issue.title}",
            issueId = issue.id
        )
    }
}
