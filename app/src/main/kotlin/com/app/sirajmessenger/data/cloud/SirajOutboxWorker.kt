package com.app.sirajmessenger.data.cloud

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.app.sirajmessenger.data.local.SirajStorage
import java.util.concurrent.TimeUnit

/**
 * Durable background WorkManager worker that drains Room's `outbox_queue`
 * automatically as soon as Android regains network connectivity.
 */
class SirajOutboxWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val storage = SirajStorage(applicationContext)
        val cloud = SirajCloudClient(storage)
        if (storage.loadCloudSession() == null) return Result.success()

        val pending = storage.pendingOutbox()
        if (pending.isEmpty()) return Result.success()

        var anyFailed = false
        for (item in pending) {
            val res = cloud.sendMessage(item.conversationId, item.body)
            if (res.isSuccess) {
                storage.removeOutbox(item.clientMsgId)
            } else {
                storage.recordOutboxFailure(item.clientMsgId, res.exceptionOrNull()?.message)
                anyFailed = true
            }
        }
        return if (anyFailed && runAttemptCount < 5) Result.retry() else Result.success()
    }

    companion object {
        private const val WORK_NAME = "siraj_outbox_drain_v5"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<SirajOutboxWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, req)
        }
    }
}
