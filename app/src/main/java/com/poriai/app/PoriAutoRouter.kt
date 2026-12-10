package com.poriai.app

import java.util.Locale

/**
 * Lightweight local intent router. It selects a response style and whether the
 * existing planner/specialist/reviewer workflow is justified; it does not call
 * separate foundation models or claim independent agents are running in parallel.
 */
internal object PoriAutoRouter {
    internal data class Route(
        val persona: PoriPersona,
        val collaborate: Boolean,
        val reason: String,
        val instructions: String,
        val useGoogleSearch: Boolean
    )

    fun route(question: String, fastResponse: Boolean, agentModeRequested: Boolean = false): Route {
        val q = question.lowercase(Locale.ROOT)
        fun has(vararg terms: String) = terms.any { q.contains(it) }

        val emotionalOrCompanion = has(
            "মন খারাপ", "কষ্ট", "একাকী", "একা লাগ", "ভয় লাগ", "চিন্তায়",
            "কথা বলতে চাই", "শুনবে", "সান্ত্বনা", "বন্ধু", "how do you feel",
            "i feel", "lonely", "sad", "upset", "anxious", "comfort me"
        )
        val complexWork = has(
            "তৈরি কর", "বানিয়ে দাও", "বাস্তবায়ন", "ডেভেলপ", "কোড লিখ", "কোড", "সমস্যা ঠিক", "বাগ",
            "পরিকল্পনা", "ধাপে ধাপে", "বিশ্লেষণ", "তুলনা করে সিদ্ধান্ত",
            "গবেষণা", "debug", "implement", "develop", "build", "architecture",
            "compare", "analyze", "research", "multi-step", "step by step", "code", "fix", "bug", "refactor", "optimize", "implementation"
        )
        val explicitTeam = has(
            "একসাথে কাজ", "সবাই মিলে", "একাধিক এআই", "team", "collaborate",
            "multiple agents", "cross-check", "দ্বিতীয়বার যাচাই"
        )
        val useGoogleSearch = has(
            "সর্বশেষ", "আজকের", "আজ", "এখন", "বর্তমান", "সাম্প্রতিক",
            "খবর", "নিউজ", "দাম", "মূল্য", "আবহাওয়া", "পূর্বাভাস",
            "latest", "today", "now", "current", "recent", "news",
            "price", "weather", "forecast", "update", "stock"
        )

        val persona = when {
            fastResponse -> PoriPersona.SONIC
            emotionalOrCompanion -> PoriPersona.MYRA
            else -> PoriPersona.PORI
        }
        val collaborate = !fastResponse && (agentModeRequested || explicitTeam || complexWork)
        val reason = when {
            fastResponse -> "দ্রুত ভয়েস/তাৎক্ষণিক উত্তর"
            emotionalOrCompanion -> "সহানুভূতিশীল কথোপকথন"
            collaborate -> "কাজটি বহু-ধাপের; পরিকল্পনা, বিশেষজ্ঞ খসড়া ও যাচাই দরকার"
            else -> "সাধারণ প্রশ্ন; সরাসরি PORI উত্তর"
        }
        val instructions = buildString {
            append("AUTO ROUTER: selected ")
            append(persona.label)
            append(" because: ")
            append(reason)
            append(". Use the selected style immediately. Do not announce hidden agents or claim separate models. ")
            if (collaborate) {
                append("Use the available sequential planner, specialist, and reviewer passes to complete and check this complex task. ")
            } else {
                append("Answer directly with the configured model; do not add unnecessary agent passes. ")
            }
            append("If the user's actual intent differs from this routing, prioritize the user's words and adapt.")
        }
        return Route(persona, collaborate, reason, instructions, useGoogleSearch)
    }
}
