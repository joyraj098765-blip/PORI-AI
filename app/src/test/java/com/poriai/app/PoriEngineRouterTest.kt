package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoriEngineRouterTest {
    private val gemini = PoriSettings(
        provider = PoriProvider.GEMINI,
        apiKey = "test-key",
        model = "gemini-test",
        baseUrl = "https://generativelanguage.googleapis.com/v1beta"
    )

    private val openAi = PoriSettings(
        provider = PoriProvider.OPENAI_COMPATIBLE,
        apiKey = "test-key",
        model = "test-model",
        baseUrl = "https://api.openai.com/v1"
    )


    private val claude = PoriSettings(
        provider = PoriProvider.ANTHROPIC,
        apiKey = "test-key",
        model = "claude-sonnet-4-5",
        baseUrl = "https://api.anthropic.com/v1"
    )

    @Test fun classifiesImageAndLiveAudioBeforeTextIntent() {
        assertEquals(PoriEngineRouter.Task.IMAGE_UNDERSTANDING,
            PoriEngineRouter.classify("এই ছবিটি বিশ্লেষণ করো", hasImage = true))
        assertEquals(PoriEngineRouter.Task.LIVE_AUDIO,
            PoriEngineRouter.classify("সাধারণ কথা", hasImage = true, liveAudio = true))
    }

    @Test fun recommendsTaskSpecificFamilies() {
        assertEquals(PoriEngineRouter.EngineFamily.HIGGSFIELD,
            PoriEngineRouter.route(PoriEngineRouter.Task.VIDEO_CREATION, gemini).recommended)
        assertEquals(PoriEngineRouter.EngineFamily.HEYGEN,
            PoriEngineRouter.route(PoriEngineRouter.Task.AVATAR_VIDEO, gemini).recommended)
        assertEquals(PoriEngineRouter.EngineFamily.DESCRIPT,
            PoriEngineRouter.route(PoriEngineRouter.Task.AUDIO_VIDEO_EDITING, gemini).recommended)
    }

    @Test fun neverClaimsUnconfiguredEngineIsExecutable() {
        val route = PoriEngineRouter.route(PoriEngineRouter.Task.VIDEO_CREATION, gemini)
        assertEquals(PoriProvider.GEMINI, route.executableProvider)
        assertTrue(route.integrationRequired)
        assertEquals(null, route.fallbackProvider)
    }

    @Test fun marksConfiguredMatchingProviderAsReady() {
        val route = PoriEngineRouter.route(PoriEngineRouter.Task.IMAGE_UNDERSTANDING, gemini)
        assertFalse(route.integrationRequired)
        assertTrue(route.explanation.contains("সংযুক্ত আছে"))
    }


    @Test fun recommendsClaudeForDeepReasoning() {
        val route = PoriEngineRouter.route(PoriEngineRouter.Task.DEEP_REASONING, claude)
        assertEquals(PoriEngineRouter.EngineFamily.ANTHROPIC, route.recommended)
        assertFalse(route.integrationRequired)
    }

    @Test fun detectsCodeAndReasoningTasks() {
        assertEquals(PoriEngineRouter.Task.CODING, PoriEngineRouter.classify("এই Kotlin code debug করো"))
        assertEquals(PoriEngineRouter.Task.DEEP_REASONING, PoriEngineRouter.classify("কারণ বিশ্লেষণ করে তুলনা করো"))
    }
}
