package com.poriai.app

import java.text.Normalizer
import java.util.Locale

/**
 * Small, transparent text-cue detector. It does not infer a person's mental state;
 * it only notices explicit phrases in the current message and is never persisted.
 */
internal enum class PoriEmotion {
    SADNESS, ANXIETY, FRUSTRATION, JOY, NEUTRAL
}

internal data class PoriEmotionSignal(
    val emotion: PoriEmotion,
    val evidenceCount: Int,
    val hasSignal: Boolean
) {
    val promptLabel: String
        get() = when (emotion) {
            PoriEmotion.SADNESS -> "the message contains wording commonly used to express sadness"
            PoriEmotion.ANXIETY -> "the message contains wording commonly used to express worry or anxiety"
            PoriEmotion.FRUSTRATION -> "the message contains wording commonly used to express frustration"
            PoriEmotion.JOY -> "the message contains wording commonly used to express happiness"
            PoriEmotion.NEUTRAL -> "no clear emotion cue was found"
        }
}

internal object PoriEmotionUnderstanding {
    private val cues = linkedMapOf(
        PoriEmotion.SADNESS to listOf("মন খারাপ", "খুব কষ্ট", "দুঃখ লাগছে", "কাঁদতে ইচ্ছে", "একাকী লাগছে", "i feel sad", "feeling down", "i am lonely", "i feel alone", "depressed today", "أنا حزين", "أشعر بالحزن", "أشعر بالوحدة"),
        PoriEmotion.ANXIETY to listOf("ভয় লাগছে", "দুশ্চিন্তা হচ্ছে", "চিন্তায় আছি", "টেনশন হচ্ছে", "ভীষণ উদ্বিগ্ন", "i am worried", "i feel anxious", "i am scared", "feeling nervous", "panic", "أنا قلق", "أشعر بالقلق", "أشعر بالخوف", "خائف"),
        PoriEmotion.FRUSTRATION to listOf("বিরক্ত লাগছে", "রাগ হচ্ছে", "হতাশ হয়ে গেছি", "আর পারছি না", "খুব বিরক্ত", "i am frustrated", "this is annoying", "i am angry", "so frustrating", "أنا غاضب", "أشعر بالإحباط", "هذا مزعج"),
        PoriEmotion.JOY to listOf("খুব খুশি", "অনেক আনন্দ", "দারুণ লাগছে", "আজ ভালো লাগছে", "আমি আনন্দিত", "i am happy", "feeling great", "i am excited", "so joyful", "أنا سعيد", "أشعر بالسعادة", "أنا فرحان")
    )

    fun analyze(message: String): PoriEmotionSignal {
        val normalized = Normalizer.normalize(message.lowercase(Locale.ROOT), Normalizer.Form.NFKC)
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.isBlank()) return PoriEmotionSignal(PoriEmotion.NEUTRAL, 0, false)

        val matches = cues.mapValues { (_, phrases) ->
            phrases.count { phrase -> normalized.contains(phrase) }
        }
        val winner = matches.maxByOrNull { it.value }
        val count = winner?.value ?: 0
        return if (winner == null || count == 0) {
            PoriEmotionSignal(PoriEmotion.NEUTRAL, 0, false)
        } else {
            PoriEmotionSignal(winner.key, count, true)
        }
    }
}
