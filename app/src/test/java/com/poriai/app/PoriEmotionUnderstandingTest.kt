package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoriEmotionUnderstandingTest {
    @Test fun detectsExplicitBengaliSadnessCue() {
        val signal = PoriEmotionUnderstanding.analyze("আজ আমার খুব মন খারাপ")
        assertEquals(PoriEmotion.SADNESS, signal.emotion)
        assertTrue(signal.hasSignal)
    }

    @Test fun detectsEnglishWorryCue() {
        val signal = PoriEmotionUnderstanding.analyze("I feel anxious about tomorrow")
        assertEquals(PoriEmotion.ANXIETY, signal.emotion)
        assertTrue(signal.hasSignal)
    }

    @Test fun doesNotInventAnEmotionForNeutralText() {
        val signal = PoriEmotionUnderstanding.analyze("আজ আকাশ পরিষ্কার")
        assertEquals(PoriEmotion.NEUTRAL, signal.emotion)
        assertFalse(signal.hasSignal)
    }

    @Test fun ignoresBlankMessages() {
        assertFalse(PoriEmotionUnderstanding.analyze("   ").hasSignal)
    }

    @Test fun detectsArabicJoyCue() {
        val signal = PoriEmotionUnderstanding.analyze("أنا سعيد اليوم")
        assertEquals(PoriEmotion.JOY, signal.emotion)
        assertTrue(signal.hasSignal)
    }
}
