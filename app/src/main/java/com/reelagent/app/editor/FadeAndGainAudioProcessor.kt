package com.reelagent.app.editor

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Applies smooth gain + fade-in / fade-out envelopes to 16-bit PCM audio frames.
 * Used for both original audio ducking and background music fades.
 */
@UnstableApi
class FadeAndGainAudioProcessor(
    private val gain: Float,
    private val totalDurationMs: Long,
    private val fadeInMs: Long,
    private val fadeOutMs: Long
) : BaseAudioProcessor() {

    private var framesProcessed: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        framesProcessed = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        outputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        val channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        val bytesPerFrame = channelCount * 2
        val frameCount = remaining / bytesPerFrame

        for (f in 0 until frameCount) {
            val timeMs = (framesProcessed * 1000L) / sampleRate
            val fadeInFactor = if (fadeInMs > 0 && timeMs < fadeInMs) {
                (timeMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
            val remainingMs = totalDurationMs - timeMs
            val fadeOutFactor = if (fadeOutMs > 0 && totalDurationMs > fadeOutMs && remainingMs < fadeOutMs) {
                (remainingMs.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
            val mult = (gain * fadeInFactor * fadeOutFactor).coerceIn(0f, 2f)

            for (ch in 0 until channelCount) {
                val sample = inputBuffer.short.toFloat()
                val scaled = (sample * mult).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outputBuffer.putShort(scaled.toShort())
            }
            framesProcessed++
        }

        // Copy any trailing partial byte safely
        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
        outputBuffer.flip()
    }
}
