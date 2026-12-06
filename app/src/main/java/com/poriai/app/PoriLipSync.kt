package com.poriai.app

/**
 * Converts the current position in a spoken sentence into the 34 facial morph weights
 * exported with PORI's GLB. The timeline is text-aligned and sampled against the audio
 * playback clock, so the mouth follows the actual player position instead of a free-running
 * animation loop.
 */
internal fun poriVisemeWeights(text: String, positionMs: Int, durationMs: Int): FloatArray {
    val weights = FloatArray(34)
    if (text.isBlank() || durationMs <= 0) return weights

    // Morph target order is read from The_Female_Executive.glb targetNames.
    // 11=jawOpen; 20..33=PP, FF, TH, DD, kk, CH, SS, nn, RR, aa, E, I, O, U.
    fun shapeFor(c: Char): Int? = when (c.lowercaseChar()) {
        // Bengali vowels and vowel signs
        'অ', 'আ', 'া' -> 29
        'ই', 'ঈ', 'ি', 'ী' -> 31
        'উ', 'ঊ', 'ু', 'ূ' -> 33
        'এ', 'ঐ', 'ে', 'ৈ' -> 30
        'ও', 'ঔ', 'ো', 'ৌ' -> 32
        // Bengali consonant groups
        'প', 'ব', 'ম' -> 20
        'ফ', 'ভ' -> 21
        'থ', 'ধ' -> 22
        'ত', 'দ', 'ট', 'ড', 'ল' -> 23
        'ক', 'খ', 'গ', 'ঘ', 'ঙ' -> 24
        'চ', 'ছ', 'জ', 'ঝ' -> 25
        'স', 'শ', 'ষ' -> 26
        'ন', 'ণ' -> 27
        'র', 'ড়', 'ঢ়' -> 28
        // English phoneme approximations
        'a' -> 29
        'e' -> 30
        'i', 'y' -> 31
        'o' -> 32
        'u', 'w' -> 33
        'p', 'b', 'm' -> 20
        'f', 'v' -> 21
        't', 'd' -> 23
        'k', 'g', 'q', 'c' -> 24
        'j', 'x' -> 25
        's', 'z' -> 26
        'n' -> 27
        'r' -> 28
        'h' -> 29
        else -> null
    }

    val chars = text.lowercase().filter { !it.isWhitespace() && (it.isLetterOrDigit()) }
    if (chars.isEmpty()) return weights
    val shapes = chars.mapNotNull { shapeFor(it) }
    if (shapes.isEmpty()) return weights

    val position = positionMs.coerceIn(0, durationMs).toFloat() / durationMs.toFloat()
    val frame = position * shapes.size
    val index = frame.toInt().coerceIn(0, shapes.lastIndex)
    val blend = (frame - index).coerceIn(0f, 1f)
    val current = shapes[index]
    val next = shapes.getOrElse(index + 1) { current }

    // Cross-fade adjacent mouth shapes to avoid abrupt phoneme changes.
    weights[current] = 0.78f * (1f - blend * 0.45f)
    weights[next] = maxOf(weights[next], 0.78f * blend * 0.45f)
    val open = when (current) {
        29, 30, 31, 32, 33 -> 0.46f
        21, 22, 23, 24, 25, 26, 27, 28 -> 0.28f
        else -> 0.12f
    }
    weights[11] = open * (0.72f + 0.28f * (1f - blend))
    return weights
}


/**
 * Uses Android TTS onRangeStart character offsets to select the mouth pose for the
 * currently spoken text segment. This is timing supplied by the TTS engine, not a
 * duration-based guess. If the engine does not emit range callbacks, the caller
 * falls back to the audio-clock approximation.
 */
internal fun poriVisemeWeightsForRange(text: String, start: Int, end: Int): FloatArray {
    if (text.isEmpty()) return FloatArray(34)
    val safeStart = start.coerceIn(0, text.length)
    val safeEnd = end.coerceIn(safeStart, text.length)
    val segment = text.substring(safeStart, safeEnd).ifBlank {
        text.getOrNull(safeStart)?.toString().orEmpty()
    }
    return if (segment.isBlank()) FloatArray(34) else poriVisemeWeights(segment, 0, 1)
}


/** Azure Speech viseme IDs mapped to PORI's facial morph target indices. */
internal fun poriVisemeWeightsForEvents(events: List<PoriVisemeEvent>, positionMs: Int): FloatArray {
    if (events.isEmpty()) return FloatArray(34)
    val index = events.indexOfLast { it.offsetMs <= positionMs }.coerceAtLeast(0)
    val event = events[index]
    val next = events.getOrNull(index + 1)
    val span = ((next?.offsetMs ?: event.offsetMs + 140) - event.offsetMs).coerceAtLeast(1)
    val fade = ((positionMs - event.offsetMs).toFloat() / span).coerceIn(0f, 1f)
    val shape = when (event.visemeId) {
        1, 2 -> 29
        3, 8, 9, 10, 11 -> 32
        4 -> 30
        5, 13, 14 -> 28
        6 -> 31
        7 -> 33
        12, 17 -> 22
        15 -> 26
        16 -> 25
        18 -> 21
        19 -> 23
        20 -> 24
        21 -> 20
        else -> -1
    }
    val weights = FloatArray(34)
    if (shape >= 0) {
        weights[shape] = 0.82f * (1f - fade * 0.28f)
        weights[11] = (when (event.visemeId) {
            1, 2, 3, 8, 9, 10, 11 -> 0.48f
            4, 6, 7 -> 0.34f
            18, 21 -> 0.06f
            else -> 0.20f
        }) * (1f - fade * 0.35f)
    }
    return weights
}
