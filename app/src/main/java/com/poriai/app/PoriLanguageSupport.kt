package com.poriai.app

import android.content.Context
import java.util.Locale

/** Script-based language routing for the languages PORI currently exposes in its voice settings. */
internal object PoriLanguageSupport {
    private const val PREFS = "pori_language_settings"
    private const val KEY_SPEECH_LANGUAGE = "speech_language_tag"
    const val BENGALI = "bn-BD"
    const val ENGLISH = "en-US"
    const val ARABIC = "ar-SA"

    fun loadPreferredSpeechLanguage(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SPEECH_LANGUAGE, BENGALI)
            ?.takeIf { it in supportedLanguageTags() } ?: BENGALI

    fun savePreferredSpeechLanguage(context: Context, languageTag: String) {
        require(languageTag in supportedLanguageTags()) { "Unsupported speech language" }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SPEECH_LANGUAGE, languageTag).apply()
    }

    fun supportedLanguageTags(): Set<String> = setOf(BENGALI, ENGLISH, ARABIC)

    /** Detects dominant writing script, not nationality or spoken-language identity. */
    fun detectLanguageTag(text: String): String {
        var bengali = 0
        var arabic = 0
        var latin = 0
        text.codePoints().forEach { codePoint ->
            when (Character.UnicodeBlock.of(codePoint)) {
                Character.UnicodeBlock.BENGALI -> bengali++
                Character.UnicodeBlock.ARABIC,
                Character.UnicodeBlock.ARABIC_PRESENTATION_FORMS_A,
                Character.UnicodeBlock.ARABIC_PRESENTATION_FORMS_B -> arabic++
                Character.UnicodeBlock.BASIC_LATIN,
                Character.UnicodeBlock.LATIN_1_SUPPLEMENT,
                Character.UnicodeBlock.LATIN_EXTENDED_A,
                Character.UnicodeBlock.LATIN_EXTENDED_B -> if (Character.isLetter(codePoint)) latin++
                else -> Unit
            }
        }
        val max = maxOf(bengali, arabic, latin)
        if (max == 0) return BENGALI
        return when (max) {
            bengali -> BENGALI
            arabic -> ARABIC
            else -> ENGLISH
        }
    }

    fun localeFor(languageTag: String): Locale =
        Locale.forLanguageTag(if (languageTag in supportedLanguageTags()) languageTag else BENGALI)
}
