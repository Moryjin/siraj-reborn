package com.app.sirajmessenger.data.calls

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * H-02 fix: Android 14+ foreground microphone service keeping active WebRTC audio calls
 * alive when the app moves to the background or screen locks.
 */
class SirajCallForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val peerName = intent?.getStringExtra(EXTRA_PEER_NAME).orEmpty().ifBlank { "مكالمة سراج" }
        ensureChannel()
        val notification = buildNotification(peerName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "مكالمات سراج الصوتية",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "إشعار استمرار المكالمة الصوتية النشطة في الخلفية"
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildNotification(peerName: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_phone_call)
            .setContentTitle("مكالمة صوتية نشطة")
            .setContentText(peerName)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    companion object {
        private const val CHANNEL_ID = "siraj_active_call_channel"
        private const val NOTIFICATION_ID = 4109
        private const val ACTION_START = "com.app.sirajmessenger.CALL_FGS_START"
        private const val ACTION_STOP = "com.app.sirajmessenger.CALL_FGS_STOP"
        private const val EXTRA_PEER_NAME = "peer_name"

        fun start(context: Context, peerName: String) {
            runCatching {
                val intent = Intent(context.applicationContext, SirajCallForegroundService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_PEER_NAME, peerName)
                }
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                val intent = Intent(context.applicationContext, SirajCallForegroundService::class.java).apply {
                    action = ACTION_STOP
                }
                context.applicationContext.stopService(intent)
            }
        }
    }
}
