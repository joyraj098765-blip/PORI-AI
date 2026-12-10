package com.poriai.app

/** Selects one configured provider per turn; expensive cross-checking is reserved for explicit collaboration. */
internal object PoriModelRouter {
    fun select(question: String, configured: List<PoriSettings>, preferred: PoriSettings): PoriSettings {
        if (configured.isEmpty()) return preferred
        val text = question.lowercase()
        val wantsCode = listOf("code", "কোড", "program", "প্রোগ্রাম", "debug", "বাগ", "build", "বিল্ড", "github", "api", "database").any(text::contains)
        val wantsDeepReasoning = listOf("analyze", "বিশ্লেষণ", "compare", "তুলনা", "research", "গবেষণা", "strategy", "পরিকল্পনা", "legal", "চুক্তি", "long document", "ডকুমেন্ট").any(text::contains)
        val preferredProvider = when {
            wantsCode -> PoriProvider.OPENAI_COMPATIBLE
            wantsDeepReasoning -> PoriProvider.ANTHROPIC
            else -> preferred.provider
        }
        return configured.firstOrNull { it.provider == preferredProvider }
            ?: configured.firstOrNull { it.provider == preferred.provider }
            ?: configured.first()
    }

    fun searchProvider(configured: List<PoriSettings>): PoriSettings? =
        configured.firstOrNull { it.provider == PoriProvider.GEMINI }
            ?: configured.firstOrNull { it.provider == PoriProvider.OPENAI_COMPATIBLE }
}