package com.poriai.app

import android.Manifest
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PoriOboeAudioEngineDeviceTest {
    @get:Rule
    val microphonePermission: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO)

    @Test
    fun opensDuplexStreamsAndTransfersPcmFrames() {
        val engine = PoriOboeAudioEngine()
        assertTrue("Native Oboe library must load on this ABI", engine.isCreated)
        try {
            assertTrue("Oboe input/output streams must open", engine.start())

            val deadline = SystemClock.elapsedRealtime() + 4_000
            var inputFrame: ByteArray? = null
            while (inputFrame == null && SystemClock.elapsedRealtime() < deadline) {
                inputFrame = engine.readInputFrame()
                if (inputFrame == null) SystemClock.sleep(5)
            }
            assertNotNull("Expected one 40 ms microphone PCM frame", inputFrame)
            assertTrue(inputFrame!!.size == PoriOboeAudioEngine.INPUT_FRAME_BYTES)

            val outputFrame = ByteArray(
                PoriOboeAudioEngine.OUTPUT_SAMPLE_RATE * 2 *
                    PoriOboeAudioEngine.FRAME_DURATION_MS / 1_000
            )
            var written = 0
            val writeDeadline = SystemClock.elapsedRealtime() + 2_000
            while (written < outputFrame.size && SystemClock.elapsedRealtime() < writeDeadline) {
                written += engine.writeOutput(outputFrame, written, outputFrame.size - written)
                if (written < outputFrame.size) SystemClock.sleep(2)
            }
            assertTrue("Expected a complete 40 ms model PCM frame to enter output ring",
                written == outputFrame.size)

            // Confirm the real Oboe output callback consumed queued samples,
            // not merely that JNI accepted bytes into the ring.
            val playbackDeadline = SystemClock.elapsedRealtime() + 1_500
            var consumedSamples = 0L
            while (consumedSamples == 0L && SystemClock.elapsedRealtime() < playbackDeadline) {
                consumedSamples = engine.stats()
                    .substringAfter("output_consumed_samples=", "0")
                    .substringBefore(' ')
                    .toLongOrNull() ?: 0L
                if (consumedSamples == 0L) SystemClock.sleep(10)
            }
            assertTrue("Expected Oboe output callback to consume queued PCM samples",
                consumedSamples > 0L)
        } finally {
            engine.stop()
            engine.release()
        }
    }
}
