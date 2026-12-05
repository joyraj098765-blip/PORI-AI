package com.poriai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object PoriAiClient {
    suspend fun sendMessage(accessToken: String, history: List<Pair<String, String>>): String =
        withContext(Dispatchers.IO) {
            val messages = JSONArray()
            history.takeLast(20).forEach { (role, content) ->
                messages.put(JSONObject().put("role", role).put("content", content))
            }
            val body = JSONObject().put("messages", messages)
            val connection = (URL(BuildConfig.SUPABASE_URL + "/functions/v1/pori-chat").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 60000
                doOutput = true
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            try {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
                if (status !in 200..299) {
                    throw IllegalStateException(json.optString("error").ifBlank { "AI অনুরোধ ব্যর্থ হয়েছে (HTTP $status)।" })
                }
                json.optString("reply").takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("AI কোনো উত্তর দেয়নি।")
            } finally {
                connection.disconnect()
            }
        }
}
