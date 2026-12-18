package com.poriai.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal object PoriMediaWorkerClient {
    suspend fun call(workerUrl: String, token: String, payload: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val endpoint = workerUrl.trim()
            require(endpoint.startsWith("https://") && URL(endpoint).host.isNotBlank()) {
                "Agent Worker URL অবশ্যই বৈধ HTTPS URL হতে হবে।"
            }
            require(token.isNotBlank()) { "Settings-এ Agent Worker Token যোগ করো।" }
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 90_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrElse {
                    throw IOException("Media Worker থেকে বৈধ JSON পাওয়া যায়নি (HTTP $status)।")
                }
                if (status !in 200..299) {
                    throw IOException(json.optString("error").ifBlank { "Media Worker error ($status)" })
                }
                json
            } finally {
                connection.disconnect()
            }
        }
}

@Composable
internal fun PoriMediaPanel(workerUrl: String, workerToken: String) {
    var provider by remember { mutableStateOf("HIGGSFIELD") }
    var prompt by remember { mutableStateOf("") }
    var modelPath by remember { mutableStateOf("bytedance/seedance-2.0/text-to-video") }
    var mediaUrl by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf("") }
    var jobId by remember { mutableStateOf("") }
    var requestId by remember { mutableStateOf("") }
    var videoId by remember { mutableStateOf("") }
    var avatarId by remember { mutableStateOf("") }
    var voiceId by remember { mutableStateOf("") }
    var heygenAvatarMode by remember { mutableStateOf(true) }
    var descriptImportReady by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var pendingAction by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun execute(action: String) {
        scope.launch {
            busy = true
            status = "সার্ভিসে অনুরোধ পাঠানো হচ্ছে…"
            try {
                val payload = JSONObject().put("media_action", action)
                when (action) {
                    "higgsfield_create" -> {
                        val input = JSONObject().put("prompt", prompt.trim())
                        if (!modelPath.contains("image", ignoreCase = true)) {
                            input.put("resolution", "720p")
                                .put("generate_audio", true)
                                .put("duration", 5)
                                .put("aspect_ratio", "16:9")
                        }
                        payload.put("model_path", modelPath.trim()).put("input", input)
                    }
                    "higgsfield_status" -> payload.put("request_id", requestId.trim())
                    "heygen_create" -> payload.put("prompt", prompt.trim())
                        .put("duration", 5).put("resolution", "768p").put("aspect_ratio", "16:9")
                    "heygen_avatar_create" -> payload.put("prompt", prompt.trim()).put("avatar_id", avatarId.trim()).put("voice_id", voiceId.trim()).put("aspect_ratio", "16:9")
                    "heygen_status", "heygen_avatar_status" -> payload.put("video_id", videoId.trim())
                    "descript_import" -> payload.put("media_url", mediaUrl.trim())
                        .put("project_name", "PORI AI Edit").put("file_name", "source-media.mp4")
                    "descript_edit" -> payload.put("project_id", projectId.trim()).put("prompt", prompt.trim())
                    "descript_status" -> payload.put("job_id", jobId.trim())
                }
                val result = PoriMediaWorkerClient.call(workerUrl, workerToken, payload)
                val data = result.optJSONObject("data") ?: result
                if (action == "higgsfield_create") requestId = data.optString("request_id", requestId)
                if (action == "heygen_create" || action == "heygen_avatar_create") videoId = data.optString("video_id", data.optString("id", videoId))
                if (action == "descript_import") {
                    projectId = data.optString("project_id", projectId)
                    jobId = data.optString("job_id", jobId)
                    descriptImportReady = false
                }
                if (action == "descript_status" && data.optString("job_state") == "stopped") {
                    descriptImportReady = data.optJSONObject("result")?.optString("status") == "success"
                }
                if (action == "descript_edit") jobId = data.optString("job_id", jobId)
                status = result.toString(2)
            } catch (error: Exception) {
                status = "ব্যর্থ: ${error.message ?: "অজানা সমস্যা"}"
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("MEDIA STUDIO • সার্ভার-সুরক্ষিত API")
        Text("API Key ফোনে রাখা হবে না। Cloudflare Worker-এর Secret হিসেবে যোগ করতে হবে। Generate চাপলে provider-এর paid credit খরচ হতে পারে।")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = provider == "HIGGSFIELD", onClick = { provider = "HIGGSFIELD" }, label = { Text("Higgsfield") })
            FilterChip(selected = provider == "HEYGEN", onClick = { provider = "HEYGEN" }, label = { Text("HeyGen") })
            FilterChip(selected = provider == "DESCRIPT", onClick = { provider = "DESCRIPT" }, label = { Text("Descript") })
        }
        when (provider) {
            "HIGGSFIELD" -> {
                OutlinedTextField(value = modelPath, onValueChange = { modelPath = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Higgsfield model path") }, singleLine = true)
                Text("Image model path দিলে prompt-only input যাবে; video model path দিলে 720p, 5s, 16:9 input যাবে। Model-specific schema catalog-এ যাচাই করো।")
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.fillMaxWidth(), label = { Text("ভিডিওর prompt") }, minLines = 3)
                Button(onClick = { pendingAction = "higgsfield_create" }, enabled = prompt.isNotBlank() && modelPath.isNotBlank() && !busy) { Text("ভিডিও তৈরি") }
                OutlinedTextField(value = requestId, onValueChange = { requestId = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Request ID") }, singleLine = true)
                OutlinedButton(onClick = { execute("higgsfield_status") }, enabled = requestId.isNotBlank() && !busy) { Text("Generation status দেখো") }
            }
            "HEYGEN" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = heygenAvatarMode, onClick = { heygenAvatarMode = true }, label = { Text("Avatar speaks") })
                    FilterChip(selected = !heygenAvatarMode, onClick = { heygenAvatarMode = false }, label = { Text("Prompt video") })
                }
                if (heygenAvatarMode) {
                    OutlinedTextField(value = avatarId, onValueChange = { avatarId = it }, modifier = Modifier.fillMaxWidth(), label = { Text("HeyGen Avatar ID") }, singleLine = true)
                    OutlinedTextField(value = voiceId, onValueChange = { voiceId = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Voice ID (optional)") }, singleLine = true)
                }
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.fillMaxWidth(), label = { Text(if (heygenAvatarMode) "যে script avatar বলবে" else "ভিডিওর prompt") }, minLines = 3)
                Button(onClick = { pendingAction = if (heygenAvatarMode) "heygen_avatar_create" else "heygen_create" }, enabled = prompt.isNotBlank() && (!heygenAvatarMode || avatarId.isNotBlank()) && !busy) { Text(if (heygenAvatarMode) "Avatar ভিডিও তৈরি" else "ভিডিও তৈরি") }
                OutlinedTextField(value = videoId, onValueChange = { videoId = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Video ID") }, singleLine = true)
                OutlinedButton(onClick = { execute(if (heygenAvatarMode) "heygen_avatar_status" else "heygen_status") }, enabled = videoId.isNotBlank() && !busy) { Text("ভিডিওর status দেখো") }
            }
            else -> {
                OutlinedTextField(value = mediaUrl, onValueChange = { mediaUrl = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Public HTTPS media URL") }, singleLine = true)
                Button(onClick = { pendingAction = "descript_import" }, enabled = mediaUrl.startsWith("https://") && !busy) { Text("Descript-এ media import") }
                OutlinedTextField(value = projectId, onValueChange = { projectId = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Project ID") }, singleLine = true)
                Text(if (descriptImportReady) "Media import complete" else "প্রথমে import status সফল হওয়া পর্যন্ত অপেক্ষা করো।")
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.fillMaxWidth(), label = { Text("কীভাবে edit করবে?") }, minLines = 2)
                Button(onClick = { pendingAction = "descript_edit" }, enabled = projectId.isNotBlank() && prompt.isNotBlank() && descriptImportReady && !busy) { Text("AI edit চালাও") }
                OutlinedTextField(value = jobId, onValueChange = { jobId = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Job ID") }, singleLine = true)
                OutlinedButton(onClick = { execute("descript_status") }, enabled = jobId.isNotBlank() && !busy) { Text("Edit status দেখো") }
            }
        }
        if (busy) CircularProgressIndicator()
        if (status.isNotBlank()) Text(status)
    }

    if (pendingAction.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { pendingAction = "" },
            title = { Text("Paid media action") },
            text = { Text("এই অনুরোধে provider-এর paid credits বা balance খরচ হতে পারে। তুমি কি নিশ্চিত?") },
            confirmButton = {
                TextButton(onClick = {
                    val action = pendingAction
                    pendingAction = ""
                    execute(action)
                }) { Text("নিশ্চিত — চালাও") }
            },
            dismissButton = { TextButton(onClick = { pendingAction = "" }) { Text("বাতিল") } }
        )
    }
}
