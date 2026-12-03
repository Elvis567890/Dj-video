package com.serato.mobile.video

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import com.serato.mobile.state.DiagnosticLog
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class MixRecorder(private val context: Context) {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var audioRecord: AudioRecord? = null
    private var muxer: MediaMuxer? = null
    private var inputSurface: Surface? = null
    private var videoTrack = -1
    private var audioTrack = -1
    private var muxerStarted = false
    private var outputFile: File? = null
    private val active = AtomicBoolean(false)
    var isRecording: Boolean = false; private set
    var lastSavedName: String = ""; private set

    fun createCaptureIntent(): Intent? = try {
        context.getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent()
    } catch (t: Throwable) {
        DiagnosticLog.log("MixRecorder", "Capture intent failed: ${t.message}", isError = true)
        null
    }

    fun start(resultCode: Int, data: Intent): Boolean {
        if (isRecording) return false
        return try {
            try { context.startForegroundService(Intent(context, RecordingService::class.java)) } catch (_: Throwable) {}
            val mgr = context.getSystemService(MediaProjectionManager::class.java)
            projection = mgr.getMediaProjection(resultCode, data)
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
            outputFile = File(dir, "SeratoSet_${System.currentTimeMillis()}.mp4")
            muxer = MediaMuxer(outputFile!!.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val vFormat = MediaFormat.createVideoFormat("video/avc", 1280, 720).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 5_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, 30)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            videoEncoder = MediaCodec.createEncoderByType("video/avc").apply {
                configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }

            val aFormat = MediaFormat.createAudioFormat("audio/mp4a-latm", 44100, 2).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            audioEncoder = MediaCodec.createEncoderByType("audio/mp4a-latm").apply {
                configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }

            audioRecord = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cfg = AudioPlaybackCaptureConfiguration.Builder(projection!!)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .build()
                val fmt = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(44100)
                    .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                    .build()
                AudioRecord.Builder()
                    .setAudioFormat(fmt)
                    .setBufferSizeInBytes(16384)
                    .setAudioPlaybackCaptureConfig(cfg)
                    .build()
            } else {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    44100,
                    AudioFormat.CHANNEL_IN_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    16384
                )
            }
            audioRecord!!.startRecording()

            virtualDisplay = projection!!.createVirtualDisplay(
                "SeratoRecDisplay",
                1280,
                720,
                context.resources.displayMetrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                inputSurface,
                null,
                null
            )

            active.set(true)
            isRecording = true
            thread(name = "serato-vid-enc") { drainVideo() }
            thread(name = "serato-aud-enc") { drainAudio() }
            true
        } catch (t: Throwable) {
            DiagnosticLog.log("MixRecorder", "Start failed: ${t.message}", isError = true)
            cleanup()
            false
        }
    }

    private fun drainVideo() {
        try {
            val info = MediaCodec.BufferInfo()
            while (active.get()) {
                val enc = videoEncoder ?: break
                val idx = enc.dequeueOutputBuffer(info, 10_000)
                if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && !muxerStarted) {
                    videoTrack = muxer!!.addTrack(enc.outputFormat)
                    if (audioTrack >= 0) {
                        muxer!!.start()
                        muxerStarted = true
                    }
                } else if (idx >= 0) {
                    val buf = enc.getOutputBuffer(idx)
                    if (buf != null && info.size > 0 && muxerStarted) {
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        muxer!!.writeSampleData(videoTrack, buf, info)
                    }
                    enc.releaseOutputBuffer(idx, false)
                }
            }
        } catch (_: Throwable) {}
    }

    private fun drainAudio() {
        try {
            val info = MediaCodec.BufferInfo()
            val pcm = ByteArray(16384)
            var pts = 0L
            val stepUs = 1_000_000L * 1024L / 44100L
            while (active.get()) {
                val enc = audioEncoder ?: break
                val rec = audioRecord ?: break
                val read = rec.read(pcm, 0, pcm.size)
                if (read > 0) {
                    val inIdx = enc.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        enc.getInputBuffer(inIdx)?.apply {
                            clear()
                            put(pcm, 0, read)
                        }
                        enc.queueInputBuffer(inIdx, 0, read, pts, 0)
                        pts += stepUs
                    }
                }
                var outIdx = enc.dequeueOutputBuffer(info, 0)
                while (outIdx >= 0) {
                    val buf = enc.getOutputBuffer(outIdx)
                    if (buf != null && info.size > 0 && muxerStarted) {
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        muxer!!.writeSampleData(audioTrack, buf, info)
                    }
                    enc.releaseOutputBuffer(outIdx, false)
                    outIdx = enc.dequeueOutputBuffer(info, 0)
                }
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && !muxerStarted) {
                    audioTrack = muxer!!.addTrack(enc.outputFormat)
                    if (videoTrack >= 0) {
                        muxer!!.start()
                        muxerStarted = true
                    }
                }
            }
        } catch (_: Throwable) {}
    }

    fun stop(): Uri? {
        active.set(false)
        isRecording = false
        try { Thread.sleep(250L) } catch (_: Throwable) {}
        cleanup()
        val raw = outputFile ?: return null
        return saveToGallery(raw)
    }

    private fun cleanup() {
        try { virtualDisplay?.release() } catch (_: Throwable) {}
        virtualDisplay = null
        try { inputSurface?.release() } catch (_: Throwable) {}
        inputSurface = null
        try { videoEncoder?.stop(); videoEncoder?.release() } catch (_: Throwable) {}
        videoEncoder = null
        try { audioEncoder?.stop(); audioEncoder?.release() } catch (_: Throwable) {}
        audioEncoder = null
        try { audioRecord?.stop(); audioRecord?.release() } catch (_: Throwable) {}
        audioRecord = null
        try { if (muxerStarted) muxer?.stop(); muxer?.release() } catch (_: Throwable) {}
        muxer = null
        try { projection?.stop() } catch (_: Throwable) {}
        projection = null
        try { context.stopService(Intent(context, RecordingService::class.java)) } catch (_: Throwable) {}
    }

    private fun saveToGallery(raw: File): Uri? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, raw.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/SERATO_MOBILE")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                values
            ) ?: return Uri.fromFile(raw)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                raw.inputStream().use { it.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            raw.delete()
            lastSavedName = raw.name
            uri
        } catch (_: Throwable) { null }
    }
}
