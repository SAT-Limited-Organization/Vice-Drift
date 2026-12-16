package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CarClass
import com.example.data.DailyRewardCatalog
import com.example.data.TrackId
import com.example.data.UserProfile
import com.example.game.TrackCatalog
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.AsphaltNight
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldNitro
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SodiumAmber

@Composable
fun HomeHubScreen(
    profile: UserProfile,
    selectedTrack: TrackId,
    onSelectTrack: (TrackId) -> Unit,
    onLaunchSolo: (TrackId) -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenDailyRewards: () -> Unit
) {
    val activeCar = CarClass.fromId(profile.selectedCarId)
    val streakStatus = DailyRewardCatalog.evaluate(profile)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_banner),
                    contentDescription = "Midnight street racing circuit",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    AsphaltNight.copy(alpha = 0.25f),
                                    AsphaltNight.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = NeonCyan.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = profile.driverName.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = AsphaltElevated.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.clickable(onClick = onOpenGarage)
                        ) {
                            Text(
                                text = "${activeCar.displayName} • CUSTOMIZE",
                                style = MaterialTheme.typography.labelSmall,
                                color = SodiumAmber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "STREET CHAMPIONSHIP",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "2.5D overhead city circuits with realistic drift & nitro physics",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Daily Login Streak & Currency Bonus Card
        item {
            val accent = if (streakStatus.canClaimToday) SodiumAmber else EmeraldNitro
            Surface(
                color = AsphaltElevated,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenDailyRewards)
                    .testTag("home_daily_reward_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (streakStatus.canClaimToday) {
                                    Icons.Filled.CardGiftcard
                                } else {
                                    Icons.Filled.LocalFireDepartment
                                },
                                contentDescription = "Daily Streak Rewards",
                                tint = accent
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (streakStatus.canClaimToday) {
                                "DAY ${streakStatus.nextClaimStreak} REWARD READY • +${streakStatus.totalClaimCredits} SC"
                            } else {
                                "DAY ${streakStatus.currentStreak} STREAK • +${streakStatus.raceCreditBonusPercent}% RACE SC"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        Text(
                            text = if (streakStatus.canClaimToday) {
                                "Tap to claim your daily login crate & keep streak bonus"
                            } else {
                                "Wallet: ${profile.credits} SC • Alerts & 7-day calendar"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = accent,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (streakStatus.canClaimToday) "CLAIM" else "VIEW",
                            style = MaterialTheme.typography.labelLarge,
                            color = AsphaltNight,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Driver Quick Telemetry Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatPill(
                    label = "WINS",
                    value = "${profile.wins}",
                    accent = SodiumAmber,
                    icon = Icons.Filled.EmojiEvents,
                    modifier = Modifier.weight(1f)
                )
                StatPill(
                    label = "RACES",
                    value = "${profile.racesCompleted}",
                    accent = NeonCyan,
                    icon = Icons.Filled.Flag,
                    modifier = Modifier.weight(1f)
                )
                StatPill(
                    label = "BEST LAP",
                    value = formatLapTime(profile.bestLapMs),
                    accent = EmeraldNitro,
                    icon = Icons.Filled.Speed,
                    modifier = Modifier.weight(1.2f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { onLaunchSolo(selectedTrack) },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("launch_solo_race_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("SOLO RACE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onOpenMultiplayer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("open_multiplayer_button")
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = NeonCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("LIVE PvP", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                }
            }
        }

        item {
            Surface(
                color = AsphaltSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenGuide)
                    .testTag("home_how_to_play_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = NeonCyan.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = NeonCyan
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DRIVER'S GUIDE • HOW TO PLAY",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Controls, drift combos, nitro boost & PvP tips",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open Driver's Guide",
                        tint = NeonCyan
                    )
                }
            }
        }

        item {
            Text(
                text = "SELECT CIRCUIT",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(TrackId.entries, key = { it.id }) { trackId ->
            TrackSelectionCard(
                trackId = trackId,
                selected = trackId == selectedTrack,
                onClick = { onSelectTrack(trackId) },
                onRaceNow = { onLaunchSolo(trackId) }
            )
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AsphaltSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(14.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TrackSelectionCard(
    trackId: TrackId,
    selected: Boolean,
    onClick: () -> Unit,
    onRaceNow: () -> Unit
) {
    val trackDef = TrackCatalog.getTrack(trackId)
    val borderColor = if (selected) ElectricCoral else MaterialTheme.colorScheme.outline
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) AsphaltElevated else AsphaltSurface
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("track_card_${trackId.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Vector Circuit Minimap Preview
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AsphaltNight)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                    val scaleX = size.width / trackDef.worldWidth
                    val scaleY = size.height / trackDef.worldHeight
                    val s = minOf(scaleX, scaleY)
                    val path = Path().apply {
                        val first = trackDef.waypoints.first()
                        moveTo(first.x * s, first.y * s)
                        for (i in 1 until trackDef.waypoints.size) {
                            val pt = trackDef.waypoints[i]
                            lineTo(pt.x * s, pt.y * s)
                        }
                        close()
                    }
                    drawPath(
                        path = path,
                        color = if (selected) ElectricCoral else NeonCyan,
                        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    val startPt = trackDef.waypoints.first()
                    drawCircle(
                        color = SodiumAmber,
                        radius = 5f,
                        center = Offset(startPt.x * s, startPt.y * s)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = trackId.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = if (selected) ElectricCoral.copy(alpha = 0.22f) else NeonCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = trackId.difficulty,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ElectricCoral else NeonCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = trackId.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${trackId.defaultLaps} Laps • ${trackDef.buildings.size} City Blocks",
                    style = MaterialTheme.typography.labelSmall,
                    color = SodiumAmber
                )
            }

            if (selected) {
                Button(
                    onClick = onRaceNow,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("GO", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

fun formatLapTime(ms: Long): String {
    if (ms <= 0L) return "--:--.--"
    val totalSeconds = ms / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val hundredths = (ms % 1000L) / 10L
    return "%d:%02d.%02d".format(minutes, seconds, hundredths)
}

fun parsePaintColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        ElectricCoral
    }
}
