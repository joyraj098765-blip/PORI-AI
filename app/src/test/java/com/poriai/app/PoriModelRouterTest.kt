package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PoriModelRouterTest {
    private fun settings(provider: PoriProvider) = PoriSettings(
        provider = provider,
        apiKey = "test-key",
        model = "test-model",
        baseUrl = when (provider) {
            PoriProvider.GEMINI -> "https://generativelanguage.googleapis.com/v1beta"
            PoriProvider.OPENAI_COMPATIBLE -> "https://api.openai.com/v1"
            PoriProvider.ANTHROPIC -> "https://api.anthropic.com/v1"
        }
    )

    @Test fun codingUsesOpenAiWhenConfigured() {
        val gemini = settings(PoriProvider.GEMINI)
        val openAi = settings(PoriProvider.OPENAI_COMPATIBLE)
        assertEquals(
            PoriProvider.OPENAI_COMPATIBLE,
            PoriModelRouter.select("এই Kotlin code debug করো", listOf(gemini, openAi), gemini).provider
        )
    }

    @Test fun deepReasoningUsesClaudeWhenConfigured() {
        val gemini = settings(PoriProvider.GEMINI)
        val claude = settings(PoriProvider.ANTHROPIC)
        assertEquals(
            PoriProvider.ANTHROPIC,
            PoriModelRouter.select("এই বিষয়টি গভীরভাবে বিশ্লেষণ ও তুলনা করো", listOf(gemini, claude), gemini).provider
        )
    }

    @Test fun missingPreferredProviderFallsBackOnlyToAnAlreadyConfiguredProfile() {
        val gemini = settings(PoriProvider.GEMINI)
        assertEquals(
            PoriProvider.GEMINI,
            PoriModelRouter.select("এই চুক্তিটি বিশ্লেষণ করো", listOf(gemini), settings(PoriProvider.ANTHROPIC)).provider
        )
    }

    @Test fun ordinaryChatKeepsTheUsersSelectedProvider() {
        val gemini = settings(PoriProvider.GEMINI)
        val claude = settings(PoriProvider.ANTHROPIC)
        assertEquals(
            PoriProvider.GEMINI,
            PoriModelRouter.select("হ্যালো, কেমন আছো?", listOf(gemini, claude), gemini).provider
        )
    }

    @Test fun imageSelectionPrefersCurrentConfiguredProvider() {
        val gemini = settings(PoriProvider.GEMINI)
        val claude = settings(PoriProvider.ANTHROPIC)
        assertEquals(
            PoriProvider.ANTHROPIC,
            PoriModelRouter.selectImageProvider(listOf(gemini, claude), claude).provider
        )
    }
}
