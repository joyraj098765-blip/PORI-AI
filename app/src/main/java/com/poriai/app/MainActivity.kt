package com.poriai.app

import android.Manifest
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

private data class ChatMessage(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var mouthOpen by mutableFloatStateOf(0f)
    private var speechRecognizer: SpeechRecognizer? = null
    private var speechStateListener: ((Boolean) -> Unit)? = null
    private var speechNetworkCallback: ConnectivityManager.NetworkCallback? = null

    internal fun startSpeechRecognition(
        onResult: (String) -> Unit,
        onState: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!PoriNetworkGate.isOnline(this)) {
            onState(false)
            onError("ইন্টারনেট নেই — মাইক্রোফোন বন্ধ রাখা হয়েছে।")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            onState(false)
            onError("এই ফোনে Speech Recognition সুবিধা নেই।")
            return
        }
        stopSpeechRecognition(onState)
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer = recognizer
        speechStateListener = onState
        val errorCallback = onError
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { onState(true) }
            override fun onBeginningOfSpeech() { onState(true) }
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { onState(false) }
            override fun onError(error: Int) {
                releaseSpeechRecognizer()
                onState(false)
                if (PoriNetworkGate.isOnline(this@MainActivity)) {
                    val reason = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "কথা স্পষ্টভাবে বোঝা যায়নি। একটু কাছে থেকে আবার বলো।"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "কোনো কথা শোনা যায়নি। মাইক্রোফোন চালু রেখে আবার বলো।"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "ভয়েস সার্ভিসে সংযোগ হচ্ছে না। ইন্টারনেট পরীক্ষা করে আবার চেষ্টা করো।"
                        SpeechRecognizer.ERROR_AUDIO ->
                            "মাইক্রোফোনে সমস্যা হয়েছে। অন্য অ্যাপ মাইক্রোফোন ব্যবহার করছে কি না দেখো।"
                        else -> "ভয়েস শনাক্ত করা যায়নি (কোড $error)। আবার চেষ্টা করো।"
                    }
                    errorCallback(reason)
                } else {
                    errorCallback("ইন্টারনেট বিচ্ছিন্ন — মাইক্রোফোন বন্ধ করা হয়েছে।")
                }
            }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                releaseSpeechRecognizer()
                onState(false)
                if (spoken.isNotBlank()) onResult(spoken)
            }
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        runCatching { recognizer.startListening(intent) }.onFailure {
            releaseSpeechRecognizer()
            onState(false)
            onError("ভয়েস ইনপুট চালু করা যায়নি: ${it.message}")
        }
    }

    internal fun stopSpeechRecognition(onState: ((Boolean) -> Unit)? = null) {
        val current = speechRecognizer
        speechRecognizer = null
        runCatching { current?.cancel() }
        runCatching { current?.destroy() }
        (onState ?: speechStateListener)?.invoke(false)
        speechStateListener = null
    }

    private fun releaseSpeechRecognizer() {
        val current = speechRecognizer
        speechRecognizer = null
        runCatching { current?.destroy() }
        speechStateListener = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val connectivity = getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                runOnUiThread { stopSpeechRecognition() }
            }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (!validated) runOnUiThread { stopSpeechRecognition() }
            }
        }
        speechNetworkCallback = callback
        runCatching { connectivity.registerDefaultNetworkCallback(callback) }
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("bn", "BD")
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        runOnUiThread { mouthOpen = 0.22f }
                    }
                    override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                        val spokenChunk = tts?.let { engine ->
                            runCatching {
                                // TTS range callbacks provide character offsets for the active utterance.
                                end - start
                            }.getOrDefault(1)
                        } ?: 1
                        runOnUiThread {
                            mouthOpen = (0.18f + spokenChunk * 0.055f).coerceIn(0.18f, 0.82f)
                        }
                    }
                    override fun onDone(utteranceId: String?) {
                        runOnUiThread { mouthOpen = 0f }
                    }
                    @Deprecated("Deprecated by Android")
                    override fun onError(utteranceId: String?) {
                        runOnUiThread { mouthOpen = 0f }
                    }
                })
            }
        }
        setContent { PoriApp(onSpeak = { speak(it) }, mouthOpen = mouthOpen) }
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pori_reply")
    }

    override fun onDestroy() {
        stopSpeechRecognition()
        speechNetworkCallback?.let { callback ->
            runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(callback) }
        }
        speechNetworkCallback = null
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun PoriApp(onSpeak: (String) -> Unit, mouthOpen: Float) {
    var darkMode by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var activePanel by remember { mutableStateOf("CHAT") }
    var isLoading by remember { mutableStateOf(false) }
    var streamingReply by remember { mutableStateOf("") }
    var autoSendVoice by remember { mutableStateOf(false) }
    var avatarState by remember { mutableStateOf(PoriAvatarState.IDLE) }
    val context = LocalContext.current
    val settingsStore = remember { PoriSettingsStore(context) }
    val autonomousSessionStore = remember { PoriAgentSessionStore(context) }
    val companionStore = remember { PoriCompanionStore(context) }
    var companionSettings by remember { mutableStateOf(companionStore.load()) }
    var emotionCheckRequested by remember { mutableStateOf(false) }
    var liveVoiceStatus by remember { mutableStateOf("লাইভ ভয়েস বন্ধ") }
    var liveVoiceActive by remember { mutableStateOf(false) }
    fun startLiveVoiceService() {
        if (!PoriNetworkGate.isOnline(context)) {
            liveVoiceActive = false
            liveVoiceStatus = "ইন্টারনেট নেই — নিরাপত্তার জন্য মাইক্রোফোন বন্ধ"
            avatarState = PoriAvatarState.IDLE
            return
        }
        val key = settingsStore.load().apiKey
        if (key.isBlank()) {
            liveVoiceStatus = "আগে Settings-এ Gemini API Key সেভ করো"
            return
        }
        runCatching {
            val serviceIntent = Intent(context, PoriLiveVoiceService::class.java)
                .setAction(PoriLiveVoiceService.ACTION_START)
                .putExtra(PoriLiveVoiceService.EXTRA_API_KEY, key)
            ContextCompat.startForegroundService(context, serviceIntent)
            liveVoiceActive = true
            liveVoiceStatus = "লাইভ ভয়েস চালু — অন্য অ্যাপেও চলবে"
        }.onFailure {
            liveVoiceActive = false
            liveVoiceStatus = "লাইভ ভয়েস চালু করা যায়নি: ${it.message}"
        }
    }
    fun stopLiveVoiceService() {
        context.startService(Intent(context, PoriLiveVoiceService::class.java).setAction(PoriLiveVoiceService.ACTION_STOP))
        liveVoiceActive = false
        liveVoiceStatus = "লাইভ সেশন বন্ধ"
        avatarState = PoriAvatarState.IDLE
    }
    val liveMicPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startLiveVoiceService()
        else liveVoiceStatus = "মাইক্রোফোনের অনুমতি দরকার"
    }
    val chatStore = remember { PoriChatStore(context) }
    val memoryStore = remember { PoriMemoryStore(context) }
    val notesStore = remember { PoriNotesStore(context) }
    val goalStore = remember { PoriGoalStore(context) }
    var noteDraft by remember { mutableStateOf("") }
    var notesRevision by remember { mutableIntStateOf(0) }
    var memoryDraft by remember { mutableStateOf("") }
    var memoryRevision by remember { mutableIntStateOf(0) }
    var agentMode by remember { mutableStateOf(false) }
    var autonomousMode by remember { mutableStateOf(false) }
    var pendingAgentAction by remember { mutableStateOf<PoriPendingAgentAction?>(null) }
    var activeBrainModuleIds by remember { mutableStateOf(setOf<Int>()) }
    var voiceOutputEnabled by remember { mutableStateOf(true) }
    val messages = remember {
        mutableStateListOf<ChatMessage>().apply {
            addAll(chatStore.load().map { ChatMessage(it.text, it.fromUser) })
            if (isEmpty()) {
                add(ChatMessage("হ্যালো! আমি PORI AI। কীভাবে সাহায্য করতে পারি?", false))
            }
        }
    }

    LaunchedEffect(messages.size) {
        chatStore.save(messages.map { StoredChatMessage(it.text, it.fromUser) })
    }
    var provider by remember { mutableStateOf(PoriProvider.GEMINI) }
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("gemini-3.5-flash-lite") }
    var baseUrl by remember { mutableStateOf("https://generativelanguage.googleapis.com/v1beta") }
    var agentWorkerUrl by remember { mutableStateOf("") }
    var agentWorkerToken by remember { mutableStateOf("") }
    var settingsLoaded by remember { mutableStateOf(false) }
    var connectionTestStatus by remember { mutableStateOf("") }
    var isTestingConnection by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val saved = settingsStore.load()
        provider = saved.provider
        apiKey = saved.apiKey
        model = saved.model
        baseUrl = saved.baseUrl
        agentWorkerUrl = saved.agentWorkerUrl
        agentWorkerToken = saved.agentWorkerToken
        settingsLoaded = true
    }

    fun beginSpeechRecognition() {
        val host = context as? MainActivity
        if (host == null) {
            avatarState = PoriAvatarState.IDLE
            messages.add(ChatMessage("ভয়েস ইনপুট চালু করা যায়নি।", false))
            return
        }
        host.startSpeechRecognition(
            onResult = { spoken -> input = spoken; autoSendVoice = true },
            onState = { listening -> avatarState = if (listening) PoriAvatarState.LISTENING else PoriAvatarState.IDLE },
            onError = { message -> avatarState = PoriAvatarState.IDLE; messages.add(ChatMessage(message, false)) }
        )
    }
    val speechMicPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) beginSpeechRecognition()
        else messages.add(ChatMessage("ভয়েস ইনপুটের জন্য Microphone permission দরকার।", false))
    }

    val bg = if (darkMode) Color(0xFF030A18) else Color(0xFFF4FBFF)
    val surface = if (darkMode) Color(0xFF08182A) else Color.White
    val fg = if (darkMode) Color(0xFFEAFBFF) else Color(0xFF102638)
    val muted = if (darkMode) Color(0xFF9ABBCB) else Color(0xFF536E80)
    val accent = Color(0xFF00D9FF)

    fun saveSettings() {
        settingsStore.save(PoriSettings(provider, apiKey, model, baseUrl, agentWorkerUrl, agentWorkerToken))
        showSettings = false
        messages.add(ChatMessage("সেটিংস সেভ হয়েছে। এখন AI-এর সঙ্গে কথা বলতে পারো।", false))
    }

    fun sendMessage(messageOverride: String? = null) {
        val question = (messageOverride ?: input).trim()
        if (question.isEmpty() || isLoading) return
        if (question.startsWith("মনে রাখো:")) {
            if (!companionSettings.personalMemory) {
                messages.add(ChatMessage(question, true))
                messages.add(ChatMessage("Personal Memory বন্ধ আছে। Companion panel থেকে চালু করলে স্মৃতি সংরক্ষণ করা যাবে।", false))
                input = ""
                return
            }
            val saved = memoryStore.remember(question.substringAfter(":").trim())
            messages.add(ChatMessage(question, true))
            messages.add(ChatMessage(if (saved) "ঠিক আছে, এই তথ্যটি এই ফোনে মনে রাখলাম।" else "তথ্যটি ফাঁকা অথবা আগে থেকেই মনে রাখা আছে।", false))
            input = ""
            return
        }
        if (question.startsWith("ভুলে যাও:")) {
            val removed = memoryStore.forget(question.substringAfter(":").trim())
            messages.add(ChatMessage(question, true))
            messages.add(ChatMessage(if (removed) "তথ্যটি মুছে দিয়েছি।" else "এই তথ্যটি মেমোরিতে খুঁজে পেলাম না।", false))
            input = ""
            return
        }
        if (question == "সব স্মৃতি মুছে ফেলো") {
            memoryStore.clear()
            messages.add(ChatMessage(question, true))
            messages.add(ChatMessage("এই ফোনে সংরক্ষিত সব স্মৃতি মুছে দিয়েছি।", false))
            input = ""
            return
        }
        val localMathAnswer = PoriMathEngine.evaluate(question)
        if (localMathAnswer != null) {
            messages.add(ChatMessage(question, true))
            messages.add(ChatMessage(localMathAnswer, false))
            activeBrainModuleIds = setOf(1, 2, 32)
            input = ""
            return
        }
        messages.add(ChatMessage(question, true))
        input = ""
        streamingReply = ""
        isLoading = true
        avatarState = PoriAvatarState.THINKING
        scope.launch {
            try {
                val conversation = messages.map {
                    PoriChatMessage(if (it.fromUser) "user" else "assistant", it.text)
                }
                val brainRun = PoriIntelligenceRuntime.prepare(
                    question = question,
                    conversation = conversation,
                    memories = if (companionSettings.personalMemory) memoryStore.all() else emptyList(),
                    agentMode = agentMode,
                    goals = goalStore.all().filter { it.completedAt == null }.map { it.title },
                    companionStyle = if (companionSettings.affectionatePersonality) companionSettings.personality else "NEUTRAL"
                )
                activeBrainModuleIds = brainRun.activeModuleIds
                val currentSettings = settingsStore.load()
                val reply = if (agentMode && autonomousMode) {
                    if (currentSettings.agentWorkerUrl.isBlank() || currentSettings.agentWorkerToken.isBlank()) {
                        throw IllegalStateException("Antigravity ব্যবহার করতে Settings-এ Worker URL ও Access Token সেট করো।")
                    }
                    val previousSession = autonomousSessionStore.load()
                    var interaction = PoriAntigravityClient.start(
                        currentSettings.agentWorkerUrl,
                        currentSettings.agentWorkerToken,
                        question,
                        previousSession
                    )
                    if (interaction.interactionId.isBlank()) {
                        throw IllegalStateException("Antigravity Agent Interaction ID দেয়নি।")
                    }
                    messages.add(ChatMessage("Antigravity Agent দূরবর্তী নিরাপদ Sandbox-এ কাজ শুরু করেছে।", false))
                    var checks = 0
                    while (interaction.status == "in_progress" && checks < 120) {
                        kotlinx.coroutines.delay(5000)
                        interaction = PoriAntigravityClient.status(
                            currentSettings.agentWorkerUrl,
                            currentSettings.agentWorkerToken,
                            interaction.interactionId
                        )
                        checks++
                    }
                    if (interaction.status == "completed") {
                        val environmentId = interaction.environmentId
                        if (!environmentId.isNullOrBlank()) {
                            autonomousSessionStore.save(PoriAutonomousSession(interaction.interactionId, environmentId))
                        }
                        val output = interaction.outputText.ifBlank { "Antigravity Agent কাজ শেষ করেছে, তবে কোনো Text Output দেয়নি।" }
                        messages.add(ChatMessage(output, false))
                        output
                    } else if (interaction.status == "in_progress") {
                        messages.add(ChatMessage("Antigravity Agent এখনও কাজ করছে। Interaction ID: ${interaction.interactionId}। পরে আবার Agent Status পরীক্ষা করতে হবে।", false))
                        "Antigravity Agent কাজ চালিয়ে যাচ্ছে।"
                    } else {
                        throw IllegalStateException(interaction.error ?: "Antigravity Agent কাজ শেষ করেছে: ${interaction.status}")
                    }
                } else if (agentMode && currentSettings.agentWorkerUrl.isNotBlank()) {
                    val agentContext = conversation.dropLast(1).takeLast(12)
                        .joinToString("\n") { "${it.role}: ${it.text.take(1800)}" }
                    val route = PoriAgentWorkerClient.route(
                        currentSettings.agentWorkerUrl,
                        currentSettings.agentWorkerToken,
                        question,
                        agentContext
                    )
                    val action = PoriAgentWorkerClient.toPendingAction(route)
                    if (route.toolName != null && action == null) {
                        messages.add(ChatMessage("নিরাপত্তার কারণে অচেনা বা অসম্পূর্ণ টুল চালানো হয়নি। ${route.spokenResponse}", false))
                    } else {
                        if (action != null) pendingAgentAction = action
                        messages.add(ChatMessage(route.spokenResponse, false))
                    }
                    route.spokenResponse
                } else if (agentMode) {
                    PoriMultiAgentOrchestrator.execute(brainRun, currentSettings)
                } else {
                    PoriAiClient.chatStreaming(brainRun.promptMessages, currentSettings) { delta ->
                        streamingReply += delta
                    }
                }
                if (!(agentMode && currentSettings.agentWorkerUrl.isNotBlank())) {
                    messages.add(ChatMessage(reply, false))
                }
                streamingReply = ""
                if (voiceOutputEnabled) {
                    avatarState = PoriAvatarState.SPEAKING
                    onSpeak(reply)
                }
                avatarState = PoriAvatarState.IDLE
            } catch (error: Exception) {
                streamingReply = ""
                avatarState = PoriAvatarState.IDLE
                val message = error.message ?: "AI সার্ভিসে সংযোগ করা যায়নি।"
                messages.add(ChatMessage("দুঃখিত, $message", false))
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(autoSendVoice) {
        if (autoSendVoice) {
            autoSendVoice = false
            sendMessage()
        }
    }

    MaterialTheme(colorScheme = if (darkMode) darkColorScheme(primary = Color(0xFF00D9FF), secondary = Color(0xFF8A7CFF), tertiary = Color(0xFF4DFFD2), background = Color(0xFF030A18), surface = Color(0xFF08182A), onPrimary = Color(0xFF00131D), onSurface = Color(0xFFEAFBFF)) else lightColorScheme(primary = Color(0xFF007F9E), secondary = Color(0xFF6253C7), tertiary = Color(0xFF008C70)) ) {
        Surface(modifier = Modifier.fillMaxSize(), color = bg) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PORI AI", color = Color(0xFFE8FFFF), fontSize = 23.sp, fontWeight = FontWeight.Black)
                        Text("HOLOGRAPHIC INTELLIGENCE", color = Color(0xFF70DDE0), fontSize = 9.sp, letterSpacing = 2.sp)
                    }
                    Text("● ONLINE", color = Color(0xFF70F5D0), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { showSettings = !showSettings }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color(0xFF8AF7F0))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().height(228.dp).padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.width(94.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PoriNavTile("♡", "HEART", Color(0xFFFF8FCB), onClick = { activePanel = "COMPANION"; showSettings = false })
                        PoriNavTile("◉", "MEMORY", Color(0xFF55E8F0), onClick = { activePanel = "MEMORY"; showSettings = false })
                        PoriNavTile("▣", "SKILLS", Color(0xFF69F5B1), onClick = { activePanel = "SKILLS"; showSettings = false })
                        PoriNavTile("⚙", "SETTING", Color(0xFF8FCBFF), onClick = { showSettings = !showSettings; activePanel = "CHAT" })
                    }
                    PoriHologramVisual(
                        state = avatarState,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("• VISUAL HUB  " + avatarState.name, color = Color(0xFF70DDE0), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { activePanel = "GESTURE"; showSettings = false }) {
                            Text("GESTURE", color = Color(0xFF8AA9B9), fontSize = 9.sp)
                        }
                        TextButton(onClick = { activePanel = "VOICE"; showSettings = false }) {
                            Text("VOICE", color = Color(0xFF8AA9B9), fontSize = 9.sp)
                        }
                        TextButton(onClick = { activePanel = "NOTES"; showSettings = false }) {
                            Text("NOTES", color = Color(0xFF8AA9B9), fontSize = 9.sp)
                        }
                        TextButton(onClick = { activePanel = "AGENT"; showSettings = false }) {
                            Text("AGENT", color = Color(0xFF8AA9B9), fontSize = 9.sp)
                        }
                        TextButton(onClick = { activePanel = "REMINDER"; showSettings = false }) {
                            Text("REMIND", color = Color(0xFF8AA9B9), fontSize = 9.sp)
                        }
                        TextButton(onClick = { activePanel = "GOALS"; showSettings = false }) {
                            Text("GOALS", color = Color(0xFF8AA9B9), fontSize = 9.sp)
                        }
                        TextButton(onClick = { activePanel = "AWARENESS"; showSettings = false }) {
                            Text("AWARENESS", color = Color(0xFF8AA9B9), fontSize = 9.sp)
                        }
                        TextButton(onClick = { activePanel = "BRAIN"; showSettings = false }) {
                            Text("BRAIN", color = Color(0xFF65E6FF), fontSize = 9.sp)
                        }
                        TextButton(onClick = { activePanel = "HISTORY"; showSettings = false }) {
                            Text("HISTORY", color = Color(0xFF8AA9B9), fontSize = 9.sp)
                        }
                    }
                }

                if (!showSettings && activePanel != "CHAT") {
                    Card(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1725)), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(activePanel, color = Color(0xFF80F4EF), fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 1.sp)
                                TextButton(onClick = { activePanel = "CHAT" }) { Text("CLOSE", color = Color(0xFF80F4EF), fontSize = 10.sp) }
                            }
                            when (activePanel) {
                                "COMPANION" -> PoriCompanionPanel(
                                    settings = companionSettings,
                                    onSettingsChange = { updated -> companionSettings = updated; companionStore.save(updated) },
                                    onMoodCheck = { emotionCheckRequested = true; activePanel = "AWARENESS" },
                                    onCheckIn = {
                                        activePanel = "CHAT"
                                        sendMessage("আজ আমার খোঁজ নাও। আমার দিন কেমন যাচ্ছে জানতে চাও এবং মন দিয়ে কথা বলো।")
                                    },
                                    onOpenMemory = { activePanel = "MEMORY" }
                                )
                                "BRAIN" -> PoriBrainPanel(
                                    state = avatarState,
                                    isOnline = PoriNetworkGate.isOnline(context),
                                    memoryCount = memoryStore.all().size,
                                    activeModuleIds = activeBrainModuleIds,
                                    systemSnapshot = PoriSystemDiagnostics.read(context)
                                )
                                "MEMORY" -> {
                                    memoryRevision
                                    val savedMemories = memoryStore.all()
                                    Text("এই ডিভাইসে " + savedMemories.size + "টি স্মৃতি সংরক্ষিত", color = Color(0xFFDAE9F0), fontSize = 12.sp)
                                    OutlinedTextField(value = memoryDraft, onValueChange = { memoryDraft = it }, modifier = Modifier.fillMaxWidth(), label = { Text("যে তথ্য মনে রাখতে বলবে") }, singleLine = true)
                                    Button(onClick = { if (memoryStore.remember(memoryDraft)) { memoryDraft = ""; memoryRevision++ } }, enabled = memoryDraft.isNotBlank()) { Text("স্মৃতি সংরক্ষণ") }
                                    savedMemories.takeLast(8).reversed().forEach { memory ->
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text("• " + memory, color = Color(0xFFB6C8D2), fontSize = 11.sp, modifier = Modifier.weight(1f))
                                            TextButton(onClick = { memoryStore.forget(memory); memoryRevision++ }) { Text("মুছুন") }
                                        }
                                    }
                                    if (savedMemories.isEmpty()) Text("চ্যাটে ‘মনে রাখো: ...’ লিখে স্মৃতি যোগ করতে পারো।", color = Color(0xFFB6C8D2), fontSize = 11.sp)
                                    if (savedMemories.isNotEmpty()) TextButton(onClick = { memoryStore.clear(); memoryRevision++ }) { Text("সব স্মৃতি মুছুন", color = Color(0xFFFF8EAA), fontSize = 10.sp) }
                                }
                                "SKILLS" -> {
                                    listOf(
                                        "AI Chat — Gemini / OpenAI-compatible API",
                                        "Speech — Android speech recognition ও Bengali TTS",
                                        "Live Voice — Gemini Live audio session",
                                        "Memory — explicit local memory",
                                        "Notes / History — on-device storage",
                                        "Gesture — Camera + MediaPipe",
                                        "OCR — on-device ML Kit text recognition",
                                        "Android Skills — browser, dialer, SMS/email composer, Maps (confirmation required)"
                                    ).forEach { Text("• " + it, color = Color(0xFFB6C8D2), fontSize = 11.sp) }
                                    Divider(color = Color(0xFF29475A))
                                    PoriAndroidSkillsPanel()
                                }
                                "NOTES" -> {
                                    notesRevision
                                    Text("এই ডিভাইসে ব্যক্তিগত নোট", color = Color(0xFFDAE9F0), fontSize = 12.sp)
                                    OutlinedTextField(value = noteDraft, onValueChange = { noteDraft = it }, modifier = Modifier.fillMaxWidth(), label = { Text("নতুন নোট") }, minLines = 2)
                                    Button(onClick = { if (notesStore.add(noteDraft)) { noteDraft = ""; notesRevision++ } }, enabled = noteDraft.isNotBlank()) { Text("নোট সংরক্ষণ") }
                                    notesStore.all().takeLast(30).reversed().forEach { note ->
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(note, color = Color(0xFFB6C8D2), fontSize = 11.sp, modifier = Modifier.weight(1f))
                                            TextButton(onClick = { notesStore.remove(note); notesRevision++ }) { Text("মুছুন") }
                                        }
                                    }
                                    if (notesStore.all().isEmpty()) Text("এখনো কোনো নোট নেই।", color = Color(0xFFB6C8D2), fontSize = 11.sp)
                                }
                                "HISTORY" -> {
                                    Text("সাম্প্রতিক কথোপকথন: ${messages.size}", color = Color(0xFFDAE9F0), fontSize = 12.sp)
                                    Text("সর্বোচ্চ ৫০০টি মেসেজ এই ফোনে রাখা হয়।", color = Color(0xFFB6C8D2), fontSize = 11.sp)
                                    Button(onClick = { messages.clear(); chatStore.clear(); messages.add(ChatMessage("চ্যাট ইতিহাস পরিষ্কার করা হয়েছে।", false)) }) { Text("চ্যাট ইতিহাস মুছুন") }
                                }
                                "REMINDER" -> PoriReminderPanel()
                                "GOALS" -> PoriGoalPanel()
                                "AGENT" -> {
                                    Text("PORI Hybrid Autonomous Agent", color = Color(0xFFDAE9F0), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Standard Agent: Gemini Worker দিয়ে Android-এর অনুমোদিত Tool বেছে নেবে।",
                                        color = Color(0xFFB6C8D2), fontSize = 11.sp
                                    )
                                    Text("Antigravity Agent: Google Remote Linux Sandbox-এ কোড লিখবে, ফাইল তৈরি করবে, পরীক্ষা চালাবে ও ওয়েব গবেষণা করবে।", color = Color(0xFF9DB8C9), fontSize = 10.sp)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Agent Mode", color = Color(0xFFDAE9F0), fontSize = 12.sp)
                                        Switch(checked = agentMode, onCheckedChange = { agentMode = it })
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Antigravity Remote Agent", color = Color(0xFFDAE9F0), fontSize = 12.sp)
                                        Switch(checked = autonomousMode, onCheckedChange = {
                                            autonomousMode = it
                                            if (it) agentMode = true
                                        })
                                    }
                                    Text(
                                        if (autonomousMode) "চালু: এখন পাঠানো কাজ Remote Sandbox-এ সম্পাদিত হবে।" else "বন্ধ: স্বাভাবিক Gemini Tool Router ব্যবহার হবে।",
                                        color = if (autonomousMode) Color(0xFF70F5D0) else Color(0xFFB6C8D2), fontSize = 10.sp
                                    )
                                    Text("আগে Settings-এ Worker URL ও Access Token সেভ করো। Remote Agent-কে পাসওয়ার্ড, API Key বা গোপন Token দেবে না।", color = Color(0xFFFFC477), fontSize = 10.sp)
                                    val savedSession = autonomousSessionStore.load()
                                    if (savedSession != null) {
                                        Text("আগের Remote Workspace সংযুক্ত আছে। পরবর্তী Agent কাজ একই Workspace-এ চালিয়ে যাবে।", color = Color(0xFF9DB8C9), fontSize = 10.sp)
                                        TextButton(onClick = { autonomousSessionStore.clear() }) { Text("Remote Workspace ভুলে যাও", color = Color(0xFFFF8EAA)) }
                                    }
                                    Button(onClick = { agentMode = !agentMode }) { Text(if (agentMode) "Agent Mode বন্ধ" else "Agent Mode চালু") }
                                }
                                "AWARENESS" -> {
                                    PoriVisionPanel(analysisPrompt = if (emotionCheckRequested) "এই ছবিতে যদি মানুষের মুখ স্পষ্ট থাকে, শুধু দৃশ্যমান মুখের অভিব্যক্তি (যেমন হাসি/ভ্রু কুঁচকানো) নিরপেক্ষভাবে বর্ণনা করো। ব্যক্তির প্রকৃত অনুভূতি বা মানসিক অবস্থা নিশ্চিত করে বলবে না; সম্ভাব্য ব্যাখ্যা হিসেবে বলবে এবং ব্যবহারকারীকে নিজে কেমন অনুভব করছে জিজ্ঞেস করবে। মুখ না থাকলে তা জানাও।" else null) { image ->
                                        activePanel = "CHAT"
                                        isLoading = true
                                        scope.launch {
                                            try {
                                                val answer = PoriAiClient.analyzeImage(image, settingsStore.load(), if (emotionCheckRequested) "এই ছবিতে যদি মানুষের মুখ স্পষ্ট থাকে, শুধু দৃশ্যমান মুখের অভিব্যক্তি (যেমন হাসি/ভ্রু কুঁচকানো) নিরপেক্ষভাবে বর্ণনা করো। ব্যক্তির প্রকৃত অনুভূতি বা মানসিক অবস্থা নিশ্চিত করে বলবে না; সম্ভাব্য ব্যাখ্যা হিসেবে বলবে এবং ব্যবহারকারীকে নিজে কেমন অনুভব করছে জিজ্ঞেস করবে। মুখ না থাকলে তা জানাও।" else null)
                                                activeBrainModuleIds = if (emotionCheckRequested) setOf(11, 23, 34) else setOf(11, 34)
                                                emotionCheckRequested = false
                                                messages.add(ChatMessage("ছবি বিশ্লেষণ: $answer", false))
                                            } catch (error: Exception) {
                                                messages.add(ChatMessage("ছবি বিশ্লেষণ করা যায়নি: ${error.message}", false))
                                            } finally {
                                                emotionCheckRequested = false
                                                isLoading = false
                                            }
                                        }
                                    }
                                    TextButton(onClick = { activePanel = "GESTURE" }) { Text("Gesture Camera খুলুন") }
                                }
                                "GESTURE" -> PoriGesturePanel { gesture ->
                                    when (gesture) {
                                        "Thumb_Up" -> { voiceOutputEnabled = true; liveVoiceStatus = "Gesture: Voice output ON" }
                                        "Closed_Fist" -> { voiceOutputEnabled = false; liveVoiceStatus = "Gesture: Voice output OFF" }
                                        "Open_Palm" -> {
                                            if (liveVoiceActive) {
                                                stopLiveVoiceService()
                                                liveVoiceStatus = "Gesture: Live voice stopped"
                                            }
                                        }
                                        "Victory" -> activePanel = "CHAT"
                                    }
                                }
                                "VOICE" -> {
                                    Text("GEMINI LIVE • BIDIRECTIONAL AUDIO", color = Color(0xFFDAE9F0), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(liveVoiceStatus, color = Color(0xFF78F3EC), fontSize = 12.sp)
                                    Text("একবার চালু করলে PORI নিজে থেকেই শুনবে ও উত্তর দেবে। Voice panel বন্ধ করে অন্য অ্যাপেও যেতে পারবে; স্থায়ী notification দেখাবে।", color = Color(0xFFB6C8D2), fontSize = 11.sp)
                                    if (liveVoiceActive) {
                                        Button(onClick = { stopLiveVoiceService() }) { Text("লাইভ ভয়েস বন্ধ করো") }
                                    } else {
                                        Button(onClick = {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                                startLiveVoiceService()
                                            } else liveMicPermission.launch(Manifest.permission.RECORD_AUDIO)
                                        }) { Text("লাইভ ভয়েস শুরু করো") }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showSettings) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        colors = CardDefaults.cardColors(containerColor = surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState())                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text("AI সেটিংস", color = fg, fontWeight = FontWeight.Bold)
                            Divider(color = muted.copy(alpha = 0.35f))
                            PoriEmailOtpPanel()
                            Divider(color = muted.copy(alpha = 0.35f))
                            Text("Particle Hologram-ই PORI-এর মূল ভিজ্যুয়াল। কোনো আলাদা character/avatar নেই।", color = muted, fontSize = 11.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("বাংলা ভয়েস উত্তর", color = muted, fontSize = 12.sp)
                                Switch(checked = voiceOutputEnabled, onCheckedChange = { voiceOutputEnabled = it })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Dark interface", color = muted, fontSize = 12.sp)
                                Switch(checked = darkMode, onCheckedChange = { darkMode = it })
                            }
                            Text("API Key সেভ করতে নিচের Save API Key চাপুন।", color = muted, fontSize = 11.sp)
                            Text("Provider", color = muted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = provider == PoriProvider.GEMINI,
                                    onClick = {
                                        provider = PoriProvider.GEMINI
                                        model = "gemini-3.5-flash-lite"
                                        baseUrl = "https://generativelanguage.googleapis.com/v1beta"
                                    },
                                    label = { Text("Gemini") }
                                )
                                FilterChip(
                                    selected = provider == PoriProvider.OPENAI_COMPATIBLE,
                                    onClick = {
                                        provider = PoriProvider.OPENAI_COMPATIBLE
                                        model = "gpt-4o-mini"
                                        baseUrl = "https://api.openai.com/v1"
                                    },
                                    label = { Text("OpenAI-compatible") }
                                )
                            }
                            if (provider == PoriProvider.GEMINI) {
                                Text("Gemini model shortcut", color = muted, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = model == "gemini-3.5-flash-lite",
                                        onClick = { model = "gemini-3.5-flash-lite"; connectionTestStatus = "" },
                                        label = { Text("3.5 Flash-Lite") }
                                    )
                                    FilterChip(
                                        selected = model == "gemini-3.1-flash-lite",
                                        onClick = { model = "gemini-3.1-flash-lite"; connectionTestStatus = "" },
                                        label = { Text("3.1 Flash-Lite") }
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = model == "gemini-2.5-flash-lite",
                                        onClick = { model = "gemini-2.5-flash-lite"; connectionTestStatus = "" },
                                        label = { Text("2.5 Flash-Lite (legacy)") }
                                    )
                                }
                                Text("নতুন ব্যবহারের জন্য 3.5 Flash-Lite বেছে নাও। Flash-Lite মডেল Gemini Live অডিও সেশনের বিকল্প নয়।", color = muted, fontSize = 10.sp)
                            }
                            OutlinedTextField(
                                value = apiKey,
                                onValueChange = { apiKey = it; connectionTestStatus = "" },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("API Key") },
                                placeholder = { Text(if (apiKey.isBlank()) "Gemini API Key এখানে Paste করো" else "Key সেট করা আছে — পরিবর্তন করতে নতুন Key লিখো") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation()
                            )
                            Text(
                                if (apiKey.isNotBlank()) "API Key: CONFIGURED • নিরাপদে সংরক্ষিত"
                                else "API Key: NOT SET • Gemini Key প্রয়োজন",
                                color = if (apiKey.isNotBlank()) Color(0xFF70F5D0) else Color(0xFFFFC477),
                                fontSize = 11.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            settingsStore.save(PoriSettings(provider, apiKey, model, baseUrl, agentWorkerUrl, agentWorkerToken))
                                        }.onSuccess {
                                            connectionTestStatus = "API Key নিরাপদে সেভ হয়েছে।"
                                        }.onFailure {
                                            connectionTestStatus = "সেভ করা যায়নি: ${it.message ?: "অজানা সমস্যা"}"
                                        }
                                    },
                                    enabled = settingsLoaded && apiKey.isNotBlank()
                                ) { Text("Save API Key") }
                                OutlinedButton(
                                    onClick = {
                                        isTestingConnection = true
                                        connectionTestStatus = "Gemini সংযোগ পরীক্ষা হচ্ছে…"
                                        scope.launch {
                                            try {
                                                settingsStore.save(PoriSettings(provider, apiKey, model, baseUrl, agentWorkerUrl, agentWorkerToken))
                                                val reply = PoriAiClient.chat(
                                                    listOf(PoriChatMessage("user", "Reply with only OK.")),
                                                    PoriSettings(provider, apiKey, model, baseUrl, agentWorkerUrl, agentWorkerToken)
                                                )
                                                connectionTestStatus = "সংযোগ সফল: ${reply.take(80)}"
                                            } catch (error: Exception) {
                                                connectionTestStatus = "সংযোগ ব্যর্থ: ${error.message ?: "অজানা সমস্যা"}"
                                            } finally {
                                                isTestingConnection = false
                                            }
                                        }
                                    },
                                    enabled = settingsLoaded && apiKey.isNotBlank() && model.isNotBlank() && !isTestingConnection
                                ) {
                                    if (isTestingConnection) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    else Text("Test Connection")
                                }
                            }
                            if (connectionTestStatus.isNotBlank()) {
                                Text(connectionTestStatus, color = muted, fontSize = 11.sp)
                            }
                            OutlinedTextField(
                                value = model,
                                onValueChange = { model = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Model ID") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = baseUrl,
                                onValueChange = { baseUrl = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Base URL") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = agentWorkerUrl,
                                onValueChange = { agentWorkerUrl = it; connectionTestStatus = "" },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("PORI Agent Worker HTTPS URL") },
                                placeholder = { Text("https://your-worker.workers.dev") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = agentWorkerToken,
                                onValueChange = { agentWorkerToken = it; connectionTestStatus = "" },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("PORI Agent Worker Access Token") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true
                            )
                            Text("একই Token Cloudflare-এ PORI_AGENT_TOKEN secret এবং এখানে সেট করো। Token Android Keystore-এ এনক্রিপ্ট থাকবে। Gemini API key Worker secret-এ থাকবে।", color = muted, fontSize = 10.sp)
                            Text(
                                "API Key Android Keystore দিয়ে এনক্রিপ্ট করে রাখা হয়। Key চ্যাটে বা লগে দেখানো হয় না।",
                                color = muted,
                                fontSize = 11.sp
                            )
                            Text("স্মৃতি: ${memoryStore.all().size}টি — ‘মনে রাখো:’ লিখে সংরক্ষণ করুন", color = muted, fontSize = 11.sp)
                            TextButton(onClick = { memoryStore.clear(); messages.add(ChatMessage("সব স্মৃতি মুছে ফেলা হয়েছে।", false)) }) { Text("সব স্মৃতি মুছুন") }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { saveSettings() }, enabled = settingsLoaded) {
                                    Text("Save Settings")
                                }
                                TextButton(onClick = { darkMode = !darkMode }) {
                                    Text(if (darkMode) "Light theme" else "Dark theme")
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(top = 12.dp)
                            .background(surface, RoundedCornerShape(14.dp)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (settingsLoaded && apiKey.isNotBlank()) "AI: $model"
                            else "AI API Key সেট করতে ⚙ চাপো",
                            color = muted,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(if (darkMode) "Dark" else "Light", color = muted, fontSize = 11.sp)
                        TextButton(onClick = { agentMode = !agentMode }) { Text(if (agentMode) "Agent: ON" else "Agent: OFF", color = accent, fontSize = 10.sp) }
                        TextButton(onClick = { voiceOutputEnabled = !voiceOutputEnabled }) { Text(if (voiceOutputEnabled) "Voice: ON" else "Voice: OFF", color = accent, fontSize = 10.sp) }
                    }
                }

                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages) { message ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
                        ) {
                            Column(
                                modifier = Modifier.widthIn(max = 310.dp)
                                    .background(
                                        if (message.fromUser) accent else surface,
                                        RoundedCornerShape(18.dp)
                                    ).padding(13.dp)
                            ) {
                                Text(
                                    if (message.fromUser) "তুমি" else "PORI AI",
                                    color = if (message.fromUser) Color.White else accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(message.text, color = if (message.fromUser) Color.White else fg)
                            }
                        }
                    }
                    if (isLoading) {
                        item {
                            if (streamingReply.isBlank()) {
                                Text("শুনেছি—এখনই উত্তর তৈরি করছি…", color = muted, fontSize = 12.sp)
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                    Column(
                                        modifier = Modifier.widthIn(max = 310.dp)
                                            .background(surface, RoundedCornerShape(18.dp)).padding(13.dp)
                                    ) {
                                        Text("EMILIA", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(4.dp))
                                        Text(streamingReply, color = fg)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth()
                        .background(surface, RoundedCornerShape(24.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (!PoriNetworkGate.isOnline(context)) {
                            avatarState = PoriAvatarState.IDLE
                            messages.add(ChatMessage("ইন্টারনেট সংযোগ নেই। PORI অফলাইনে কোনো কথা শুনবে না।", false))
                            return@IconButton
                        }
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            beginSpeechRecognition()
                        } else {
                            speechMicPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }) {
                        Icon(Icons.Default.Mic, contentDescription = "Voice input", tint = accent)
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(color = fg, fontSize = 15.sp),
                        decorationBox = { inner ->
                            Box {
                                if (input.isEmpty()) Text("PORI-কে কিছু বলো...", color = muted)
                                inner()
                            }
                        }
                    )
                    IconButton(onClick = { sendMessage() }, enabled = !isLoading) {
                        Icon(Icons.Default.Send, contentDescription = "Send", tint = accent)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "PORI AI • Bengali Voice Chat • Memory • Agent Plan",
                    color = muted,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
        pendingAgentAction?.let { action ->
            AlertDialog(
                onDismissRequest = { pendingAgentAction = null },
                title = { Text("PORI একটি কাজ করতে চায়") },
                text = {
                    Text("${action.title}\n${action.input}\n\nএটি চালালে সংশ্লিষ্ট Android অ্যাপ খুলবে। PORI নিজে কল করবে না বা কোনো মেসেজ পাঠাবে না।")
                },
                confirmButton = {
                    TextButton(onClick = {
                        val result = PoriSkillRuntime.execute(context, action.skillId, action.input)
                        messages.add(ChatMessage(
                            result.fold(
                                { "নিশ্চিত করা কাজটি Android অ্যাপে খোলা হয়েছে। পরবর্তী ধাপ সংশ্লিষ্ট অ্যাপে নিজে সম্পন্ন করো।" },
                                { "কাজটি চালানো যায়নি: ${it.message ?: "অজানা সমস্যা"}" }
                            ), false
                        ))
                        pendingAgentAction = null
                    }) { Text("নিশ্চিত — চালাও") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        pendingAgentAction = null
                        messages.add(ChatMessage("PORI-এর প্রস্তাবিত কাজ বাতিল করা হয়েছে।", false))
                    }) { Text("বাতিল") }
                }
            )
        }
    }
}