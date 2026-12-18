package com.poriai.app

import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream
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
                        PoriProvider.ANTHROPIC -> callAnthropic(messages, settings)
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

    /**
     * Streams the first available model tokens to the UI so the user sees a reply
     * as soon as the provider starts generating it. Falls back to the regular
     * non-streaming endpoint when a compatible provider does not expose SSE.
     */
    suspend fun chatStreaming(
        messages: List<PoriChatMessage>,
        settings: PoriSettings,
        onDelta: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        require(settings.apiKey.isNotBlank()) { "সেটিংসে API Key যোগ করো।" }
        require(settings.model.isNotBlank()) { "সেটিংসে Model ID লিখো।" }
        require(messages.isNotEmpty()) { "কোনো মেসেজ পাওয়া যায়নি।" }

        var lastError: Exception? = null
        for (attempt in 1..MAX_ATTEMPTS) {
            val emitted = StringBuilder()
            try {
                val answer = when (settings.provider) {
                    PoriProvider.GEMINI -> streamGemini(messages, settings) { delta ->
                        emitted.append(delta)
                        withContext(Dispatchers.Main) { onDelta(delta) }
                    }
                    PoriProvider.OPENAI_COMPATIBLE -> streamOpenAiCompatible(messages, settings) { delta ->
                        emitted.append(delta)
                        withContext(Dispatchers.Main) { onDelta(delta) }
                    }
                    PoriProvider.ANTHROPIC -> callAnthropic(messages, settings).also { answer ->
                        emitted.append(answer)
                        withContext(Dispatchers.Main) { onDelta(answer) }
                    }
                }
                if (answer.isBlank()) throw IOException("AI খালি উত্তর দিয়েছে।")
                return@withContext answer
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                lastError = error
                if (emitted.isNotEmpty()) {
                    throw IOException("উত্তরের মাঝখানে সংযোগ বিচ্ছিন্ন হয়েছে। আবার পাঠালে নতুন করে চেষ্টা হবে।", error)
                }
                if (error is ApiResponseException && error.statusCode in setOf(404, 405, 501)) {
                    val fallback = chat(messages, settings)
                    withContext(Dispatchers.Main) { onDelta(fallback) }
                    return@withContext fallback
                }
                val retryable = error !is ApiResponseException ||
                    error.statusCode == 408 || error.statusCode == 409 ||
                    error.statusCode == 429 || error.statusCode in 500..599
                if (!retryable || attempt == MAX_ATTEMPTS) break
                delay(700L * attempt)
            }
        }
        throw IOException(lastError?.message ?: "AI সার্ভিসে সংযোগ করা যায়নি।", lastError)
    }

    private suspend fun streamGemini(
        messages: List<PoriChatMessage>,
        settings: PoriSettings,
        onDelta: suspend (String) -> Unit
    ): String {
        val contents = JSONArray()
        val systemText = messages.filter { it.role == "system" || it.role == "developer" }
            .joinToString("\n\n") { it.text }
        messages.filterNot { it.role == "system" || it.role == "developer" }.forEach { message ->
            val role = if (message.role == "assistant") "model" else "user"
            contents.put(JSONObject().put("role", role)
                .put("parts", JSONArray().put(JSONObject().put("text", message.text))))
        }
        if (contents.length() == 0) throw IOException("AI-তে পাঠানোর মতো user message নেই।")
        val body = JSONObject().put("contents", contents)
        if (systemText.isNotBlank()) {
            body.put("systemInstruction", JSONObject().put(
                "parts", JSONArray().put(JSONObject().put("text", systemText))
            ))
        }
        val endpoint = "${settings.baseUrl.trimEnd('/')}/models/${settings.model}:streamGenerateContent?alt=sse"
        return streamRequest(endpoint, body, "x-goog-api-key", settings.apiKey, ::parseGeminiDelta, onDelta)
    }

    private suspend fun streamOpenAiCompatible(
        messages: List<PoriChatMessage>,
        settings: PoriSettings,
        onDelta: suspend (String) -> Unit
    ): String {
        val messageArray = JSONArray()
        messages.forEach { message ->
            messageArray.put(JSONObject().put("role", message.role).put("content", message.text))
        }
        val body = JSONObject()
            .put("model", settings.model)
            .put("messages", messageArray)
            .put("temperature", 0.7)
            .put("stream", true)
        val endpoint = "${settings.baseUrl.trimEnd('/')}/chat/completions"
        return streamRequest(endpoint, body, "Authorization", "Bearer ${settings.apiKey}", ::parseOpenAiDelta, onDelta)
    }

    private suspend fun streamRequest(
        endpoint: String,
        body: JSONObject,
        authHeader: String,
        authValue: String,
        parseDelta: (String) -> String,
        onDelta: suspend (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        require(URL(endpoint).protocol == "https") { "API Base URL অবশ্যই HTTPS হতে হবে।" }
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty(authHeader, authValue.trim())
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                val responseText = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val providerMessage = runCatching {
                    JSONObject(responseText).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("").take(240)
                throw ApiResponseException(
                    status,
                    if (providerMessage.isNotBlank()) "API error ($status): $providerMessage"
                    else "API error ($status). Key, model ও provider settings যাচাই করো।"
                )
            }
            val answer = StringBuilder()
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val payload = line.substringAfter("data:").trim()
                    if (payload.isEmpty() || payload == "[DONE]") continue
                    val delta = parseDelta(payload)
                    if (delta.isNotEmpty()) {
                        answer.append(delta)
                        onDelta(delta)
                    }
                }
            }
            answer.toString().trim()
        } finally {
            connection.disconnect()
        }
    }

    private fun parseGeminiDelta(payload: String): String = runCatching {
        val parts = JSONObject(payload).optJSONArray("candidates")
            ?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            ?: return@runCatching ""
        buildString {
            for (index in 0 until parts.length()) {
                val text = parts.optJSONObject(index)?.optString("text").orEmpty()
                if (text.isNotBlank()) append(text)
            }
        }
    }.getOrDefault("")

    private fun parseOpenAiDelta(payload: String): String = runCatching {
        JSONObject(payload).optJSONArray("choices")
            ?.optJSONObject(0)?.optJSONObject("delta")
            ?.opt("content") as? String ?: ""
    }.getOrDefault("")

    suspend fun analyzeImage(bitmap: Bitmap, settings: PoriSettings, promptOverride: String? = null): String = withContext(Dispatchers.IO) {
        require(settings.apiKey.isNotBlank()) { "সেটিংসে API Key যোগ করো।" }
        val scaled = if (bitmap.width > 1600 || bitmap.height > 1600) {
            val ratio = minOf(1600f / bitmap.width, 1600f / bitmap.height)
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true)
        } else bitmap
        val bytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.toByteArray()
        }
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val prompt = promptOverride ?: "ছবিটি বিশ্লেষণ করো। দৃশ্যের বস্তু, পরিবেশ, দৃশ্যমান লেখা, সম্ভাব্য কার্যকর তথ্য এবং অনিশ্চয়তা বাংলায় বর্ণনা করো। যা নিশ্চিত নও তা অনুমান হিসেবে চিহ্নিত করো।"
        val response = when (settings.provider) {
            PoriProvider.GEMINI -> {
                val parts = JSONArray()
                    .put(JSONObject().put("text", prompt))
                    .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", encoded)))
                val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                request("${settings.baseUrl.trimEnd('/')}/models/${settings.model}:generateContent", body, "x-goog-api-key", settings.apiKey)
            }
            PoriProvider.OPENAI_COMPATIBLE -> {
                val content = JSONArray()
                    .put(JSONObject().put("type", "text").put("text", prompt))
                    .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$encoded")))
                val body = JSONObject().put("model", settings.model).put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
                request("${settings.baseUrl.trimEnd('/')}/chat/completions", body, "Authorization", "Bearer ${settings.apiKey}")
            }
            PoriProvider.ANTHROPIC -> {
                val content = JSONArray()
                    .put(JSONObject().put("type", "text").put("text", prompt))
                    .put(JSONObject().put("type", "image").put("source", JSONObject()
                        .put("type", "base64").put("media_type", "image/jpeg").put("data", encoded)))
                val body = JSONObject().put("model", settings.model).put("max_tokens", 1024)
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
                request("${settings.baseUrl.trimEnd('/')}/messages", body, "x-api-key", settings.apiKey,
                    mapOf("anthropic-version" to "2023-06-01"))
            }
        }
        when (settings.provider) {
            PoriProvider.GEMINI -> response.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.let { parts ->
                (0 until parts.length()).mapNotNull { parts.optJSONObject(it)?.optString("text")?.takeIf(String::isNotBlank) }.joinToString("\\n")
            }.orEmpty()
            PoriProvider.OPENAI_COMPATIBLE -> response.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
            PoriProvider.ANTHROPIC -> response.optJSONArray("content")?.let { blocks ->
                (0 until blocks.length()).mapNotNull { index ->
                    blocks.optJSONObject(index)?.takeIf { it.optString("type") == "text" }?.optString("text")
                }.joinToString("\\n")
            }.orEmpty()
        }.ifBlank { throw IOException("ছবি বিশ্লেষণের উত্তর পাওয়া যায়নি।") }
    }

    private fun callGemini(messages: List<PoriChatMessage>, settings: PoriSettings): String {
        val contents = JSONArray()
        val systemText = messages.filter { it.role == "system" || it.role == "developer" }
            .joinToString("\n\n") { it.text }
        messages.filterNot { it.role == "system" || it.role == "developer" }.forEach { message ->
            val role = if (message.role == "assistant") "model" else "user"
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", message.text)))
            )
        }
        if (contents.length() == 0) throw IOException("AI-তে পাঠানোর মতো user message নেই।")
        // Gemini's systemInstruction is distinct from conversation turns.
        val body = JSONObject().put("contents", contents)
        if (systemText.isNotBlank()) {
            body.put("systemInstruction", JSONObject().put(
                "parts", JSONArray().put(JSONObject().put("text", systemText))
            ))
        }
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

    private fun callAnthropic(messages: List<PoriChatMessage>, settings: PoriSettings): String {
        val systemText = messages
            .filter { it.role == "system" || it.role == "developer" }
            .joinToString("\\n\\n") { it.text }
        val turns = JSONArray()
        messages.filterNot { it.role == "system" || it.role == "developer" }.forEach { message ->
            val role = if (message.role == "assistant") "assistant" else "user"
            turns.put(JSONObject().put("role", role).put("content", message.text))
        }
        if (turns.length() == 0) throw IOException("AI-তে পাঠানোর মতো user message নেই।")
        val body = JSONObject()
            .put("model", settings.model)
            .put("max_tokens", 4096)
            .put("messages", turns)
        if (systemText.isNotBlank()) body.put("system", systemText)
        val response = request(
            "${settings.baseUrl.trimEnd('/')}/messages",
            body,
            "x-api-key",
            settings.apiKey,
            mapOf("anthropic-version" to "2023-06-01")
        )
        val blocks = response.optJSONArray("content") ?: throw IOException("Claude থেকে উত্তর পাওয়া যায়নি।")
        val answer = buildString {
            for (index in 0 until blocks.length()) {
                val block = blocks.optJSONObject(index) ?: continue
                if (block.optString("type") == "text") {
                    if (isNotEmpty()) append("\\n")
                    append(block.optString("text"))
                }
            }
        }.trim()
        if (answer.isBlank()) throw IOException("Claude খালি উত্তর দিয়েছে।")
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

    private fun request(
        endpoint: String,
        body: JSONObject,
        authHeader: String?,
        authValue: String?,
        extraHeaders: Map<String, String> = emptyMap()
    ): JSONObject {
        require(URL(endpoint).protocol == "https") { "API Base URL অবশ্যই HTTPS হতে হবে।" }
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (!authHeader.isNullOrBlank() && !authValue.isNullOrBlank()) setRequestProperty(authHeader, authValue.trim())
            extraHeaders.forEach { (name, value) -> setRequestProperty(name, value) }
        }
        try {
            connection.outputStream.use { output ->
                output.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val providerMessage = runCatching {
                    JSONObject(responseText).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                val safeMessage = providerMessage.take(240)
                throw ApiResponseException(
                    status,
                    if (safeMessage.isNotBlank()) "API error ($status): $safeMessage"
                    else "API error ($status). Key, model ও provider settings যাচাই করো।"
                )
            }
            return JSONObject(responseText)
        } finally {
            connection.disconnect()
        }
    }

    private class ApiResponseException(val statusCode: Int, message: String) : IOException(message)
}
