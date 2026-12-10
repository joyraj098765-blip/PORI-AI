package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PoriOboeAudioEngineSpecTest {
    @Test
    fun fortyMillisecondInputFrameIs1280Bytes() {
        assertEquals(1_280, PoriOboeAudioEngine.INPUT_FRAME_BYTES)
    }

    @Test
    fun fortyMillisecondModelOutputFrameIs1920Bytes() {
        val bytes = PoriOboeAudioEngine.OUTPUT_SAMPLE_RATE * 2 *
            PoriOboeAudioEngine.FRAME_DURATION_MS / 1_000
        assertEquals(1_920, bytes)
    }
}
