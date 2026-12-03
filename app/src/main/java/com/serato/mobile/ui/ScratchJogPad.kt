package com.serato.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serato.mobile.state.SeratoTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ScratchJogPad(
    accent: Color,
    isPlaying: Boolean,
    size: Dp = 36.dp,
    onScratchStart: () -> Unit,
    onScratchDelta: (Float) -> Unit,
    onScratchEnd: () -> Unit
) {
    var angleDeg by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier = Modifier
            .size(size)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onScratchStart() },
                    onDragCancel = { onScratchEnd() },
                    onDragEnd = { onScratchEnd() }
                ) { change, drag ->
                    change.consume()
                    val deltaX = drag.x
                    angleDeg = (angleDeg + deltaX * 2.5f) % 360f
                    if (this.size.width > 0) {
                        onScratchDelta(deltaX / this.size.width.toFloat())
                    }
                }
            }
    ) {
        val r = this.size.minDimension / 2f - 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(SeratoTheme.ControlBg, radius = r, center = c)
        drawCircle(
            if (isPlaying) accent else SeratoTheme.Border,
            radius = r,
            center = c,
            style = Stroke(1.8f)
        )
        drawCircle(SeratoTheme.DeckBg, radius = r * 0.35f, center = c)
        val rad = Math.toRadians(angleDeg.toDouble())
        val marker = Offset(
            c.x + (r - 3f) * cos(rad).toFloat(),
            c.y + (r - 3f) * sin(rad).toFloat()
        )
        drawLine(accent, c, marker, strokeWidth = 2f)
    }
}
