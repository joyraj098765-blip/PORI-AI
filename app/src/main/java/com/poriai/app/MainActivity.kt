package com.poriai.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.clickable
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

private data class ChatMessage(
    val text: String,
    val fromUser: Boolean,
    val sources: List<PoriGroundingSource> = emptyList(),
    val searchSuggestionsHtml: String? = null
)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private lateinit var emiliaVoiceEngine: PoriEmiliaVoiceEngine
    private var emiliaApiKey: String = ""
    internal fun setEmiliaApiKey(value: String) { emiliaApiKey = value.trim() }
    private var mouthOpen by mutableFloatStateOf(0f)
    private var speechRecognizer: SpeechRecognizer? = null
    private var speechStateListener: ((Boolean) -> Unit)? = null
    private var speechNetworkCallback: ConnectivityManager.NetworkCallback? = null

    internal fun startSpeechRecognition(
        onResult: (String) -> Unit,
        onState: (Boolean) -> Unit,
        onError: (String) -> Unit,
        languageTag: String = PoriLanguageSupport.BENGALI,
        onPartial: (String) -> Unit = {}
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
                    errorCallback("ভয়েস শনাক্ত করা যায়নি (কোড $error)। আবার চেষ্টা করো।")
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
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                if (partial.isNotBlank()) onPartial(partial)
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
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
        emiliaVoiceEngine = PoriEmiliaVoiceEngine(this)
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
        setContent { PoriApp(onSpeak = { text, cloudTts, persona -> speak(text, cloudTts, persona) }, mouthOpen = mouthOpen) }
    }

    private fun speak(text: String, useCloudTts: Boolean, persona: PoriPersona) {
        val (rate, pitch) = persona.voiceProfile
        tts?.setSpeechRate(rate)
        tts?.setPitch(pitch)
        emiliaVoiceEngine.speak(text, if (useCloudTts && persona == PoriPersona.PORI) emiliaApiKey else "") {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pori_reply_fallback")
        }
    }

    override fun onDestroy() {
        stopSpeechRecognition()
        speechNetworkCallback?.let { callback ->
            runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(callback) }
        }
        speechNetworkCallback = null
        emiliaVoiceEngine.close()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}


@Composable
private fun PoriSearchSuggestions(html: String) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                webViewClient = WebViewClient()
                loadDataWithBaseURL("https://www.google.com", html, "text/html", "UTF-8", null)
            }
        },
        update = { view ->
            view.loadDataWithBaseURL("https://www.google.com", html, "text/html", "UTF-8", null)
        },
        modifier = Modifier.fillMaxWidth().height(76.dp)
    )
}

@Composable
private fun PoriApp(onSpeak: (String, Boolean, PoriPersona) -> Unit, mouthOpen: Float) {
    var darkMode by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var activePanel by remember { mutableStateOf("CHAT") }
    var isLoading by remember { mutableStateOf(false) }
    var autoSendVoice by remember { mutableStateOf(false) }
    var avatarState by remember { mutableStateOf(PoriAvatarState.IDLE) }
    val context = LocalContext.current
    var speechLanguageTag by remember { mutableStateOf(PoriLanguageSupport.loadPreferredSpeechLanguage(context)) }
    val settingsStore = remember { PoriSettingsStore(context) }
    val personaStore = remember { PoriPersonaStore(context) }
    var selectedPersona by remember { mutableStateOf(personaStore.load()) }
    var autoRoutingEnabled by remember { mutableStateOf(true) }
    var activeResponsePersona by remember { mutableStateOf(PoriPersona.PORI) }
    val companionStore = remember { PoriCompanionStore(context) }
    var companionSettings by remember { mutableStateOf(companionStore.load()) }
    var emotionCheckRequested by remember { mutableStateOf(false) }
    var webSearchEnabled by remember { mutableStateOf(false) }
    var liveVoiceStatus by remember { mutableStateOf("লাইভ ভয়েস বন্ধ") }
    var liveVoiceActive by remember { mutableStateOf(false) }
    fun startLiveVoiceService() {
        if (!PoriNetworkGate.isOnline(context)) {
            liveVoiceActive = false
            liveVoiceStatus = "ইন্টারনেট নেই — নিরাপত্তার জন্য মাইক্রোফোন বন্ধ"
            avatarState = PoriAvatarState.IDLE
            return
        }
        val savedSettings = settingsStore.load()
        if (savedSettings.provider != PoriProvider.GEMINI) {
            liveVoiceStatus = "Live Voice চালাতে Settings-এ Gemini provider নির্বাচন করো"
            return
        }
        if (savedSettings.apiKey.isBlank()) {
            liveVoiceStatus = "আগে Settings-এ Gemini API Key সেভ করো"
            return
        }
        runCatching {
            val serviceIntent = Intent(context, PoriLiveVoiceService::class.java)
                .setAction(PoriLiveVoiceService.ACTION_START)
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
    var activeBrainModuleIds by remember { mutableStateOf(setOf<Int>()) }
    var voiceOutputEnabled by remember { mutableStateOf(true) }
    // Cloud synthesis is opt-in each app session; local Android TTS remains the default.
    var cloudTtsConsent by remember { mutableStateOf(false) }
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
    var model by remember { mutableStateOf("gemini-4-carbon") }
    var baseUrl by remember { mutableStateOf("https://generativelanguage.googleapis.com/v1beta") }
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
        (context as? MainActivity)?.setEmiliaApiKey(if (saved.provider == PoriProvider.GEMINI) saved.apiKey else "")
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
            onError = { message -> avatarState = PoriAvatarState.IDLE; messages.add(ChatMessage(message, false)) },
            languageTag = speechLanguageTag,
            onPartial = { partial -> input = partial }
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
        settingsStore.save(PoriSettings(provider, apiKey, model, baseUrl))
        (context as? MainActivity)?.setEmiliaApiKey(if (provider == PoriProvider.GEMINI) apiKey else "")
        showSettings = false
        messages.add(ChatMessage("সেটিংস সেভ হয়েছে। এখন AI-এর সঙ্গে কথা বলতে পারো।", false))
    }

    fun sendMessage(messageOverride: String? = null, fastResponse: Boolean = false) {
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
        isLoading = true
        avatarState = PoriAvatarState.THINKING
        scope.launch {
            try {
                val conversation = messages.map {
                    PoriChatMessage(if (it.fromUser) "user" else "assistant", it.text)
                }.let { history -> if (fastResponse) history.takeLast(12) else history }
                val brainRun = PoriIntelligenceRuntime.prepare(
                    question = question,
                    conversation = conversation,
                    memories = if (companionSettings.personalMemory) memoryStore.all() else emptyList(),
                    agentMode = agentMode && !fastResponse,
                    goals = goalStore.all().filter { it.completedAt == null }.map { it.title },
                    companionStyle = if (companionSettings.affectionatePersonality) companionSettings.personality else "NEUTRAL",
                    emotionUnderstandingEnabled = companionSettings.emotionUnderstanding
                )
                activeBrainModuleIds = brainRun.activeModuleIds
                val detectedRoute = PoriAutoRouter.route(question, fastResponse, agentMode)
                val routing = if (autoRoutingEnabled) detectedRoute else detectedRoute.copy(
                    persona = selectedPersona,
                    collaborate = agentMode && !fastResponse,
                    reason = "ব্যবহারকারীর ম্যানুয়াল নির্বাচন"
                )
                val responsePersona = routing.persona
                activeResponsePersona = responsePersona
                val personaMessages = brainRun.promptMessages + PoriChatMessage(
                    "system",
                    responsePersona.systemPrompt + "\n\n" + routing.instructions
                )
                val personaBrainRun = brainRun.copy(promptMessages = personaMessages)
                val configuredSettings = settingsStore.loadConfigured()
                val preferredSettings = settingsStore.load()
                val savedSettings = PoriModelRouter.select(question, configuredSettings, preferredSettings)
                val searchSettings = PoriModelRouter.searchProvider(configuredSettings)
                val useCollaboration = routing.collaborate && !fastResponse
                val groundedReply = if (
                    (webSearchEnabled || (autoRoutingEnabled && detectedRoute.useGoogleSearch)) &&
                    !useCollaboration && !agentMode && !fastResponse && searchSettings != null
                ) {
                    if (searchSettings.provider == PoriProvider.GEMINI) {
                        PoriAiClient.chatWithGoogleSearch(personaMessages, searchSettings)
                    } else {
                        PoriAiClient.chatWithOpenAiWebSearch(personaMessages, searchSettings)
                    }
                } else null
                val publicUrls = Regex("https://[^\\s<>]+", RegexOption.IGNORE_CASE)
                    .findAll(question).map { it.value.trimEnd('.', ',', ')', ']', '!') }.distinct().take(3).toList()
                val websiteResult = if (publicUrls.isNotEmpty() && !fastResponse) {
                    PoriAiClient.analyzePublicWebsites(
                        publicUrls,
                        personaMessages + PoriChatMessage("user", "এই URL-গুলোর ওয়েবপেজ বিশ্লেষণ ও তুলনা করো: " + publicUrls.joinToString(", ")),
                        savedSettings
                    )
                } else null
                val reply = websiteResult?.text ?: groundedReply?.text ?: when {
                    fastResponse -> PoriAiClient.chatFast(
                        personaMessages + PoriChatMessage(
                            "system",
                            "এটি কথোপকথনের ভয়েস উত্তর। প্রথমেই সরাসরি উত্তর দাও; স্বাভাবিকভাবে সংক্ষিপ্ত, পরিষ্কার ও কথ্য বাংলায় বলো। অপ্রয়োজনীয় ভূমিকা, পুনরুক্তি ও দীর্ঘ বিশ্লেষণ বাদ দাও। প্রশ্নে একাধিক অংশ থাকলে সব অংশের উত্তর সংক্ষেপে দাও। জটিল বা নিরাপত্তা-সংবেদনশীল বিষয়ে প্রয়োজনীয় সতর্কতা বাদ দেবে না।"
                        ),
                        savedSettings
                    )
                    useCollaboration -> PoriMultiAgentOrchestrator.executeAcrossProviders(personaBrainRun, configuredSettings, savedSettings)
                    else -> PoriAiClient.chat(personaMessages, savedSettings)
                }
                messages.add(
                    ChatMessage(
                        reply,
                        false,
                        websiteResult?.sources ?: groundedReply?.sources.orEmpty(),
                        groundedReply?.searchSuggestionsHtml
                    )
                )
                if (voiceOutputEnabled) {
                    avatarState = PoriAvatarState.SPEAKING
                    onSpeak(reply, !fastResponse && cloudTtsConsent && provider == PoriProvider.GEMINI && responsePersona == PoriPersona.PORI, responsePersona)
                }
                avatarState = PoriAvatarState.IDLE
            } catch (error: Exception) {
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
            sendMessage(fastResponse = true)
        }
    }

    MaterialTheme(colorScheme = if (darkMode) darkColorScheme(primary = Color(0xFF00D9FF), secondary = Color(0xFF8A7CFF), tertiary = Color(0xFF4DFFD2), background = Color(0xFF030A18), surface = Color(0xFF08182A), onPrimary = Color(0xFF00131D), onSurface = Color(0xFFEAFBFF)) else lightColorScheme(primary = Color(0xFF007F9E), secondary = Color(0xFF6253C7), tertiary = Color(0xFF008C70)) ) {
        Surface(modifier = Modifier.fillMaxSize(), color = bg) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                PoriHolographicDashboard(
                    avatarState = avatarState,
                    mouthOpen = mouthOpen,
                    liveVoiceActive = liveVoiceActive,
                    onPanel = { panel -> activePanel = panel; showSettings = false },
                    onSettings = { showSettings = true; activePanel = "CHAT" }
                )
                if (!showSettings && activePanel == "CHAT") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = autoRoutingEnabled,
                            onClick = { autoRoutingEnabled = true },
                            label = { Text("AUTO") }
                        )
                        PoriPersona.values().forEach { persona ->
                            FilterChip(
                                selected = !autoRoutingEnabled && selectedPersona == persona,
                                onClick = {
                                    autoRoutingEnabled = false
                                    selectedPersona = persona
                                    personaStore.save(persona)
                                },
                                label = { Text(persona.label) }
                            )
                        }
                    }
                    Text(
                        text = if (autoRoutingEnabled) "স্বয়ংক্রিয় নির্বাচন • বর্তমান: ${activeResponsePersona.label}" else "ম্যানুয়াল নির্বাচন • ${selectedPersona.label}",
                        color = Color(0xFF80F4EF),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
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
                                    Text("নিরাপদ Agent Planner", color = Color(0xFFDAE9F0), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("Agent Mode চালু করলে একই AI মডেলের Planner, Specialist ও Reviewer আলাদা ধাপে কাজ করে। এটি একাধিক স্বতন্ত্র AI মডেল নয়; বাহ্যিক কাজের আগে অনুমতি প্রয়োজন।", color = Color(0xFFB6C8D2), fontSize = 11.sp)
                                    Button(onClick = { agentMode = !agentMode }) { Text(if (agentMode) "Agent Mode বন্ধ" else "Agent Mode চালু") }
                                }
                                "AWARENESS" -> {
                                    PoriVisionPanel(analysisPrompt = if (emotionCheckRequested) "এই ছবিতে যদি মানুষের মুখ স্পষ্ট থাকে, শুধু দৃশ্যমান মুখের অভিব্যক্তি (যেমন হাসি/ভ্রু কুঁচকানো) নিরপেক্ষভাবে বর্ণনা করো। ব্যক্তির প্রকৃত অনুভূতি বা মানসিক অবস্থা নিশ্চিত করে বলবে না; সম্ভাব্য ব্যাখ্যা হিসেবে বলবে এবং ব্যবহারকারীকে নিজে কেমন অনুভব করছে জিজ্ঞেস করবে। মুখ না থাকলে তা জানাও।" else null) { image ->
                                        activePanel = "CHAT"
                                        isLoading = true
                                        scope.launch {
                                            try {
                                                val visionSettings = settingsStore.loadConfigured().firstOrNull { it.provider == PoriProvider.GEMINI || it.provider == PoriProvider.OPENAI_COMPATIBLE } ?: throw IllegalStateException("ছবি বিশ্লেষণের জন্য Gemini বা OpenAI API Key যোগ করো।")
                                                val answer = PoriAiClient.analyzeImage(image, visionSettings, if (emotionCheckRequested) "এই ছবিতে যদি মানুষের মুখ স্পষ্ট থাকে, শুধু দৃশ্যমান মুখের অভিব্যক্তি (যেমন হাসি/ভ্রু কুঁচকানো) নিরপেক্ষভাবে বর্ণনা করো। ব্যক্তির প্রকৃত অনুভূতি বা মানসিক অবস্থা নিশ্চিত করে বলবে না; সম্ভাব্য ব্যাখ্যা হিসেবে বলবে এবং ব্যবহারকারীকে নিজে কেমন অনুভব করছে জিজ্ঞেস করবে। মুখ না থাকলে তা জানাও।" else null)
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
                                Text("Emilia Signature Voice • বাংলা", color = muted, fontSize = 12.sp)
                                Switch(checked = voiceOutputEnabled, onCheckedChange = { voiceOutputEnabled = it })
                            }
                            Text("Gemini 3.8 TTS • Bengali • Kore base voice + Emilia style. ইন্টারনেট ও Gemini API Key দরকার; কথার লেখা Google-এ পাঠানো হয়। Free-tier data Google-এর পণ্য উন্নত করতে ব্যবহৃত হতে পারে; usage অনুযায়ী খরচও হতে পারে। ব্যর্থ হলে ফোনের বাংলা TTS fallback হবে।", color = muted, fontSize = 10.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Google Cloud TTS-এ কথার লেখা পাঠানোর অনুমতি", color = muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                Switch(checked = cloudTtsConsent, onCheckedChange = { cloudTtsConsent = it })
                            }
                            Text("অনুমতি বন্ধ থাকলে উত্তর ফোনের Android বাংলা TTS-এ শোনানো হবে। এই অনুমতি প্রতিবার অ্যাপ চালু হলে আবার নিতে হবে।", color = muted, fontSize = 10.sp)
                            OutlinedButton(
                                onClick = { onSpeak("হ্যালো! আমি এমিলিয়া। তোমার সঙ্গে বাংলায় কথা বলতে পেরে আমার খুব ভালো লাগছে। আজ তোমার দিনটা কেমন কাটছে?", cloudTtsConsent && provider == PoriProvider.GEMINI, PoriPersona.PORI) },
                                enabled = settingsLoaded && provider == PoriProvider.GEMINI && apiKey.isNotBlank() && voiceOutputEnabled && cloudTtsConsent,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Emilia-র কণ্ঠ শুনে দেখো") }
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
                                        val saved = settingsStore.load(PoriProvider.GEMINI)
                                        apiKey = saved.apiKey
                                        model = saved.model
                                        baseUrl = saved.baseUrl
                                        connectionTestStatus = ""
                                    },
                                    label = { Text("Gemini") }
                                )
                                FilterChip(
                                    selected = provider == PoriProvider.OPENAI_COMPATIBLE,
                                    onClick = {
                                        provider = PoriProvider.OPENAI_COMPATIBLE
                                        val saved = settingsStore.load(PoriProvider.OPENAI_COMPATIBLE)
                                        apiKey = saved.apiKey
                                        model = saved.model
                                        baseUrl = saved.baseUrl
                                        connectionTestStatus = ""
                                    },
                                    label = { Text("OpenAI") }
                                )
                                FilterChip(
                                    selected = provider == PoriProvider.ANTHROPIC,
                                    onClick = {
                                        provider = PoriProvider.ANTHROPIC
                                        val saved = settingsStore.load(PoriProvider.ANTHROPIC)
                                        apiKey = saved.apiKey
                                        model = saved.model
                                        baseUrl = saved.baseUrl
                                        connectionTestStatus = ""
                                    },
                                    label = { Text("Claude") }
                                )
                            }
                            if (provider == PoriProvider.GEMINI) {
                                Text("Gemini model shortcut", color = muted, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = model == "gemini-4-carbon",
                                        onClick = { model = "gemini-4-carbon"; connectionTestStatus = "" },
                                        label = { Text("4 Carbon • Quality") }
                                    )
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
                                Text("গভীর বিশ্লেষণের জন্য Gemini 4 Carbon; দ্রুত উত্তরের জন্য Flash-Lite ব্যবহার করো। Flash-Lite মডেল Gemini Live অডিও সেশনের বিকল্প নয়।", color = muted, fontSize = 10.sp)
                            }
                            OutlinedTextField(
                                value = apiKey,
                                onValueChange = { apiKey = it; connectionTestStatus = "" },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("API Key") },
                                placeholder = { Text(if (apiKey.isBlank()) "Provider API Key এখানে Paste করো" else "Key সেট করা আছে — পরিবর্তন করতে নতুন Key লিখো") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation()
                            )
                            Text(
                                if (apiKey.isNotBlank()) "API Key: CONFIGURED • নিরাপদে সংরক্ষিত"
                                else "API Key: NOT SET • Provider Key প্রয়োজন",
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
                                            settingsStore.save(PoriSettings(provider, apiKey, model, baseUrl))
                                        }.onSuccess {
                                            (context as? MainActivity)?.setEmiliaApiKey(if (provider == PoriProvider.GEMINI) apiKey else "")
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
                                        connectionTestStatus = "Provider সংযোগ পরীক্ষা হচ্ছে…"
                                        scope.launch {
                                            try {
                                                settingsStore.save(PoriSettings(provider, apiKey, model, baseUrl))
                                                val reply = PoriAiClient.chat(
                                                    listOf(PoriChatMessage("user", "Reply with only OK.")),
                                                    PoriSettings(provider, apiKey, model, baseUrl)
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
                            Text("VOICE INPUT LANGUAGE", color = muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = speechLanguageTag == PoriLanguageSupport.BENGALI, onClick = {
                                    speechLanguageTag = PoriLanguageSupport.BENGALI
                                    PoriLanguageSupport.savePreferredSpeechLanguage(context, speechLanguageTag)
                                }, label = { Text("বাংলা") })
                                FilterChip(selected = speechLanguageTag == PoriLanguageSupport.ENGLISH, onClick = {
                                    speechLanguageTag = PoriLanguageSupport.ENGLISH
                                    PoriLanguageSupport.savePreferredSpeechLanguage(context, speechLanguageTag)
                                }, label = { Text("English") })
                                FilterChip(selected = speechLanguageTag == PoriLanguageSupport.ARABIC, onClick = {
                                    speechLanguageTag = PoriLanguageSupport.ARABIC
                                    PoriLanguageSupport.savePreferredSpeechLanguage(context, speechLanguageTag)
                                }, label = { Text("العربية") })
                            }
                            Text("এটি শুধু মাইক্রোফোনে তোমার কথা শনাক্ত করার ভাষা বদলায়। Emilia-র উত্তর ও কণ্ঠ বাংলা থাকবে।", color = muted, fontSize = 10.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Google Search grounding", color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("সাম্প্রতিক তথ্যের জন্য Google Search ব্যবহার করবে। প্রতি search query-তে খরচ হতে পারে; প্রশ্ন/প্রাসঙ্গিক কথোপকথন Google-এ পাঠানো হবে।", color = muted, fontSize = 10.sp)
                                }
                                Switch(
                                    checked = webSearchEnabled,
                                    onCheckedChange = { webSearchEnabled = it },
                                    enabled = settingsStore.loadConfigured().any { it.provider == PoriProvider.GEMINI || it.provider == PoriProvider.OPENAI_COMPATIBLE } && !agentMode
                                )
                            }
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
                                    if (message.fromUser) "তুমি" else selectedPersona.replyLabel,
                                    color = if (message.fromUser) Color.White else accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(message.text, color = if (message.fromUser) Color.White else fg)
                                if (!message.fromUser && message.sources.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("উৎস", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    message.sources.take(6).forEach { source ->
                                        Text(
                                            source.title,
                                            color = accent,
                                            fontSize = 11.sp,
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url)))
                                                }
                                            }
                                        )
                                    }
                                }
                                if (!message.fromUser && !message.searchSuggestionsHtml.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    PoriSearchSuggestions(message.searchSuggestionsHtml)
                                }
                            }
                        }
                    }
                    if (isLoading) {
                        item { Text("PORI উত্তর তৈরি করছে…", color = muted, fontSize = 12.sp) }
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
    }
}