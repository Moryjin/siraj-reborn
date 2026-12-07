package com.app.sirajmessenger.data.cloud

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.app.sirajmessenger.data.local.SirajStorage
import com.app.sirajmessenger.data.model.RebornMessageEffect
import com.app.sirajmessenger.data.model.RebornWireCodec
import com.app.sirajmessenger.data.model.isUuid
import com.app.sirajmessenger.data.bubbles.RebornBubbleHelper
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * H-05 fix: Durable WorkManager worker that dispatches due scheduled messages and
 * message reminders even after the app process closes.
 * Note: Under Android 12+ Doze mode, WorkManager execution timing is approximate rather
 * than exact-to-the-second.
 */
class RebornSchedulerWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val storage = SirajStorage(applicationContext)
        val cloud = SirajCloudClient(storage)
        val now = System.currentTimeMillis()

        // 1. Dispatch due scheduled messages
        val scheduled = storage.loadScheduledMessages()
        val dueMsgs = scheduled.filter { it.scheduledForMs <= now }
        val remainingMsgs = scheduled.filterNot { it.scheduledForMs <= now }
        if (dueMsgs.isNotEmpty()) {
            storage.saveScheduledMessages(remainingMsgs)
            val signedIn = storage.loadCloudSession() != null
            dueMsgs.forEach { item ->
                val wireText = if (item.effect != RebornMessageEffect.NONE) {
                    RebornWireCodec.encodeEffect(item.text, item.effect, vanish = false)
                } else {
                    item.text
                }
                if (signedIn && isUuid(item.chatId)) {
                    val sent = runCatching { cloud.sendMessage(item.chatId, wireText) }.getOrNull()
                    if (sent == null || sent.isFailure) {
                        storage.enqueueOutbox(
                            clientMsgId = "sched_${item.id}_${UUID.randomUUID().toString().take(8)}",
                            conversationId = item.chatId,
                            body = wireText,
                        )
                        SirajOutboxWorker.schedule(applicationContext)
                    }
                }
            }
        }

        // 2. Fire due local message reminders and mark them dismissed so they fire once
        val reminders = storage.loadReminders()
        var remindersChanged = false
        val updatedReminders = reminders.map { rem ->
            if (!rem.dismissed && rem.remindAtMs <= now) {
                remindersChanged = true
                runCatching {
                    RebornBubbleHelper.postReminderNotification(
                        context = applicationContext,
                        reminderId = rem.id,
                        chatId = rem.chatId,
                        chatName = rem.chatName,
                        previewText = rem.previewText,
                    )
                }
                rem.copy(dismissed = true)
            } else {
                rem
            }
        }
        if (remindersChanged) {
            storage.saveReminders(updatedReminders)
        }

        // 3. Schedule next wake-up for the earliest remaining item
        val nextMsgAt = remainingMsgs.minOfOrNull { it.scheduledForMs }
        val nextRemAt = updatedReminders.filterNot { it.dismissed }.minOfOrNull { it.remindAtMs }
        val nextTrigger = listOfNotNull(nextMsgAt, nextRemAt).minOrNull()
        if (nextTrigger != null) {
            scheduleNext(applicationContext, nextTrigger)
        }

        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "reborn_power_scheduler_v1"

        fun scheduleNext(context: Context, triggerAtMs: Long) {
            val delayMs = (triggerAtMs - System.currentTimeMillis()).coerceAtLeast(1_000L)
            val req = OneTimeWorkRequestBuilder<RebornSchedulerWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, req)
        }

        fun cancelAll(context: Context) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(WORK_NAME)
        }
    }
}
