package com.serato.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serato.mobile.state.SeratoTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RotaryPot(
    label: String,
    accent: Color,
    valueDb: Float,
    minDb: Float = -24f,
    maxDb: Float = 6f,
    size: Dp = 26.dp,
    onChangeDb: (Float) -> Unit
) {
    var localDb by remember(valueDb) { mutableFloatStateOf(valueDb) }
    val span = (maxDb - minDb).coerceAtLeast(1f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            modifier = Modifier
                .size(size)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        localDb = (localDb + (-drag.y * 0.35f)).coerceIn(minDb, maxDb)
                        onChangeDb(localDb)
                    }
                }
        ) {
            val r = this.size.minDimension / 2f - 3f
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(SeratoTheme.ControlBg, radius = r, center = c)
            drawCircle(SeratoTheme.Border, radius = r, center = c, style = Stroke(1.5f))
            val norm = ((localDb - minDb) / span).coerceIn(0f, 1f)
            val rad = Math.toRadians((135f + norm * 270f).toDouble())
            val tip = Offset(
                c.x + (r - 4f) * cos(rad).toFloat(),
                c.y + (r - 4f) * sin(rad).toFloat()
            )
            drawLine(accent, c, tip, strokeWidth = 2.5f, cap = StrokeCap.Round)
        }
        Spacer(Modifier.height(2.dp))
        Text(label, color = SeratoTheme.TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}
