package com.poriai.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun PoriRoot(
    onSpeak: (String) -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onFacebookLogin: () -> Unit,
    callbackUri: String?,
    onCallbackConsumed: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var signedInEmail by remember { mutableStateOf<String?>(null) }
    var accessToken by remember { mutableStateOf<String?>(null) }
    var guestMode by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(callbackUri) {
        if (!callbackUri.isNullOrBlank()) {
            val uri = android.net.Uri.parse(callbackUri)
            val error = uri.getQueryParameter("error_description") ?: uri.getQueryParameter("error")
            val code = uri.getQueryParameter("code")
            if (error != null) {
                loginError = "Facebook লগইন সম্পন্ন হয়নি: $error"
                onCallbackConsumed()
            } else if (!code.isNullOrBlank()) {
                busy = true
                try {
                    val result = SupabaseAuth.exchangeFacebookCode(context, code)
                    SessionStore.save(context, result.email, result.session.refreshToken, result.session.accessToken)
                    accessToken = result.session.accessToken
                    signedInEmail = result.email
                    guestMode = false
                    loginError = null
                } catch (e: Exception) {
                    loginError = e.message ?: "Facebook লগইন যাচাই করা যায়নি।"
                } finally {
                    busy = false
                    onCallbackConsumed()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val stored = SessionStore.load(context)
        if (stored != null) {
            try {
                val refreshed = SupabaseAuth.refreshSession(stored.refreshToken)
                SessionStore.save(context, stored.email, refreshed.refreshToken, refreshed.accessToken)
                accessToken = refreshed.accessToken
                signedInEmail = stored.email
            } catch (_: Exception) { SessionStore.clear(context) }
        }
    }

    MaterialTheme {
        when {
            signedInEmail != null -> PoriApp(
                onSpeak = onSpeak, onVoicePitchChange = onVoicePitchChange,
                accessToken = accessToken.orEmpty(), accountEmail = signedInEmail.orEmpty(),
                onLogout = {
                    SessionStore.clear(context)
                    accessToken = null
                    signedInEmail = null
                    guestMode = false
                }
            )
            guestMode -> PoriApp(
                onSpeak = onSpeak, onVoicePitchChange = onVoicePitchChange,
                accessToken = "", accountEmail = "guest",
                onLogout = { guestMode = false }
            )
            else -> FacebookLoginScreen(
                busy = busy,
                error = loginError,
                onFacebookLogin = {
                    loginError = null
                    onFacebookLogin()
                },
                onGuest = { guestMode = true }
            )
        }
    }
}

@Composable
private fun FacebookLoginScreen(
    busy: Boolean,
    error: String?,
    onFacebookLogin: () -> Unit,
    onGuest: () -> Unit
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🧚‍♀️", style = MaterialTheme.typography.displayMedium)
            Text("PORI AI", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("তোমার ব্যক্তিগত AI সহকারী")
            Spacer(Modifier.height(26.dp))
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Facebook দিয়ে লগইন", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onFacebookLogin,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (busy) "অপেক্ষা করো..." else "Continue with Facebook") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onGuest, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("এখনই লগইন ছাড়া ব্যবহার করো")
                    }
                    if (!error.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Facebook লগইন চালু করতে Supabase-এ Facebook Provider সেটআপ করতে হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
