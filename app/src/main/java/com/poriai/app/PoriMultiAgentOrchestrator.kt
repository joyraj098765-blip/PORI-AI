package com.poriai.app

/**
 * Role-based multi-agent workflow using the user's configured foundation model.
 * Planner, research, specialist and reviewer are separate prompted passes, not separate models.
 * Research is performed only when the user explicitly enables Google Search grounding.
 */
internal object PoriMultiAgentOrchestrator {
    suspend fun execute(
        run: PoriBrainRun,
        settings: PoriSettings,
        groundedResearch: PoriGroundedReply? = null
    ): String {
        val currentQuestion = run.promptMessages.lastOrNull { it.role == "user" }?.text
            ?: error("Agent-এর জন্য ব্যবহারকারীর প্রশ্ন পাওয়া যায়নি।")

        val researchContext = groundedResearch?.let { result ->
            buildString {
                append("Research Agent-এর Google Search-ভিত্তিক ফলাফল (শুধু এই উৎসগুলোকে প্রমাণ হিসেবে ধরবে):\n")
                append(result.text)
                if (result.sources.isNotEmpty()) {
                    append("\n\nযাচাইয়ের উৎস:\n")
                    result.sources.forEachIndexed { index, source ->
                        append("[${index + 1}] ${source.title}: ${source.url}\n")
                    }
                }
                append("\nঅনুসন্ধান-ফলাফলের বাইরে কোনো তথ্যকে যাচাইকৃত বলে দাবি করবে না।")
            }
        }

        val plannerMessages = listOf(
            PoriChatMessage(
                "system",
                "তুমি PORI-এর Planner Agent। ব্যবহারকারীর লক্ষ্যকে ৩-৬টি বাস্তব ধাপে ভাঙো। " +
                    "প্রয়োজনীয় তথ্য, নির্ভরতা, ঝুঁকি এবং কোন কাজের আগে অনুমতি দরকার তা সংক্ষেপে দাও। " +
                    "কোনো কাজ সম্পন্ন হয়েছে বলে দাবি করবে না।"
            ),
            PoriChatMessage(
                "user",
                buildString {
                    append(currentQuestion)
                    if (researchContext != null) {
                        append("\n\nউপলব্ধ গবেষণা-প্রমাণ:\n")
                        append(researchContext)
                    }
                }
            )
        )
        val plan = PoriAiClient.chat(plannerMessages, settings)

        val specialistMessages = buildList {
            addAll(run.promptMessages)
            if (researchContext != null) {
                add(PoriChatMessage("system", researchContext))
            }
            add(PoriChatMessage(
                "system",
                "Planner Agent-এর প্রস্তাবিত পরিকল্পনা:\n$plan\n" +
                    "এখন উপলব্ধ তথ্য ও সীমার মধ্যে কাজটি সম্পন্ন করে উত্তর দাও। " +
                    "গবেষণার উৎসের নম্বর [1], [2] ইত্যাদি প্রাসঙ্গিক দাবির পাশে রাখো। " +
                    "বাহ্যিক কাজের জন্য বাস্তব tool result না থাকলে কাজটি সম্পন্ন হয়েছে বলবে না।"
            ))
        }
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
                    (researchContext?.let { "গবেষণা-প্রমাণ:\n$it\n\n" } ?: "") +
                    "Specialist Agent-এর খসড়া:\n$draft\n\nযাচাই করে চূড়ান্ত উত্তর দাও।"
            )
        )
        return PoriAiClient.chat(reviewerMessages, settings)
    }
}
