package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoriIntelligenceRuntimeTest {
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

    @Test fun plannerCreatesTaskSpecificTroubleshootingSteps() {
        val plan = PoriAgentPlanner.plan("অ্যাপে error হচ্ছে, fix করো")

        assertTrue(plan.first().contains("প্রত্যাশিত আচরণ"))
        assertTrue(plan.any { it.contains("regression") })
        assertTrue(plan.last().contains("অনুমতি"))
    }

    @Test fun plannerUsesResearchVerificationSteps() {
        val plan = PoriAgentPlanner.plan("এই তথ্য research করে যাচাই করো")

        assertTrue(plan.any { it.contains("বিশ্বস্ত") })
        assertTrue(plan.any { it.contains("অনিশ্চিত") })
    }

    @Test fun plannerReturnsNoStepsForBlankGoal() {
        assertTrue(PoriAgentPlanner.plan("   ").isEmpty())
    }


    @Test fun decisionRequestsActivateDecisionAndUncertaintyProcedures() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "দুটি ফোনের মধ্যে কোনটা ভালো, তুলনা করে সিদ্ধান্ত দাও",
            conversation = listOf(PoriChatMessage("user", "দুটি ফোনের মধ্যে কোনটা ভালো, তুলনা করে সিদ্ধান্ত দাও")),
            memories = emptyList(),
            agentMode = false
        )

        assertTrue(42 in run.activeModuleIds)
        assertTrue(10 in run.activeModuleIds)
        val systemPrompt = run.promptMessages.first().text
        assertTrue(systemPrompt.contains("consistent criteria"))
        assertTrue(systemPrompt.contains("do not invent scores"))
        assertTrue(systemPrompt.contains("qualitative labels"))
    }

    @Test fun explanationRequestsActivateExplainabilityProcedure() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "এই সিদ্ধান্তের কারণ ব্যাখ্যা করো",
            conversation = listOf(PoriChatMessage("user", "এই সিদ্ধান্তের কারণ ব্যাখ্যা করো")),
            memories = emptyList(),
            agentMode = false
        )

        assertTrue(41 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("key evidence or criteria"))
    }

    @Test fun causalReasonQuestionsAlsoActivateExplainabilityProcedure() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "এই সিদ্ধান্তের কারণ কী?",
            conversation = listOf(PoriChatMessage("user", "এই সিদ্ধান্তের কারণ কী?")),
            memories = emptyList(),
            agentMode = false
        )

        assertTrue(18 in run.activeModuleIds)
        assertTrue(41 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("key evidence or criteria"))
    }

    @Test fun englishWhyQuestionsActivateCausalAndExplainabilityProcedures() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "Why did this happen?",
            conversation = listOf(PoriChatMessage("user", "Why did this happen?")),
            memories = emptyList(),
            agentMode = false
        )

        assertTrue(18 in run.activeModuleIds)
        assertTrue(41 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("key evidence or criteria"))
    }

    @Test fun unrelatedChatDoesNotActivateDecisionModules() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "হ্যালো, কেমন আছো?",
            conversation = listOf(PoriChatMessage("user", "হ্যালো, কেমন আছো?")),
            memories = emptyList(),
            agentMode = false
        )

        assertFalse(10 in run.activeModuleIds)
        assertFalse(41 in run.activeModuleIds)
        assertFalse(42 in run.activeModuleIds)
    }


    @Test fun causalQuestionsActivateCauseAndEffectChecks() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "এই সমস্যার আসল কারণ কী?",
            conversation = listOf(PoriChatMessage("user", "এই সমস্যার আসল কারণ কী?")),
            memories = emptyList(),
            agentMode = false
        )

        assertTrue(18 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("correlation from causation"))
        assertTrue(run.promptMessages.first().text.contains("alternative causes"))
    }

    @Test fun ethicalQuestionsActivateConsentAndHarmReview() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "এই কাজের নৈতিক ঝুঁকি ও সম্মতি যাচাই করো",
            conversation = listOf(PoriChatMessage("user", "এই কাজের নৈতিক ঝুঁকি ও সম্মতি যাচাই করো")),
            memories = emptyList(),
            agentMode = false
        )

        assertTrue(40 in run.activeModuleIds)
        assertTrue(run.promptMessages.first().text.contains("informed consent"))
        assertTrue(run.promptMessages.first().text.contains("less-invasive alternatives"))
    }


    @Test fun casualPositiveReplyDoesNotActivateDecisionModule() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "আমি ভালো আছি",
            conversation = listOf(PoriChatMessage("user", "আমি ভালো আছি")),
            memories = emptyList(),
            agentMode = false
        )

        assertFalse(42 in run.activeModuleIds)
    }

    @Test fun genericSecurityQuestionDoesNotPretendEthicalReviewRan() {
        val run = PoriIntelligenceRuntime.prepare(
            question = "ফোনের security setting কীভাবে বদলাবো",
            conversation = listOf(PoriChatMessage("user", "ফোনের security setting কীভাবে বদলাবো")),
            memories = emptyList(),
            agentMode = false
        )

        assertFalse(40 in run.activeModuleIds)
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
