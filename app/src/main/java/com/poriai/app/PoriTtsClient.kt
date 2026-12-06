package com.poriai.app

/**
 * Cloud neural TTS is intentionally bypassed while Azure Speech credentials are not
 * configured. MainActivity catches this signal and immediately uses Android's
 * built-in TextToSpeech engine, including its onRangeStart callbacks for lip sync.
 *
 * Keep the payload/event types so Azure viseme playback can be restored later
 * without changing the fairy rendering interface.
 */
data class PoriVisemeEvent(val offsetMs: Int, val visemeId: Int)
data class PoriSpeechPayload(val audio: ByteArray, val visemes: List<PoriVisemeEvent>)

object PoriTtsClient {
    suspend fun synthesize(accessToken: String, text: String, gender: String, age: String): PoriSpeechPayload {
        require(text.isNotBlank()) { "Speech text is empty." }
        require(text.length <= 2500) { "Speech text is too long." }
        throw IllegalStateException("Azure Speech is not configured; use Android female TTS.")
    }
}
