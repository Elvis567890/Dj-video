package com.ultimate.dj
import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultimate.dj.audio.*
import com.ultimate.dj.state.*
import com.ultimate.dj.ui.*
import com.ultimate.dj.video.MixRecorder
import kotlinx.coroutines.delay

private enum class PadMode(val label: String) {
    CUE("CUES"),
    LOOP("LOOP"),
    FX("FX")
}

@Composable
fun MainScreen(engine: AudioEngine, recorder: MixRecorder, activity: Activity) {
    val context = LocalContext.current
    val isLowEnd = remember { DeviceCapabilities.isLowEnd(context) }

    val audioCrossfader = rememberFloatSignal(0.5f)
    val videoCrossfader = rememberFloatSignal(0.5f)
    val anyPlaying = rememberSignal(false)
    val recording = rememberSignal(false)
    val recordingTime = rememberLongSignal(0L)
    val theaterMode = rememberSignal(false)
    val libraryOpen = rememberSignal(false)
    val libraryTarget = rememberIntSignal(0)
    val countdown = rememberIntSignal(0)
    val clubMode = rememberSignal(false)
    val videoLinkAudio = rememberSignal(true)

    val activeDeckA by rememberDerived { engine.activeDeckA }
    val activeDeckB by rememberDerived { engine.activeDeckB }
    val deckA by rememberDerived { engine.decks[activeDeckA] }
    val deckB by rememberDerived { engine.decks[activeDeckB] }
    val masterBpm by rememberDerived { deckA.bpm }

    val recordLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            if (recorder.start(result.resultCode, result.data!!)) {
                recording.value = true
                recordingTime.value = 0L
                countdown.value = 3
            }
        }
    }

    ObserveEffect(countdown.value) {
        if (countdown.value > 0) {
            delay(1000)
            countdown.value -= 1
            if (countdown.value == 0) theaterMode.value = true
        }
    }

    ObserveEffect(Unit) {
        while (true) {
            anyPlaying.value = engine.decks.any { it.isPlaying }
            if (recording.value) recordingTime.value += 1000L
            delay(1000)
        }
    }

    fun toggleRecording() {
        if (recording.value) {
            val uri = recorder.stop()
            recording.value = false
            recordingTime.value = 0L
            theaterMode.value = false
            if (uri != null) {
                Toast.makeText(context, "Saved to Movies/ULTIMATE/${recorder.lastSavedName}", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Recording failed", Toast.LENGTH_SHORT).show()
            }
        } else {
            recorder.buildIntent()?.let { recordLauncher.launch(it) }
        }
    }

    fun openLibrary(targetDeck: Int) {
        libraryTarget.value = targetDeck
        libraryOpen.value = true
    }

    val accentA = Neon.BLUE
    val accentB = Neon.AMBER
    val bgColor = if (clubMode.value) Neon.CLUB_BG else Neon.BG

    Box(modifier = Modifier.fillMaxSize().background(bgColor)) {
        if (theaterMode.value) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { theaterMode.value = false })
                    }
            ) {
                VideoFullscreen(deckA, deckB, videoCrossfader.value)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("ULTIMATE", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                        Text(
                            "DJ STUDIO · ${"%.0f".format(masterBpm)} BPM",
                            color = Neon.BLUE, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (isLowEnd) {
                        TopBtn("LITE", Neon.AMBER, true) {}
                        Spacer(Modifier.width(4.dp))
                    }
                    TopBtn("CLUB", Neon.BLUE, clubMode.value) { clubMode.value = !clubMode.value }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (recording.value) Neon.RED.copy(alpha = 0.30f) else Neon.RED.copy(alpha = 0.12f))
                            .border(1.dp, Neon.RED.copy(alpha = if (recording.value) 1f else 0.6f), RoundedCornerShape(20.dp))
                            .clickable { toggleRecording() }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Neon.RED))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (recording.value) fmt(recordingTime.value) else "REC",
                                color = Neon.RED, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                VideoBox(deckA, deckB, videoCrossfader.value)

                Spacer(Modifier.height(4.dp))

                DeckStrip(
                    decks = engine.decks,
                    activeA = activeDeckA,
                    activeB = activeDeckB,
                    onSelectA = { idx -> engine.swapToA(idx) },
                    onSelectB = { idx -> engine.swapToB(idx) }
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeckPanel(
                        deck = deckA, accent = accentA, label = "DECK A",
                        engine = engine, deckIndex = activeDeckA,
                        onOpenLibrary = { openLibrary(activeDeckA) },
                        onPlay = { engine.togglePlay(activeDeckA) },
                        onSync = { engine.syncBpm(activeDeckB, activeDeckA) },
                        onEqChange = { l, m, h -> engine.setEq(activeDeckA, l, m, h) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    DeckPanel(
                        deck = deckB, accent = accentB, label = "DECK B",
                        engine = engine, deckIndex = activeDeckB,
                        onOpenLibrary = { openLibrary(activeDeckB) },
                        onPlay = { engine.togglePlay(activeDeckB) },
                        onSync = { engine.syncBpm(activeDeckA, activeDeckB) },
                        onEqChange = { l, m, h -> engine.setEq(activeDeckB, l, m, h) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().height(26.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SmallBtn("ECHO", Neon.BLUE, engine.echoEnabled, { engine.setEcho(!engine.echoEnabled) }, Modifier.weight(1f))
                    SmallBtn("FILT", Neon.AMBER, engine.filterEnabled, { engine.setFilter(!engine.filterEnabled) }, Modifier.weight(1f))
                    SmallBtn("HPF", Neon.PURPLE, engine.highPassEnabled, { engine.setFilterHighPass(!engine.highPassEnabled) }, Modifier.weight(1f))
                    SmallBtn("LOCK", Neon.GREEN, engine.keyLockEnabled, { engine.setKeyLock(!engine.keyLockEnabled) }, Modifier.weight(1f))
                    SmallBtn(
                        label = if (videoLinkAudio.value) "VID=AUD" else "VID IND",
                        accent = Neon.YELLOW,
                        active = videoLinkAudio.value,
                        onClick = {
                            videoLinkAudio.value = !videoLinkAudio.value
                            if (videoLinkAudio.value) videoCrossfader.value = audioCrossfader.value
                        },
                        modifier = Modifier.weight(1.2f)
                    )
                    MasterVu(playing = anyPlaying.value)
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().height(34.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Neon.BTN_BG)
                            .border(0.5.dp, Neon.GREEN.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .clickable { openLibrary(activeDeckA) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("LIB", color = Neon.GREEN, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("A", color = accentA, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Slider(
                        value = audioCrossfader.value,
                        onValueChange = { v: Float ->
                            audioCrossfader.value = v
                            engine.updateCrossfader(v)
                            if (videoLinkAudio.value) videoCrossfader.value = v
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = accentA.copy(alpha = 0.8f),
                            inactiveTrackColor = accentB.copy(alpha = 0.8f)
                        ),
                        modifier = Modifier.weight(1f).height(22.dp)
                    )
                    Text("B", color = accentB, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    if (!videoLinkAudio.value) {
                        Spacer(Modifier.width(4.dp))
                        Text("V", color = Neon.YELLOW, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Slider(
                            value = videoCrossfader.value,
                            onValueChange = { v: Float -> videoCrossfader.value = v },
                            colors = SliderDefaults.colors(
                                thumbColor = Neon.YELLOW,
                                activeTrackColor = Neon.YELLOW.copy(alpha = 0.7f),
                                inactiveTrackColor = Neon.BORDER_SOFT
                            ),
                            modifier = Modifier.width(72.dp).height(22.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Neon.BTN_BG)
                            .border(0.5.dp, Neon.TEXT_FAINT.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .clickable { theaterMode.value = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("VID", color = Neon.TEXT_DIM, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }
            }

            AnimatedVisibility(visible = libraryOpen.value, enter = fadeIn(), exit = fadeOut()) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f))) {
                    LibraryBrowser(
                        context = context,
                        targetDeckName = if (libraryTarget.value == activeDeckA) "DECK A" else "DECK B",
                        onPickTrack = { track ->
                            engine.loadDeck(libraryTarget.value, track.uri, track.title)
                            libraryOpen.value = false
                        },
                        onPickForOtherDeck = { track ->
                            val other = if (libraryTarget.value == activeDeckA) activeDeckB else activeDeckA
                            engine.loadDeck(other, track.uri, track.title)
                            libraryOpen.value = false
                        },
                        onClose = { libraryOpen.value = false },
                        modifier = Modifier.fillMaxSize().padding(14.dp)
                    )
                }
            }

            if (countdown.value > 0) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Recording starts in", color = Neon.TEXT_DIM, fontSize = 12.sp, letterSpacing = 3.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("${countdown.value}", color = Neon.RED, fontSize = 72.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBtn(label: String, accent: Color, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (active) accent.copy(alpha = 0.25f) else accent.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = if (active) 1f else 0.6f), RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

@Composable
private fun SmallBtn(
    label: String,
    accent: Color,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) accent.copy(alpha = 0.30f) else Neon.BTN_BG)
            .border(0.5.dp, accent.copy(alpha = if (active) 1f else 0.35f), RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, maxLines = 1)
    }
}

@Composable
private fun VideoBox(deckA: DeckPlayer, deckB: DeckPlayer, videoCrossfader: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black)
            .border(1.dp, Neon.BORDER_SOFT, RoundedCornerShape(8.dp))
    ) {
        VideoContents(deckA, deckB, videoCrossfader)
    }
}

@Composable
private fun VideoFullscreen(deckA: DeckPlayer, deckB: DeckPlayer, videoCrossfader: Float) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        VideoContents(deckA, deckB, videoCrossfader)
    }
}

@Composable
private fun BoxScope.VideoContents(
    deckA: DeckPlayer, deckB: DeckPlayer, videoCrossfader: Float
) {
    if (deckA.hasVideo) {
        VideoDeckView(deckA, videoCrossfader, false, VideoTransition.CROSSFADE, Neon.BLUE, true, Modifier.fillMaxSize())
    } else if (deckA.isLoaded) {
        Box(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = (1f - videoCrossfader).coerceIn(0f, 1f)
            }
        ) {
            AudioVisualizer(Neon.BLUE, deckA.isPlaying, deckA.loadedName, deckA.waveform, Modifier.fillMaxSize())
        }
    }
    if (deckB.hasVideo) {
        VideoDeckView(deckB, videoCrossfader, true, VideoTransition.CROSSFADE, Neon.AMBER, true, Modifier.fillMaxSize())
    } else if (deckB.isLoaded) {
        Box(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = videoCrossfader.coerceIn(0f, 1f)
            }
        ) {
            AudioVisualizer(Neon.AMBER, deckB.isPlaying, deckB.loadedName, deckB.waveform, Modifier.fillMaxSize())
        }
    }
    if (!deckA.isLoaded && !deckB.isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "LOAD A VIDEO OR AUDIO", color = Neon.BLUE, fontSize = 13.sp,
                    fontWeight = FontWeight.Black, letterSpacing = 3.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tap LOAD or LIB to select tracks from device storage",
                    color = Neon.TEXT_FAINT, fontSize = 9.sp, letterSpacing = 1.sp
                )
            }
        }
    }
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Neon.BLUE.copy(alpha = 0.15f))
            .border(1.dp, Neon.BLUE.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text("VIDEO MIX", color = Neon.BLUE, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
    }
    Row(
        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (deckA.isPlaying) Neon.BLUE else Color(0x33FFFFFF)))
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (deckB.isPlaying) Neon.AMBER else Color(0x33FFFFFF)))
    }
}

@Composable
private fun DeckPanel(
    deck: DeckPlayer, accent: Color, label: String,
    engine: AudioEngine, deckIndex: Int,
    onOpenLibrary: () -> Unit, onPlay: () -> Unit, onSync: () -> Unit,
    onEqChange: (Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val positionMs = rememberLongSignal(0L)
    val durationMs = rememberLongSignal(0L)
    val hiVal = rememberFloatSignal(0f)
    val midVal = rememberFloatSignal(0f)
    val lowVal = rememberFloatSignal(0f)
    val pitchVal = rememberFloatSignal(1f)
    val padMode = rememberSignal(PadMode.CUE)
    val isPlaying = deck.isPlaying

    ObserveEffect(deck) {
        while (true) {
            positionMs.value = deck.positionMs()
            durationMs.value = deck.durationMs()
            delay(250)
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Neon.PANEL)
            .border(
                0.5.dp,
                if (isPlaying) accent.copy(alpha = 0.6f) else Neon.BORDER_SOFT,
                RoundedCornerShape(8.dp)
            )
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent.copy(alpha = 0.15f))
                    .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .clickable { onOpenLibrary() }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text("LOAD", color = accent, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                MetalJogWheel(
                    accent = accent, size = 58.dp, isPlaying = isPlaying,
                    onScratchStart = { engine.beginScratch(deckIndex) },
                    onScratchMove = { dy: Float -> engine.scratchMove(deckIndex, dy) },
                    onScratchEnd = { engine.endScratch(deckIndex) }
                )
            }
            Column(
                modifier = Modifier.width(30.dp).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("VOL", color = Neon.TEXT_FAINT, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    VolumeFader(
                        accent = accent,
                        initialValue = 0.75f,
                        onValueChange = { v: Float -> deck.setVolume(v) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            KnobSmall("LO", accent, lowVal.value, size = 28.dp,
                onValueChange = { v -> lowVal.value = v; onEqChange(v, midVal.value, hiVal.value) })
            KnobSmall("MID", accent, midVal.value, size = 28.dp,
                onValueChange = { v -> midVal.value = v; onEqChange(lowVal.value, v, hiVal.value) })
            KnobSmall("HI", accent, hiVal.value, size = 28.dp,
                onValueChange = { v -> hiVal.value = v; onEqChange(lowVal.value, midVal.value, v) })
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            SmallBtn(
                label = if (isPlaying) "PAUSE" else "PLAY",
                accent = accent, active = isPlaying,
                onClick = onPlay,
                modifier = Modifier.weight(1.3f)
            )
            SmallBtn("SYNC", accent, false, onSync, Modifier.weight(1f))
            SmallBtn("CUE", accent, false, { engine.setCue(deckIndex, 0) }, Modifier.weight(1f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            PadMode.entries.forEach { mode ->
                SmallBtn(
                    label = mode.label,
                    accent = accent,
                    active = padMode.value == mode,
                    onClick = { padMode.value = mode },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (padMode.value) {
            PadMode.CUE -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (i in 0..3) {
                        val has = deck.hasCue(i)
                        SmallBtn(
                            label = if (has) "C${i + 1}" else "+${i + 1}",
                            accent = accent, active = has,
                            onClick = {
                                if (has) engine.jumpCue(deckIndex, i)
                                else engine.setCue(deckIndex, i)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (i in 4..7) {
                        val has = deck.hasCue(i)
                        SmallBtn(
                            label = if (has) "C${i + 1}" else "+${i + 1}",
                            accent = accent, active = has,
                            onClick = {
                                if (has) engine.jumpCue(deckIndex, i)
                                else engine.setCue(deckIndex, i)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            PadMode.LOOP -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (b in intArrayOf(1, 2, 4, 8, 16)) {
                        SmallBtn(
                            label = "${b}B",
                            accent = accent,
                            active = deck.loopActive && deck.loopBeats == b,
                            onClick = { engine.toggleLoop(deckIndex, b) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    SmallBtn("-8", accent, false, { engine.beatJump(deckIndex, -8) }, Modifier.weight(1f))
                    SmallBtn("-4", accent, false, { engine.beatJump(deckIndex, -4) }, Modifier.weight(1f))
                    SmallBtn("+4", accent, false, { engine.beatJump(deckIndex, 4) }, Modifier.weight(1f))
                    SmallBtn("+8", accent, false, { engine.beatJump(deckIndex, 8) }, Modifier.weight(1f))
                }
            }
            PadMode.FX -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    SmallBtn(
                        "ROLL", accent, deck.loopRollActive,
                        {
                            if (deck.loopRollActive) engine.stopLoopRoll(deckIndex)
                            else engine.loopRoll(deckIndex, 1)
                        },
                        Modifier.weight(1f)
                    )
                    SmallBtn("CENS", accent, deck.censorActive, { engine.censor(deckIndex, 4) }, Modifier.weight(1f))
                    SmallBtn("SPIN", accent, false, { engine.spinback(deckIndex) }, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    SmallBtn("BRK", accent, false, { engine.brake(deckIndex) }, Modifier.weight(1f))
                    SmallBtn("SLIP", accent, deck.slipMode, { engine.toggleSlip(deckIndex) }, Modifier.weight(1f))
                    SmallBtn(
                        "KICK", accent, false,
                        { SampleSynth.play("KICK") },
                        Modifier.weight(1f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PITCH", color = Neon.TEXT_FAINT, fontSize = 7.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = pitchVal.value,
                onValueChange = { v: Float -> pitchVal.value = v; engine.setSpeed(deckIndex, v) },
                valueRange = 0.5f..1.5f,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent.copy(alpha = 0.6f),
                    inactiveTrackColor = Neon.BORDER_SOFT
                ),
                modifier = Modifier.weight(1f).height(18.dp)
            )
            Text(
                "${"%.2f".format(pitchVal.value)}x",
                color = accent, fontSize = 8.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(32.dp)
            )
        }

        Text(
            if (deck.loadedName.isNotEmpty()) deck.loadedName else "No track loaded",
            color = if (deck.isLoaded) Neon.TEXT else Neon.TEXT_FAINT,
            fontSize = 9.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "${fmt(positionMs.value)} / ${fmt(durationMs.value)}",
                color = Neon.TEXT_DIM, fontSize = 8.sp, fontWeight = FontWeight.Medium
            )
            Text(
                "${"%.0f".format(deck.bpm)} BPM",
                color = accent, fontSize = 8.sp, fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun fmt(ms: Long): String {
    if (ms <= 0) return "00:00"
    val s = ms / 1000
    return "%02d:%02d".format(s / 60, s % 60)
}
