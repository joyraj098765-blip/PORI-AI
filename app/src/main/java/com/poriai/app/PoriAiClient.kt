package com.poriai.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class PoriChatMessage(val role: String, val text: String)

object PoriAiClient {
    private const val MAX_ATTEMPTS = 3

    suspend fun chat(messages: List<PoriChatMessage>, settings: PoriSettings): String =
        withContext(Dispatchers.IO) {
            require(settings.apiKey.isNotBlank()) { "সেটিংসে API Key যোগ করো।" }
            require(settings.model.isNotBlank()) { "সেটিংসে Model ID লিখো।" }
            require(messages.isNotEmpty()) { "কোনো মেসেজ পাওয়া যায়নি।" }

            var lastError: Exception? = null
            for (attempt in 1..MAX_ATTEMPTS) {
                try {
                    return@withContext when (settings.provider) {
                        PoriProvider.GEMINI -> callGemini(messages, settings)
                        PoriProvider.OPENAI_COMPATIBLE -> callOpenAiCompatible(messages, settings)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    lastError = error
                    val retryable = error !is ApiResponseException ||
                        error.statusCode == 408 || error.statusCode == 409 ||
                        error.statusCode == 429 || error.statusCode in 500..599
                    if (!retryable || attempt == MAX_ATTEMPTS) break
                    delay(700L * attempt)
                }
            }
            throw IOException(
                lastError?.message ?: "AI সার্ভিসে সংযোগ করা যায়নি।",
                lastError
            )
        }

    private fun callGemini(messages: List<PoriChatMessage>, settings: PoriSettings): String {
        val contents = JSONArray()
        messages.forEach { message ->
            val role = if (message.role == "assistant") "model" else "user"
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", message.text)))
            )
        }
        val body = JSONObject()
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("temperature", 0.7))
        val endpoint = "${settings.baseUrl.trimEnd('/')}/models/${settings.model}:generateContent"
        val response = request(endpoint, body, "x-goog-api-key", settings.apiKey)
        val candidates = response.optJSONArray("candidates")
            ?: throw IOException("AI থেকে কোনো উত্তর আসেনি।")
        val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            ?: throw IOException("AI-এর উত্তর পড়া যায়নি।")
        val answer = buildString {
            for (i in 0 until parts.length()) {
                val text = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (text.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(text)
                }
            }
        }.trim()
        if (answer.isBlank()) throw IOException("AI খালি উত্তর দিয়েছে।")
        return answer
    }

    private fun callOpenAiCompatible(messages: List<PoriChatMessage>, settings: PoriSettings): String {
        val messageArray = JSONArray()
        messages.forEach { message ->
            messageArray.put(JSONObject().put("role", message.role).put("content", message.text))
        }
        val body = JSONObject()
            .put("model", settings.model)
            .put("messages", messageArray)
            .put("temperature", 0.7)
        val endpoint = "${settings.baseUrl.trimEnd('/')}/chat/completions"
        val response = request(endpoint, body, "Authorization", "Bearer ${settings.apiKey}")
        val answer = response.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?.trim()
            .orEmpty()
        if (answer.isBlank()) throw IOException("AI খালি উত্তর দিয়েছে।")
        return answer
    }

    private fun request(endpoint: String, body: JSONObject, authHeader: String?, authValue: String?): JSONObject {
        require(URL(endpoint).protocol == "https") { "API Base URL অবশ্যই HTTPS হতে হবে।" }
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (!authHeader.isNullOrBlank() && !authValue.isNullOrBlank()) setRequestProperty(authHeader, authValue)
        }
        try {
            connection.outputStream.use { output ->
                output.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                throw ApiResponseException(status, "API error ($status). Key, model ও provider settings যাচাই করো।")
            }
            return JSONObject(responseText)
        } finally {
            connection.disconnect()
        }
    }

    private class ApiResponseException(val statusCode: Int, message: String) : IOException(message)
}
