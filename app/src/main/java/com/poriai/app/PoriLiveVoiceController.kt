package com.poriai.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground-only Gemini Live audio session.
 * Audio is streamed as 16 kHz PCM and returned audio is played at 24 kHz.
 * The caller must obtain RECORD_AUDIO permission before start().
 */
internal class PoriLiveVoiceController(
    private val onStatus: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val running = AtomicBoolean(false)
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private var socket: WebSocket? = null
    private var recorder: AudioRecord? = null
    private var player: AudioTrack? = null
    private var captureThread: Thread? = null
    private val sampleRateIn = 16_000
    private val sampleRateOut = 24_000

    fun start(apiKey: String) {
        if (running.get()) return
        if (apiKey.isBlank()) {
            onError("আগে Gemini API Key সেটিংসে যোগ করো।")
            return
        }
        running.set(true)
        onStatus("Gemini Live-এ সংযোগ হচ্ছে…")
        val request = Request.Builder()
            .url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent")
            .header("x-goog-api-key", apiKey)
            .build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setup = JSONObject()
                    .put("setup", JSONObject()
                        .put("model", "models/gemini-3.8-live")
                        .put("generationConfig", JSONObject().put("responseModalities", org.json.JSONArray().put("AUDIO")))
                        .put("systemInstruction", JSONObject().put("parts", org.json.JSONArray().put(
                            JSONObject().put("text", "You are Emilia, the AI companion inside the PORI AI app. PORI AI is the app name; your companion name is Emilia. Never confuse the user's name with your own. Be warm, helpful, multilingual, and reply naturally in the language the user uses.")
                        )))
                    )
                webSocket.send(setup.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    val apiError = root.optJSONObject("error")
                    if (apiError != null) {
                        val code = apiError.optInt("code", -1)
                        val message = apiError.optString("message", "অজানা Gemini API সমস্যা")
                        onError("Gemini Live API ত্রুটি (কোড $code): $message")
                        stop()
                        return
                    }
                    if (root.has("setupComplete")) {
                        onStatus("লাইভ শুনছি — কথা বলো")
                        startCapture()
                    }
                    val serverContent = root.optJSONObject("serverContent")
                    val parts = serverContent?.optJSONObject("modelTurn")?.optJSONArray("parts")
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val data = parts.optJSONObject(i)?.optJSONObject("inlineData")?.optString("data")
                            if (!data.isNullOrBlank()) playAudio(Base64.decode(data, Base64.DEFAULT))
                        }
                    }
                    if (serverContent?.optBoolean("turnComplete") == true) onStatus("তোমার কথা শুনছি…")
                } catch (error: Exception) {
                    onError("লাইভ অডিও ডেটা পড়তে সমস্যা হয়েছে: ${error.message ?: "unknown"}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onError("Gemini Live সংযোগ ব্যর্থ: ${t.message ?: "network error"}")
                stop()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onStatus("লাইভ সেশন বন্ধ")
                stop()
            }
        })
    }

    private fun startCapture() {
        if (!running.get() || captureThread != null) return
        try {
            val min = AudioRecord.getMinBufferSize(
                sampleRateIn, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            require(min > 0) { "এই ডিভাইসে অডিও রেকর্ডিং সাপোর্ট নেই।" }
            val audioRecord = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRateIn,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(min * 2, 4096)
            )
            recorder = audioRecord
            audioRecord.startRecording()
            captureThread = Thread {
                val buffer = ByteArray(2048) // 64 ms at 16 kHz mono PCM for lower response latency
                while (running.get()) {
                    val count = audioRecord.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        val chunk = ByteArray(count)
                        System.arraycopy(buffer, 0, chunk, 0, count)
                        val packet = JSONObject().put(
                            "realtimeInput",
                            JSONObject().put(
                                "audio",
                                JSONObject()
                                    .put("mimeType", "audio/pcm;rate=16000")
                                    .put("data", Base64.encodeToString(chunk, Base64.NO_WRAP))
                            )
                        )
                        socket?.send(packet.toString())
                    }
                }
            }.apply { name = "PoriLiveAudioCapture"; start() }
        } catch (error: Exception) {
            onError("মাইক্রোফোন চালু করা যায়নি: ${error.message ?: "unknown"}")
            stop()
        }
    }

    @Synchronized
    private fun playAudio(pcm: ByteArray) {
        if (!running.get() || pcm.isEmpty()) return
        try {
            var track = player
            if (track == null) {
                val min = AudioTrack.getMinBufferSize(
                    sampleRateOut, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(AudioFormat.Builder()
                        .setSampleRate(sampleRateOut)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(maxOf(min * 2, pcm.size * 2))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                player = track
                track.play()
            }
            track.write(pcm, 0, pcm.size)
            onStatus("PORI কথা বলছে…")
        } catch (error: Exception) {
            onError("অডিও চালানো যায়নি: ${error.message ?: "unknown"}")
        }
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        captureThread = null
        runCatching { player?.pause(); player?.flush(); player?.stop(); player?.release() }
        player = null
        socket?.close(1000, "User stopped")
        socket = null
        onStatus("লাইভ সেশন বন্ধ")
    }
}
