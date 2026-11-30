package com.example.bugtracker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.io.IOException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

class IssueSyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val database = IssueDatabase.getDatabase(context)
    private val issueDao = database.issueDao()
    private val activityLogDao = database.activityLogDao()
    private val supabaseApi = SupabaseClient.api
    private val apiKey = SupabaseConfig.API_KEY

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
                    "SYNC_RETRY",
                    "Sync retry attempt $runAttemptCount started."
                )
            } else {
                recordEvent(
                    "SYNC_STARTED",
                    "Synchronisation started."
                )
            }

            // Phase 1: Upload local changes
            val pendingIssues = issueDao.getPendingIssues()

            for (issue in pendingIssues) {
                currentIssue = issue

                when (issue.syncStatus) {
                    "PENDING_CREATE" -> syncNewIssue(issue)
                    "PENDING_UPDATE" -> syncUpdatedIssue(issue)
                    "PENDING_DELETE" -> syncDeletedIssue(issue)
                }
            }

            // Phase 2: Download remote changes
            currentIssue = null
            downloadRemoteIssues()

            recordEvent(
                "SYNC_COMPLETED",
                "Bidirectional synchronisation completed."
            )

            return Result.success()

        } catch (exception: CancellationException) {
            // Allow WorkManager to handle worker cancellation.
            throw exception

        } catch (exception: IOException) {
            recordFailure(
                currentIssue,
                exception.message ?: "Network connection unavailable."
            )

            return Result.retry()

        } catch (exception: HttpException) {
            val message = "Supabase returned HTTP ${exception.code()}."

            val retryable = exception.code() == 408 ||
                    exception.code() == 425 ||
                    exception.code() == 429 ||
                    exception.code() >= 500

            if (retryable) {
                recordFailure(currentIssue, message)
                return Result.retry()
            } else {
                recordEvent(
                    "SYNC_FAILED",
                    "$message Check the API key, permissions or request data.",
                    currentIssue?.id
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
            "SYNC_FAILED",
            "Synchronisation failed: $reason",
            issue?.id
        )

        recordEvent(
            "SYNC_RETRY",
            "Retry attempt ${runAttemptCount + 1} scheduled.",
            issue?.id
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

        issueDao.markIssueSyncedIfUnchanged(
            localId = issue.id,
            remoteId = remoteId,
            title = issue.title,
            description = issue.description,
            priority = issue.priority,
            status = issue.status,
            creationDate = issue.creationDate
        )

        recordEvent(
            "SYNC_CREATED",
            "Issue uploaded to Supabase: ${issue.title}",
            issue.id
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

        issueDao.markIssueSyncedIfUnchanged(
            localId = issue.id,
            remoteId = remoteId,
            title = issue.title,
            description = issue.description,
            priority = issue.priority,
            status = issue.status,
            creationDate = issue.creationDate
        )

        recordEvent(
            "SYNC_UPDATED",
            "Issue updated in Supabase: ${issue.title}",
            issue.id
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
            "SYNC_DELETED",
            "Issue deleted from Supabase: ${issue.title}",
            issue.id
        )
    }

    private suspend fun downloadRemoteIssues() {
        val response = supabaseApi.getIssues(
            apiKey = apiKey
        )

        if (!response.isSuccessful) {
            throw HttpException(response)
        }

        val remoteIssues = response.body()
            ?: throw IOException("Supabase returned an empty response.")

        var downloadedCount = 0
        var updatedCount = 0

        for (remoteIssue in remoteIssues) {
            val remoteId = remoteIssue.id ?: continue

            val localIssue = issueDao.getIssueByRemoteId(remoteId)

            if (localIssue == null) {
                val newLocalIssue = Issue(
                    title = remoteIssue.title,
                    description = remoteIssue.description,
                    priority = remoteIssue.priority,
                    status = remoteIssue.status,
                    creationDate = remoteIssue.creationDate,
                    remoteId = remoteId,
                    syncStatus = "SYNCED",
                    isDeleted = false
                )

                val localId = issueDao.insertIssue(newLocalIssue)

                recordEvent(
                    "SYNC_DOWNLOADED",
                    "Issue downloaded from Supabase: ${remoteIssue.title}",
                    localId.toInt()
                )

                downloadedCount++

            } else if (localIssue.syncStatus == "SYNCED") {
                val updatedLocalIssue = localIssue.copy(
                    title = remoteIssue.title,
                    description = remoteIssue.description,
                    priority = remoteIssue.priority,
                    status = remoteIssue.status,
                    creationDate = remoteIssue.creationDate,
                    isDeleted = false
                )

                if (updatedLocalIssue != localIssue) {
                    issueDao.updateIssue(updatedLocalIssue)

                    recordEvent(
                        "SYNC_REMOTE_UPDATED",
                        "Issue updated from Supabase: ${remoteIssue.title}",
                        localIssue.id
                    )

                    updatedCount++
                }
            }

            // Pending local changes are deliberately preserved.
        }

        recordEvent(
            "SYNC_DOWNLOAD_COMPLETED",
            "Remote reconciliation completed. " +
                    "Downloaded: $downloadedCount, updated: $updatedCount."
        )
    }
}
