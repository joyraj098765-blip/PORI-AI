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
