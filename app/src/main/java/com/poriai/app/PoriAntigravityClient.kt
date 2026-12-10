package com.poriai.app

import android.content.Context
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class PoriAutonomousInteraction(
    val interactionId: String,
    val environmentId: String?,
    val status: String,
    val outputText: String,
    val error: String?
)

internal data class PoriAutonomousSession(
    val interactionId: String,
    val environmentId: String
)

internal class PoriAgentSessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("pori_agent_session", Context.MODE_PRIVATE)

    fun load(): PoriAutonomousSession? {
        val interactionId = prefs.getString("interaction_id", null).orEmpty()
        val environmentId = prefs.getString("environment_id", null).orEmpty()
        return if (interactionId.isNotBlank() && environmentId.isNotBlank()) {
            PoriAutonomousSession(interactionId, environmentId)
        } else null
    }

    fun save(session: PoriAutonomousSession) {
        prefs.edit()
            .putString("interaction_id", session.interactionId)
            .putString("environment_id", session.environmentId)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}

internal object PoriAntigravityClient {
    suspend fun start(
        workerUrl: String,
        workerToken: String,
        task: String,
        previousSession: PoriAutonomousSession? = null
    ): PoriAutonomousInteraction = withContext(Dispatchers.IO) {
        val base = workerUrl.trim().trimEnd('/')
        require(base.startsWith("https://") && URL(base).host.isNotBlank()) {
            "Agent Worker URL অবশ্যই বৈধ HTTPS URL হতে হবে।"
        }
        require(workerToken.isNotBlank()) { "PORI Agent Worker Token Settings-এ যোগ করো।" }
        require(task.isNotBlank() && task.length <= 8000) { "কাজের নির্দেশ ফাঁকা অথবা অতিরিক্ত বড়।" }
        val body = JSONObject()
            .put("task", task)
        previousSession?.let {
            body.put("previous_interaction_id", it.interactionId)
                .put("environment_id", it.environmentId)
        }
        request(
            url = "$base/autonomous",
            token = workerToken,
            method = "POST",
            body = body
        )
    }

    suspend fun status(
        workerUrl: String,
        workerToken: String,
        interactionId: String
    ): PoriAutonomousInteraction = withContext(Dispatchers.IO) {
        val base = workerUrl.trim().trimEnd('/')
        require(base.startsWith("https://") && URL(base).host.isNotBlank()) {
            "Agent Worker URL অবশ্যই বৈধ HTTPS URL হতে হবে।"
        }
        require(workerToken.isNotBlank()) { "PORI Agent Worker Token Settings-এ যোগ করো।" }
        require(interactionId.matches(Regex("[A-Za-z0-9_-]{1,200}"))) { "Interaction ID সঠিক নয়।" }
        request(
            url = "$base/autonomous/$interactionId",
            token = workerToken,
            method = "GET",
            body = null
        )
    }

    private fun request(
        url: String,
        token: String,
        method: String,
        body: JSONObject?
    ): PoriAutonomousInteraction {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrElse {
                throw IOException("Antigravity Worker থেকে বৈধ JSON পাওয়া যায়নি (HTTP $statusCode)।")
            }
            if (statusCode !in 200..299) {
                throw IOException(json.optString("error").ifBlank {
                    "Antigravity Agent সংযোগ ব্যর্থ (HTTP $statusCode)।"
                })
            }
            return PoriAutonomousInteraction(
                interactionId = json.optString("interaction_id"),
                environmentId = json.optString("environment_id").takeUnless { it.isBlank() || it == "null" },
                status = json.optString("status", "unknown"),
                outputText = json.optString("output_text"),
                error = json.optString("error").takeUnless { it.isBlank() || it == "null" }
            )
        } finally {
            connection.disconnect()
        }
    }
}
