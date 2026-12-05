package com.poriai.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlinx.coroutines.launch

private data class ChatMessage(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity() {
    private var callbackUri by mutableStateOf<String?>(null)
    private var tts: TextToSpeech? = null
    private var voicePitch: Float = 1.25f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale("bn", "BD")
        }
        callbackUri = intent?.dataString
        setContent {
            PoriRoot(
                onSpeak = { speak(it) },
                onVoicePitchChange = { voicePitch = it; tts?.setPitch(it) },
                onFacebookLogin = {
                    val url = SupabaseAuth.createFacebookAuthUrl(this)
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                },
                callbackUri = callbackUri,
                onCallbackConsumed = { callbackUri = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        callbackUri = intent.dataString
    }

    private fun speak(text: String) {
        tts?.setPitch(voicePitch)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pori_reply")
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun PoriApp(onSpeak: (String) -> Unit, onVoicePitchChange: (Float) -> Unit, accessToken: String, accountEmail: String, onLogout: () -> Unit) {
    val context = LocalContext.current
    val voicePrefs = remember { context.getSharedPreferences("pori_voice_settings", android.content.Context.MODE_PRIVATE) }
    var darkMode by remember { mutableStateOf(true) }
    var onlineMode by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var thinking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var voiceType by remember { mutableStateOf(voicePrefs.getString("voice_type", "female") ?: "female") }
    var voiceChoice by remember { mutableStateOf(voicePrefs.getString("voice_choice", "female_1") ?: "female_1") }
    val voicePresets = listOf(
        Triple("female_1", "Female 1", 1.20f), Triple("female_2", "Female 2", 1.35f), Triple("female_3", "Female 3", 1.50f),
        Triple("male_1", "Male 1", 0.85f), Triple("male_2", "Male 2", 0.95f), Triple("male_3", "Male 3", 1.05f)
    )
    val messages = remember(accountEmail) {
        mutableStateListOf<ChatMessage>().apply {
            ChatHistoryStore.load(context, accountEmail).forEach { (text, fromUser) ->
                add(ChatMessage(text, fromUser))
            }
            if (isEmpty()) add(ChatMessage("হ্যালো! আমি পরী AI 🧚‍♀️ তোমার কী কাজে সাহায্য করতে পারি?", false))
        }
    }
    fun saveChatHistory() {
        ChatHistoryStore.save(context, accountEmail, messages.map { it.text to it.fromUser })
    }
    LaunchedEffect(Unit) { onVoicePitchChange(voicePrefs.getFloat("voice_pitch", 1.20f)) }
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) input = spoken
    }

    val bg = if (darkMode) Color(0xFF090D22) else Color(0xFFF7F4FF)
    val surface = if (darkMode) Color(0xFF171D3B) else Color.White
    val fg = if (darkMode) Color(0xFFF6F2FF) else Color(0xFF211A35)
    val muted = if (darkMode) Color(0xFFB8B5D0) else Color(0xFF655D78)
    val accent = Color(0xFF9B69F5)

    MaterialTheme(colorScheme = if (darkMode) darkColorScheme() else lightColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize(), color = bg) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).background(Color(0xFF30215F), CircleShape), contentAlignment = Alignment.Center) {
                        Text("🧚‍♀️", fontSize = 25.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("PORI AI", color = fg, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("তোমার ব্যক্তিগত AI সহকারী", color = muted, fontSize = 12.sp)
                    }
                    IconButton(onClick = { showSettings = !showSettings }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = fg)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().background(surface, RoundedCornerShape(14.dp)).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModeChip("Online", onlineMode, Modifier.weight(1f)) { onlineMode = true }
                    ModeChip("Offline", !onlineMode, Modifier.weight(1f)) { onlineMode = false }
                }
                if (showSettings) {
                    Card(Modifier.fillMaxWidth().padding(top = 10.dp), colors = CardDefaults.cardColors(containerColor = surface)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("সেটিংস", color = fg, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Dark theme", color = fg, modifier = Modifier.weight(1f))
                                Switch(checked = darkMode, onCheckedChange = { darkMode = it })
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("কণ্ঠ নির্বাচন", color = fg, fontWeight = FontWeight.SemiBold)
                            Text("যে ধরনের কণ্ঠ পছন্দ, সেটি বেছে নাও।", color = muted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = voiceType == "female", onClick = { voiceType = "female"; voiceChoice = "female_1"; voicePrefs.edit().putString("voice_type", "female").putString("voice_choice", "female_1").putFloat("voice_pitch", 1.20f).apply(); onVoicePitchChange(1.20f) }, label = { Text("Female") })
                                FilterChip(selected = voiceType == "male", onClick = { voiceType = "male"; voiceChoice = "male_1"; voicePrefs.edit().putString("voice_type", "male").putString("voice_choice", "male_1").putFloat("voice_pitch", 0.85f).apply(); onVoicePitchChange(0.85f) }, label = { Text("Male") })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                voicePresets.filter { it.first.startsWith(voiceType) }.forEach { preset ->
                                    FilterChip(
                                        selected = voiceChoice == preset.first,
                                        onClick = { voiceChoice = preset.first; voicePrefs.edit().putString("voice_choice", preset.first).putFloat("voice_pitch", preset.third).apply(); onVoicePitchChange(preset.third) },
                                        label = { Text(preset.second.substringAfter(" ")) }
                                    )
                                }
                            }
                            OutlinedButton(onClick = { onSpeak("হ্যালো! আমি পরী AI। তোমার কী কাজে সাহায্য করতে পারি?") }) {
                                Text("নির্বাচিত কণ্ঠ শুনে দেখো")
                            }
                            Text("এই বিকল্পগুলো ফোনের Text-to-Speech কণ্ঠের pitch পরিবর্তন করে। আসল কণ্ঠের ধরন ও ভাষার প্রাপ্যতা ফোনে ইনস্টল করা TTS voice-এর ওপর নির্ভর করে।", color = muted, fontSize = 11.sp)
                            TextButton(onClick = onLogout) { Text("সাইন আউট", color = fg) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(messages) { message ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
                            Column(Modifier.widthIn(max = 310.dp).background(if (message.fromUser) accent else surface, RoundedCornerShape(18.dp)).padding(13.dp)) {
                                Text(if (message.fromUser) "তুমি" else "🧚‍♀️ পরী", color = if (message.fromUser) Color.White else accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(message.text, color = if (message.fromUser) Color.White else fg)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().background(surface, RoundedCornerShape(24.dp)).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "পরীকে বলো কী করতে হবে")
                        }
                        try { speechLauncher.launch(intent) }
                        catch (_: Exception) { messages.add(ChatMessage("এই ফোনে Speech Recognition অ্যাপ পাওয়া যায়নি।", false)) }
                    }) { Icon(Icons.Default.Mic, contentDescription = "Voice input", tint = accent) }
                    BasicTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f).padding(horizontal = 8.dp), textStyle = androidx.compose.ui.text.TextStyle(color = fg, fontSize = 15.sp), decorationBox = { inner ->
                        Box { if (input.isEmpty()) Text("পরীকে কিছু বলো...", color = muted); inner() }
                    })
                    IconButton(
                        enabled = !thinking,
                        onClick = {
                            val question = input.trim()
                            if (question.isNotEmpty()) {
                                messages.add(ChatMessage(question, true))
                                input = ""
                                saveChatHistory()
                                if (!onlineMode) {
                                    val reply = "অফলাইন AI এখনো সংযুক্ত করা হয়নি। অনলাইন মোড চালু করে আবার চেষ্টা করো।"
                                    messages.add(ChatMessage(reply, false))
                                    saveChatHistory()
                                    onSpeak(reply)
                                } else {
                                    if (accessToken.isBlank()) {
                                        val reply = "Gmail লগইন আপাতত বন্ধ আছে। তাই অনলাইন AI চ্যাট এখন ব্যবহার করা যাচ্ছে না। অন্য অ্যাপের ফিচারগুলো পরীক্ষা করতে পারো।"
                                        messages.add(ChatMessage(reply, false))
                                        saveChatHistory()
                                        onSpeak(reply)
                                    } else {
                                        thinking = true
                                        scope.launch {
                                            try {
                                                val history = messages.takeLast(20).map {
                                                    (if (it.fromUser) "user" else "assistant") to it.text
                                                }
                                                val reply = PoriAiClient.sendMessage(accessToken, history)
                                                messages.add(ChatMessage(reply, false))
                                                saveChatHistory()
                                                onSpeak(reply)
                                            } catch (error: Exception) {
                                                val reply = "AI-তে সংযোগ করা যায়নি: ${error.message ?: "আবার চেষ্টা করো।"}"
                                                messages.add(ChatMessage(reply, false))
                                                saveChatHistory()
                                            } finally {
                                                thinking = false
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    ) { Icon(Icons.Default.Send, contentDescription = "Send", tint = accent) }
                }
                if (thinking) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("পরী ভাবছে...", color = muted, fontSize = 11.sp) }
                Spacer(Modifier.height(6.dp))
                Text(if (onlineMode) "অনলাইন AI • সার্ভার সংযোগ প্রয়োজন" else "অফলাইন AI এখনো উপলব্ধ নয়", color = muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier = modifier, color = if (selected) Color(0xFF9B69F5) else Color.Transparent, shape = RoundedCornerShape(10.dp), onClick = onClick) {
        Text(label, modifier = Modifier.padding(vertical = 10.dp), color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
