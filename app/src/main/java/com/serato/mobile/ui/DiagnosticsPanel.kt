package com.serato.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serato.mobile.state.DiagnosticLog
import com.serato.mobile.state.SeratoTheme

@Composable
fun DiagnosticsPanel(
    deck1Error: String,
    deck2Error: String,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SeratoTheme.DeckBg)
            .border(1.dp, SeratoTheme.AlertRed.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "RUNTIME LOG & DIAGNOSTICS",
                color = SeratoTheme.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SeratoTheme.ControlBg)
                    .border(1.dp, SeratoTheme.Border, RoundedCornerShape(6.dp))
                    .clickable { DiagnosticLog.clear() }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text("CLEAR", color = SeratoTheme.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SeratoTheme.ControlBg)
                    .border(1.dp, SeratoTheme.Border, RoundedCornerShape(6.dp))
                    .clickable { onClose() }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text("CLOSE", color = SeratoTheme.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        Text(
            "D1 Error: ${if (deck1Error.isBlank()) "None" else deck1Error}",
            color = if (deck1Error.isBlank()) SeratoTheme.TextSecondary else SeratoTheme.AlertRed,
            fontSize = 11.sp
        )
        Text(
            "D2 Error: ${if (deck2Error.isBlank()) "None" else deck2Error}",
            color = if (deck2Error.isBlank()) SeratoTheme.TextSecondary else SeratoTheme.AlertRed,
            fontSize = 11.sp
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(DiagnosticLog.entries) { entry ->
                Text(
                    "[${entry.source}] ${entry.message}",
                    color = if (entry.isError) SeratoTheme.AlertRed else SeratoTheme.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}
