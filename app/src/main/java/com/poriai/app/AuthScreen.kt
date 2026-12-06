package com.poriai.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun PoriRoot(
    isSpeaking: Boolean,
    speechRange: Pair<Int, Int>,
    installedVoices: List<String>,
    onVoiceChange: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onVoiceRateChange: (Float) -> Unit
) {
    val context = LocalContext.current
    var accessToken by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(true) }
    var connectionError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun createOrRestoreSession() {
        busy = true
        connectionError = null
        try {
            val stored = SessionStore.load(context)
            val session = if (stored != null) {
                try {
                    SupabaseAuth.refreshSession(stored.refreshToken)
                } catch (_: Exception) {
                    SessionStore.clear(context)
                    SupabaseAuth.signInAnonymously()
                }
            } else {
                SupabaseAuth.signInAnonymously()
            }
            SessionStore.save(context, "personal-device", session.refreshToken, session.accessToken)
            accessToken = session.accessToken
        } catch (e: Exception) {
            accessToken = null
            connectionError = e.message ?: "সার্ভারের সঙ্গে সংযোগ করা যায়নি।"
        } finally {
            busy = false
        }
    }

    LaunchedEffect(Unit) { createOrRestoreSession() }

    MaterialTheme {
        when {
            accessToken != null -> PoriApp(
                isSpeaking = isSpeaking,
                speechRange = speechRange,
                installedVoices = installedVoices,
                onVoiceChange = onVoiceChange,
                onSpeak = onSpeak,
                onVoicePitchChange = onVoicePitchChange,
                onVoiceRateChange = onVoiceRateChange,
                accessToken = accessToken!!,
                accountEmail = "personal-device"
            )
            else -> Surface(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🧚‍♀️", style = MaterialTheme.typography.displayMedium)
                    Text("PORI AI", style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(12.dp))
                    Text(if (busy) "PORI AI প্রস্তুত হচ্ছে..." else connectionError ?: "সংযোগ করা যায়নি")
                    if (!busy) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { scope.launch { createOrRestoreSession() } }) {
                            Text("আবার চেষ্টা করো")
                        }
                    }
                    if (busy) {
                        Spacer(Modifier.height(16.dp))
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}
