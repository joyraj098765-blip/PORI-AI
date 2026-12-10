package com.poriai.app

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class PoriAgentRoute(
    val toolName: String?,
    val args: JSONObject,
    val spokenResponse: String
)

internal data class PoriPendingAgentAction(
    val skillId: PoriSkillId,
    val input: String,
    val title: String
)

internal object PoriAgentWorkerClient {
    private const val TOOL_CATALOG = """
open_web: args.url (HTTPS website URL). Opens the browser only after user confirmation.
dial_number: args.phone (phone number). Opens the dialer only after user confirmation; never places a call.
compose_sms: args.phone (recipient phone number). Opens the SMS composer only after user confirmation; never sends.
compose_email: args.to (email address). Opens the email composer only after user confirmation; never sends.
open_maps: args.query (place or address). Opens a map search only after user confirmation.
Do not select a tool if required arguments are missing. For any unsupported action, return tool_name null and explain.
"""

    suspend fun route(
        workerUrl: String,
        workerToken: String,
        command: String,
        conversationContext: String = ""
    ): PoriAgentRoute = withContext(Dispatchers.IO) {
        val endpoint = workerUrl.trim()
        require(endpoint.startsWith("https://") && URL(endpoint).host.isNotBlank()) {
            "Agent Worker URL অবশ্যই বৈধ HTTPS URL হতে হবে।"
        }
        require(workerToken.isNotBlank()) { "PORI Agent Worker Token Settings-এ যোগ করো।" }
        require(command.isNotBlank() && command.length <= 8000) { "কমান্ডটি ফাঁকা অথবা অতিরিক্ত বড়।" }
        val body = JSONObject()
            .put("command", command)
            .put("tools", TOOL_CATALOG)
            .put("conversationContext", conversationContext.take(12_000))
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $workerToken")
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrElse {
                throw IOException("Agent Worker থেকে বৈধ JSON পাওয়া যায়নি (HTTP $status)।")
            }
            if (status !in 200..299) {
                throw IOException(json.optString("error").ifBlank {
                    json.optString("spoken_response").ifBlank { "Agent Worker সংযোগ ব্যর্থ (HTTP $status)।" }
                })
            }
            PoriAgentRoute(
                toolName = json.optString("tool_name").takeUnless { it.isBlank() || it == "null" },
                args = json.optJSONObject("args") ?: JSONObject(),
                spokenResponse = json.optString("spoken_response").ifBlank { "PORI কোনো উত্তর পায়নি।" }
            )
        } finally {
            connection.disconnect()
        }
    }

    fun toPendingAction(route: PoriAgentRoute): PoriPendingAgentAction? {
        val name = route.toolName ?: return null
        val args = route.args
        return when (name) {
            "open_web" -> PoriPendingAgentAction(
                PoriSkillId.OPEN_WEB, args.optString("url"), "ওয়েবসাইট খুলবে"
            ).takeIf { it.input.isNotBlank() }
            "dial_number" -> PoriPendingAgentAction(
                PoriSkillId.DIAL_NUMBER, args.optString("phone"), "ডায়ালার খুলবে"
            ).takeIf { it.input.isNotBlank() }
            "compose_sms" -> PoriPendingAgentAction(
                PoriSkillId.COMPOSE_SMS, args.optString("phone"), "SMS খসড়া খুলবে"
            ).takeIf { it.input.isNotBlank() }
            "compose_email" -> PoriPendingAgentAction(
                PoriSkillId.COMPOSE_EMAIL, args.optString("to"), "ইমেইল খসড়া খুলবে"
            ).takeIf { it.input.isNotBlank() }
            "open_maps" -> PoriPendingAgentAction(
                PoriSkillId.OPEN_MAPS, args.optString("query"), "Maps-এ খুঁজবে"
            ).takeIf { it.input.isNotBlank() }
            else -> null
        }
    }
}
