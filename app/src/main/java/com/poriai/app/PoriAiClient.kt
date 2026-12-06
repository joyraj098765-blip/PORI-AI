package com.poriai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object PoriAiClient {
    suspend fun loadMemory(accessToken: String): String = withContext(Dispatchers.IO) {
        val connection = (URL(BuildConfig.SUPABASE_URL + "/functions/v1/pori-chat").openConnection() as HttpURLConnection).apply {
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
                it.write(JSONObject().put("action", "memory_get").toString().toByteArray(Charsets.UTF_8))
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
            if (status !in 200..299) throw IllegalStateException(json.optString("error").ifBlank { "মেমোরি লোড করা যায়নি (HTTP $status)" })
            json.optString("memory")
        } finally {
            connection.disconnect()
        }
    }

    suspend fun saveMemory(accessToken: String, memory: String): String = withContext(Dispatchers.IO) {
        val connection = (URL(BuildConfig.SUPABASE_URL + "/functions/v1/pori-chat").openConnection() as HttpURLConnection).apply {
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
            val body = JSONObject().put("action", "memory_save").put("memory", memory.take(4000))
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
            if (status !in 200..299) throw IllegalStateException(json.optString("error").ifBlank { "মেমোরি সংরক্ষণ হয়নি (HTTP $status)" })
            json.optString("memory", memory)
        } finally {
            connection.disconnect()
        }
    }

    suspend fun sendMessage(accessToken: String, history: List<Pair<String, String>>, memory: String = ""): String =
        withContext(Dispatchers.IO) {
            val messages = JSONArray()
            history.takeLast(20).forEach { (role, content) ->
                messages.put(JSONObject().put("role", role).put("content", content))
            }
            val body = JSONObject()
                .put("messages", messages)
                .put("memory", memory.take(4000))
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
                val json = try { if (raw.isBlank()) JSONObject() else JSONObject(raw) } catch (_: Exception) { null }
                if (status !in 200..299) {
                    val serverMessage = json?.optString("error").orEmpty()
                    val fallback = raw.trim().take(180).ifBlank { "কোনো বিস্তারিত পাওয়া যায়নি" }
                    throw IllegalStateException(serverMessage.ifBlank { "AI সার্ভার ত্রুটি (HTTP $status): $fallback" })
                }
                json?.optString("reply")?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("AI সার্ভার সঠিক JSON উত্তর দেয়নি (HTTP $status): ${raw.trim().take(180)}")
            } finally {
                connection.disconnect()
            }
        }
}
