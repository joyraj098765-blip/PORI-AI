package com.poriai.app

import android.content.Context

/**
 * User-selectable response and local TTS profiles. These profiles share the configured
 * PORI model and do not represent separate third-party AI services.
 */
internal enum class PoriPersona(
    val label: String,
    val replyLabel: String,
    val systemPrompt: String,
    val voiceProfile: Pair<Float, Float>
) {
    PORI(
        label = "PORI",
        replyLabel = "PORI AI",
        systemPrompt = "Persona: PORI. Be the balanced default Bengali-first assistant: accurate, practical, calm, transparent about uncertainty, and adapt detail to the user's request.",
        voiceProfile = 1.0f to 1.0f
    ),
    SONIC(
        label = "SONIC",
        replyLabel = "SONIC",
        systemPrompt = "Persona: SONIC. Be a fast-response assistant. Lead with the answer, use short direct spoken Bengali, prioritize actionable steps, avoid filler, and preserve essential safety and accuracy. Do not claim faster hardware or a separate model.",
        voiceProfile = 1.12f to 1.0f
    ),
    MYRA(
        label = "MYRA",
        replyLabel = "MYRA",
        systemPrompt = "Persona: MYRA. Be a warm, friendly, patient conversational assistant. Use natural Bengali, gentle phrasing, and thoughtful follow-up when useful. Be supportive without claiming human emotions, identity, or a personal relationship.",
        voiceProfile = 0.94f to 1.08f
    );

    companion object {
        fun fromStored(value: String?): PoriPersona =
            entries.firstOrNull { it.name == value } ?: PORI
    }
}

internal class PoriPersonaStore(context: Context) {
    private val preferences = context.getSharedPreferences("pori_persona", Context.MODE_PRIVATE)

    fun load(): PoriPersona = PoriPersona.fromStored(preferences.getString("selected_persona", null))

    fun save(persona: PoriPersona) {
        preferences.edit().putString("selected_persona", persona.name).apply()
    }
}
