package com.serato.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serato.mobile.state.SeratoTheme

@Composable
fun StackedWaveformBar(
    peaks: FloatArray,
    progress: Float,
    accent: Color,
    height: Dp = 32.dp,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF05070C))
            .border(1.dp, SeratoTheme.Border, RoundedCornerShape(6.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onSeekFraction((offset.x / size.width).coerceIn(0f, 1f))
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val mid = h / 2f
            val n = peaks.size.coerceAtLeast(1)
            val step = w / n
            val headX = w * p

            for (i in 0 until n) {
                val x = i * step + step * 0.5f
                val amp = peaks[i].coerceIn(0.08f, 1f) * (h * 0.44f)
                val color = if (x <= headX) accent else accent.copy(alpha = 0.22f)
                drawLine(
                    color = color,
                    start = Offset(x, mid - amp),
                    end = Offset(x, mid + amp),
                    strokeWidth = (step * 0.65f).coerceAtLeast(1.5f),
                    cap = StrokeCap.Round
                )
            }

            drawLine(
                color = Color.White,
                start = Offset(headX, 2f),
                end = Offset(headX, h - 2f),
                strokeWidth = 2.5f
            )
        }
    }
}
