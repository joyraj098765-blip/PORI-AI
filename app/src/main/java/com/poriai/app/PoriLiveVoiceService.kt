package com.poriai.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Keeps the explicit Gemini Live session alive only while validated internet is available.
 * Audio capture is stopped immediately when the active network is lost.
 */
class PoriLiveVoiceService : Service() {
    private var controller: PoriLiveVoiceController? = null
    private lateinit var connectivityManager: ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        connectivityManager = getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                stopForNetworkLoss()
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (!validated) stopForNetworkLoss()
            }
        }
        networkCallback = callback
        runCatching { connectivityManager.registerDefaultNetworkCallback(callback) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                publishStatus("লাইভ সেশন বন্ধ", false)
                stopVoiceSession()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                if (!PoriNetworkGate.isOnline(this)) {
                    stopVoiceSession()
                    publishStatus("ইন্টারনেট নেই — Live Voice বন্ধ", false)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val apiKey = intent.getStringExtra(EXTRA_API_KEY).orEmpty()
                if (apiKey.isBlank()) {
                    publishStatus("Gemini API Key পাওয়া যায়নি", false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val notification = buildNotification("ইন্টারনেট যাচাই হয়েছে — Live Voice চালু")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                if (controller == null) {
                    controller = PoriLiveVoiceController(
                        onStatus = { status ->
                            updateNotification(status)
                            publishStatus(status, status != "লাইভ সেশন বন্ধ")
                        },
                        onError = { error ->
                            stopVoiceSession()
                            updateNotification(error)
                            publishStatus(error, false)
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    )
                    controller?.start(apiKey)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun stopForNetworkLoss() {
        stopVoiceSession()
        publishStatus("ইন্টারনেট সংযোগ বিচ্ছিন্ন — Live Voice বন্ধ", false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun publishStatus(status: String, active: Boolean) {
        sendBroadcast(
            Intent(ACTION_STATUS)
                .setPackage(packageName)
                .putExtra(EXTRA_STATUS, status)
                .putExtra(EXTRA_ACTIVE, active)
        )
    }

    private fun stopVoiceSession() {
        controller?.stop()
        controller = null
    }

    override fun onDestroy() {
        stopVoiceSession()
        networkCallback?.let { callback ->
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
        networkCallback = null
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
                description = "Visible status while PORI listens for an active online voice conversation"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(status: String = "Listening and replying") =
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
        const val ACTION_STATUS = "com.poriai.app.action.LIVE_VOICE_STATUS"
        const val EXTRA_API_KEY = "api_key"
        const val EXTRA_STATUS = "status"
        const val EXTRA_ACTIVE = "active"
        private const val CHANNEL_ID = "pori_live_voice"
        private const val NOTIFICATION_ID = 4107
    }
}