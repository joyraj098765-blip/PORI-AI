package com.poriai.app

import org.json.JSONObject

/**
 * Screen analysis is opt-in: the user confirms before screen text is sent to
 * the configured AI provider. Touch and scroll actions also require confirmation.
 */
internal class PoriScreenControlTool(
    private val analyzeScreenWithAi: suspend (screenContext: String, userGoal: String) -> String
) : PoriAgentTool {
    override val name = "screen_vision_control"
    override val description = """
        Read and analyze the currently visible Android screen, or perform a user-confirmed touch/scroll.
        args: action=analyze_screen|click_xy|scroll_down|scroll_up; x/y for click; goal for analysis.
        Screen text is sent to the configured AI provider only after user confirmation.
    """.trimIndent()

    override val requiresConfirmation: (JSONObject) -> Boolean = { true }

    override suspend fun execute(args: JSONObject): PoriToolResult {
        val service = PoriAgentAccessibilityService.instance
            ?: return PoriToolResult(
                name,
                false,
                "স্ক্রিন কন্ট্রোল চালু করতে Android Settings → Accessibility → Downloaded/Installed apps → PORI AI service চালু করো। এটি ঐচ্ছিক এবং Android-এর অনুমতি প্রয়োজন।"
            )

        return when (args.optString("action")) {
            "analyze_screen" -> {
                val goal = args.optString("goal", "স্ক্রিনে কী আছে বুঝিয়ে বলো এবং পরবর্তী পদক্ষেপ সাজেস্ট করো।").trim().take(500)
                val summary = service.readCurrentScreenSummary()
                if (summary.isBlank()) PoriToolResult(name, false, "স্ক্রিনের তথ্য পাওয়া যায়নি।")
                else runCatching {
                    val answer = analyzeScreenWithAi(summary, goal)
                    PoriToolResult(name, true, answer, "Screen Analysis", goal.take(80))
                }.getOrElse { PoriToolResult(name, false, "স্ক্রিন বিশ্লেষণ ব্যর্থ: ${it.message ?: "AI সংযোগ সমস্যা"}") }
            }
            "click_xy" -> {
                if (!args.has("x") || !args.has("y")) {
                    PoriToolResult(name, false, "ক্লিকের জন্য x এবং y স্থানাঙ্ক প্রয়োজন।")
                } else {
                    val x = args.optDouble("x", Double.NaN).toFloat()
                    val y = args.optDouble("y", Double.NaN).toFloat()
                    val accepted = service.clickAt(x, y)
                    PoriToolResult(name, accepted, if (accepted) "Android-কে নির্দিষ্ট স্থানে ট্যাপের নির্দেশ পাঠানো হয়েছে।" else "ট্যাপ পাঠানো যায়নি; স্থানাঙ্ক বা Accessibility অনুমতি যাচাই করো।", "Screen Tap", "($x, $y)")
                }
            }
            "scroll_down", "scroll_up" -> {
                val down = args.optString("action") == "scroll_down"
                val accepted = service.scrollScreen(down)
                PoriToolResult(name, accepted, if (accepted) {
                    if (down) "নিচে স্ক্রল করার gesture পাঠানো হয়েছে।" else "ওপরে স্ক্রল করার gesture পাঠানো হয়েছে।"
                } else "স্ক্রল gesture পাঠানো যায়নি।")
            }
            else -> PoriToolResult(name, false, "অজানা screen action।")
        }
    }
}
