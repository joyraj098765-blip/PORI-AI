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
                stopVoiceSession()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                if (!PoriNetworkGate.isOnline(this)) {
                    stopVoiceSession()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                // Read the encrypted saved key locally and enforce the provider here too.
                // Never accept an API key through an Intent extra.
                val savedSettings = PoriSettingsStore(this).load()
                if (savedSettings.provider != PoriProvider.GEMINI || savedSettings.apiKey.isBlank()) {
                    stopVoiceSession()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val apiKey = savedSettings.apiKey
                val notification = buildNotification("ইন্টারনেট যাচাই হয়েছে — Live Voice চালু")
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

    private fun stopForNetworkLoss() {
        stopVoiceSession()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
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
        private const val CHANNEL_ID = "pori_live_voice"
        private const val NOTIFICATION_ID = 4107
    }
}