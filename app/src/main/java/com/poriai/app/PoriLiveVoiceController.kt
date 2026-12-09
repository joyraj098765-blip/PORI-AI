package com.poriai.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Process
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground-only Gemini Live audio session.
 *
 * Input: 16 kHz, 16-bit, mono PCM in 40 ms frames.
 * Output: 24 kHz, 16-bit, mono PCM, queued away from the WebSocket callback.
 * The caller must obtain RECORD_AUDIO permission before start().
 */
internal class PoriLiveVoiceController(
    private val onStatus: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val running = AtomicBoolean(false)
    private val captureStarted = AtomicBoolean(false)
    private val playbackStarted = AtomicBoolean(false)
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val playbackQueue = LinkedBlockingDeque<ByteArray>(MAX_QUEUED_AUDIO_FRAMES)
    private var socket: WebSocket? = null
    @Volatile private var recorder: AudioRecord? = null
    @Volatile private var player: AudioTrack? = null
    @Volatile private var oboeEngine: PoriOboeAudioEngine? = null
    @Volatile private var captureThread: Thread? = null
    @Volatile private var playbackThread: Thread? = null

    private val sampleRateIn = 16_000
    private val sampleRateOut = 24_000
    private val inputFrameBytes = sampleRateIn * PCM_BYTES_PER_SAMPLE * INPUT_FRAME_MS / 1_000
    @Volatile private var sessionStartedAtMs = 0L
    @Volatile private var firstInputFrameAtMs = 0L
    @Volatile private var firstModelAudioAtMs = 0L
    @Volatile private var firstPlaybackAtMs = 0L
    @Volatile private var lastSpeechEndAtMs = 0L
    @Volatile private var speechStartedAtMs = 0L

    fun start(apiKey: String) {
        if (running.get()) return
        if (apiKey.isBlank()) {
            onError("আগে Gemini API Key সেটিংসে যোগ করো।")
            return
        }
        running.set(true)
        sessionStartedAtMs = SystemClock.elapsedRealtime()
        onStatus("Gemini Live-এ সংযোগ হচ্ছে…")
        val request = Request.Builder()
            .url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey")
            .build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setup = JSONObject()
                    .put("setup", JSONObject()
                        .put("model", "models/gemini-3.8-live")
                        .put("explicitVadSignal", true)
                        .put("generationConfig", JSONObject()
                            .put("responseModalities", JSONArray().put("AUDIO"))
                            .put("speechConfig", JSONObject()
                                .put("languageCode", "bn-BD")
                                .put("voiceConfig", JSONObject()
                                    .put("prebuiltVoiceConfig", JSONObject().put("voiceName", "Kore"))
                                )
                            )
                        )
                        .put("realtimeInputConfig", JSONObject()
                            .put("automaticActivityDetection", JSONObject()
                                .put("startOfSpeechSensitivity", "START_SENSITIVITY_HIGH")
                                .put("endOfSpeechSensitivity", "END_SENSITIVITY_HIGH")
                                .put("prefixPaddingMs", 120)
                                .put("silenceDurationMs", 200)
                            )
                        )
                        .put("systemInstruction", JSONObject().put("parts", JSONArray().put(
                            JSONObject().put("text", "তুমি PORI AI-এর Emilia। সব সময় বাংলায় কথা বলবে। ব্যবহারকারী বাংলা, ইংরেজি বা আরবিতে বললেও উত্তর বাংলায় দেবে। কণ্ঠের ভঙ্গি হবে কোমল, মিষ্টি, বন্ধুত্বপূর্ণ, উষ্ণ ও আবেগ-সচেতন; পরিষ্কার উচ্চারণ ও স্বাভাবিক বিরতি রাখবে। কোনো নির্দিষ্ট অভিনেতা বা চরিত্রের কণ্ঠ নকল করবে না। ব্যবহারকারী কথা থামালে মনোযোগ দিয়ে শুনবে এবং সংক্ষিপ্ত, স্বাভাবিক turn-taking বজায় রাখবে।")
                        )))
                    )
                if (!webSocket.send(setup.toString())) {
                    onError("Gemini Live সেটআপ পাঠানো যায়নি।")
                    stop()
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    if (root.has("setupComplete")) {
                        startCapture()
                        startPlaybackWorker()
                        onStatus("লাইভ শুনছি — কথা বলো")
                    }

                    val voiceActivity = root.optJSONObject("voiceActivity")
                    when (voiceActivity?.optString("type")) {
                        "ACTIVITY_START" -> {
                            speechStartedAtMs = SystemClock.elapsedRealtime()
                            lastSpeechEndAtMs = 0L
                            firstModelAudioAtMs = 0L
                            firstPlaybackAtMs = 0L
                        }
                        "ACTIVITY_END" -> lastSpeechEndAtMs = SystemClock.elapsedRealtime()
                    }

                    val serverContent = root.optJSONObject("serverContent")
                    if (serverContent?.optBoolean("interrupted") == true) {
                        clearPlaybackQueue()
                        onStatus("তোমার কথা শুনছি…")
                    }

                    val parts = serverContent?.optJSONObject("modelTurn")?.optJSONArray("parts")
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val inlineData = parts.optJSONObject(i)?.optJSONObject("inlineData")
                            val data = inlineData?.optString("data")
                            if (!data.isNullOrBlank()) {
                                val pcm = Base64.decode(data, Base64.DEFAULT)
                                if (pcm.isNotEmpty()) enqueuePlayback(pcm)
                            }
                        }
                    }
                    if (serverContent?.optBoolean("turnComplete") == true) {
                        onStatus("তোমার কথা শুনছি…")
                    }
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
        if (!running.get() || !captureStarted.compareAndSet(false, true)) return
        try {
            val nativeEngine = runCatching { PoriOboeAudioEngine() }.getOrNull()
            if (nativeEngine != null && nativeEngine.isCreated && nativeEngine.start()) {
                oboeEngine = nativeEngine
                onStatus("কম-ল্যাটেন্সি Oboe অডিও চালু")
                startNativeCapture(nativeEngine)
                return
            }
            nativeEngine?.release()
            onStatus("Native অডিও অনুপলব্ধ — Android অডিও fallback চালু")
            val min = AudioRecord.getMinBufferSize(
                sampleRateIn, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            require(min > 0) { "এই ডিভাইসে অডিও রেকর্ডিং সাপোর্ট নেই।" }

            val audioRecord = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRateIn,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(min, inputFrameBytes * 4)
            )
            require(audioRecord.state == AudioRecord.STATE_INITIALIZED) {
                "মাইক্রোফোন রেকর্ডার চালু করা যায়নি।"
            }
            recorder = audioRecord
            audioRecord.startRecording()

            val thread = Thread({
                // 640 samples = 40 ms at 16 kHz, mono, 16-bit PCM.
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
                val buffer = ByteArray(inputFrameBytes)
                while (running.get() && !Thread.currentThread().isInterrupted) {
                    val count = audioRecord.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                    if (count < 0) {
                        if (running.get()) {
                            onError("মাইক্রোফোন স্ট্রিমে ত্রুটি হয়েছে: $count")
                            stop()
                        }
                        break
                    }
                    if (count > 0) {
                        if (firstInputFrameAtMs == 0L) {
                            firstInputFrameAtMs = SystemClock.elapsedRealtime()
                            logLatency("first_mic_frame", firstInputFrameAtMs - sessionStartedAtMs)
                        }
                        val chunk = buffer.copyOf(count)
                        if (!sendInputAudioFrame(chunk)) {
                            if (running.get()) onError("লাইভ অডিও পাঠানো যাচ্ছে না বা নেটওয়ার্ক ধীর হয়ে গেছে।")
                            stop()
                            break
                        }
                    }
                }
            }, "PoriLiveAudioCapture").also {
                it.priority = Thread.NORM_PRIORITY
                captureThread = it
                it.start()
            }
        } catch (error: Exception) {
            captureStarted.set(false)
            onError("মাইক্রোফোন চালু করা যায়নি: ${error.message ?: "unknown"}")
            stop()
        }
    }

    private fun startNativeCapture(engine: PoriOboeAudioEngine) {
        captureThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            var nextStatsAt = SystemClock.elapsedRealtime()
            while (running.get() && !Thread.currentThread().isInterrupted) {
                val now = SystemClock.elapsedRealtime()
                if (now >= nextStatsAt) {
                    Log.i(TAG, "oboe_audio_stats=${engine.stats()}")
                    nextStatsAt = now + 5_000
                }
                if (engine.hasError()) {
                    onError("Native অডিও স্ট্রিম বন্ধ হয়েছে। সেশনটি পুনরায় চালু করো।")
                    stop()
                    break
                }
                val chunk = engine.readInputFrame()
                if (chunk == null) {
                    SystemClock.sleep(1)
                    continue
                }
                if (firstInputFrameAtMs == 0L) {
                    firstInputFrameAtMs = SystemClock.elapsedRealtime()
                    logLatency("first_mic_frame", firstInputFrameAtMs - sessionStartedAtMs)
                }
                if (!sendInputAudioFrame(chunk)) {
                    if (running.get()) onError("লাইভ অডিও পাঠানো যাচ্ছে না বা নেটওয়ার্ক ধীর হয়ে গেছে।")
                    stop()
                    break
                }
            }
        }, "PoriOboeCapture").also {
            it.priority = Thread.NORM_PRIORITY
            it.start()
        }
    }

    private fun sendInputAudioFrame(chunk: ByteArray): Boolean {
        val packet = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "audio",
                JSONObject()
                    .put("mimeType", "audio/pcm;rate=16000")
                    .put("data", Base64.encodeToString(chunk, Base64.NO_WRAP))
            )
        )
        val liveSocket = socket
        return liveSocket != null &&
            liveSocket.queueSize() <= MAX_PENDING_WEBSOCKET_BYTES &&
            liveSocket.send(packet.toString())
    }

    private fun startPlaybackWorker() {
        if (!running.get() || !playbackStarted.compareAndSet(false, true)) return
        playbackThread = Thread({
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
                while (running.get() && !Thread.currentThread().isInterrupted) {
                    val pcm = playbackQueue.pollFirst(100, TimeUnit.MILLISECONDS) ?: continue
                    val native = oboeEngine
                    var offset = 0
                    if (native != null) {
                        while (offset < pcm.size && running.get()) {
                            val written = native.writeOutput(pcm, offset, pcm.size - offset)
                            if (written <= 0) {
                                SystemClock.sleep(2)
                            } else {
                                offset += written
                            }
                        }
                    } else {
                        if (player == null) createPlayer(pcm.size)
                        val track = player ?: continue
                        while (offset < pcm.size && running.get()) {
                            val written = track.write(
                                pcm, offset, pcm.size - offset, AudioTrack.WRITE_BLOCKING
                            )
                            if (written < 0) {
                                onError("অডিও প্লেব্যাকে সমস্যা হয়েছে: $written")
                                stop()
                                break
                            }
                            if (written == 0) break
                            offset += written
                        }
                    }
                    if (firstPlaybackAtMs == 0L && offset > 0) {
                        firstPlaybackAtMs = SystemClock.elapsedRealtime()
                        logLatency("first_audio_write_session_ms", firstPlaybackAtMs - sessionStartedAtMs)
                        if (speechStartedAtMs != 0L) {
                            logLatency("speech_start_to_first_audio_write", firstPlaybackAtMs - speechStartedAtMs)
                        }
                        if (firstModelAudioAtMs != 0L) {
                            logLatency("model_audio_to_audio_write", firstPlaybackAtMs - firstModelAudioAtMs)
                        }
                        if (lastSpeechEndAtMs != 0L) {
                            logLatency("speech_end_to_first_audio_write", firstPlaybackAtMs - lastSpeechEndAtMs)
                        }
                    }
                    if (offset > 0) onStatus("PORI কথা বলছে…")
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (error: Exception) {
                if (running.get()) {
                    onError("অডিও চালানো যায়নি: ${error.message ?: "unknown"}")
                    stop()
                }
            }
        }, "PoriLiveAudioPlayback").also {
            it.priority = Thread.NORM_PRIORITY
            it.start()
        }
    }

    private fun createPlayer(firstChunkBytes: Int) {
        val min = AudioTrack.getMinBufferSize(
            sampleRateOut, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        require(min > 0) { "এই ডিভাইসে অডিও আউটপুট সাপোর্ট নেই।" }
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder()
                .setSampleRate(sampleRateOut)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(maxOf(min, firstChunkBytes))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        require(track.state == AudioTrack.STATE_INITIALIZED) { "অডিও প্লেয়ার চালু করা যায়নি।" }
        player = track
        track.play()
    }

    private fun enqueuePlayback(pcm: ByteArray) {
        if (!running.get() || pcm.isEmpty()) return
        if (firstModelAudioAtMs == 0L) {
            firstModelAudioAtMs = SystemClock.elapsedRealtime()
            logLatency("first_model_audio_session_ms", firstModelAudioAtMs - sessionStartedAtMs)
            if (speechStartedAtMs != 0L) {
                logLatency("speech_start_to_first_model_audio", firstModelAudioAtMs - speechStartedAtMs)
            }
            if (lastSpeechEndAtMs != 0L) {
                logLatency("speech_end_to_first_model_audio", firstModelAudioAtMs - lastSpeechEndAtMs)
            }
        }
        // Split model packets into 40 ms frames so the queue has a predictable latency bound.
        val outputFrameBytes = sampleRateOut * PCM_BYTES_PER_SAMPLE * INPUT_FRAME_MS / 1_000
        var offset = 0
        while (offset < pcm.size && running.get()) {
            val end = minOf(offset + outputFrameBytes, pcm.size)
            val frame = pcm.copyOfRange(offset, end)
            // Keep the queue bounded. Drop stale audio rather than letting playback lag grow.
            if (!playbackQueue.offerLast(frame)) {
                playbackQueue.pollFirst()
                playbackQueue.offerLast(frame)
            }
            offset = end
        }
    }

    private fun clearPlaybackQueue() {
        playbackQueue.clear()
        oboeEngine?.flushOutput()
        runCatching {
            player?.let { track ->
                track.pause()
                track.flush()
                if (running.get()) track.play()
            }
        }
    }

    private fun logLatency(stage: String, elapsedMs: Long) {
        // Timing only; never log transcripts, audio, or API credentials.
        Log.i(TAG, "voice_latency_${stage}_ms=$elapsedMs")
    }

    fun stop() {
        if (!running.getAndSet(false)) return

        playbackQueue.clear()
        // Stop and join Kotlin/JNI callers before freeing the native engine handle.
        captureThread?.interrupt()
        playbackThread?.interrupt()
        runCatching { oboeEngine?.stop() }
        runCatching { recorder?.stop() }
        runCatching { captureThread?.takeIf { it !== Thread.currentThread() }?.join(500) }
        runCatching { playbackThread?.takeIf { it !== Thread.currentThread() }?.join(500) }
        runCatching { oboeEngine?.release() }
        oboeEngine = null
        runCatching { recorder?.release() }
        recorder = null
        captureThread = null
        captureStarted.set(false)

        runCatching {
            player?.pause()
            player?.flush()
            player?.stop()
            player?.release()
        }
        player = null
        playbackThread = null
        playbackStarted.set(false)

        socket?.close(1000, "User stopped")
        socket = null
        onStatus("লাইভ সেশন বন্ধ")
    }

    companion object {
        private const val TAG = "PoriLiveVoice"
        private const val PCM_BYTES_PER_SAMPLE = 2
        private const val INPUT_FRAME_MS = 40
        private const val MAX_QUEUED_AUDIO_FRAMES = 12
        private const val MAX_PENDING_WEBSOCKET_BYTES = 64 * 1024L
    }
}
