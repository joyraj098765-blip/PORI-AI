package com.poriai.app

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class PoriVisemeEvent(val offsetMs: Int, val visemeId: Int)
data class PoriSpeechPayload(val audio: ByteArray, val visemes: List<PoriVisemeEvent>)

object PoriTtsClient {
    private const val BASE_URL = BuildConfig.SUPABASE_URL
    private const val PUBLISHABLE_KEY = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    suspend fun synthesize(accessToken: String, text: String, gender: String, age: String): PoriSpeechPayload =
        withContext(Dispatchers.IO) {
            require(text.isNotBlank()) { "Speech text is empty." }
            require(text.length <= 2500) { "Speech text is too long." }
            val body = JSONObject().put("text", text).put("gender", "female").put("age", age)
            val connection = (URL("$BASE_URL/functions/v1/pori-tts").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("apikey", PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            try {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val responseText = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    throw IllegalStateException(runCatching { JSONObject(responseText).optString("error") }
                        .getOrNull()?.takeIf { it.isNotBlank() } ?: "Neural TTS request failed (HTTP $status).")
                }
                val response = JSONObject(responseText)
                val encodedAudio = response.optString("audioBase64")
                if (encodedAudio.isBlank()) throw IllegalStateException("TTS response did not include audio.")
                val audio = Base64.decode(encodedAudio, Base64.DEFAULT)
                val events = mutableListOf<PoriVisemeEvent>()
                response.optJSONArray("visemes")?.let { array ->
                    for (i in 0 until array.length()) {
                        val event = array.optJSONObject(i) ?: continue
                        events += PoriVisemeEvent(event.optInt("offsetMs").coerceAtLeast(0), event.optInt("visemeId"))
                    }
                }
                PoriSpeechPayload(audio, events)
            } finally { connection.disconnect() }
        }
}
