package com.poriai.app

import android.Manifest
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.UUID

internal data class PoriReminder(val id: Long, val title: String, val triggerAtMillis: Long)

internal object PoriReminderScheduler {
    private const val PREFS = "pori_local_reminders"
    private const val KEY = "items"
    private const val CHANNEL = "pori_reminders"

    fun list(context: Context): List<PoriReminder> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val reminder = PoriReminder(item.optLong("id"), item.optString("title"), item.optLong("at"))
                    if (reminder.id != 0L && reminder.title.isNotBlank() && reminder.triggerAtMillis > System.currentTimeMillis()) add(reminder)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun schedule(context: Context, title: String, atMillis: Long): PoriReminder {
        require(title.isNotBlank()) { "রিমাইন্ডারের নাম লিখো।" }
        require(atMillis > System.currentTimeMillis()) { "ভবিষ্যতের সময় নির্বাচন করো।" }
        val reminder = PoriReminder(
            id = UUID.randomUUID().mostSignificantBits and Long.MAX_VALUE,
            title = title.trim().take(120),
            triggerAtMillis = atMillis
        )
        val items = list(context).toMutableList().apply { add(reminder) }
        save(context, items)
        scheduleAlarm(context, reminder)
        return reminder
    }

    fun cancel(context: Context, id: Long) {
        val items = list(context).filterNot { it.id == id }
        save(context, items)
        val pending = pendingIntent(context, id, "", PendingIntent.FLAG_NO_CREATE)
        pending?.let { (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(it) }
    }

    internal fun restore(context: Context) {
        list(context).forEach { scheduleAlarm(context, it) }
    }

    internal fun complete(context: Context, id: Long) {
        save(context, list(context).filterNot { it.id == id })
    }

    private fun save(context: Context, reminders: List<PoriReminder>) {
        val array = JSONArray()
        reminders.forEach { array.put(JSONObject().put("id", it.id).put("title", it.title).put("at", it.triggerAtMillis)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }

    private fun scheduleAlarm(context: Context, reminder: PoriReminder) {
        val alarm = context.getSystemService(AlarmManager::class.java)
            ?: error("Android Alarm Manager পাওয়া যায়নি।")
        val pending = pendingIntent(context, reminder.id, reminder.title, PendingIntent.FLAG_UPDATE_CURRENT)
            ?: error("রিমাইন্ডার তৈরি করা যায়নি।")
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pending)
    }

    private fun pendingIntent(context: Context, id: Long, title: String, flag: Int): PendingIntent? {
        val intent = Intent(context, PoriReminderReceiver::class.java)
            .setAction(PoriReminderReceiver.ACTION_REMIND)
            .putExtra(PoriReminderReceiver.EXTRA_ID, id)
            .putExtra(PoriReminderReceiver.EXTRA_TITLE, title)
        return PendingIntent.getBroadcast(
            context, (id xor (id ushr 32)).toInt(), intent,
            flag or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun showNotification(context: Context, id: Long, title: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "PORI Reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("PORI AI • Reminder")
            .setContentText(title)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        if (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            manager.notify((id xor (id ushr 32)).toInt(), notification)
        }
    }
}

class PoriReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED -> PoriReminderScheduler.restore(context)
            ACTION_REMIND -> {
                val id = intent.getLongExtra(EXTRA_ID, 0L)
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                if (id != 0L && title.isNotBlank()) {
                    PoriReminderScheduler.showNotification(context, id, title)
                    PoriReminderScheduler.complete(context, id)
                }
            }
        }
    }

    companion object {
        const val ACTION_REMIND = "com.poriai.app.action.LOCAL_REMINDER"
        const val EXTRA_ID = "reminder_id"
        const val EXTRA_TITLE = "reminder_title"
    }
}

@Composable
internal fun PoriReminderPanel() {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var triggerAt by remember { mutableLongStateOf(System.currentTimeMillis() + 60 * 60 * 1000L) }
    var status by remember { mutableStateOf("") }
    val reminders = remember { mutableStateListOf<PoriReminder>().apply { addAll(PoriReminderScheduler.list(context)) } }

    fun saveReminder() {
        runCatching { PoriReminderScheduler.schedule(context, title, triggerAt) }
            .onSuccess {
                reminders.add(it)
                title = ""
                status = "রিমাইন্ডার ফোনে সেভ হয়েছে।"
            }
            .onFailure { status = it.message ?: "রিমাইন্ডার তৈরি করা যায়নি।" }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) saveReminder() else status = "Notification permission না থাকায় নোটিফিকেশন দেখানো যাবে না।"
    }

    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(triggerAt))
    val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(triggerAt))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("LOCAL REMINDERS • ফোনেই সংরক্ষিত")
        OutlinedTextField(
            value = title, onValueChange = { title = it.take(120) },
            modifier = Modifier.fillMaxWidth(), label = { Text("কী মনে করিয়ে দেবে?") }, singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val selected = Calendar.getInstance().apply { timeInMillis = triggerAt }
                DatePickerDialog(context, { _, year, month, day ->
                    val updated = Calendar.getInstance().apply {
                        timeInMillis = triggerAt
                        set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, day)
                    }
                    triggerAt = updated.timeInMillis
                }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH), selected.get(Calendar.DAY_OF_MONTH)).show()
            }) { Text(date) }
            OutlinedButton(onClick = {
                val selected = Calendar.getInstance().apply { timeInMillis = triggerAt }
                TimePickerDialog(context, { _, hour, minute ->
                    val updated = Calendar.getInstance().apply {
                        timeInMillis = triggerAt
                        set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0)
                    }
                    triggerAt = updated.timeInMillis
                }, selected.get(Calendar.HOUR_OF_DAY), selected.get(Calendar.MINUTE), false).show()
            }) { Text(time) }
        }
        Button(
            enabled = title.isNotBlank() && triggerAt > System.currentTimeMillis(),
            onClick = {
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                else saveReminder()
            }
        ) { Text("রিমাইন্ডার সেট করো") }
        if (status.isNotBlank()) Text(status)
        Text("সেট করা রিমাইন্ডার",)
        reminders.sortedBy { it.triggerAtMillis }.forEach { reminder ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(reminder.title)
                    Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(reminder.triggerAtMillis)))
                }
                OutlinedButton(onClick = {
                    PoriReminderScheduler.cancel(context, reminder.id)
                    reminders.removeAll { it.id == reminder.id }
                    status = "রিমাইন্ডার বাতিল হয়েছে।"
                }) { Text("বাতিল") }
            }
        }
        if (reminders.isEmpty()) Text("এখনো কোনো রিমাইন্ডার নেই।")
    }
}
