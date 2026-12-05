package com.poriai.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun PoriRoot(onSpeak: (String) -> Unit, onVoicePitchChange: (Float) -> Unit) {
    var signedInEmail by remember { mutableStateOf<String?>(null) }
    MaterialTheme {
        if (signedInEmail == null) PoriAuthScreen { signedInEmail = it }
        else PoriApp(onSpeak = onSpeak, onVoicePitchChange = onVoicePitchChange)
    }
}

@Composable
private fun PoriAuthScreen(onVerified: (String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("নিজের Gmail ঠিকানা দিয়ে সাইন ইন করো।") }
    val scope = rememberCoroutineScope()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("🧚‍♀️", style = MaterialTheme.typography.displayMedium)
            Text("PORI AI", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("তোমার ব্যক্তিগত AI সহকারী")
            Spacer(Modifier.height(24.dp))
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text("Gmail দিয়ে সাইন ইন", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.trim(); codeSent = false; code = "" },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Gmail ঠিকানা") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    if (codeSent) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it.filter(Char::isDigit).take(8) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("৮ সংখ্যার যাচাইকরণ কোড") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                message = "অপেক্ষা করো..."
                                try {
                                    if (!codeSent) {
                                        if (!email.matches(Regex("^[A-Za-z0-9._%+-]+@gmail\\.com$", RegexOption.IGNORE_CASE))) {
                                            throw IllegalArgumentException("সঠিক @gmail.com ঠিকানা লিখো।")
                                        }
                                        message = SupabaseAuth.sendEmailOtp(email)
                                        codeSent = true
                                    } else {
                                        if (code.length != 8) throw IllegalArgumentException("৮ সংখ্যার কোড লিখো।")
                                        SupabaseAuth.verifyEmailOtp(email, code)
                                        onVerified(email)
                                    }
                                } catch (error: Exception) {
                                    message = error.message ?: "কিছু সমস্যা হয়েছে। আবার চেষ্টা করো।"
                                } finally { busy = false }
                            }
                        },
                        enabled = !busy && if (codeSent) code.length == 8 else email.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (busy) "অপেক্ষা করো..." else if (codeSent) "কোড যাচাই করো" else "কোড পাঠাও") }
                    Spacer(Modifier.height(10.dp))
                    Text(message, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "প্রথম সংস্করণে সাইন-ইন অবস্থা অ্যাপ চালু থাকা পর্যন্ত থাকবে। নিরাপদ সেশন সংরক্ষণ ও স্বয়ংক্রিয় নবায়ন রিলিজের আগে যোগ করতে হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
