package com.poriai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object PoriTtsClient {
    private const val BASE_URL = BuildConfig.SUPABASE_URL
    private const val PUBLISHABLE_KEY = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    suspend fun synthesize(
        accessToken: String,
        text: String,
        gender: String,
        age: String
    ): ByteArray = withContext(Dispatchers.IO) {
        require(text.isNotBlank()) { "Speech text is empty." }
        require(text.length <= 2500) { "Speech text is too long." }
        val body = JSONObject()
            .put("text", text)
            .put("gender", if (gender == "male") "male" else "female")
            .put("age", age)
        val connection = (URL("$BASE_URL/functions/v1/pori-tts").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12000
            readTimeout = 35000
            doOutput = true
            setRequestProperty("apikey", PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "audio/mpeg")
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException(
                    runCatching { JSONObject(detail).optString("error") }.getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: "Neural TTS is not configured (HTTP $status)."
                )
            }
            val contentType = connection.contentType.orEmpty()
            if (!contentType.startsWith("audio/")) {
                throw IllegalStateException("Neural TTS returned an invalid audio response.")
            }
            val audio = connection.inputStream.use { it.readBytes() }
            if (audio.isEmpty()) throw IllegalStateException("Neural TTS returned empty audio.")
            audio
        } finally {
            connection.disconnect()
        }
    }
}
