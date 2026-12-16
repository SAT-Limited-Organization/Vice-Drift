package com.example.ui.screens

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commit
import com.example.data.CarClass
import com.example.data.RaceCreditBreakdown
import com.example.data.RacerState
import com.example.data.TrackId
import com.example.data.UserProfile
import com.example.game.ControlInput
import com.example.game.TrackCatalog
import com.example.game.gdx.RaceGdxBridge
import com.example.game.gdx.RaceGdxFragment
import com.example.game.gdx.RaceHudSnapshot
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.AsphaltNight
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldNitro
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SodiumAmber

@Composable
fun RaceScreen(
    currentUserId: String,
    profile: UserProfile,
    trackId: TrackId,
    totalLaps: Int,
    roomId: String?,
    remoteRacers: List<RacerState>,
    racePayout: RaceCreditBreakdown?,
    onPublishTelemetry: (String, RacerState) -> Unit,
    onRaceFinished: (bestLapMs: Long, totalRaceMs: Long, driftScore: Long, won: Boolean) -> Unit,
    onExitRace: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val track = remember(trackId) { TrackCatalog.getTrack(trackId) }

    var hud by remember { mutableStateOf(RaceHudSnapshot()) }
    var isPaused by remember { mutableStateOf(false) }
    var showRaceGuide by remember { mutableStateOf(false) }

    // Touch controls state
    var steerLeft by remember { mutableStateOf(false) }
    var steerRight by remember { mutableStateOf(false) }
    var gasPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }
    var driftPressed by remember { mutableStateOf(false) }
    var nitroPressed by remember { mutableStateOf(false) }

    val containerId = remember { View.generateViewId() }
    val fragmentTag = remember(trackId, roomId) { "gdx_race_${trackId.id}_${roomId ?: "solo"}" }

    // Configure bridge before attaching LibGDX fragment
    remember(trackId, roomId, currentUserId, profile) {
        RaceGdxBridge.config = RaceGdxBridge.Config(
            currentUserId = currentUserId,
            driverName = profile.driverName,
            carClass = CarClass.fromId(profile.selectedCarId),
            paintColor = parsePaintColor(profile.primaryPaintHex),
            trackId = trackId,
            totalLaps = totalLaps,
            roomId = roomId,
            initialRemoteRacers = remoteRacers,
            onPublishTelemetry = onPublishTelemetry,
            onRaceFinished = onRaceFinished,
            onHapticImpact = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onHudSnapshot = { snap ->
                hud = snap
            }
        )
        true
    }

    // Push multi-touch inputs to LibGDX GL thread
    LaunchedEffect(steerLeft, steerRight, gasPressed, brakePressed, driftPressed, nitroPressed) {
        val steerVal = when {
            steerLeft && !steerRight -> -1f
            steerRight && !steerLeft -> 1f
            else -> 0f
        }
        RaceGdxBridge.updateControls(
            ControlInput(
                throttle = if (gasPressed) 1f else 0f,
                brakeReverse = if (brakePressed) 1f else 0f,
                steer = steerVal,
                handbrake = driftPressed,
                nitro = nitroPressed
            )
        )
    }

    LaunchedEffect(isPaused) {
        RaceGdxBridge.setPaused(isPaused)
    }

    LaunchedEffect(remoteRacers, roomId) {
        if (roomId != null) {
            RaceGdxBridge.pushRemoteRacers(remoteRacers)
        }
    }

    DisposableEffect(fragmentTag) {
        onDispose {
            val activity = context as? FragmentActivity
            val fm = activity?.supportFragmentManager
            val existing = fm?.findFragmentByTag(fragmentTag)
            if (existing != null && fm.isStateSaved.not()) {
                fm.commit(allowStateLoss = true) { remove(existing) }
            }
            RaceGdxBridge.config = null
        }
    }

    BackHandler {
        isPaused = !isPaused
    }

    Box(modifier = Modifier.fillMaxSize().background(AsphaltNight)) {
        // Hardware OpenGL ES 3D/2.5D LibGDX Surface + Box2D Physics Engine
        AndroidView(
            factory = { ctx ->
                FragmentContainerView(ctx).apply {
                    id = containerId
                    val activity = ctx as? FragmentActivity
                    val fm = activity?.supportFragmentManager
                    if (fm != null && fm.findFragmentByTag(fragmentTag) == null) {
                        fm.commit(allowStateLoss = true) {
                            replace(containerId, RaceGdxFragment(), fragmentTag)
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top Corner HUD (Mini-Radar + Race Telemetry + Pause)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // GTA Corner Mini-Radar
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AsphaltNight.copy(alpha = 0.78f))
                    .border(1.5.dp, NeonCyan.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .padding(6.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val s = minOf(size.width / track.worldWidth, size.height / track.worldHeight)
                    val path = Path().apply {
                        val first = track.waypoints.first()
                        moveTo(first.x * s, first.y * s)
                        for (i in 1 until track.waypoints.size) {
                            lineTo(track.waypoints[i].x * s, track.waypoints[i].y * s)
                        }
                        close()
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFF4C5675),
                        style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    for (dot in hud.radarDots) {
                        val px = dot.xNorm * track.worldWidth * s
                        val py = dot.yNorm * track.worldHeight * s
                        drawCircle(
                            color = if (dot.isPlayer) Color.White else dot.color,
                            radius = if (dot.isPlayer) 4.5f else 3.2f,
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // Lap & Position Pill
            Surface(
                color = AsphaltNight.copy(alpha = 0.82f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${ordinalRank(hud.playerRank)} / ${hud.totalCars}",
                            style = MaterialTheme.typography.titleMedium,
                            color = SodiumAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "LAP ${hud.playerLap}/$totalLaps",
                            style = MaterialTheme.typography.titleMedium,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = formatLapTime(hud.raceElapsedMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            IconButton(
                onClick = { isPaused = true },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(AsphaltNight.copy(alpha = 0.82f))
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .testTag("pause_race_button")
            ) {
                Icon(Icons.Filled.Pause, contentDescription = "Pause Race", tint = Color.White)
            }
        }

        // Live Drift Combo Banner
        if (hud.isDrifting || hud.driftPointsCurrent >= 10) {
            Surface(
                color = HotMagenta.copy(alpha = 0.25f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 84.dp)
                    .border(1.5.dp, HotMagenta, RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = "DRIFT +${hud.driftPointsCurrent}",
                    style = MaterialTheme.typography.titleLarge,
                    color = SodiumAmber,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        // Countdown Overlay (3, 2, 1)
        AnimatedVisibility(
            visible = hud.countdownSeconds > 0 && !isPaused,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = AsphaltNight.copy(alpha = 0.85f),
                shape = CircleShape,
                modifier = Modifier
                    .size(120.dp)
                    .border(3.dp, ElectricCoral, CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${hud.countdownSeconds}",
                        style = MaterialTheme.typography.displayLarge,
                        color = SodiumAmber
                    )
                }
            }
        }

        // Bottom Controls & Speedometer Bar
        if (!hud.finished) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.BottomStart),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HoldControlButton(
                        isPressed = steerLeft,
                        onPressChange = { steerLeft = it },
                        accent = NeonCyan,
                        modifier = Modifier
                            .size(width = 76.dp, height = 68.dp)
                            .testTag("steer_left_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Steer Left",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    HoldControlButton(
                        isPressed = steerRight,
                        onPressChange = { steerRight = it },
                        accent = NeonCyan,
                        modifier = Modifier
                            .size(width = 76.dp, height = 68.dp)
                            .testTag("steer_right_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Steer Right",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Surface(
                    color = AsphaltNight.copy(alpha = 0.80f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .widthIn(min = 108.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${hud.speedKmh}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (hud.isBoosting) NeonCyan else Color.White
                        )
                        Text(
                            text = "KM/H • DRIFT ${hud.totalDriftScore}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { hud.nitroCharge },
                            color = if (hud.isBoosting) HotMagenta else NeonCyan,
                            trackColor = AsphaltSurface,
                            modifier = Modifier
                                .width(94.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoldControlButton(
                            isPressed = nitroPressed,
                            onPressChange = { nitroPressed = it },
                            accent = NeonCyan,
                            modifier = Modifier
                                .size(width = 68.dp, height = 50.dp)
                                .testTag("nitro_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Bolt, contentDescription = "Nitro", tint = NeonCyan, modifier = Modifier.size(18.dp))
                                Text("NOS", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                            }
                        }
                        HoldControlButton(
                            isPressed = driftPressed,
                            onPressChange = { driftPressed = it },
                            accent = HotMagenta,
                            modifier = Modifier
                                .size(width = 74.dp, height = 50.dp)
                                .testTag("drift_button")
                        ) {
                            Text("DRIFT", style = MaterialTheme.typography.labelLarge, color = HotMagenta)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoldControlButton(
                            isPressed = brakePressed,
                            onPressChange = { brakePressed = it },
                            accent = DangerCrimson,
                            modifier = Modifier
                                .size(width = 68.dp, height = 66.dp)
                                .testTag("brake_button")
                        ) {
                            Text("BRK", style = MaterialTheme.typography.labelLarge, color = DangerCrimson)
                        }
                        HoldControlButton(
                            isPressed = gasPressed,
                            onPressChange = { gasPressed = it },
                            accent = EmeraldNitro,
                            modifier = Modifier
                                .size(width = 78.dp, height = 66.dp)
                                .testTag("gas_button")
                        ) {
                            Text("GAS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldNitro)
                        }
                    }
                }
            }
        }

        // Pause Modal Overlay
        if (isPaused && !hud.finished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AsphaltNight.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AsphaltElevated),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth(0.85f)
                        .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("RACE PAUSED", style = MaterialTheme.typography.headlineMedium)
                        Text(trackId.displayName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            onClick = { isPaused = false },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("RESUME")
                        }
                        if (roomId == null) {
                            OutlinedButton(
                                onClick = {
                                    isPaused = false
                                    RaceGdxBridge.requestReset()
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("RESTART")
                            }
                        }
                        OutlinedButton(
                            onClick = { showRaceGuide = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("pause_how_to_play_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = NeonCyan)
                            Spacer(Modifier.width(6.dp))
                            Text("HOW TO PLAY", color = NeonCyan)
                        }
                        OutlinedButton(
                            onClick = onExitRace,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text("EXIT TO HUB")
                        }
                    }
                }
            }
        }

        if (showRaceGuide) {
            RaceGuideDialog(onDismiss = { showRaceGuide = false })
        }

        // Finish Podium Results Overlay
        if (hud.finished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AsphaltNight.copy(alpha = 0.84f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AsphaltElevated),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(0.90f)
                        .border(2.dp, SodiumAmber.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = SodiumAmber, modifier = Modifier.size(44.dp))
                        Text(
                            text = if (hud.playerRank == 1) "VICTORY — 1ST PLACE!" else "FINISHED ${ordinalRank(hud.playerRank)}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (hud.playerRank == 1) SodiumAmber else NeonCyan
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            hud.standings.forEachIndexed { idx, r ->
                                Surface(
                                    color = if (r.isPlayer) ElectricCoral.copy(alpha = 0.22f) else AsphaltSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${idx + 1}. ${r.name}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (r.isPlayer) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Text(
                                            text = if (r.finished) formatLapTime(r.finishTimeMs) else "RACING",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = EmeraldNitro
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Best Lap: ${formatLapTime(hud.bestLapMs)}", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                            Text("Drift: ${hud.totalDriftScore}", style = MaterialTheme.typography.labelLarge, color = HotMagenta)
                        }

                        if (racePayout != null) {
                            Surface(
                                color = SodiumAmber.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SodiumAmber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (racePayout.streakBonusPercent > 0) {
                                            "REWARD (+${racePayout.streakBonusPercent}% STREAK)"
                                        } else {
                                            "RACE REWARD"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SodiumAmber
                                    )
                                    Text(
                                        text = "+${racePayout.totalEarned} SC",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SodiumAmber
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (roomId == null) {
                                OutlinedButton(
                                    onClick = { RaceGdxBridge.requestReset() },
                                    modifier = Modifier.weight(1f).height(50.dp)
                                ) {
                                    Text("REMATCH")
                                }
                            }
                            Button(
                                onClick = onExitRace,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                                modifier = Modifier.weight(1f).height(50.dp)
                            ) {
                                Text("CONTINUE", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldControlButton(
    isPressed: Boolean,
    onPressChange: (Boolean) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isPressed) accent.copy(alpha = 0.34f) else AsphaltNight.copy(alpha = 0.74f)
            )
            .border(
                width = if (isPressed) 2.dp else 1.2.dp,
                color = if (isPressed) accent else accent.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChange(true)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val anyDown = event.changes.any { it.pressed }
                            if (!anyDown || event.type == PointerEventType.Release) break
                        }
                    } finally {
                        onPressChange(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

private fun ordinalRank(rank: Int): String = when (rank) {
    1 -> "1ST"
    2 -> "2ND"
    3 -> "3RD"
    else -> "${rank}TH"
}
