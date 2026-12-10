package com.poriai.app

/**
 * Role-based multi-agent workflow using the user's configured model.
 * Planner, specialist and reviewer are separate prompted passes, not separate foundation models.
 */
internal object PoriMultiAgentOrchestrator {
    suspend fun execute(run: PoriBrainRun, settings: PoriSettings): String {
        val currentQuestion = run.promptMessages.lastOrNull { it.role == "user" }?.text
            ?: error("Agent-এর জন্য ব্যবহারকারীর প্রশ্ন পাওয়া যায়নি।")

        val plannerMessages = listOf(
            PoriChatMessage(
                "system",
                "তুমি PORI-এর Planner Agent। ব্যবহারকারীর লক্ষ্যকে ৩-৬টি বাস্তব ধাপে ভাঙো। " +
                    "প্রয়োজনীয় তথ্য, নির্ভরতা, ঝুঁকি এবং কোন কাজের আগে অনুমতি দরকার তা সংক্ষেপে দাও। " +
                    "কোনো কাজ সম্পন্ন হয়েছে বলে দাবি করবে না।"
            ),
            PoriChatMessage("user", currentQuestion)
        )
        val plan = PoriAiClient.chat(plannerMessages, settings)

        val specialistMessages = run.promptMessages + PoriChatMessage(
            "system",
            "Planner Agent-এর প্রস্তাবিত পরিকল্পনা:\n$plan\n" +
                "এখন উপলব্ধ তথ্য ও সীমার মধ্যে কাজটি সম্পন্ন করে উত্তর দাও।"
        )
        val draft = PoriAiClient.chat(specialistMessages, settings)

        val reviewerMessages = listOf(
            PoriChatMessage(
                "system",
                "তুমি PORI-এর independent Review Agent। খসড়ার ভুল, অসঙ্গতি, অনিশ্চিত দাবি, " +
                    "নিরাপত্তা ও ব্যবহারকারীর শর্ত যাচাই করো। ভুল থাকলে সংশোধিত পূর্ণ উত্তর দাও। " +
                    "নতুন তথ্য বা ভুয়া উৎস যোগ করবে না। সঠিক হলে উত্তরটি পরিষ্কারভাবে পুনর্লিখো। " +
                    "ব্যক্তিগত chain-of-thought প্রকাশ করবে না।"
            ),
            PoriChatMessage(
                "user",
                "ব্যবহারকারীর অনুরোধ:\n$currentQuestion\n\n" +
                    "Specialist Agent-এর খসড়া:\n$draft\n\n" +
                    "যাচাই করে চূড়ান্ত উত্তর দাও।"
            )
        )
        return PoriAiClient.chat(reviewerMessages, settings)
    }
    /** Uses distinct configured providers for planner, specialist and reviewer when available. */
    suspend fun executeAcrossProviders(run: PoriBrainRun, configured: List<PoriSettings>, fallback: PoriSettings): String {
        if (configured.size < 2) return execute(run, fallback)
        val question = run.promptMessages.lastOrNull { it.role == "user" }?.text
            ?: error("Agent-এর জন্য ব্যবহারকারীর প্রশ্ন পাওয়া যায়নি।")
        val planner = configured.firstOrNull { it.provider == PoriProvider.ANTHROPIC } ?: configured.first()
        val specialist = configured.firstOrNull { it.provider == PoriProvider.OPENAI_COMPATIBLE }
            ?: configured.firstOrNull { it.provider != planner.provider } ?: fallback
        val reviewer = configured.firstOrNull { it.provider == PoriProvider.GEMINI && it.provider != specialist.provider }
            ?: configured.firstOrNull { it.provider != specialist.provider && it.provider != planner.provider }
            ?: configured.firstOrNull { it.provider != specialist.provider } ?: fallback
        val plan = PoriAiClient.chat(listOf(
            PoriChatMessage("system", "তুমি Planner Agent। কাজের ধাপ, প্রয়োজনীয় প্রমাণ, নির্ভরতা ও ঝুঁকি চিহ্নিত করো। কোনো কাজ হয়েছে বলে দাবি করবে না।"),
            PoriChatMessage("user", question)
        ), planner)
        val draft = PoriAiClient.chat(run.promptMessages + PoriChatMessage("system", "পরিকল্পনা:\\n$plan\\nএখন কাজটি সম্পন্ন করো; অনিশ্চয়তা স্পষ্ট করো।"), specialist)
        return PoriAiClient.chat(listOf(
            PoriChatMessage("system", "তুমি স্বাধীন Reviewer। খসড়ার তথ্য, যুক্তি, নিরাপত্তা ও ব্যবহারকারীর শর্ত যাচাই করে সংশোধিত চূড়ান্ত উত্তর দাও। নতুন উৎস বানাবে না।"),
            PoriChatMessage("user", "অনুরোধ:\\n$question\\n\\nখসড়া:\\n$draft\\n\\nযাচাই করে চূড়ান্ত উত্তর দাও।")
        ), reviewer)
    }
}
