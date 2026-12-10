package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoriModelRouterTest {
    private fun settings(provider: PoriProvider) = PoriSettings(provider, "test-key", "test-model", when (provider) {
        PoriProvider.GEMINI -> "https://generativelanguage.googleapis.com/v1beta"
        PoriProvider.OPENAI_COMPATIBLE -> "https://api.openai.com/v1"
        PoriProvider.ANTHROPIC -> "https://api.anthropic.com/v1"
    })

    @Test fun codingTasksPreferOpenAiWhenConfigured() {
        val configured = listOf(settings(PoriProvider.GEMINI), settings(PoriProvider.OPENAI_COMPATIBLE))
        assertEquals(PoriProvider.OPENAI_COMPATIBLE, PoriModelRouter.select("Fix this Kotlin code and debug the build", configured, configured.first()).provider)
    }

    @Test fun deepResearchPrefersClaudeWhenConfigured() {
        val configured = listOf(settings(PoriProvider.GEMINI), settings(PoriProvider.ANTHROPIC))
        assertEquals(PoriProvider.ANTHROPIC, PoriModelRouter.select("তথ্য বিশ্লেষণ ও তুলনা করো", configured, configured.first()).provider)
    }

    @Test fun unavailablePreferredProviderFallsBackToConfiguredProvider() {
        val onlyGemini = listOf(settings(PoriProvider.GEMINI))
        assertEquals(PoriProvider.GEMINI, PoriModelRouter.select("Analyze this contract", onlyGemini, settings(PoriProvider.ANTHROPIC)).provider)
    }

    @Test fun webSearchSelectsGeminiOnlyWhenConfigured() {
        assertEquals(null, PoriModelRouter.searchProvider(listOf(settings(PoriProvider.ANTHROPIC))))
        assertEquals(PoriProvider.GEMINI, PoriModelRouter.searchProvider(listOf(settings(PoriProvider.ANTHROPIC), settings(PoriProvider.GEMINI)))?.provider)
    }
}