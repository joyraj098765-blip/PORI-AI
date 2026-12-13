package com.poriai.app

/**
 * Deterministic, explainable decision scoring.
 *
 * Scores and weights are user/task-supplied inputs, not facts inferred by PORI.
 * The engine ranks options; it never performs the selected action.
 */
internal enum class PoriCriterionDirection { BENEFIT, COST }

internal data class PoriDecisionCriterion(
    val id: String,
    val weight: Double,
    val direction: PoriCriterionDirection
)

internal data class PoriDecisionOption(
    val id: String,
    /** Criterion ID to score (0.0..100.0). Missing scores reduce coverage. */
    val scores: Map<String, Double>
)

internal data class PoriDecisionResult(
    val optionId: String,
    /** Weighted score normalized over available criteria (0.0..100.0). */
    val score: Double?,
    /** Fraction of total criterion weight represented by supplied scores (0.0..1.0). */
    val coverage: Double
)

internal data class PoriDecisionAssessment(
    val ranking: List<PoriDecisionResult>,
    /** Null when evidence coverage is inadequate or the top options are too close. */
    val leadingOptionId: String?,
    val warnings: List<String>
)

internal object PoriDecisionEngine {
    private const val MIN_RECOMMENDATION_COVERAGE = 0.80
    private const val MIN_LEAD_MARGIN = 3.0

    fun evaluate(
        criteria: List<PoriDecisionCriterion>,
        options: List<PoriDecisionOption>
    ): PoriDecisionAssessment {
        require(criteria.isNotEmpty()) { "At least one decision criterion is required." }
        require(options.size >= 2) { "At least two decision options are required." }
        require(criteria.map { it.id }.all { it.isNotBlank() }) { "Criterion IDs must not be blank." }
        require(options.map { it.id }.all { it.isNotBlank() }) { "Option IDs must not be blank." }
        require(criteria.map { it.id }.distinct().size == criteria.size) { "Criterion IDs must be unique." }
        require(options.map { it.id }.distinct().size == options.size) { "Option IDs must be unique." }
        require(criteria.all { it.weight.isFinite() && it.weight >= 0.0 }) {
            "Criterion weights must be finite and non-negative."
        }
        val totalWeight = criteria.sumOf { it.weight }
        require(totalWeight.isFinite() && totalWeight > 0.0) { "At least one criterion weight must be positive." }

        val criterionIds = criteria.mapTo(hashSetOf()) { it.id }
        options.forEach { option ->
            require(option.scores.keys.all { it in criterionIds }) {
                "Option '${option.id}' contains a score for an unknown criterion."
            }
            require(option.scores.values.all { it.isFinite() && it in 0.0..100.0 }) {
                "Option '${option.id}' scores must be finite values from 0 to 100."
            }
        }

        val results = options.map { option ->
            var weightedScore = 0.0
            var availableWeight = 0.0
            criteria.forEach criterionLoop@{ criterion ->
                val raw = option.scores[criterion.id] ?: return@criterionLoop
                val normalized = when (criterion.direction) {
                    PoriCriterionDirection.BENEFIT -> raw
                    PoriCriterionDirection.COST -> 100.0 - raw
                }
                weightedScore += normalized * criterion.weight
                availableWeight += criterion.weight
            }
            PoriDecisionResult(
                optionId = option.id,
                score = if (availableWeight > 0.0) weightedScore / availableWeight else null,
                coverage = (availableWeight / totalWeight).coerceIn(0.0, 1.0)
            )
        }.sortedWith(
            compareByDescending<PoriDecisionResult> { it.score ?: Double.NEGATIVE_INFINITY }
                .thenBy { it.optionId }
        )

        val warnings = buildList {
            if (results.any { it.coverage < MIN_RECOMMENDATION_COVERAGE }) {
                add("Some options have less than 80% evidence coverage; collect missing scores before relying on the ranking.")
            }
            if (results.any { it.score == null }) {
                add("At least one option has no scored criteria and cannot be ranked reliably.")
            }
            if (results.size >= 2) {
                val first = results[0].score
                val second = results[1].score
                if (first != null && second != null && first - second < MIN_LEAD_MARGIN) {
                    add("The leading options are within 3 points; treat them as effectively tied.")
                }
            }
        }

        val first = results.first()
        val second = results.getOrNull(1)
        val enoughEvidence = results.all { it.coverage >= MIN_RECOMMENDATION_COVERAGE && it.score != null }
        val clearLead = first.score != null && second?.score != null &&
            first.score - second.score >= MIN_LEAD_MARGIN
        val leading = if (enoughEvidence && clearLead) first.optionId else null

        return PoriDecisionAssessment(results, leading, warnings)
    }
}
