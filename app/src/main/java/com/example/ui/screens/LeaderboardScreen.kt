package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CarClass
import com.example.data.LeaderboardEntry
import com.example.data.TrackId
import com.example.data.UiState
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldNitro
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SodiumAmber

@Composable
fun LeaderboardScreen(
    selectedTrack: TrackId,
    onSelectTrack: (TrackId) -> Unit,
    leaderboardState: UiState<List<LeaderboardEntry>>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("TRACK STANDINGS", style = MaterialTheme.typography.headlineMedium)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TrackId.entries, key = { it.id }) { track ->
                FilterChip(
                    selected = track == selectedTrack,
                    onClick = { onSelectTrack(track) },
                    label = { Text(track.displayName) }
                )
            }
        }

        when (leaderboardState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonCyan)
                }
            }
            is UiState.Error -> {
                Text(
                    text = leaderboardState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            is UiState.Success -> {
                val entries = leaderboardState.data
                if (entries.isEmpty()) {
                    Surface(
                        color = AsphaltSurface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = SodiumAmber, modifier = Modifier.size(36.dp))
                            Text("No records set on ${selectedTrack.displayName} yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Complete a race to claim the #1 street record!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        itemsIndexed(entries, key = { idx, item -> item.id.ifBlank { "$idx" } }) { index, entry ->
                            val rankColor = when (index) {
                                0 -> SodiumAmber
                                1 -> Color(0xFFD8DEE9)
                                2 -> ElectricCoral
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                color = if (index == 0) AsphaltElevated else AsphaltSurface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, if (index == 0) SodiumAmber.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(
                                            text = "#${index + 1}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = rankColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Column {
                                            Text(
                                                text = entry.driverName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${CarClass.fromId(entry.carId).displayName} • ${entry.raceMode.uppercase()} • ${entry.driftScore} DRIFT",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatLapTime(entry.bestLapMs),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = EmeraldNitro
                                        )
                                        Text(
                                            text = "TOTAL ${formatLapTime(entry.totalRaceMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
