package com.poriai.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val PORI_PRIVACY_POLICY_URL =
    "https://github.com/joyraj098765-blip/PORI-AI/blob/feature/gmail-otp-auth/PRIVACY_POLICY.md"

@Composable
fun PoriPrivacySettings(accessToken: String, accountId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    Column(Modifier.fillMaxWidth()) {
        Text("গোপনীয়তা ও অ্যাকাউন্ট")
        OutlinedButton(onClick = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PORI_PRIVACY_POLICY_URL)))
            }.onFailure { status = "Privacy Policy খোলা যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করো।" }
        }, modifier = Modifier.fillMaxWidth()) {
            Text("Privacy Policy পড়ুন")
        }
        Button(
            onClick = { showDeleteDialog = true },
            enabled = !deleting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (deleting) "অ্যাকাউন্ট মুছে ফেলা হচ্ছে…" else "আমার অ্যাকাউন্ট ও তথ্য মুছে ফেলুন")
        }
        if (status.isNotBlank()) Text(status)
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!deleting) showDeleteDialog = false },
            title = { Text("PORI AI অ্যাকাউন্ট স্থায়ীভাবে মুছবেন?") },
            text = {
                Text("এই কাজটি ফেরানো যাবে না। আপনার Supabase অ্যাকাউন্ট ও সার্ভারে থাকা Memory মুছে যাবে। এই ফোনের স্থানীয় চ্যাট ও Memory-ও পরিষ্কার করা হবে। AI provider-এর নিজস্ব আইনগত/নিরাপত্তা লগ তাদের retention policy অনুযায়ী থাকতে পারে।")
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        deleting = true
                        status = ""
                        scope.launch {
                            try {
                                deletePoriAccount(accessToken)
                                SessionStore.clear(context)
                                ChatHistoryStore.save(context, accountId, emptyList())
                                PoriMemoryStore.save(context, accountId, "")
                                context.getSharedPreferences("pori_voice_settings", Activity.MODE_PRIVATE)
                                    .edit().clear().apply()
                                status = "অ্যাকাউন্ট মুছে ফেলা হয়েছে। অ্যাপ বন্ধ হচ্ছে।"
                                showDeleteDialog = false
                                (context as? Activity)?.finishAffinity()
                            } catch (e: Exception) {
                                status = e.message ?: "অ্যাকাউন্ট মুছে ফেলা যায়নি। Privacy Contact-এ যোগাযোগ করুন।"
                            } finally {
                                deleting = false
                            }
                        }
                    }
                ) { Text("স্থায়ীভাবে মুছে ফেলুন") }
            },
            dismissButton = {
                TextButton(enabled = !deleting, onClick = { showDeleteDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

private suspend fun deletePoriAccount(accessToken: String) = withContext(Dispatchers.IO) {
    val connection = (URL(BuildConfig.SUPABASE_URL + "/functions/v1/pori-delete-account")
        .openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 20000
        readTimeout = 30000
        doOutput = true
        setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
    }
    try {
        connection.outputStream.use {
            it.write(JSONObject().put("confirm", "DELETE MY PORI AI ACCOUNT")
                .toString().toByteArray(Charsets.UTF_8))
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val json = if (body.isBlank()) JSONObject() else JSONObject(body)
        if (code !in 200..299 || !json.optBoolean("deleted", false)) {
            throw IllegalStateException(
                json.optString("error").ifBlank { "অ্যাকাউন্ট মুছে ফেলা যায়নি (HTTP $code)।" }
            )
        }
    } finally {
        connection.disconnect()
    }
}
