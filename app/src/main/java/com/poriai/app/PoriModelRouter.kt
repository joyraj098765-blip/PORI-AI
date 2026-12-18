package com.poriai.app

/**
 * Chooses one configured provider for a turn. It never fans a prompt out to
 * multiple vendors; cross-provider collaboration must be an explicit feature.
 */
internal object PoriModelRouter {
    fun select(question: String, configured: List<PoriSettings>, preferred: PoriSettings): PoriSettings {
        if (configured.isEmpty()) return preferred
        val task = PoriEngineRouter.classify(question)
        val preferredProvider = when (task) {
            PoriEngineRouter.Task.CODING -> PoriProvider.OPENAI_COMPATIBLE
            PoriEngineRouter.Task.DEEP_REASONING -> PoriProvider.ANTHROPIC
            else -> preferred.provider
        }
        return configured.firstOrNull { it.provider == preferredProvider }
            ?: configured.firstOrNull { it.provider == preferred.provider }
            ?: configured.first()
    }

    fun selectImageProvider(configured: List<PoriSettings>, preferred: PoriSettings): PoriSettings {
        if (preferred.apiKey.isNotBlank()) return preferred
        return configured.firstOrNull { it.provider == PoriProvider.GEMINI }
            ?: configured.firstOrNull { it.provider == PoriProvider.ANTHROPIC }
            ?: configured.firstOrNull { it.provider == PoriProvider.OPENAI_COMPATIBLE }
            ?: preferred
    }
}
