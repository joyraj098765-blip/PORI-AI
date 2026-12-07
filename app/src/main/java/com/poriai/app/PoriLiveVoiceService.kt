package com.poriai.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Keeps the explicit Gemini Live session alive when PORI's activity is backgrounded.
 * Android displays a persistent microphone foreground-service notification while active.
 */
class PoriLiveVoiceService : Service() {
    private var controller: PoriLiveVoiceController? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                controller?.stop()
                controller = null
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val apiKey = intent.getStringExtra(EXTRA_API_KEY).orEmpty()
                if (apiKey.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val notification = buildNotification()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                if (controller == null) {
                    controller = PoriLiveVoiceController(
                        onStatus = { status -> updateNotification(status) },
                        onError = { error -> updateNotification(error) }
                    )
                    controller?.start(apiKey)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        controller?.stop()
        controller = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "PORI Live Voice",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Visible status while PORI listens for an active voice conversation"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(status: String = "Listening and replying"): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .addAction(
                android.R.drawable.ic_media_pause,
                "Stop listening",
                PendingIntent.getService(
                    this,
                    4108,
                    Intent(this, PoriLiveVoiceService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("PORI AI • Live Voice")
            .setContentText(status)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    private fun updateNotification(status: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(status.take(100)))
    }

    companion object {
        const val ACTION_START = "com.poriai.app.action.START_LIVE_VOICE"
        const val ACTION_STOP = "com.poriai.app.action.STOP_LIVE_VOICE"
        const val EXTRA_API_KEY = "api_key"
        private const val CHANNEL_ID = "pori_live_voice"
        private const val NOTIFICATION_ID = 4107
    }
}
