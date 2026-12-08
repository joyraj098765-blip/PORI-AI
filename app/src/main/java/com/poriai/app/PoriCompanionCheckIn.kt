package com.poriai.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

/** Opt-in daily check-in notification. It never starts the microphone or camera. */
internal object PoriCompanionCheckIn {
    private const val ACTION = "com.poriai.app.action.COMPANION_CHECK_IN"
    private const val CHANNEL = "pori_companion_checkin"
    private const val REQUEST_CODE = 74021

    fun schedule(context: Context, hour: Int, minute: Int) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val pending = pendingIntent(context) ?: return
        alarm.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            next.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pending
        )
    }

    fun cancel(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        pendingIntent(context)?.let(alarm::cancel)
    }

    internal fun restore(context: Context) {
        val prefs = context.getSharedPreferences("pori_companion_settings", Context.MODE_PRIVATE)
        if (prefs.getBoolean("active_companion", true) && prefs.getBoolean("daily_checkin", false)) {
            schedule(context, prefs.getInt("checkin_hour", 20), prefs.getInt("checkin_minute", 0))
        }
    }

    private fun pendingIntent(context: Context): PendingIntent? {
        val intent = Intent(context, PoriCompanionCheckInReceiver::class.java).setAction(ACTION)
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun showNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "PORI Companion Check-ins", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val openApp = PendingIntent.getActivity(
            context,
            74022,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setContentIntent(openApp)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("PORI AI")
            .setContentText("কেমন আছো? আজ তোমার দিনটা কেমন গেল? 💙")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(74021, notification)
    }
}

class PoriCompanionCheckInReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED -> PoriCompanionCheckIn.restore(context)
            "com.poriai.app.action.COMPANION_CHECK_IN" -> PoriCompanionCheckIn.showNotification(context)
        }
    }
}
