package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PoriDecisionEngineTest {
    @Test fun ranksBenefitAndCostCriteriaWithNormalizedWeights() {
        val result = PoriDecisionEngine.evaluate(
            criteria = listOf(
                PoriDecisionCriterion("quality", 2.0, PoriCriterionDirection.BENEFIT),
                PoriDecisionCriterion("price", 1.0, PoriCriterionDirection.COST)
            ),
            options = listOf(
                PoriDecisionOption("A", mapOf("quality" to 90.0, "price" to 70.0)),
                PoriDecisionOption("B", mapOf("quality" to 70.0, "price" to 20.0))
            )
        )

        assertEquals("B", result.ranking.first().optionId)
        assertEquals(1.0, result.ranking.first().coverage, 0.0001)
        assertEquals("B", result.leadingOptionId)
        assertTrue(result.warnings.isEmpty())
    }

    @Test fun missingEvidenceReducesCoverageAndBlocksRecommendation() {
        val result = PoriDecisionEngine.evaluate(
            criteria = listOf(
                PoriDecisionCriterion("quality", 1.0, PoriCriterionDirection.BENEFIT),
                PoriDecisionCriterion("cost", 1.0, PoriCriterionDirection.COST)
            ),
            options = listOf(
                PoriDecisionOption("A", mapOf("quality" to 95.0)),
                PoriDecisionOption("B", mapOf("quality" to 60.0, "cost" to 50.0))
            )
        )

        assertNull(result.leadingOptionId)
        assertTrue(result.warnings.any { it.contains("coverage") })
        assertEquals(0.5, result.ranking.first { it.optionId == "A" }.coverage, 0.0001)
    }

    @Test fun closeScoresAreReportedAsTieRatherThanFalseCertainty() {
        val result = PoriDecisionEngine.evaluate(
            criteria = listOf(PoriDecisionCriterion("fit", 1.0, PoriCriterionDirection.BENEFIT)),
            options = listOf(
                PoriDecisionOption("A", mapOf("fit" to 81.0)),
                PoriDecisionOption("B", mapOf("fit" to 80.0))
            )
        )

        assertNull(result.leadingOptionId)
        assertTrue(result.warnings.any { it.contains("effectively tied") })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownCriterionScores() {
        PoriDecisionEngine.evaluate(
            criteria = listOf(PoriDecisionCriterion("quality", 1.0, PoriCriterionDirection.BENEFIT)),
            options = listOf(
                PoriDecisionOption("A", mapOf("unknown" to 50.0)),
                PoriDecisionOption("B", mapOf("quality" to 60.0))
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteWeights() {
        PoriDecisionEngine.evaluate(
            criteria = listOf(PoriDecisionCriterion("quality", Double.NaN, PoriCriterionDirection.BENEFIT)),
            options = listOf(
                PoriDecisionOption("A", mapOf("quality" to 50.0)),
                PoriDecisionOption("B", mapOf("quality" to 60.0))
            )
        )
    }
    @Test fun rigProducesDistinctStateDrivenMotion() {
        val idle = PoriAvatarRig.pose(PoriAvatarState.IDLE, 2f)
        val listening = PoriAvatarRig.pose(PoriAvatarState.LISTENING, 2f)
        val thinking = PoriAvatarRig.pose(PoriAvatarState.THINKING, 2f)
        val speaking = PoriAvatarRig.pose(PoriAvatarState.SPEAKING, 2f)

        assertTrue(idle != listening)
        assertTrue(listening != thinking)
        assertTrue(thinking != speaking)
        assertTrue(speaking.leftUpperArm in -25f..25f)
        assertTrue(speaking.rightForearm in -35f..35f)
    }

    @Test fun rigPoseRemainsFiniteAndBoundedForLongRunningSessions() {
        for (state in PoriAvatarState.values()) {
            val pose = PoriAvatarRig.pose(state, 1_000_000f)
            val values = listOf(
                pose.floatY, pose.headYaw, pose.headPitch, pose.headTilt,
                pose.torsoSway, pose.leftUpperArm, pose.rightUpperArm,
                pose.leftForearm, pose.rightForearm, pose.hairSway
            )
            assertTrue(values.all { it.isFinite() })
            assertTrue(pose.headYaw in -10f..10f)
            assertTrue(pose.headTilt in -8f..8f)
        }
    }

}
