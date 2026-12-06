package com.poriai.app

import android.content.Intent
import android.media.MediaPlayer
import java.io.File
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import io.github.sceneview.SceneView
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.math.Rotation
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
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class ChatMessage(val text: String, val fromUser: Boolean)

@Composable
private fun PoriFairyAnimation() {
    val motion = rememberInfiniteTransition(label = "pori_fairy_motion")
    val floatY by motion.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "fairy_float"
    )
    val wingAngle by motion.animateFloat(
        initialValue = -9f,
        targetValue = 9f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "fairy_wings"
    )
    val sparkle by motion.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "fairy_sparkle"
    )
    Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
        Text("🧚‍♀️", fontSize = 31.sp, modifier = Modifier.graphicsLayer {
            translationY = floatY
            scaleX = 1f + (wingAngle / 180f)
            scaleY = 1f - (wingAngle / 260f)
        })
        Text("✦", color = Color(0xFFFFD76A), fontSize = 15.sp, modifier = Modifier.align(Alignment.TopEnd).graphicsLayer {
            alpha = sparkle
            rotationZ = wingAngle * 2f
        })
        Text("✧", color = Color(0xFFB9A0FF), fontSize = 13.sp, modifier = Modifier.align(Alignment.BottomStart).graphicsLayer {
            alpha = 1f - sparkle / 2f
            rotationZ = -wingAngle * 2f
        })
    }
}

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var voicePitch: Float = 1.25f
    private var voiceRate: Float = 1.0f
    private var selectedTtsVoiceName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val speechState = mutableStateOf(false)
        val installedVoices = mutableStateOf(emptyList<String>())
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setLanguage(Locale("bn", "BD"))
                tts?.setPitch(voicePitch)
                installedVoices.value = tts?.voices
                    ?.filter { it.locale.language == "bn" || it.locale.language == "en" }
                    ?.map { it.name }?.distinct()?.sorted().orEmpty()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        runOnUiThread { speechState.value = true }
                    }
                    override fun onDone(utteranceId: String?) {
                        runOnUiThread { speechState.value = false }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        runOnUiThread { speechState.value = false }
                    }
                })
            }
        }
        setContent {
            PoriRoot(
                isSpeaking = speechState.value,
                installedVoices = installedVoices.value,
                onVoiceChange = { name ->
                    selectedTtsVoiceName = name
                    tts?.voices?.firstOrNull { it.name == name }?.let { tts?.voice = it }
                },
                onSpeak = { speak(it) },
                onVoicePitchChange = { voicePitch = it; tts?.setPitch(it) },
                onVoiceRateChange = { voiceRate = it; tts?.setSpeechRate(it) }
            )
        }
    }

    private fun speak(text: String) {
        val engine = tts ?: return
        if (!ttsReady || text.isBlank()) return
        val containsBangla = text.any { it.code in 0x0980..0x09FF }
        val requestedLocale = if (containsBangla) Locale("bn", "BD") else Locale.US
        val languageResult = engine.setLanguage(requestedLocale)
        if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
            languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.getDefault())
        }
        selectedTtsVoiceName?.let { name ->
            engine.voices?.firstOrNull { it.name == name }?.let { engine.voice = it }
        }
        engine.setPitch(voicePitch)
        engine.setSpeechRate(voiceRate)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pori_reply_${System.currentTimeMillis()}")
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun PoriHeroFairy(isSpeaking: Boolean) {
    val motion = rememberInfiniteTransition(label = "hero_fairy_3d")
    val floatY by motion.animateFloat(
        -5f, 5f,
        infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hero_float"
    )
    val glow by motion.animateFloat(
        0.35f, 0.9f,
        infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "hero_glow"
    )
    val bodySway by motion.animateFloat(
        -4f, 4f,
        infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hero_body_sway"
    )
    val orbit by motion.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(9000, easing = androidx.compose.animation.core.LinearEasing), RepeatMode.Restart),
        label = "hero_orbit"
    )

    Box(
        Modifier.fillMaxWidth().height(270.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF030B19)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(218.dp).graphicsLayer { alpha = glow }
                .background(Color(0xFF075A68).copy(alpha = 0.24f), CircleShape)
        )
        // The character is a real rigged GLB rendered by Google Filament through SceneView.
        // It is fetched from the model author's stable asset URL and cached by SceneView.
        SceneView(
            modifier = Modifier.fillMaxSize().graphicsLayer { translationY = floatY * 3.5f },
            cameraManipulator = null
        ) {
            val fairy = rememberModelInstance(
                modelLoader,
                "https://assets.stoicsoft.com/1designtool/3d/models/fairy/7e834fc8b0/model.glb"
            )
            fairy?.let { instance ->
                ModelNode(
                    modelInstance = instance,
                    scaleToUnits = 1.15f,
                    rotation = Rotation(z = bodySway * if (isSpeaking) 2.2f else 1f),
                    autoAnimate = false
                )
            }
        }
        if (isSpeaking) {
            Text(
                "◖ )))",
                color = Color(0xFF8CFFF4),
                fontSize = 18.sp,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 26.dp)
                    .graphicsLayer { alpha = glow; rotationZ = bodySway }
            )
        }
        Text(
            "✦",
            color = Color(0xFF8CFFF4),
            fontSize = 23.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(34.dp)
                .graphicsLayer { alpha = glow; rotationZ = orbit }
        )
        Text(
            "✧",
            color = Color(0xFFB59BFF),
            fontSize = 21.sp,
            modifier = Modifier.align(Alignment.BottomStart)
                .padding(start = 42.dp, bottom = 60.dp)
                .graphicsLayer { alpha = 1f - glow / 2f; rotationZ = -orbit }
        )
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PORI IS HERE", color = Color(0xFFB7FFF8), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("তোমার কথা শুনতে প্রস্তুত", color = Color(0xFFB5C8D2), fontSize = 10.sp)
        }
    }
}

@Composable
fun PoriApp(isSpeaking: Boolean, installedVoices: List<String>, onVoiceChange: (String) -> Unit, onSpeak: (String) -> Unit, onVoicePitchChange: (Float) -> Unit, onVoiceRateChange: (Float) -> Unit, accessToken: String, accountEmail: String) {
    val context = LocalContext.current
    val voicePrefs = remember { context.getSharedPreferences("pori_voice_settings", android.content.Context.MODE_PRIVATE) }
    var darkMode by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var selectedPanel by remember { mutableStateOf("home") }
    var thinking by remember { mutableStateOf(false) }
    var personalMemory by remember(accountEmail) { mutableStateOf(PoriMemoryStore.load(context, accountEmail)) }
    var memorySavedNotice by remember { mutableStateOf(false) }
    var memorySaveError by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var cloudSpeaking by remember { mutableStateOf(false) }
    var audioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            audioPlayer?.runCatching { stop() }
            audioPlayer?.release()
            audioPlayer = null
        }
    }
    var voiceType by remember { mutableStateOf(voicePrefs.getString("voice_type", "female") ?: "female") }
    var voiceAge by remember { mutableStateOf(voicePrefs.getString("voice_age", "young") ?: "young") }
    var selectedTtsVoice by remember { mutableStateOf(voicePrefs.getString("tts_voice", "") ?: "") }
    var voiceMenuExpanded by remember { mutableStateOf(false) }
    val ageProfiles = listOf(
        Triple("child", "শিশু", 1.48f to 1.10f),
        Triple("teen", "কিশোর", 1.34f to 1.05f),
        Triple("young", "তরুণ", 1.20f to 1.00f),
        Triple("adult", "প্রাপ্তবয়স্ক", 1.08f to 0.96f),
        Triple("senior", "বয়স্ক", 0.98f to 0.90f)
    )
    fun speakReply(text: String) {
        if (text.isBlank()) return
        scope.launch {
            var tempFile: File? = null
            try {
                audioPlayer?.runCatching { stop() }
                audioPlayer?.release()
                audioPlayer = null
                cloudSpeaking = true
                val audio = PoriTtsClient.synthesize(
                    accessToken = accessToken,
                    text = text,
                    gender = voiceType,
                    age = voiceAge
                )
                tempFile = File(context.cacheDir, "pori-tts-${System.currentTimeMillis()}.mp3")
                withContext(Dispatchers.IO) { tempFile!!.writeBytes(audio) }
                val player = MediaPlayer()
                audioPlayer = player
                player.setDataSource(tempFile!!.absolutePath)
                val playbackFile = tempFile!!
                player.setOnPreparedListener { media ->
                    media.start()
                    cloudSpeaking = true
                }
                player.setOnCompletionListener { media ->
                    media.release()
                    playbackFile.delete()
                    if (audioPlayer === media) audioPlayer = null
                    cloudSpeaking = false
                }
                player.setOnErrorListener { media, _, _ ->
                    media.release()
                    playbackFile.delete()
                    if (audioPlayer === media) audioPlayer = null
                    cloudSpeaking = false
                    onSpeak(text)
                    true
                }
                player.prepareAsync()
            } catch (_: Exception) {
                tempFile?.delete()
                cloudSpeaking = false
                onSpeak(text)
            }
        }
    }
    fun applyVoiceProfile(age: String, gender: String) {
        val profile = ageProfiles.firstOrNull { it.first == age } ?: ageProfiles[2]
        val pitch = if (gender == "female") profile.third.first else profile.third.first * 0.72f
        val rate = profile.third.second
        voiceAge = profile.first
        voicePrefs.edit().putString("voice_type", gender).putString("voice_age", age)
            .putFloat("voice_pitch", pitch).putFloat("voice_rate", rate).apply()
        onVoicePitchChange(pitch)
        onVoiceRateChange(rate)
    }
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
    LaunchedEffect(accessToken) {
        try {
            val remoteMemory = PoriAiClient.loadMemory(accessToken)
            if (remoteMemory.isNotBlank()) {
                personalMemory = remoteMemory
                PoriMemoryStore.save(context, accountEmail, remoteMemory)
            } else if (personalMemory.isNotBlank()) {
                val synced = PoriAiClient.saveMemory(accessToken, personalMemory)
                personalMemory = synced
                PoriMemoryStore.save(context, accountEmail, synced)
            }
        } catch (_: Exception) {
            // Keep the encrypted device copy available if the network is temporarily unavailable.
        }
    }
    LaunchedEffect(Unit) {
        onVoicePitchChange(voicePrefs.getFloat("voice_pitch", 1.20f))
        onVoiceRateChange(voicePrefs.getFloat("voice_rate", 1.0f))
    }
    LaunchedEffect(installedVoices, selectedTtsVoice) {
        if (selectedTtsVoice.isNotBlank() && selectedTtsVoice in installedVoices) {
            onVoiceChange(selectedTtsVoice)
        }
    }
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
                    Box(Modifier.size(42.dp).background(Color(0xFF062D38), CircleShape), contentAlignment = Alignment.Center) {
                        Text("✦", color = Color(0xFF75FFF0), fontSize = 25.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("PORI AI", color = Color(0xFFB7FFF8), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text("তোমার ব্যক্তিগত AI সঙ্গী", color = muted, fontSize = 11.sp)
                    }
                    Text("● ONLINE", color = Color(0xFF63E9C0), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedPanel == "memory", onClick = { selectedPanel = "memory" }, label = { Text("🧠 Memory", fontSize = 10.sp) })
                    FilterChip(selected = selectedPanel == "skills", onClick = { selectedPanel = "skills" }, label = { Text("▣ Skills", fontSize = 10.sp) })
                    FilterChip(selected = selectedPanel == "character", onClick = { selectedPanel = "character" }, label = { Text("♡ Character", fontSize = 10.sp) })
                    FilterChip(selected = selectedPanel == "settings", onClick = { selectedPanel = "settings" }, label = { Text("⚙ Settings", fontSize = 10.sp) })
                }
                Spacer(Modifier.height(8.dp))
                PoriHeroFairy(isSpeaking || cloudSpeaking)
                Spacer(Modifier.height(8.dp))
                if (selectedPanel == "skills") {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("PORI SKILLS", color = Color(0xFF75FFF0), fontWeight = FontWeight.Bold)
                            Text("চ্যাট, ভয়েস ইনপুট, কণ্ঠে উত্তর এবং ব্যক্তিগত মেমোরি এখন ব্যবহার করা যায়।", color = fg, fontSize = 12.sp)
                            Text("নতুন দক্ষতা ধাপে ধাপে যুক্ত হবে।", color = muted, fontSize = 10.sp)
                        }
                    }
                }
                if (selectedPanel == "character") {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("পরীর কণ্ঠ ও চরিত্র", color = Color(0xFF75FFF0), fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = voiceType == "female", onClick = { voiceType = "female"; applyVoiceProfile(voiceAge, "female") }, label = { Text("নারী কণ্ঠ") })
                                FilterChip(selected = voiceType == "male", onClick = { voiceType = "male"; applyVoiceProfile(voiceAge, "male") }, label = { Text("পুরুষ কণ্ঠ") })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                ageProfiles.forEach { profile ->
                                    FilterChip(selected = voiceAge == profile.first, onClick = { applyVoiceProfile(profile.first, voiceType) }, label = { Text(profile.second, fontSize = 9.sp) })
                                }
                            }
                            Text("নির্বাচিত কণ্ঠ শুনে দেখার জন্য নিচের সেটিংসে যান।", color = muted, fontSize = 10.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (selectedPanel == "settings" || selectedPanel == "memory") {
                    Card(Modifier.fillMaxWidth().padding(top = 10.dp), colors = CardDefaults.cardColors(containerColor = surface)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("সেটিংস", color = fg, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("স্থায়ী ব্যক্তিগত মেমোরি", color = fg, fontWeight = FontWeight.SemiBold)
                            Text("মেমোরি ফোনে এনক্রিপ্ট করে রাখা হয় এবং তোমার PORI অ্যাকাউন্টে সিঙ্ক হয়।", color = muted, fontSize = 11.sp)
                            BasicTextField(
                                value = personalMemory,
                                onValueChange = { personalMemory = it.take(4000); memorySavedNotice = false },
                                modifier = Modifier.fillMaxWidth().background(bg, RoundedCornerShape(12.dp)).padding(10.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(color = fg, fontSize = 13.sp),
                                minLines = 3,
                                maxLines = 6,
                                decorationBox = { inner ->
                                    Box {
                                        if (personalMemory.isEmpty()) Text("এখানে পছন্দ, তথ্য বা নির্দেশনা লিখে রাখো…", color = muted, fontSize = 13.sp)
                                        inner()
                                    }
                                }
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(onClick = {
                                    val value = personalMemory.trim().take(4000)
                                    personalMemory = value
                                    PoriMemoryStore.save(context, accountEmail, value)
                                    memorySavedNotice = false
                                    memorySaveError = ""
                                    scope.launch {
                                        try {
                                            personalMemory = PoriAiClient.saveMemory(accessToken, value)
                                            PoriMemoryStore.save(context, accountEmail, personalMemory)
                                            memorySavedNotice = true
                                        } catch (_: Exception) {
                                            memorySaveError = "ফোনে সংরক্ষিত; সার্ভারে সিঙ্ক হয়নি"
                                        }
                                    }
                                }) { Text("মেমোরি সংরক্ষণ") }
                                if (memorySavedNotice) Text("সিঙ্ক হয়েছে ✓", color = Color(0xFF6BCB8B), fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp))
                            }
                            if (memorySaveError.isNotBlank()) Text(memorySaveError, color = Color(0xFFE5A45C), fontSize = 11.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Dark theme", color = fg, modifier = Modifier.weight(1f))
                                Switch(checked = darkMode, onCheckedChange = { darkMode = it })
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("ফোনের ইনস্টল করা কণ্ঠ", color = fg, fontWeight = FontWeight.SemiBold)
                            if (installedVoices.isNotEmpty()) {
                                Box {
                                    OutlinedButton(onClick = { voiceMenuExpanded = true }) {
                                        Text(selectedTtsVoice.ifBlank { "কণ্ঠ বেছে নাও" })
                                    }
                                    DropdownMenu(
                                        expanded = voiceMenuExpanded,
                                        onDismissRequest = { voiceMenuExpanded = false }
                                    ) {
                                        installedVoices.forEach { voiceName ->
                                            DropdownMenuItem(
                                                text = { Text(voiceName) },
                                                onClick = {
                                                    selectedTtsVoice = voiceName
                                                    voicePrefs.edit().putString("tts_voice", voiceName).apply()
                                                    onVoiceChange(voiceName)
                                                    voiceMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text("এই ফোনে আলাদা বাংলা/ইংরেজি TTS voice তালিকা পাওয়া যায়নি। ফোনের Text-to-Speech সেটিংসে voice ইনস্টল করলে এখানে দেখাবে।", color = muted, fontSize = 11.sp)
                            }
                            Text("Neural TTS কণ্ঠ", color = fg, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (voiceType == "female") "বাংলা: Nabanita (নারী) • English: Jenny (নারী)"
                                else "বাংলা: Pradeep (পুরুষ) • English: Guy (পুরুষ)",
                                color = Color(0xFF75FFF0), fontSize = 11.sp
                            )
                            Text("PORI Neural TTS চালু থাকলে নির্বাচিত নারী/পুরুষ কণ্ঠে বাংলা ও ইংরেজি শোনাবে। নেটওয়ার্ক বা TTS সার্ভিস না থাকলে ফোনের voice-এ fallback হবে।",
                                color = muted, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = voiceType == "female", onClick = { voiceType = "female"; applyVoiceProfile(voiceAge, "female") }, label = { Text("নারী কণ্ঠ") })
                                FilterChip(selected = voiceType == "male", onClick = { voiceType = "male"; applyVoiceProfile(voiceAge, "male") }, label = { Text("পুরুষ কণ্ঠ") })
                            }
                            Text("কণ্ঠের বয়সের ধরন", color = fg, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                ageProfiles.forEach { profile ->
                                    FilterChip(
                                        selected = voiceAge == profile.first,
                                        onClick = { applyVoiceProfile(profile.first, voiceType) },
                                        label = { Text(profile.second, fontSize = 10.sp) }
                                    )
                                }
                            }
                            OutlinedButton(onClick = { speakReply("হ্যালো! আমি পরী AI। তোমার কী কাজে সাহায্য করতে পারি?") }) {
                                Text("নির্বাচিত কণ্ঠ শুনে দেখো")
                            }
                            Text("শিশু/কিশোর/তরুণ/প্রাপ্তবয়স্ক/বয়স্ক প্রোফাইল Neural voice-এর pitch ও গতি সামঞ্জস্য করে; এগুলো আলাদা প্রশিক্ষিত বয়সের কণ্ঠ নয়।", color = muted, fontSize = 11.sp)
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
                                if (!message.fromUser) {
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { speakReply(message.text) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.VolumeUp,
                                                contentDescription = "Replay voice",
                                                tint = accent
                                            )
                                        }
                                        Text("আবার শুনুন", color = muted, fontSize = 11.sp)
                                    }
                                }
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
                                input = ""
                                val rememberPrefix = listOf("মনে রাখো ", "মনে রাখবে ", "remember that ", "remember: ")
                                    .firstOrNull { question.startsWith(it, ignoreCase = true) }
                                if (rememberPrefix != null) {
                                    val note = question.substring(rememberPrefix.length).trim()
                                    if (note.isNotEmpty()) {
                                        val existing = personalMemory.lines().filter { it.isNotBlank() }
                                        if (existing.none { it.equals(note, ignoreCase = true) }) {
                                            personalMemory = (existing + note).joinToString("\n").take(4000)
                                            PoriMemoryStore.save(context, accountEmail, personalMemory)
                                            scope.launch {
                                                try {
                                                    PoriAiClient.saveMemory(accessToken, personalMemory)
                                                } catch (_: Exception) {
                                                    memorySaveError = "মেমোরি ফোনে আছে; সার্ভার সিঙ্কের জন্য ইন্টারনেট লাগবে"
                                                }
                                            }
                                        }
                                        messages.add(ChatMessage(question, true))
                                        messages.add(ChatMessage("মনে রাখলাম। এই তথ্যটি তোমার ব্যক্তিগত মেমোরিতে সংরক্ষণ করেছি। 🧚‍♀️", false))
                                        saveChatHistory()
                                    } else {
                                        messages.add(ChatMessage("কী মনে রাখতে হবে, সেটি লিখে পাঠাও।", false))
                                    }
                                } else {
                                    messages.add(ChatMessage(question, true))
                                    saveChatHistory()
                                    thinking = true
                                    scope.launch {
                                        try {
                                            val history = messages.takeLast(20).map {
                                                (if (it.fromUser) "user" else "assistant") to it.text
                                            }
                                            val reply = PoriAiClient.sendMessage(accessToken, history, personalMemory)
                                        messages.add(ChatMessage(reply, false))
                                        saveChatHistory()
                                        speakReply(reply)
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
                    ) { Icon(Icons.Default.Send, contentDescription = "Send", tint = accent) }
                }
                if (thinking) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("পরী ভাবছে...", color = muted, fontSize = 11.sp) }
                Spacer(Modifier.height(6.dp))
                Text("অনলাইন AI • ইন্টারনেট সংযোগ প্রয়োজন", color = muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

