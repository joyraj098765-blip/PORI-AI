package com.poriai.app

/**
 * JNI bridge to the Oboe full-duplex audio engine. Native real-time callbacks
 * only move PCM through bounded rings; networking and Kotlin work stay off them.
 */
internal class PoriOboeAudioEngine {
    private var handle: Long = 0L

    init {
        if (nativeLibraryLoaded) handle = nativeCreate()
    }

    val isCreated: Boolean get() = handle != 0L
    fun start(): Boolean = handle != 0L && nativeStart(handle)

    /** Exactly one 40 ms, 16 kHz mono PCM frame, or null while insufficient data exists. */
    fun readInputFrame(): ByteArray? =
        if (handle == 0L) null else nativeReadInput(handle, INPUT_FRAME_BYTES)

    /** Returns the number of 24 kHz mono PCM bytes accepted by the bounded native queue. */
    fun writeOutput(pcm: ByteArray, offset: Int = 0, length: Int = pcm.size - offset): Int {
        if (handle == 0L || offset < 0 || length <= 0 || offset + length > pcm.size) return 0
        val slice = if (offset == 0 && length == pcm.size) pcm else pcm.copyOfRange(offset, offset + length)
        return nativeWriteOutput(handle, slice, slice.size)
    }

    fun hasError(): Boolean = handle == 0L || nativeHasError(handle)
    fun stats(): String = if (handle == 0L) "native_engine=unavailable" else nativeGetStats(handle)
    fun flushOutput() { if (handle != 0L) nativeFlushOutput(handle) }
    fun stop() { if (handle != 0L) nativeStop(handle) }
    fun release() {
        if (handle != 0L) {
            nativeDestroy(handle)
            handle = 0L
        }
    }

    private external fun nativeCreate(): Long
    private external fun nativeStart(handle: Long): Boolean
    private external fun nativeReadInput(handle: Long, requestedBytes: Int): ByteArray?
    private external fun nativeWriteOutput(handle: Long, source: ByteArray, requestedBytes: Int): Int
    private external fun nativeFlushOutput(handle: Long)
    private external fun nativeHasError(handle: Long): Boolean
    private external fun nativeGetStats(handle: Long): String
    private external fun nativeStop(handle: Long)
    private external fun nativeDestroy(handle: Long)

    companion object {
        const val INPUT_SAMPLE_RATE = 16_000
        const val OUTPUT_SAMPLE_RATE = 24_000
        const val FRAME_DURATION_MS = 40
        const val INPUT_FRAME_BYTES = INPUT_SAMPLE_RATE * 2 * FRAME_DURATION_MS / 1_000
        private val nativeLibraryLoaded: Boolean = try {
            System.loadLibrary("pori_audio")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
