package com.serato.mobile.audio

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.serato.mobile.dsp.EchoAudioProcessor
import com.serato.mobile.dsp.EqProcessor
import com.serato.mobile.dsp.FilterAudioProcessor
import com.serato.mobile.dsp.MasterLimiterProcessor
import com.serato.mobile.state.DiagnosticLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SeratoDeck(val deckNumber: Int, private val appContext: Context) {
    val eq = EqProcessor()
    val filter = FilterAudioProcessor()
    val echo = EchoAudioProcessor()
    val limiter = MasterLimiterProcessor()

    private val audioSink: AudioSink = DefaultAudioSink.Builder(appContext)
        .setAudioProcessors(arrayOf<AudioProcessor>(eq, filter, echo, limiter))
        .build()

    private val renderersFactory = object : DefaultRenderersFactory(appContext) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean
        ): AudioSink = audioSink
    }

    private val musicAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    val player: ExoPlayer = ExoPlayer.Builder(appContext, renderersFactory)
        .build()
        .apply {
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = false
            volume = 0.85f
            setAudioAttributes(musicAttributes, true)
        }

    var isLoaded by mutableStateOf(false); private set
    var isPlaying by mutableStateOf(false); private set
    var isScratching by mutableStateOf(false); private set
    var hasVideo by mutableStateOf(false); private set
    var bpm by mutableFloatStateOf(125f); private set
    var pitchRatio by mutableFloatStateOf(1.0f); private set
    var channelVolume by mutableFloatStateOf(1.0f); private set
    var trackTitle by mutableStateOf(""); private set
    var trackArtist by mutableStateOf(""); private set
    var statusMessage by mutableStateOf("EMPTY"); private set
    var lastError by mutableStateOf(""); private set
    var waveform by mutableStateOf(FloatArray(220) { 0.3f }); private set
    val hotCues = mutableStateListOf(-1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L)
    var loopActive by mutableStateOf(false); private set
    var loopBeats by mutableIntStateOf(4); private set
    var slipEnabled by mutableStateOf(false); private set
    var quantizeEnabled by mutableStateOf(true); private set
    private var loopStartMs = 0L
    private var loopEndMs = 0L
    private var wasPlayingBeforeScratch = false

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var loopJob: Job? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                var videoFound = false
                for (g in tracks.groups) {
                    if (g.type == C.TRACK_TYPE_VIDEO && g.isSupported) {
                        videoFound = true
                        break
                    }
                }
                hasVideo = videoFound
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                if (!isScratching) {
                    isPlaying = playing
                    statusMessage = when {
                        playing -> "PLAYING"
                        isLoaded -> "PAUSED"
                        else -> "EMPTY"
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> if (isLoaded) statusMessage = "BUFFERING"
                    Player.STATE_READY -> if (isLoaded && !isPlaying) statusMessage = "READY"
                    Player.STATE_ENDED -> {
                        isPlaying = false
                        player.seekTo(0L)
                        player.pause()
                        statusMessage = "ENDED"
                    }
                    Player.STATE_IDLE -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isPlaying = false
                lastError = "${error.errorCodeName} (${error.errorCode}): ${error.message ?: "unknown"}"
                statusMessage = "ERROR"
                DiagnosticLog.log("Deck $deckNumber", lastError, isError = true)
            }
        })
    }

    fun loadTrack(uriString: String, title: String, artist: String = "", autoPlay: Boolean = true) {
        try {
            stopLoop()
            for (i in hotCues.indices) hotCues[i] = -1L
            hasVideo = false
            lastError = ""
            trackTitle = title
            trackArtist = artist
            isLoaded = true
            statusMessage = if (autoPlay) "LOADING" else "LOADED"
            DiagnosticLog.log("Deck $deckNumber", "Loading '$title' from $uriString")

            val uri = Uri.parse(uriString)
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = autoPlay
            if (autoPlay) {
                player.play()
            }

            scope.launch(Dispatchers.IO) {
                val detected = BpmAnalyzer.detectBpm(appContext, uriString)
                val peaks = WaveformBuilder.buildPeaks(appContext, uriString)
                launch(Dispatchers.Main) {
                    bpm = detected
                    waveform = peaks
                }
            }
        } catch (t: Throwable) {
            isLoaded = false
            isPlaying = false
            lastError = "Load failed: ${t.javaClass.simpleName}: ${t.message}"
            statusMessage = "ERROR"
            DiagnosticLog.log("Deck $deckNumber", lastError, isError = true)
        }
    }

    fun play() {
        if (!isLoaded) {
            lastError = "No track loaded on Deck $deckNumber"
            DiagnosticLog.log("Deck $deckNumber", lastError, isError = true)
            return
        }
        try {
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.playWhenReady = true
            player.play()
            isPlaying = true
            statusMessage = "PLAYING"
        } catch (t: Throwable) {
            lastError = "Play failed: ${t.message}"
            statusMessage = "ERROR"
            DiagnosticLog.log("Deck $deckNumber", lastError, isError = true)
        }
    }

    fun pause() {
        try {
            player.playWhenReady = false
            player.pause()
            isPlaying = false
            statusMessage = "PAUSED"
        } catch (_: Throwable) {}
    }

    fun togglePlay() {
        if (player.isPlaying || isPlaying) pause() else play()
    }

    fun beginScratch() {
        if (!isLoaded) return
        isScratching = true
        wasPlayingBeforeScratch = player.isPlaying || isPlaying
        try { player.pause() } catch (_: Throwable) {}
        statusMessage = "SCRATCH"
    }

    fun scrubScratch(deltaFraction: Float) {
        if (!isLoaded) return
        val dur = durationMs()
        if (dur <= 0L) return
        try {
            val deltaMs = (dur * deltaFraction * 0.35f).toLong()
            val target = (positionMs() + deltaMs).coerceIn(0L, dur)
            player.seekTo(target)
        } catch (_: Throwable) {}
    }

    fun endScratch() {
        isScratching = false
        if (wasPlayingBeforeScratch) {
            play()
        } else if (isLoaded) {
            statusMessage = "PAUSED"
        }
    }

    fun nudgePitch(deltaRatio: Float) {
        try {
            val tempSpeed = (pitchRatio + deltaRatio).coerceIn(0.5f, 1.8f)
            player.setPlaybackSpeed(tempSpeed)
        } catch (_: Throwable) {}
    }

    fun restorePitch() {
        try {
            player.setPlaybackSpeed(pitchRatio)
        } catch (_: Throwable) {}
    }

    fun updateChannelVolume(v: Float) {
        channelVolume = v.coerceIn(0f, 1f)
    }

    fun applyEffectiveVolume(mixWeight: Float) {
        try {
            player.volume = (channelVolume * mixWeight).coerceIn(0f, 1f)
        } catch (_: Throwable) {}
    }

    fun setPitch(ratio: Float) {
        val clamped = ratio.coerceIn(0.84f, 1.16f)
        pitchRatio = clamped
        try {
            player.setPlaybackSpeed(clamped)
        } catch (_: Throwable) {}
    }

    fun seekToFraction(fraction: Float) {
        val dur = durationMs()
        if (dur <= 0L) return
        try {
            player.seekTo(quantizePosition((dur * fraction.coerceIn(0f, 1f)).toLong()))
        } catch (_: Throwable) {}
    }

    fun beatJump(beats: Int) {
        val beatMs = if (bpm > 0f) (60000f / bpm).toLong() else 480L
        val dur = durationMs().takeIf { it > 0L } ?: Long.MAX_VALUE
        try {
            player.seekTo((positionMs() + beatMs * beats).coerceIn(0L, dur))
        } catch (_: Throwable) {}
    }

    fun triggerHotCue(slot: Int) {
        if (slot !in hotCues.indices) return
        val pos = hotCues[slot]
        if (pos >= 0L) {
            try {
                player.seekTo(pos)
                play()
            } catch (_: Throwable) {}
        } else {
            hotCues[slot] = quantizePosition(positionMs())
            DiagnosticLog.log("Deck $deckNumber", "Hot Cue ${slot + 1} set at ${hotCues[slot]}ms")
        }
    }

    fun hasHotCue(slot: Int): Boolean = slot in hotCues.indices && hotCues[slot] >= 0L

    fun toggleLoop(beats: Int = loopBeats) {
        loopBeats = beats
        if (loopActive) stopLoop() else startLoop(beats)
    }

    private fun startLoop(beats: Int) {
        val beatMs = if (bpm > 0f) (60000f / bpm).toLong() else 480L
        val start = quantizePosition(positionMs())
        loopStartMs = start
        loopEndMs = start + beatMs * beats
        loopActive = true
        loopJob?.cancel()
        loopJob = scope.launch {
            while (loopActive) {
                try {
                    if (player.currentPosition >= loopEndMs) {
                        player.seekTo(loopStartMs)
                    }
                } catch (_: Throwable) {}
                delay(20L)
            }
        }
    }

    fun stopLoop() {
        loopActive = false
        loopJob?.cancel()
        loopJob = null
    }

    fun toggleSlip() {
        slipEnabled = !slipEnabled
    }

    fun toggleQuantize() {
        quantizeEnabled = !quantizeEnabled
    }

    private fun quantizePosition(rawMs: Long): Long {
        if (!quantizeEnabled || bpm <= 0f) return rawMs.coerceAtLeast(0L)
        val beatMs = (60000f / bpm).coerceAtLeast(100f)
        val snapped = ((rawMs / beatMs).toInt() * beatMs).toLong()
        return snapped.coerceAtLeast(0L)
    }

    fun effectiveBpm(): Float = bpm * pitchRatio

    fun positionMs(): Long = try {
        player.currentPosition.coerceAtLeast(0L)
    } catch (_: Throwable) { 0L }

    fun durationMs(): Long = try {
        val d = player.duration
        if (d > 0L) d else 0L
    } catch (_: Throwable) { 0L }

    fun release() {
        stopLoop()
        scope.cancel()
        try { player.release() } catch (_: Throwable) {}
        try { audioSink.release() } catch (_: Throwable) {}
    }
}
