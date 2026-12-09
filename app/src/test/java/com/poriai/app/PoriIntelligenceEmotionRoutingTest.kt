package com.poriai.app

import org.junit.Assert.assertTrue
import org.junit.Test

class PoriIntelligenceEmotionRoutingTest {
    @Test fun routesExplicitEmotionCueToEmpathyModule() {
        val question = "আজ আমার খুব মন খারাপ"
        val run = PoriIntelligenceRuntime.prepare(
            question = question,
            conversation = listOf(PoriChatMessage("user", question)),
            memories = emptyList(),
            agentMode = false
        )
        assertTrue(23 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("Tentative text cue"))
    }

    @Test fun respectsDisabledEmotionUnderstandingSetting() {
        val question = "আজ আমার খুব মন খারাপ"
        val run = PoriIntelligenceRuntime.prepare(
            question = question,
            conversation = listOf(PoriChatMessage("user", question)),
            memories = emptyList(),
            agentMode = false,
            emotionUnderstandingEnabled = false
        )
        assertTrue(23 !in run.activeModuleIds)
        assertTrue(!run.promptMessages.first().text.contains("Tentative text cue"))
    }
}
