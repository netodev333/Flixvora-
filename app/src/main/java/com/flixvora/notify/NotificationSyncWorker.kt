package com.flixvora.notify

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Polls the message inbox and raises a system notification for rows the user has
 * not seen. Runs every six hours while the device is online.
 */
class NotificationSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val (repository, prefs) = FlixRepositories.build(applicationContext)
        if (!prefs.notificationsEnabled) return Result.success()

        val messages = runCatching { repository.getInbox(1) }.getOrDefault(emptyList())
        if (messages.isEmpty()) return Result.success()

        val lastSeen = prefs.lastNotifiedMessageId
        val fresh = messages
            .filter { !it.isRead }
            .filter { it.id.ifBlank { it.messageId } != lastSeen }
        if (fresh.isEmpty()) return Result.success()

        val payload = fresh.take(5).map { message ->
            (message.title.ifBlank { "MovieBox" }) to message.content.ifBlank { message.body }
        }
        FlixNotifier.showMessages(applicationContext, payload)
        prefs.lastNotifiedMessageId = fresh.first().id.ifBlank { fresh.first().messageId }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "flixvora_inbox_sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<NotificationSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            runCatching {
                WorkManager.getInstance(context)
                    .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            }
        }
    }
}
