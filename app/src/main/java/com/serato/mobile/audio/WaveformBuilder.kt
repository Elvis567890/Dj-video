package com.serato.mobile.audio

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

object WaveformBuilder {
    private val cache = mutableMapOf<String, FloatArray>()

    fun buildPeaks(context: Context, uriString: String, bars: Int = 220): FloatArray {
        cache[uriString]?.let { if (it.size == bars) return it }
        return try {
            val extractor = MediaExtractor()
            val uri = Uri.parse(uriString)
            extractor.setDataSource(context, uri, null)
            var trackIdx = -1
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    trackIdx = i
                    break
                }
            }
            if (trackIdx < 0) {
                extractor.release()
                return FloatArray(bars) { i -> 0.25f + 0.55f * ((i % 8) / 7f) }
            }
            extractor.selectTrack(trackIdx)
            val buf = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
            val peaks = mutableListOf<Float>()
            var reads = 0
            while (peaks.size < bars && reads < bars * 24) {
                buf.clear()
                val n = extractor.readSampleData(buf, 0)
                if (n < 0) break
                buf.position(0)
                buf.limit(n)
                var peak = 0
                while (buf.remaining() >= 2) {
                    val v = abs(buf.short.toInt())
                    if (v > peak) peak = v
                }
                peaks.add((peak / 32768f).coerceIn(0.08f, 1f))
                reads++
                repeat(2) { extractor.advance() }
            }
            extractor.release()
            val out = FloatArray(bars) { i ->
                if (i < peaks.size) peaks[i]
                else if (peaks.isNotEmpty()) peaks[i % peaks.size]
                else 0.35f
            }
            cache[uriString] = out
            out
        } catch (_: Throwable) {
            FloatArray(bars) { i -> 0.25f + 0.55f * ((i % 8) / 7f) }
        }
    }
}
