package com.poriai.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private data class PoriRelease(val version: String, val apkUrl: String, val notes: String)

private object PoriUpdateService {
    private const val RELEASE_API = "https://api.github.com/repos/joyraj098765-blip/PORI-AI/releases/latest"

    fun checkLatest(): PoriRelease {
        val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "PORI-AI-Android")
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("আপডেট সার্ভারে সংযোগ করা যায়নি (" + connection.responseCode + ")")
            }
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val assets = json.getJSONArray("assets")
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            return PoriRelease(
                version = json.optString("tag_name").removePrefix("v"),
                apkUrl = apkUrl ?: throw IllegalStateException("সর্বশেষ রিলিজে APK ফাইল পাওয়া যায়নি"),
                notes = json.optString("body").take(500)
            )
        } finally {
            connection.disconnect()
        }
    }

    fun downloadAndOpenInstaller(context: Context, apkUrl: String) {
        val connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 30000
            setRequestProperty("User-Agent", "PORI-AI-Android")
        }
        val apk = File(context.cacheDir, "updates/pori-ai-update.apk")
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("APK ডাউনলোড করা যায়নি (" + connection.responseCode + ")")
            }
            apk.parentFile?.mkdirs()
            connection.inputStream.use { input -> apk.outputStream().use { output -> input.copyTo(output) } }
        } finally {
            connection.disconnect()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permissionIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + context.packageName)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permissionIntent)
            throw IllegalStateException("এই অ্যাপের জন্য Install unknown apps অনুমতি চালু করে আবার Update চাপুন")
        }

        val apkUri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", apk)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
    }

    fun isNewer(latest: String, current: String): Boolean {
        val a = latest.split(".").map { it.toIntOrNull() ?: 0 }
        val b = current.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }
}

@Composable
internal fun PoriAppUpdateCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<PoriRelease?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("নতুন সংস্করণ আছে কি না যাচাই করো") }
    var error by remember { mutableStateOf(false) }

    val currentVersion = remember {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
    }
    val updateAvailable = release?.let { PoriUpdateService.isNewer(it.version, currentVersion) } == true

    LaunchedEffect(Unit) {
        checking = true
        try {
            release = withContext(Dispatchers.IO) { PoriUpdateService.checkLatest() }
            message = if (PoriUpdateService.isNewer(release!!.version, currentVersion)) "নতুন আপডেট পাওয়া গেছে" else "এখন কোনো নতুন আপডেট নেই"
        } catch (e: Exception) {
            error = true
            message = e.message ?: "আপডেট যাচাই করা যায়নি"
        } finally {
            checking = false
        }
    }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF202044))) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("অ্যাপ আপডেট", color = Color.White, fontSize = 16.sp)
            Text("বর্তমান সংস্করণ: $currentVersion", color = Color(0xFFC9C5E5), fontSize = 12.sp)
            Text(message, color = if (error) Color(0xFFFFB4AB) else Color(0xFFB8F5D8), fontSize = 12.sp)
            if (checking || downloading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp, color = Color(0xFFBDA0FF))
                    Text(if (checking) "আপডেট খোঁজা হচ্ছে…" else "APK ডাউনলোড হচ্ছে…", color = Color.White, fontSize = 12.sp)
                }
            }
            if (updateAvailable) {
                Text("নতুন সংস্করণ পাওয়া গেছে: " + release!!.version, color = Color(0xFF9CF2C7), fontSize = 13.sp)
                if (release!!.notes.isNotBlank()) Text(release!!.notes, color = Color(0xFFC9C5E5), fontSize = 11.sp)
                Button(
                    enabled = !downloading,
                    onClick = {
                        val url = release!!.apkUrl
                        downloading = true
                        error = false
                        message = "নতুন APK ডাউনলোড করা হচ্ছে"
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { PoriUpdateService.downloadAndOpenInstaller(context, url) }
                                message = "Android-এর ইনস্টল নির্দেশনা অনুসরণ করো"
                            } catch (e: Exception) {
                                error = true
                                message = e.message ?: "আপডেট ইনস্টল শুরু করা যায়নি"
                            } finally {
                                downloading = false
                            }
                        }
                    }
                ) { Text("এখনই আপডেট") }
            } else if (release != null) {
                Text("তুমি সর্বশেষ সংস্করণ ব্যবহার করছো ✓", color = Color(0xFF9CF2C7), fontSize = 12.sp)
            }
            OutlinedButton(
                enabled = !checking && !downloading,
                onClick = {
                    checking = true
                    error = false
                    message = "GitHub Release থেকে সংস্করণ যাচাই করা হচ্ছে"
                    scope.launch {
                        try {
                            release = withContext(Dispatchers.IO) { PoriUpdateService.checkLatest() }
                            message = if (PoriUpdateService.isNewer(release!!.version, currentVersion)) "আপডেট প্রস্তুত" else "এখন কোনো নতুন আপডেট নেই"
                        } catch (e: Exception) {
                            error = true
                            message = e.message ?: "আপডেট যাচাই করা যায়নি"
                        } finally {
                            checking = false
                        }
                    }
                }
            ) { Text("আপডেট খুঁজুন") }
        }
    }
}
