package com.poriai.app

/**
 * Classifies the requested work and reports which engine family is best suited.
 * Execution is restricted to provider profiles that have an API key saved on-device.
 */
internal object PoriEngineRouter {
    enum class Task {
        GENERAL_CHAT, DEEP_REASONING, CODING, IMAGE_UNDERSTANDING, LIVE_AUDIO,
        WRITING, VIDEO_CREATION, AVATAR_VIDEO, AUDIO_VIDEO_EDITING
    }

    enum class EngineFamily {
        GEMINI, OPENAI_COMPATIBLE, ANTHROPIC, IMAGE_GENERATION, HEYGEN, HIGGSFIELD, DESCRIPT
    }

    data class Route(
        val task: Task,
        val recommended: EngineFamily,
        val executableProvider: PoriProvider,
        val fallbackProvider: PoriProvider?,
        val integrationRequired: Boolean,
        val explanation: String
    )

    fun classify(prompt: String, hasImage: Boolean = false, liveAudio: Boolean = false): Task {
        if (liveAudio) return Task.LIVE_AUDIO
        if (hasImage) return Task.IMAGE_UNDERSTANDING
        val text = prompt.lowercase()
        return when {
            listOf("ভিডিও বানাও", "video create", "generate video").any(text::contains) -> Task.VIDEO_CREATION
            listOf("avatar", "অ্যাভাটার", "talking head").any(text::contains) -> Task.AVATAR_VIDEO
            listOf("ভিডিও এডিট", "audio edit", "podcast edit").any(text::contains) -> Task.AUDIO_VIDEO_EDITING
            listOf("কোড", "code", "debug", "প্রোগ্রাম", "program", "compile", "build", "kotlin", "github", "api").any(text::contains) -> Task.CODING
            listOf("বিশ্লেষণ", "যুক্তি", "reason", "analysis", "analyze", "deep reasoning", "compare", "তুলনা", "গবেষণা", "research", "পরিকল্পনা", "strategy").any(text::contains) -> Task.DEEP_REASONING
            listOf("লিখে দাও", "rewrite", "draft", "ইমেইল", "email").any(text::contains) -> Task.WRITING
            else -> Task.GENERAL_CHAT
        }
    }

    fun route(task: Task, settings: PoriSettings): Route {
        val preferred = when (task) {
            Task.IMAGE_UNDERSTANDING, Task.LIVE_AUDIO -> EngineFamily.GEMINI
            Task.DEEP_REASONING -> EngineFamily.ANTHROPIC
            Task.CODING, Task.WRITING, Task.GENERAL_CHAT -> EngineFamily.OPENAI_COMPATIBLE
            Task.VIDEO_CREATION -> EngineFamily.HIGGSFIELD
            Task.AVATAR_VIDEO -> EngineFamily.HEYGEN
            Task.AUDIO_VIDEO_EDITING -> EngineFamily.DESCRIPT
        }
        val required = when (preferred) {
            EngineFamily.GEMINI -> settings.provider != PoriProvider.GEMINI
            EngineFamily.OPENAI_COMPATIBLE -> settings.provider != PoriProvider.OPENAI_COMPATIBLE
            EngineFamily.ANTHROPIC -> settings.provider != PoriProvider.ANTHROPIC
            else -> true
        }
        return Route(
            task = task,
            recommended = preferred,
            executableProvider = settings.provider,
            fallbackProvider = null,
            integrationRequired = required,
            explanation = if (required) {
                "এই কাজের জন্য $preferred উপযুক্ত; তবে সেটি আলাদাভাবে সংযুক্ত/কনফিগার করা নেই। বর্তমানে নির্বাচিত ${settings.provider} দিয়েই কেবল কাজ চালানো যাবে।"
            } else {
                "নির্বাচিত ${settings.provider} সংযুক্ত আছে; এই কাজটি বর্তমান সেটআপে চালানো সম্ভব।"
            }
        )
    }
}
