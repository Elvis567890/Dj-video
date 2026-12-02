package com.ultimate.dj.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.ultimate.dj.R
import com.ultimate.dj.audio.DeckPlayer
enum class VideoTransition { CROSSFADE, ZOOM, WIPE, SLIDE, FLIP, GLITCH, STROBE, SPIN, BURN }
@Composable
fun VideoDeckView(
    deck: DeckPlayer, progress: Float, isIncoming: Boolean,
    transition: VideoTransition = VideoTransition.CROSSFADE,
    accentColor: Color = Color.Cyan,
    showScratchOverlay: Boolean = true,
    modifier: Modifier = Modifier
) {
    val weight = if (isIncoming) progress.coerceIn(0f, 1f) else (1f - progress).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .clipToBounds()
            .graphicsLayer {
                alpha = weight
                when (transition) {
                    VideoTransition.ZOOM -> {
                        val s = 0.85f + 0.15f * weight
                        scaleX = s; scaleY = s
                    }
                    VideoTransition.SLIDE -> {
                        translationX = (1f - weight) * (if (isIncoming) 180f else -180f)
                    }
                    VideoTransition.FLIP -> {
                        rotationY = (1f - weight) * (if (isIncoming) 75f else -75f)
                    }
                    VideoTransition.SPIN -> {
                        rotationZ = (1f - weight) * (if (isIncoming) 45f else -45f)
                        val s = 0.8f + 0.2f * weight
                        scaleX = s; scaleY = s
                    }
                    else -> {}
                }
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                val view = android.view.LayoutInflater.from(c)
                    .inflate(R.layout.player_view, null) as PlayerView
                view.player = deck.player
                view
            },
            update = { view -> view.player = deck.player },
            onRelease = { view -> view.player = null }
        )
        if (showScratchOverlay && deck.scratching) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor.copy(alpha = 0.85f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    "SCRATCH ${"%.1f".format(deck.scratchRate)}x",
                    color = Color.Black,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}
