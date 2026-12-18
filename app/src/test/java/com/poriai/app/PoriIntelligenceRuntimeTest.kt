package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoriIntelligenceRuntimeTest {
    @Test fun keepsEmiliaAsTheAssistantIdentityInsidePoriAi() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "তোমার নাম কী?",
            conversation = listOf(PoriChatMessage("user", "তোমার নাম কী?")),
            memories = emptyList(),
            agentMode = false
        )

        val systemPrompt = run.promptMessages.first().text
        assertTrue(systemPrompt.contains("Your companion name is Emilia"))
        assertTrue(systemPrompt.contains("PORI AI is the app/platform name"))
        assertTrue(systemPrompt.contains("never claim the user is Emilia"))
    }


    @Test fun decisionAssessmentIsAttachedToRuntimePromptAndActivatesDecisionModule() {
        val assessment = PoriIntelligenceRuntime.assessDecision(
            criteria = listOf(PoriDecisionCriterion("quality", 1.0, PoriCriterionDirection.BENEFIT)),
            options = listOf(
                PoriDecisionOption("A", mapOf("quality" to 90.0)),
                PoriDecisionOption("B", mapOf("quality" to 70.0))
            )
        )
        val run = PoriIntelligenceRuntime.prepare(
            question = "দুটি বিকল্পের মধ্যে সিদ্ধান্ত নিতে সাহায্য করো",
            conversation = listOf(PoriChatMessage("user", "দুটি বিকল্পের মধ্যে সিদ্ধান্ত নিতে সাহায্য করো")),
            memories = emptyList(),
            agentMode = false,
            decisionAssessment = assessment
        )

        assertEquals("A", run.decisionAssessment?.leadingOptionId)
        assertTrue(20 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("Deterministic decision assessment"))
        assertTrue(run.promptMessages.first().text.contains("Option A"))
    }

    @Test fun brainPromptPrioritizesDirectLowLatencyReplies() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "হ্যালো",
            conversation = listOf(PoriChatMessage("user", "হ্যালো")),
            memories = emptyList(),
            agentMode = false
        )

        assertTrue(run.promptMessages.first().text.contains("Fast response"))
        assertTrue(run.promptMessages.first().text.contains("avoid filler"))
    }

    @Test fun activatesOnlyIntegratedModulesRelevantToTheRequest() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "গণিতের হিসাব calculate 12 + 4",
            conversation = listOf(PoriChatMessage("user", "গণিতের হিসাব calculate 12 + 4")),
            memories = emptyList(),
            agentMode = false
        )

        assertTrue(32 in run.activeModuleIds)
        assertTrue(1 in run.activeModuleIds)
        assertFalse(33 in run.activeModuleIds)
        assertFalse(44 in run.activeModuleIds)
    }

    @Test fun agentModeActivatesPlannerReviewerAndCollaboration() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "একটি কাজের পরিকল্পনা তৈরি করো",
            conversation = listOf(PoriChatMessage("user", "একটি কাজের পরিকল্পনা তৈরি করো")),
            memories = emptyList(),
            agentMode = true
        )

        assertTrue(5 in run.activeModuleIds)
        assertTrue(9 in run.activeModuleIds)
        assertTrue(20 in run.activeModuleIds)
        assertTrue(26 in run.activeModuleIds)
        assertFalse(21 in run.activeModuleIds)
    }

    @Test fun doesNotClaimResourceOptimizationFromMetricsAlone() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "আমার ফোনের battery performance কেমন",
            conversation = listOf(PoriChatMessage("user", "আমার ফোনের battery performance কেমন")),
            memories = emptyList(),
            agentMode = false
        )

        assertTrue(28 in run.activeModuleIds)
        assertFalse(43 in run.activeModuleIds)
    }

    @Test fun plannedCapabilitiesAreNotAdvertisedInTheModelPrompt() {
        val question = "কেন এই সমস্যাটি হচ্ছে এবং এর কারণ যাচাই করে ভবিষ্যৎ অনুমান করো"
        val run = PoriIntelligenceRuntime.prepare(
            question = question,
            conversation = listOf(PoriChatMessage("user", question)),
            memories = emptyList(),
            agentMode = false
        )

        val prompt = run.promptMessages.first().text
        assertTrue(20 in run.activeModuleIds)
        assertFalse(16 in run.activeModuleIds)
        assertFalse(18 in run.activeModuleIds)
        assertFalse(22 in run.activeModuleIds)
        val advertisedLine = prompt.lineSequence()
            .first { it.startsWith("Relevant task modules: ") }
        val advertisedIds = advertisedLine.substringAfter(": ")
            .trimEnd('.')
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
        assertTrue(20 in advertisedIds)
        assertFalse(advertisedIds.any { it in setOf(16, 18, 22, 31, 44) })
    }

 
    @Test fun decisionRequestsActivateDecisionAndUncertaintyProcedures() {
        val question = "দুটি ফোনের মধ্যে কোনটা ভালো, তুলনা করে সিদ্ধান্ত দাও"
        val run = PoriIntelligenceRuntime.prepare(
            question = question,
            conversation = listOf(PoriChatMessage("user", question)),
            memories = emptyList(),
            agentMode = false
        )
        assertTrue(42 in run.activeModuleIds)
        assertTrue(10 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("consistent criteria"))
        assertTrue(run.promptMessages.first().text.contains("do not invent scores"))
        assertTrue(run.promptMessages.first().text.contains("qualitative labels"))
    }

    @Test fun explanationRequestsActivateExplainabilityProcedure() {
        val question = "এই সিদ্ধান্তের কারণ ব্যাখ্যা করো"
        val run = PoriIntelligenceRuntime.prepare(
            question = question,
            conversation = listOf(PoriChatMessage("user", question)),
            memories = emptyList(),
            agentMode = false
        )
        assertTrue(41 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("key evidence or criteria"))
    }

    @Test fun causalQuestionsActivateCauseAndEffectChecks() {
        val question = "এই সমস্যার আসল কারণ কী?"
        val run = PoriIntelligenceRuntime.prepare(
            question = question,
            conversation = listOf(PoriChatMessage("user", question)),
            memories = emptyList(),
            agentMode = false
        )
        assertTrue(18 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("correlation from causation"))
        assertTrue(run.promptMessages.first().text.contains("alternative causes"))
    }

    @Test fun ethicalQuestionsActivateConsentAndHarmReview() {
        val question = "এই কাজের নৈতিক ঝুঁকি ও সম্মতি যাচাই করো"
        val run = PoriIntelligenceRuntime.prepare(
            question = question,
            conversation = listOf(PoriChatMessage("user", question)),
            memories = emptyList(),
            agentMode = false
        )
        assertTrue(40 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("informed consent"))
        assertTrue(run.promptMessages.first().text.contains("less-invasive alternatives"))
    }

    @Test fun unrelatedChatDoesNotActivateProceduralDecisionModules() {
        val question = "হ্যালো, কেমন আছো?"
        val run = PoriIntelligenceRuntime.prepare(
            question = question,
            conversation = listOf(PoriChatMessage("user", question)),
            memories = emptyList(),
            agentMode = false
        )
        assertFalse(10 in run.activeModuleIds)
        assertFalse(18 in run.activeModuleIds)
        assertFalse(40 in run.activeModuleIds)
        assertFalse(41 in run.activeModuleIds)
        assertFalse(42 in run.activeModuleIds)
    }

    @Test fun retrievesOnlyRelevantLocalMemories() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "বাংলা ভাষায় উত্তর দাও",
            conversation = listOf(PoriChatMessage("user", "বাংলা ভাষায় উত্তর দাও")),
            memories = listOf("ব্যবহারকারী বাংলা ভাষা পছন্দ করেন", "প্রিয় রং নীল"),
            agentMode = false
        )

        assertEquals(1, run.retrievedMemoryCount)
        assertTrue(4 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("বাংলা ভাষা পছন্দ করেন"))
        assertFalse(run.promptMessages.first().text.contains("প্রিয় রং নীল"))
    }
}
