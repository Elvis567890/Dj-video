package com.serato.mobile.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serato.mobile.library.CrateFilter
import com.serato.mobile.library.CrateLibrary
import com.serato.mobile.library.CrateTrack
import com.serato.mobile.state.SeratoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CrateDrawer(
    context: Context,
    targetDeck: Int,
    onLoadTrack: (CrateTrack, Int) -> Unit,
    onBrowseSystemFile: (Int) -> Unit,
    onClose: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CrateFilter.ALL) }
    var savedVersion by remember { mutableStateOf(0) }
    var tracks by remember { mutableStateOf<List<CrateTrack>>(emptyList()) }

    LaunchedEffect(search, filter, savedVersion) {
        tracks = withContext(Dispatchers.IO) {
            CrateLibrary.scanTracks(context, search, filter)
        }
    }

    val accent = if (targetDeck == 0) SeratoTheme.Deck1 else SeratoTheme.Deck2
    val label = if (targetDeck == 0) "DECK 1" else "DECK 2"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SeratoTheme.DeckBg)
            .border(1.dp, accent, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "CRATE → $label",
                color = accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SeratoTheme.ControlBg)
                    .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .clickable { onBrowseSystemFile(targetDeck) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("PICK FILE", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SeratoTheme.ControlBg)
                    .border(1.dp, SeratoTheme.Border, RoundedCornerShape(6.dp))
                    .clickable { onClose() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("CLOSE", color = SeratoTheme.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CrateFilter.entries.forEach { tab ->
                val selected = filter == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) accent.copy(alpha = 0.25f) else SeratoTheme.ControlBg)
                        .border(1.dp, if (selected) accent else SeratoTheme.Border, RoundedCornerShape(6.dp))
                        .clickable { filter = tab }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        tab.label,
                        color = SeratoTheme.TextPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            singleLine = true,
            placeholder = { Text("Search tracks & samples...", color = SeratoTheme.TextDim, fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No tracks match this filter.\nTap PICK FILE to browse folders or switch to ALL.",
                    color = SeratoTheme.TextSecondary,
                    fontSize = 12.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(tracks, key = { "${it.isVideo}_${it.id}_${it.uri}" }) { item ->
                    val pinned = CrateLibrary.isSaved(item)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SeratoTheme.MixerBg)
                            .border(1.dp, SeratoTheme.Border, RoundedCornerShape(8.dp))
                            .clickable { onLoadTrack(item, targetDeck) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.title,
                                color = SeratoTheme.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                item.artist,
                                color = SeratoTheme.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (pinned) accent.copy(alpha = 0.25f) else SeratoTheme.ControlBg)
                                .border(1.dp, if (pinned) accent else SeratoTheme.Border, RoundedCornerShape(5.dp))
                                .clickable {
                                    CrateLibrary.toggleSaved(item)
                                    savedVersion++
                                }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Text(
                                if (pinned) "IN" else "+",
                                color = SeratoTheme.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        val sec = (item.durationMs / 1000L).coerceAtLeast(0L)
                        Text(
                            "%d:%02d".format(sec / 60L, sec % 60L),
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
