package com.serato.mobile.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer

class FilterAudioProcessor : BaseAudioProcessor() {
    @Volatile var enabled: Boolean = false
    @Volatile var depth: Float = 0.16f
    @Volatile var highPass: Boolean = false
    private var prev = FloatArray(2)

    override fun onConfigure(inputFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputFormat)
        }
        prev = FloatArray(inputFormat.channelCount.coerceAtLeast(1))
        return inputFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val out = replaceOutputBuffer(inputBuffer.remaining())
        if (!enabled) {
            out.put(inputBuffer)
        } else {
            val ch = prev.size.coerceAtLeast(1)
            val alpha = depth.coerceIn(0.01f, 1f)
            var i = 0
            while (inputBuffer.remaining() >= 2) {
                val s = inputBuffer.short.toFloat() / 32768f
                val c = i % ch
                val lp = alpha * s + (1f - alpha) * prev[c]
                prev[c] = lp
                val y = if (highPass) s - lp else lp
                out.putShort((y * 32767f).coerceIn(-32768f, 32767f).toInt().toShort())
                i++
            }
        }
        out.flip()
    }

    override fun onFlush() { prev.fill(0f) }
    override fun onReset() { prev = FloatArray(2) }
}
