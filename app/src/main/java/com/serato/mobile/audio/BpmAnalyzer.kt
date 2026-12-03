package com.serato.mobile.audio

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

object BpmAnalyzer {
    fun detectBpm(context: Context, uriString: String): Float {
        return try {
            val extractor = MediaExtractor()
            val uri = Uri.parse(uriString)
            extractor.setDataSource(context, uri, null)
            var trackIdx = -1
            var sr = 44100
            var ch = 2
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    trackIdx = i
                    sr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    break
                }
            }
            if (trackIdx < 0) {
                extractor.release()
                return 125f
            }
            extractor.selectTrack(trackIdx)
            val hop = 512
            val buf = ByteBuffer.allocate(hop * ch * 2).order(ByteOrder.LITTLE_ENDIAN)
            val energies = mutableListOf<Float>()
            var reads = 0
            while (energies.size < 2000 && reads < 4000) {
                buf.clear()
                val n = extractor.readSampleData(buf, 0)
                if (n < 0) break
                buf.position(0)
                buf.limit(n)
                var sum = 0L
                while (buf.remaining() >= 2) {
                    val v = buf.short.toInt()
                    sum += v.toLong() * v.toLong()
                }
                energies.add(sqrt(sum.toDouble() / hop).toFloat())
                reads++
                extractor.advance()
            }
            extractor.release()
            estimate(energies, sr, hop)
        } catch (_: Throwable) {
            125f
        }
    }

    private fun estimate(energies: List<Float>, sr: Int, hop: Int): Float {
        if (energies.size < 100) return 125f
        val onsets = FloatArray(energies.size) { i ->
            if (i == 0) 0f else (energies[i] - energies[i - 1]).coerceAtLeast(0f)
        }
        val minLag = (sr * 0.32f / hop).toInt().coerceAtLeast(1)
        val maxLag = (sr * 0.95f / hop).toInt().coerceAtLeast(minLag + 1)
        var bestLag = 0
        var bestScore = 0f
        for (lag in minLag..maxLag) {
            var score = 0f
            for (i in 0 until onsets.size - lag) {
                score += onsets[i] * onsets[i + lag]
            }
            if (score > bestScore) {
                bestScore = score
                bestLag = lag
            }
        }
        if (bestLag == 0) return 125f
        return (60f / (bestLag.toFloat() * hop / sr)).coerceIn(70f, 180f)
    }
}
