package com.serato.mobile.audio

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.serato.mobile.state.FxTarget
import com.serato.mobile.state.VideoFxMode
import kotlin.math.cos
import kotlin.math.sin

class SeratoMixerEngine(context: Context) {
    val deck1 = SeratoDeck(1, context)
    val deck2 = SeratoDeck(2, context)
    val decks: List<SeratoDeck> = listOf(deck1, deck2)

    var crossfader by mutableFloatStateOf(0.5f); private set
    var deck1VideoWeight by mutableFloatStateOf(0.707f); private set
    var deck2VideoWeight by mutableFloatStateOf(0.707f); private set
    var echoOn by mutableStateOf(false); private set
    var filterOn by mutableStateOf(false); private set
    var highPassMode by mutableStateOf(false); private set
    var fxTarget by mutableStateOf(FxTarget.BOTH); private set
    var videoFx by mutableStateOf(VideoFxMode.NONE); private set

    init {
        applyVolumes()
    }

    fun updateCrossfader(pos: Float) {
        crossfader = pos.coerceIn(0f, 1f)
        applyVolumes()
    }

    fun setChannelFader(deckIndex: Int, level: Float) {
        val d = decks.getOrNull(deckIndex) ?: return
        d.updateChannelVolume(level)
        applyVolumes()
    }

    private fun applyVolumes() {
        val theta = crossfader * (Math.PI.toFloat() / 2f)
        val w1 = cos(theta)
        val w2 = sin(theta)
        deck1VideoWeight = w1
        deck2VideoWeight = w2
        deck1.applyEffectiveVolume(w1)
        deck2.applyEffectiveVolume(w2)
    }

    fun setDeckEq(deckIndex: Int, lowDb: Float, midDb: Float, highDb: Float, trimDb: Float? = null) {
        val d = decks.getOrNull(deckIndex) ?: return
        d.eq.lowGainDb = lowDb.coerceIn(-24f, 6f)
        d.eq.midGainDb = midDb.coerceIn(-24f, 6f)
        d.eq.highGainDb = highDb.coerceIn(-24f, 6f)
        if (trimDb != null) {
            d.eq.trimGainDb = trimDb.coerceIn(-12f, 12f)
        }
    }

    fun cycleFxTarget() {
        fxTarget = when (fxTarget) {
            FxTarget.BOTH -> FxTarget.DECK_1
            FxTarget.DECK_1 -> FxTarget.DECK_2
            FxTarget.DECK_2 -> FxTarget.BOTH
        }
        applyFxRouting()
    }

    fun cycleVideoFx() {
        videoFx = when (videoFx) {
            VideoFxMode.NONE -> VideoFxMode.STROBE
            VideoFxMode.STROBE -> VideoFxMode.MIRROR
            VideoFxMode.MIRROR -> VideoFxMode.ZOOM_PULSE
            VideoFxMode.ZOOM_PULSE -> VideoFxMode.NONE
        }
    }

    private fun applyFxRouting() {
        decks.forEachIndexed { idx, deck ->
            val routed = when (fxTarget) {
                FxTarget.BOTH -> true
                FxTarget.DECK_1 -> idx == 0
                FxTarget.DECK_2 -> idx == 1
            }
            deck.echo.enabled = echoOn && routed
            deck.filter.enabled = filterOn && routed
            deck.filter.highPass = highPassMode
        }
    }

    fun toggleEcho() {
        echoOn = !echoOn
        applyFxRouting()
    }

    fun toggleFilter() {
        filterOn = !filterOn
        applyFxRouting()
    }

    fun toggleFilterMode() {
        highPassMode = !highPassMode
        applyFxRouting()
    }

    fun syncTempo(targetIndex: Int) {
        val target = decks.getOrNull(targetIndex) ?: return
        val source = decks.getOrNull(if (targetIndex == 0) 1 else 0) ?: return
        if (source.bpm > 0f && target.bpm > 0f) {
            val desiredRatio = source.effectiveBpm() / target.bpm
            target.setPitch(desiredRatio)
        }
    }

    fun release() {
        decks.forEach { it.release() }
    }
}
