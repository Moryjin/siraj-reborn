package com.app.sirajmessenger.data.bubbles

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.app.sirajmessenger.MainActivity
import com.app.sirajmessenger.R
import com.app.sirajmessenger.data.model.ChatThread

/**
 * Messenger-like Floating Chat Bubbles (Android 11+ Bubbles API via NotificationCompat.BubbleMetadata)
 * with graceful standard conversation notification fallback on Android 8-10.
 */
object RebornBubbleHelper {
    private const val CHANNEL_ID = "siraj_reborn_bubbles"
    private const val CHANNEL_NAME = "فقاعات الدردشة العائمة"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "فقاعات محادثة عائمة بنمط مسنجر للوصول الفوري"
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        setAllowBubbles(true)
                    }
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun openChatBubble(
        context: Context,
        chat: ChatThread,
        displayName: String = chat.name,
        previewText: String = chat.lastMessage.ifBlank { "محادثة نشطة في سراج ريبورن" },
    ): Boolean {
        return runCatching {
            ensureChannel(context)
            val shortcutId = "reborn_chat_${chat.id.take(28)}"
            val icon = IconCompat.createWithResource(context, R.mipmap.ic_launcher)

            val person = Person.Builder()
                .setName(displayName)
                .setKey(chat.handle)
                .setIcon(icon)
                .setImportant(true)
                .build()

            val deepLinkIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("sirajreborn://chat/${Uri.encode(chat.id)}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            val shortcut = ShortcutInfoCompat.Builder(context, shortcutId)
                .setShortLabel(displayName.take(24).ifBlank { "محادثة" })
                .setLongLabel(displayName)
                .setIcon(icon)
                .setPerson(person)
                .setLongLived(true)
                .setIntent(deepLinkIntent)
                .build()

            ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)

            val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val bubbleIntent = PendingIntent.getActivity(
                context,
                chat.id.hashCode(),
                deepLinkIntent,
                pendingFlags,
            )

            val bubbleMeta = NotificationCompat.BubbleMetadata.Builder(bubbleIntent, icon)
                .setDesiredHeight(600)
                .setAutoExpandBubble(true)
                .setSuppressNotification(false)
                .build()

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(displayName)
                .setContentText(previewText)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setShortcutId(shortcutId)
                .addPerson(person)
                .setStyle(
                    NotificationCompat.MessagingStyle(person)
                        .addMessage(previewText, System.currentTimeMillis(), person),
                )
                .setBubbleMetadata(bubbleMeta)
                .setContentIntent(bubbleIntent)
                .setAutoCancel(true)
                .build()

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(chat.id.hashCode(), notification)
            true
        }.getOrDefault(false)
    }

    fun postReminderNotification(
        context: Context,
        reminderId: String,
        chatId: String,
        chatName: String,
        previewText: String,
    ) {
        runCatching {
            ensureChannel(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("sirajreborn://chat/${Uri.encode(chatId)}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pi = PendingIntent.getActivity(context, reminderId.hashCode(), intent, flags)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("تذكير من محادثة $chatName ⏰")
                .setContentText(previewText)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(reminderId.hashCode(), notification)
        }
    }
}
