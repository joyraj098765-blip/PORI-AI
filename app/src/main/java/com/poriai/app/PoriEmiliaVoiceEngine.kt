package com.poriai.app

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Bengali Emilia voice preset backed by Gemini 3.8 Flash TTS.
 * Uses a prebuilt licensed voice and style direction; it does not clone an actor.
 */
class PoriEmiliaVoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val requestId = AtomicLong(0)
    private val client = OkHttpClient.Builder()
        .callTimeout(45, TimeUnit.SECONDS)
        .build()
    private var pending: Future<*>? = null
    private var player: MediaPlayer? = null

    fun speak(text: String, apiKey: String, onFallback: () -> Unit) {
        val cleanText = text.trim()
        val id = requestId.incrementAndGet()
        pending?.cancel(true)
        main.post { releasePlayer() }
        if (cleanText.isEmpty() || apiKey.isBlank()) {
            main.post {
                if (requestId.get() == id) onFallback()
            }
            return
        }
        pending = executor.submit {
            try {
                val annotation = JSONObject()
                    .put("type", "speech_metadata")
                    .put(
                        "style",
                        "Speak only in Bengali as used in Bangladesh. Use a gentle, sweet, warm, friendly, " +
                            "feminine conversational delivery with a soft soothing timbre, clear natural Bengali " +
                            "pronunciation, relaxed pacing, natural pauses and subtle emotional expression. " +
                            "Sound like a caring companion, not a narrator. Keep this vocal character consistent. " +
                            "Do not imitate or reproduce any existing actor's identifiable voice."
                    )
                val textPart = JSONObject()
                    .put("type", "text")
                    .put("text", cleanText)
                    .put("annotations", JSONArray().put(annotation))
                val inputTurn = JSONObject()
                    .put("type", "user_input")
                    .put("content", JSONArray().put(textPart))
                val speechConfig = JSONArray().put(JSONObject().put("voice", "Kore"))
                val body = JSONObject()
                    .put("model", MODEL)
                    .put("input", JSONArray().put(inputTurn))
                    .put("response_format", JSONObject().put("type", "audio"))
                    .put("generation_config", JSONObject().put("speech_config", speechConfig))

                val request = Request.Builder()
                    .url(ENDPOINT)
                    .header("x-goog-api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Emilia voice service returned HTTP ${response.code}")
                    }
                    val responseText = response.body?.string()
                        ?: throw IllegalStateException("Emilia voice service returned an empty response")
                    val root = JSONObject(responseText)
                    val audioData = extractAudio(root)
                        ?: throw IllegalStateException("No audio was returned by Emilia voice service")
                    val audioBytes = android.util.Base64.decode(audioData, android.util.Base64.DEFAULT)
                    val audioFile = File(appContext.cacheDir, "emilia_voice_${id}.wav")
                    audioFile.writeBytes(audioBytes)
                    main.post {
                        if (requestId.get() != id) {
                            audioFile.delete()
                            return@post
                        }
                        play(audioFile, onFallback)
                    }
                }
            } catch (_: Exception) {
                main.post {
                    if (requestId.get() == id) onFallback()
                }
            }
        }
    }

    fun stop() {
        requestId.incrementAndGet()
        pending?.cancel(true)
        pending = null
        main.post { releasePlayer() }
    }

    fun close() {
        stop()
        executor.shutdownNow()
        client.dispatcher.cancelAll()
    }

    private fun extractAudio(root: JSONObject): String? {
        root.optJSONObject("output_audio")?.optString("data")?.takeIf { it.isNotBlank() }?.let { return it }
        val steps = root.optJSONArray("steps") ?: return null
        for (i in steps.length() - 1 downTo 0) {
            val step = steps.optJSONObject(i) ?: continue
            if (step.optString("type") != "model_output") continue
            val content = step.optJSONArray("content") ?: continue
            for (j in content.length() - 1 downTo 0) {
                val part = content.optJSONObject(j) ?: continue
                if (part.optString("type") == "audio") {
                    part.optString("data").takeIf { it.isNotBlank() }?.let { return it }
                }
            }
        }
        return null
    }

    private fun play(file: File, onFallback: () -> Unit) {
        releasePlayer()
        val media = MediaPlayer()
        player = media
        try {
            media.setDataSource(file.absolutePath)
            media.setOnCompletionListener {
                releasePlayer()
                file.delete()
            }
            media.setOnErrorListener { _, _, _ ->
                releasePlayer()
                file.delete()
                onFallback()
                true
            }
            media.setOnPreparedListener { it.start() }
            media.prepareAsync()
        } catch (_: Exception) {
            releasePlayer()
            file.delete()
            onFallback()
        }
    }

    private fun releasePlayer() {
        player?.let { current ->
            runCatching { current.setOnCompletionListener(null); current.setOnErrorListener(null); current.stop() }
            runCatching { current.release() }
        }
        player = null
    }

    private companion object {
        const val MODEL = "gemini-3.8-flash-tts"
        const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
