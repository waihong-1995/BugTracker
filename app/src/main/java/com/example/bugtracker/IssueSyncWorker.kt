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
                eventType = "SYNC_COMPLETED",
                message = "Bidirectional synchronisation completed."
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

    private suspend fun downloadRemoteIssues() {

        val response = supabaseApi.getIssues(
            apiKey = apiKey
        )

        if (!response.isSuccessful) {
            throw HttpException(response)
        }

        val remoteIssues = response.body()
            ?: throw IOException("Supabase returned an empty response.")

        val remoteIds = remoteIssues.mapNotNull {
            it.id
        }.toSet()

        var downloadedCount = 0
        var updatedCount = 0
        var deletedCount = 0

        // Insert new remote records or update existing synced records
        for (remoteIssue in remoteIssues) {

            val remoteId = remoteIssue.id
                ?: continue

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
                    eventType = "SYNC_DOWNLOADED",
                    message = "Issue downloaded from Supabase: ${remoteIssue.title}",
                    issueId = localId.toInt()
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
                        eventType = "SYNC_REMOTE_UPDATED",
                        message = "Issue updated from Supabase: ${remoteIssue.title}",
                        issueId = localIssue.id
                    )

                    updatedCount++
                }
            }

            // Pending local changes are deliberately preserved.
        }

        // Remove local synced records that no longer exist remotely.
        val syncedLocalIssues = issueDao.getSyncedIssues()

        for (localIssue in syncedLocalIssues) {

            val remoteId = localIssue.remoteId
                ?: continue

            if (remoteId !in remoteIds) {

                issueDao.deleteIssueByRemoteId(remoteId)

                recordEvent(
                    eventType = "SYNC_REMOTE_DELETED",
                    message = "Issue removed because it no longer exists in Supabase: ${localIssue.title}",
                    issueId = localIssue.id
                )

                deletedCount++
            }
        }

        recordEvent(
            eventType = "SYNC_DOWNLOAD_COMPLETED",
            message = "Remote reconciliation completed. Downloaded: $downloadedCount, updated: $updatedCount, removed: $deletedCount."
        )
    }
}
