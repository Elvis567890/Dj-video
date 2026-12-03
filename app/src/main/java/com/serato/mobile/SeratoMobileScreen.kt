package com.serato.mobile

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serato.mobile.audio.SeratoDeck
import com.serato.mobile.audio.SeratoMixerEngine
import com.serato.mobile.state.DiagnosticLog
import com.serato.mobile.state.PadMode
import com.serato.mobile.state.SeratoTheme
import com.serato.mobile.ui.CrateDrawer
import com.serato.mobile.ui.DiagnosticsPanel
import com.serato.mobile.ui.RotaryPot
import com.serato.mobile.ui.ScratchJogPad
import com.serato.mobile.ui.StackedWaveformBar
import com.serato.mobile.video.MixRecorder
import com.serato.mobile.video.VideoDeckCrossfadeRow
import kotlinx.coroutines.delay

@Composable
fun SeratoMobileScreen(
    engine: SeratoMixerEngine,
    recorder: MixRecorder
) {
    val context = LocalContext.current
    var crateDeckTarget by remember { mutableStateOf<Int?>(null) }
    var pendingFileDeck by remember { mutableStateOf(0) }
    var diagnosticsOpen by remember { mutableStateOf(false) }
    var videoRowVisible by remember { mutableStateOf(true) }
    var isRecording by remember { mutableStateOf(false) }
    var d1Fader by remember { mutableStateOf(1.0f) }
    var d2Fader by remember { mutableStateOf(1.0f) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {}
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected Track"
            engine.decks[pendingFileDeck].loadTrack(uri.toString(), name, "Local File", autoPlay = true)
            crateDeckTarget = null
        } else {
            DiagnosticLog.log("FilePicker", "No file selected")
        }
    }

    val captureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            if (recorder.start(res.resultCode, res.data!!)) {
                isRecording = true
                Toast.makeText(context, "Recording live set...", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val hasError = engine.deck1.lastError.isNotBlank() || engine.deck2.lastError.isNotBlank()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SeratoTheme.Bg)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "SERATO DJ",
                    color = SeratoTheme.Deck1,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "D1 ${"%.1f".format(engine.deck1.effectiveBpm())} · D2 ${"%.1f".format(engine.deck2.effectiveBpm())}",
                    color = SeratoTheme.TextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                SeratoPadButton(
                    label = "VID",
                    accent = SeratoTheme.FxPurple,
                    active = videoRowVisible,
                    onClick = { videoRowVisible = !videoRowVisible }
                )
                Spacer(Modifier.width(4.dp))
                SeratoPadButton(
                    label = if (hasError) "LOG!" else "LOG",
                    accent = if (hasError) SeratoTheme.AlertRed else SeratoTheme.TextSecondary,
                    active = hasError,
                    onClick = { diagnosticsOpen = true }
                )
                Spacer(Modifier.width(4.dp))
                SeratoPadButton(
                    label = if (isRecording) "STOP" else "REC",
                    accent = SeratoTheme.AlertRed,
                    active = isRecording,
                    onClick = {
                        if (isRecording) {
                            recorder.stop()
                            isRecording = false
                            Toast.makeText(context, "Saved to Movies/SERATO_MOBILE", Toast.LENGTH_LONG).show()
                        } else {
                            recorder.createCaptureIntent()?.let { captureLauncher.launch(it) }
                        }
                    }
                )
            }

            if (videoRowVisible) {
                VideoDeckCrossfadeRow(
                    player1 = engine.deck1.player,
                    player2 = engine.deck2.player,
                    hasVideo1 = engine.deck1.hasVideo,
                    hasVideo2 = engine.deck2.hasVideo,
                    alpha1 = engine.deck1VideoWeight,
                    alpha2 = engine.deck2VideoWeight,
                    videoFx = engine.videoFx,
                    fxTarget = engine.fxTarget
                )
            }

            SeratoDeckSection(
                deck = engine.deck1,
                accent = SeratoTheme.Deck1,
                onOpenCrate = { crateDeckTarget = 0 },
                onSync = { engine.syncTempo(0) },
                onEqChange = { l, m, h, t -> engine.setDeckEq(0, l, m, h, t) },
                modifier = Modifier.weight(1f)
            )

            SeratoDeckSection(
                deck = engine.deck2,
                accent = SeratoTheme.Deck2,
                onOpenCrate = { crateDeckTarget = 1 },
                onSync = { engine.syncTempo(1) },
                onEqChange = { l, m, h, t -> engine.setDeckEq(1, l, m, h, t) },
                modifier = Modifier.weight(1f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SeratoPadButton(
                    label = "FX: ${engine.fxTarget.label}",
                    accent = SeratoTheme.CueGreen,
                    active = true,
                    onClick = { engine.cycleFxTarget() },
                    modifier = Modifier.weight(1f)
                )
                SeratoPadButton(
                    label = engine.videoFx.label,
                    accent = SeratoTheme.FxPurple,
                    active = engine.videoFx.name != "NONE",
                    onClick = { engine.cycleVideoFx() },
                    modifier = Modifier.weight(1f)
                )
                SeratoPadButton(
                    label = "ECHO",
                    accent = SeratoTheme.Deck1,
                    active = engine.echoOn,
                    onClick = { engine.toggleEcho() },
                    modifier = Modifier.weight(1f)
                )
                SeratoPadButton(
                    label = "FILTER",
                    accent = SeratoTheme.Deck2,
                    active = engine.filterOn,
                    onClick = { engine.toggleFilter() },
                    modifier = Modifier.weight(1f)
                )
                SeratoPadButton(
                    label = if (engine.highPassMode) "HPF" else "LPF",
                    accent = SeratoTheme.FxPurple,
                    active = engine.highPassMode,
                    onClick = { engine.toggleFilterMode() },
                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SeratoTheme.MixerBg)
                    .border(1.dp, SeratoTheme.Border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CH 1", color = SeratoTheme.Deck1, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Slider(
                            value = d1Fader,
                            onValueChange = {
                                d1Fader = it
                                engine.setChannelFader(0, it)
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = SeratoTheme.Deck1,
                                activeTrackColor = SeratoTheme.Deck1,
                                inactiveTrackColor = SeratoTheme.ControlBg
                            ),
                            modifier = Modifier.fillMaxWidth().height(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CH 2", color = SeratoTheme.Deck2, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Slider(
                            value = d2Fader,
                            onValueChange = {
                                d2Fader = it
                                engine.setChannelFader(1, it)
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = SeratoTheme.Deck2,
                                activeTrackColor = SeratoTheme.Deck2,
                                inactiveTrackColor = SeratoTheme.ControlBg
                            ),
                            modifier = Modifier.fillMaxWidth().height(20.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("DECK 1", color = SeratoTheme.Deck1, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    Text("CROSSFADER", color = SeratoTheme.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("DECK 2", color = SeratoTheme.Deck2, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
                Slider(
                    value = engine.crossfader,
                    onValueChange = { engine.updateCrossfader(it) },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = SeratoTheme.Deck1,
                        inactiveTrackColor = SeratoTheme.Deck2
                    ),
                    modifier = Modifier.fillMaxWidth().height(22.dp)
                )
            }
        }

        val target = crateDeckTarget
        if (target != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
            ) {
                CrateDrawer(
                    context = context,
                    targetDeck = target,
                    onLoadTrack = { track, deckIdx ->
                        engine.decks[deckIdx].loadTrack(track.uri, track.title, track.artist, autoPlay = true)
                        crateDeckTarget = null
                    },
                    onBrowseSystemFile = { deckIdx ->
                        pendingFileDeck = deckIdx
                        try {
                            filePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                        } catch (t: Throwable) {
                            DiagnosticLog.log("FilePicker", "Launch failed: ${t.message}", isError = true)
                        }
                    },
                    onClose = { crateDeckTarget = null }
                )
            }
        }

        if (diagnosticsOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f))
            ) {
                DiagnosticsPanel(
                    deck1Error = engine.deck1.lastError,
                    deck2Error = engine.deck2.lastError,
                    onClose = { diagnosticsOpen = false }
                )
            }
        }
    }
}

@Composable
private fun SeratoDeckSection(
    deck: SeratoDeck,
    accent: Color,
    onOpenCrate: () -> Unit,
    onSync: () -> Unit,
    onEqChange: (Float, Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var posMs by remember { mutableStateOf(0L) }
    var durMs by remember { mutableStateOf(0L) }
    var lowDb by remember { mutableStateOf(0f) }
    var midDb by remember { mutableStateOf(0f) }
    var highDb by remember { mutableStateOf(0f) }
    var trimDb by remember { mutableStateOf(0f) }
    var padMode by remember { mutableStateOf(PadMode.HOT_CUE) }

    LaunchedEffect(deck) {
        while (true) {
            posMs = deck.positionMs()
            durMs = deck.durationMs()
            delay(150L)
        }
    }

    val progress = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
    val remSec = ((durMs - posMs).coerceAtLeast(0L)) / 1000L

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SeratoTheme.DeckBg)
            .border(1.dp, if (deck.isPlaying) accent else SeratoTheme.Border, RoundedCornerShape(10.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "D${deck.deckNumber}",
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (deck.trackTitle.isNotEmpty()) deck.trackTitle else "No track loaded",
                color = if (deck.isLoaded) SeratoTheme.TextPrimary else SeratoTheme.TextDim,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                "-%d:%02d".format(remSec / 60L, remSec % 60L),
                color = SeratoTheme.TextSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(6.dp))
            SeratoPadButton(
                label = "LOAD",
                accent = accent,
                active = false,
                onClick = onOpenCrate
            )
        }

        StackedWaveformBar(
            peaks = deck.waveform,
            progress = progress,
            accent = accent,
            height = 30.dp,
            onSeekFraction = { deck.seekToFraction(it) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScratchJogPad(
                accent = accent,
                isPlaying = deck.isPlaying,
                size = 32.dp,
                onScratchStart = { deck.beginScratch() },
                onScratchDelta = { deck.scrubScratch(it) },
                onScratchEnd = { deck.endScratch() }
            )
            SeratoPadButton(
                label = if (deck.isPlaying) "PAUSE" else "PLAY",
                accent = SeratoTheme.CueGreen,
                active = deck.isPlaying,
                onClick = { deck.togglePlay() },
                modifier = Modifier.weight(1.1f)
            )
            SeratoPadButton(
                label = "CUE",
                accent = accent,
                active = deck.hasHotCue(0),
                onClick = { deck.triggerHotCue(0) },
                modifier = Modifier.weight(0.85f)
            )
            SeratoPadButton(
                label = "SYNC",
                accent = accent,
                active = false,
                onClick = onSync,
                modifier = Modifier.weight(0.85f)
            )
            RotaryPot("GAIN", accent, trimDb, -12f, 12f, 24.dp) {
                trimDb = it
                onEqChange(lowDb, midDb, highDb, trimDb)
            }
            RotaryPot("LO", accent, lowDb, -24f, 6f, 24.dp) {
                lowDb = it
                onEqChange(lowDb, midDb, highDb, trimDb)
            }
            RotaryPot("MID", accent, midDb, -24f, 6f, 24.dp) {
                midDb = it
                onEqChange(lowDb, midDb, highDb, trimDb)
            }
            RotaryPot("HI", accent, highDb, -24f, 6f, 24.dp) {
                highDb = it
                onEqChange(lowDb, midDb, highDb, trimDb)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "PITCH ${"%+.1f".format((deck.pitchRatio - 1f) * 100f)}%",
                color = SeratoTheme.TextSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Slider(
                value = deck.pitchRatio,
                onValueChange = { deck.setPitch(it) },
                valueRange = 0.84f..1.16f,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = SeratoTheme.ControlBg
                ),
                modifier = Modifier.weight(1f).height(18.dp)
            )
            SeratoPadButton(
                label = "Q",
                accent = SeratoTheme.CueGreen,
                active = deck.quantizeEnabled,
                onClick = { deck.toggleQuantize() }
            )
            SeratoPadButton(
                label = "SLIP",
                accent = SeratoTheme.FxPurple,
                active = deck.slipEnabled,
                onClick = { deck.toggleSlip() }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PadMode.entries.forEach { mode ->
                SeratoPadButton(
                    label = mode.label,
                    accent = accent,
                    active = padMode == mode,
                    onClick = { padMode = mode },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (padMode) {
            PadMode.HOT_CUE -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 0..3) {
                        val active = deck.hasHotCue(i)
                        SeratoPadButton(
                            label = if (active) "CUE ${i + 1}" else "+CUE ${i + 1}",
                            accent = accent,
                            active = active,
                            onClick = { deck.triggerHotCue(i) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            PadMode.CUE_BANK_B -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 4..7) {
                        val active = deck.hasHotCue(i)
                        SeratoPadButton(
                            label = if (active) "CUE ${i + 1}" else "+CUE ${i + 1}",
                            accent = accent,
                            active = active,
                            onClick = { deck.triggerHotCue(i) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            PadMode.AUTO_LOOP -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1, 2, 4, 8).forEach { beats ->
                        SeratoPadButton(
                            label = "${beats} BEAT",
                            accent = accent,
                            active = deck.loopActive && deck.loopBeats == beats,
                            onClick = { deck.toggleLoop(beats) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            PadMode.BEAT_JUMP -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(-8, -4, 4, 8).forEach { jump ->
                        val text = if (jump > 0) "+$jump" else "$jump"
                        SeratoPadButton(
                            label = text,
                            accent = accent,
                            active = false,
                            onClick = { deck.beatJump(jump) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeratoPadButton(
    label: String,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) accent.copy(alpha = 0.25f) else SeratoTheme.ControlBg)
            .border(1.dp, if (active) accent else SeratoTheme.Border, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (active) Color.White else SeratoTheme.TextPrimary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
