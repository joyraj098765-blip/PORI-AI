package com.poriai.app

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class PoriCompanionSettings(
    val emotionUnderstanding: Boolean = true,
    val activeCompanion: Boolean = true,
    val personalMemory: Boolean = true,
    val affectionatePersonality: Boolean = true,
    val personality: String = "BALANCED",
    val dailyCheckIn: Boolean = false,
    val checkInHour: Int = 20,
    val checkInMinute: Int = 0
)

internal class PoriCompanionStore(context: Context) {
    private val prefs = context.getSharedPreferences("pori_companion_settings", Context.MODE_PRIVATE)

    fun load() = PoriCompanionSettings(
        emotionUnderstanding = prefs.getBoolean("emotion_understanding", true),
        activeCompanion = prefs.getBoolean("active_companion", true),
        personalMemory = prefs.getBoolean("personal_memory", true),
        affectionatePersonality = prefs.getBoolean("affectionate_personality", true),
        personality = prefs.getString("personality", "BALANCED") ?: "BALANCED",
        dailyCheckIn = prefs.getBoolean("daily_checkin", false),
        checkInHour = prefs.getInt("checkin_hour", 20),
        checkInMinute = prefs.getInt("checkin_minute", 0)
    )

    fun save(value: PoriCompanionSettings) {
        prefs.edit()
            .putBoolean("emotion_understanding", value.emotionUnderstanding)
            .putBoolean("active_companion", value.activeCompanion)
            .putBoolean("personal_memory", value.personalMemory)
            .putBoolean("affectionate_personality", value.affectionatePersonality)
            .putString("personality", value.personality)
            .putBoolean("daily_checkin", value.dailyCheckIn)
            .putInt("checkin_hour", value.checkInHour)
            .putInt("checkin_minute", value.checkInMinute)
            .apply()
    }
}

@Composable
internal fun PoriCompanionPanel(
    settings: PoriCompanionSettings,
    onSettingsChange: (PoriCompanionSettings) -> Unit,
    onMoodCheck: () -> Unit,
    onCheckIn: () -> Unit,
    onOpenMemory: () -> Unit
) {
    val context = LocalContext.current
    var checkInStatus by remember { mutableStateOf("") }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && settings.activeCompanion && settings.dailyCheckIn) {
            PoriCompanionCheckIn.schedule(context, settings.checkInHour, settings.checkInMinute)
            checkInStatus = "প্রতিদিনের খোঁজ নেওয়ার নোটিফিকেশন সেট হয়েছে।"
        } else if (!granted) checkInStatus = "নোটিফিকেশনের অনুমতি না থাকায় দৈনিক খোঁজ নেওয়া চালু হয়নি।"
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("COMPANION INTELLIGENCE", color = Color(0xFF80F4EF), fontSize = 13.sp)
        Text("চারটি ফিচার এখান থেকে নিয়ন্ত্রণ করো। পরিবর্তনগুলো এই ফোনে সংরক্ষিত হবে।", color = Color(0xFFB6C8D2), fontSize = 11.sp)
        CompanionFeatureCard(
            "01 • EMOTION UNDERSTANDING",
            "বাংলা ও ইংরেজি কথায় স্পষ্ট আবেগসূচক বাক্য পেলে সহানুভূতিশীল উত্তর সাজাবে। এটি কেবল ভাষার সংকেত—মনের অবস্থা নিশ্চিত করে না এবং কোনো অনুমিত আবেগ সংরক্ষণ করে না। নিজের নির্বাচিত ছবির দৃশ্যমান মুখের অভিব্যক্তি সম্পর্কেও সম্ভাব্য ধারণা নিতে পারো।",
            settings.emotionUnderstanding,
            { onSettingsChange(settings.copy(emotionUnderstanding = it)) },
            "ছবি দিয়ে মুড চেক",
            onMoodCheck
        )
        CompanionFeatureCard(
            "02 • ACTIVE COMPANION",
            "আগের কথোপকথনের ধারাবাহিকতা ধরে কথা বলবে। চাইলে নির্ধারিত সময়ে নোটিফিকেশন দিয়ে নিজে থেকে খোঁজ নেবে—গোপনে নজরদারি করবে না।",
            settings.activeCompanion,
            { enabled ->
                val updated = settings.copy(activeCompanion = enabled)
                onSettingsChange(updated)
                if (!enabled) PoriCompanionCheckIn.cancel(context)
                else if (updated.dailyCheckIn) PoriCompanionCheckIn.schedule(context, updated.checkInHour, updated.checkInMinute)
            },
            "আমার খোঁজ নাও",
            onCheckIn
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("প্রতিদিন নিজে থেকে খোঁজ নেবে", color = Color(0xFFE2F4FF), fontSize = 11.sp)
                Text("নির্বাচিত সময়ে নোটিফিকেশন পাঠাবে; মাইক বা ক্যামেরা চালু করবে না।", color = Color(0xFFB6C8D2), fontSize = 10.sp)
            }
            Switch(
                checked = settings.dailyCheckIn,
                enabled = settings.activeCompanion,
                onCheckedChange = { enabled ->
                    val updated = settings.copy(dailyCheckIn = enabled)
                    onSettingsChange(updated)
                    if (!enabled) {
                        PoriCompanionCheckIn.cancel(context)
                        checkInStatus = "দৈনিক খোঁজ নেওয়া বন্ধ করা হয়েছে।"
                    } else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        PoriCompanionCheckIn.schedule(context, updated.checkInHour, updated.checkInMinute)
                        checkInStatus = "প্রতিদিনের খোঁজ নেওয়ার নোটিফিকেশন সেট হয়েছে।"
                    }
                }
            )
        }
        OutlinedButton(
            enabled = settings.activeCompanion && settings.dailyCheckIn,
            onClick = {
                TimePickerDialog(context, { _, hour, minute ->
                    val updated = settings.copy(checkInHour = hour, checkInMinute = minute)
                    onSettingsChange(updated)
                    PoriCompanionCheckIn.schedule(context, hour, minute)
                    checkInStatus = "খোঁজ নেওয়ার সময় আপডেট হয়েছে।"
                }, settings.checkInHour, settings.checkInMinute, false).show()
            }
        ) { Text("সময়: %02d:%02d".format(settings.checkInHour, settings.checkInMinute)) }
        if (checkInStatus.isNotBlank()) Text(checkInStatus, color = Color(0xFF80F4EF), fontSize = 10.sp)
        CompanionFeatureCard(
            "03 • PERSONAL MEMORY",
            "পছন্দ ও গুরুত্বপূর্ণ ঘটনা শুধু তুমি স্পষ্টভাবে মনে রাখতে বললে লোকালি সেভ হবে। অপ্রয়োজনীয় ব্যক্তিগত তথ্য নিজে থেকে জমাবে না; স্মৃতি দেখা বা মুছে ফেলা যাবে।",
            settings.personalMemory,
            { onSettingsChange(settings.copy(personalMemory = it)) },
            "স্মৃতি পরিচালনা",
            onOpenMemory
        )
        CompanionFeatureCard(
            "04 • AFFECTIONATE PERSONALITY",
            "আদর করে কথা বলবে, মজা করবে, দিনের খবর নেবে এবং মন খারাপ হলে সহানুভূতির সঙ্গে সঙ্গ দেবে। PORI সবসময় AI—এটি গোপন করবে না।",
            settings.affectionatePersonality,
            { onSettingsChange(settings.copy(affectionatePersonality = it)) },
            null,
            {}
        )
        Text("PERSONALITY STYLE", color = Color(0xFF80F4EF), fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ROMANTIC" to "রোমান্টিক", "CARING" to "যত্নশীল", "BALANCED" to "মিশ্র").forEach { (value, label) ->
                FilterChip(
                    selected = settings.personality == value,
                    enabled = settings.affectionatePersonality,
                    onClick = { onSettingsChange(settings.copy(personality = value)) },
                    label = { Text(label, fontSize = 10.sp) }
                )
            }
        }
        Text("ক্যামেরা: এখন শুধু তুমি নিজে ছবি নির্বাচন করলে বিশ্লেষণ হবে। স্বয়ংক্রিয়/ব্যাকগ্রাউন্ড ক্যামেরা চালু নেই।", color = Color(0xFFFFC477), fontSize = 10.sp)
    }
}

@Composable
private fun CompanionFeatureCard(
    title: String,
    description: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    actionLabel: String?,
    onAction: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().background(Color(0xFF14283D), RoundedCornerShape(10.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(title, color = Color(0xFFE2F4FF), fontSize = 10.sp, modifier = Modifier.weight(1f))
            Switch(checked = enabled, onCheckedChange = onEnabledChange)
        }
        Text(description, color = Color(0xFFB6C8D2), fontSize = 10.sp)
        if (actionLabel != null) {
            TextButton(onClick = onAction, enabled = enabled) { Text(actionLabel, fontSize = 10.sp) }
        }
    }
}
