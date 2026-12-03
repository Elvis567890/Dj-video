package com.serato.mobile.video

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.serato.mobile.state.FxTarget
import com.serato.mobile.state.SeratoTheme
import com.serato.mobile.state.VideoFxMode
import kotlinx.coroutines.delay

@Composable
fun VideoDeckCrossfadeRow(
    player1: Player,
    player2: Player,
    hasVideo1: Boolean,
    hasVideo2: Boolean,
    alpha1: Float,
    alpha2: Float,
    videoFx: VideoFxMode,
    fxTarget: FxTarget,
    modifier: Modifier = Modifier
) {
    var strobeOn by remember { mutableStateOf(true) }
    LaunchedEffect(videoFx) {
        while (videoFx == VideoFxMode.STROBE) {
            strobeOn = !strobeOn
            delay(85L)
        }
        strobeOn = true
    }

    Row(
        modifier = modifier.fillMaxWidth().height(76.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        VideoSlotBox(
            label = "D1 VID",
            accent = SeratoTheme.Deck1,
            player = player1,
            hasVideo = hasVideo1,
            alpha = (alpha1.coerceIn(0.18f, 1f)) * (if (videoFx == VideoFxMode.STROBE && (fxTarget == FxTarget.BOTH || fxTarget == FxTarget.DECK_1) && !strobeOn) 0.15f else 1f),
            mirror = videoFx == VideoFxMode.MIRROR && (fxTarget == FxTarget.BOTH || fxTarget == FxTarget.DECK_1),
            zoom = videoFx == VideoFxMode.ZOOM_PULSE && (fxTarget == FxTarget.BOTH || fxTarget == FxTarget.DECK_1),
            modifier = Modifier.weight(1f)
        )
        VideoSlotBox(
            label = "D2 VID",
            accent = SeratoTheme.Deck2,
            player = player2,
            hasVideo = hasVideo2,
            alpha = (alpha2.coerceIn(0.18f, 1f)) * (if (videoFx == VideoFxMode.STROBE && (fxTarget == FxTarget.BOTH || fxTarget == FxTarget.DECK_2) && !strobeOn) 0.15f else 1f),
            mirror = videoFx == VideoFxMode.MIRROR && (fxTarget == FxTarget.BOTH || fxTarget == FxTarget.DECK_2),
            zoom = videoFx == VideoFxMode.ZOOM_PULSE && (fxTarget == FxTarget.BOTH || fxTarget == FxTarget.DECK_2),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun VideoSlotBox(
    label: String,
    accent: Color,
    player: Player,
    hasVideo: Boolean,
    alpha: Float,
    mirror: Boolean,
    zoom: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF04060A))
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
    ) {
        if (hasVideo) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player !== player) {
                        view.player = player
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(alpha.coerceIn(0.05f, 1f))
                    .graphicsLayer(
                        scaleX = if (mirror) -1.25f else if (zoom) 1.25f else 1f,
                        scaleY = if (zoom) 1.25f else 1f
                    )
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize().alpha(alpha.coerceIn(0.15f, 1f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "NO VIDEO",
                    color = SeratoTheme.TextDim,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            label,
            color = accent,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .align(Alignment.TopStart)
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}
