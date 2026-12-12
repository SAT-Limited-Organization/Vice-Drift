package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.data.CarClass
import com.example.data.TrackId
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.AsphaltNight
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldNitro
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SodiumAmber

private enum class GuideSection(val label: String) {
    ALL("ALL"),
    CONTROLS("CONTROLS"),
    PHYSICS("DRIFT & NITRO"),
    CARS("MACHINES"),
    MODES("SOLO & PVP")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverGuideScreen(
    onBack: () -> Unit,
    onStartQuickRace: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = AsphaltNight,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "DRIVER'S MANUAL",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            color = NeonCyan.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("guide_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.guide_close_action),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AsphaltNight)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            DriverGuideContent(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                onStartQuickRace = onStartQuickRace
            )
        }
    }
}

@Composable
fun RaceGuideDialog(
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = AsphaltNight,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(14.dp)
                .border(1.5.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = NeonCyan
                        )
                        Text(
                            text = "RACE FIELD GUIDE",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(AsphaltSurface)
                            .testTag("race_guide_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.guide_close_action),
                            tint = Color.White
                        )
                    }
                }
                DriverGuideContent(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    onStartQuickRace = null
                )
            }
        }
    }
}

@Composable
private fun DriverGuideContent(
    modifier: Modifier = Modifier,
    onStartQuickRace: (() -> Unit)?
) {
    var selectedSection by rememberSaveable { mutableStateOf(GuideSection.ALL) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                AsphaltElevated,
                                ElectricCoral.copy(alpha = 0.22f),
                                AsphaltSurface
                            )
                        )
                    )
                    .border(1.dp, ElectricCoral.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = ElectricCoral
                        )
                        Text(
                            text = "HOW TO PLAY VICE DRIFT",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Master 2.5D top-down street racing powered by LibGDX 3D cityscapes and Box2D tire physics. Chain high-angle drifts to charge Nitro, outrun rivals, and dominate Solo & Live PvP circuits.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (onStartQuickRace != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onStartQuickRace,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("guide_race_now_button")
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("HIT THE STREETS", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Section Filter Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GuideSection.entries.forEach { section ->
                    val active = selectedSection == section
                    Surface(
                        color = if (active) NeonCyan.copy(alpha = 0.22f) else AsphaltSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) NeonCyan else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedSection = section }
                            .testTag("guide_filter_${section.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) NeonCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 1. Controls & Cockpit HUD
        if (selectedSection == GuideSection.ALL || selectedSection == GuideSection.CONTROLS) {
            item {
                GuideSectionCard(
                    title = "COCKPIT CONTROLS",
                    subtitle = "Multi-touch pedals & steering layout",
                    icon = Icons.Filled.SportsEsports,
                    accent = NeonCyan
                ) {
                    // Visual cockpit schematic
                    Surface(
                        color = AsphaltNight,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                KeycapBadge("◀", NeonCyan)
                                KeycapBadge("▶", NeonCyan)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("SPEED • NOS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("185 KM/H", style = MaterialTheme.typography.labelLarge, color = SodiumAmber)
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    KeycapBadge("NOS", NeonCyan)
                                    KeycapBadge("DRIFT", HotMagenta)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    KeycapBadge("BRK", DangerCrimson)
                                    KeycapBadge("GAS", EmeraldNitro)
                                }
                            }
                        }
                    }

                    ControlRow(
                        badge = "◀ / ▶",
                        accent = NeonCyan,
                        title = "Steer Left & Right",
                        detail = "Hold to carve corners. Counter-steer slightly while drifting to hold long apex slides."
                    )
                    ControlRow(
                        badge = "GAS",
                        accent = EmeraldNitro,
                        title = "Throttle",
                        detail = "Hold with your right thumb for full acceleration. Keep GAS held through drifts to carry exit speed."
                    )
                    ControlRow(
                        badge = "BRK",
                        accent = DangerCrimson,
                        title = "Brake & Reverse",
                        detail = "Slow down before sharp 90° Downtown corners, or hold while stopped to reverse off a barrier."
                    )
                    ControlRow(
                        badge = "DRIFT",
                        accent = HotMagenta,
                        title = "Handbrake Drift",
                        detail = "Tap or hold while steering to kick the rear tires loose, score Drift Points, and charge Nitro fast."
                    )
                    ControlRow(
                        badge = "NOS",
                        accent = NeonCyan,
                        title = "Nitro Boost",
                        detail = "Unleashes twin exhaust flames for up to +44% top speed once your cyan Nitro bar has charge."
                    )
                }
            }

            item {
                GuideSectionCard(
                    title = "READING THE RACE HUD",
                    subtitle = "Mini-radar, lap counter & live combos",
                    icon = Icons.Filled.Speed,
                    accent = SodiumAmber
                ) {
                    GuideBullet(
                        title = "Corner Mini-Radar",
                        body = "The white dot is your car; colored dots are rivals. Watch hairpin approaches early so you brake before skyscraper blocks hide the apex.",
                        accent = NeonCyan
                    )
                    GuideBullet(
                        title = "Sectors & Lap Counting",
                        body = "Follow the glowing street markers around the loop. Every sector checkpoint must be cleared in order for crossing the start/finish line to count a lap.",
                        accent = SodiumAmber
                    )
                    GuideBullet(
                        title = "Drift Combo Banner",
                        body = "Sustaining a lateral slide spawns the magenta DRIFT +pts banner and banks combo points once you straighten out cleanly.",
                        accent = HotMagenta
                    )
                }
            }
        }

        // 2. Drift & Box2D Physics
        if (selectedSection == GuideSection.ALL || selectedSection == GuideSection.PHYSICS) {
            item {
                GuideSectionCard(
                    title = "DRIFT & BOX2D PHYSICS",
                    subtitle = "Pro driving techniques for faster laps",
                    icon = Icons.Filled.LocalFireDepartment,
                    accent = HotMagenta
                ) {
                    GuideBullet(
                        title = "1. Initiate Before the Apex",
                        body = "Start steering 1–2 car lengths before a 90° intersection, tap DRIFT + GAS together, then release DRIFT once your nose points down the exit street.",
                        accent = HotMagenta
                    )
                    GuideBullet(
                        title = "2. Nitro Out of Corners",
                        body = "Fire NOS only when your wheels are straightened on exit—boosting mid-slide pushes you wide into outer curbs.",
                        accent = NeonCyan
                    )
                    GuideBullet(
                        title = "3. Clean Walls, Fast Times",
                        body = "Box2D rigid-body collisions transfer real momentum and spark on impact. Grinding skyscraper walls scrubs velocity rapidly.",
                        accent = ElectricCoral
                    )
                    GuideBullet(
                        title = "4. Stuck? Reverse or Restart",
                        body = "Hold BRK to back out of tight dead-ends, or tap Pause (top-right) in Solo mode to Restart immediately.",
                        accent = SodiumAmber
                    )
                }
            }
        }

        // 3. Cars & Circuits
        if (selectedSection == GuideSection.ALL || selectedSection == GuideSection.CARS) {
            item {
                GuideSectionCard(
                    title = "STREET MACHINES & CIRCUITS",
                    subtitle = "Pick the right chassis in the Garage",
                    icon = Icons.Filled.DirectionsCar,
                    accent = ElectricCoral
                ) {
                    CarClass.entries.forEach { car ->
                        Surface(
                            color = AsphaltNight,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(car.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "+${((car.nitroBoostMultiplier - 1f) * 100).toInt()}% NOS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan
                                    )
                                }
                                Text(car.tagline, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MiniStatBar("SPD", car.statSpeed, ElectricCoral, Modifier.weight(1f))
                                    MiniStatBar("ACC", car.statAccel, EmeraldNitro, Modifier.weight(1f))
                                    MiniStatBar("HND", car.statHandling, NeonCyan, Modifier.weight(1f))
                                    MiniStatBar("DRF", car.statDrift, HotMagenta, Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text("CIRCUIT GUIDE", style = MaterialTheme.typography.labelLarge, color = SodiumAmber)
                    TrackId.entries.forEach { track ->
                        GuideBullet(
                            title = "${track.displayName} (${track.difficulty})",
                            body = "${track.subtitle} • ${track.defaultLaps} Laps",
                            accent = SodiumAmber
                        )
                    }
                }
            }
        }

        // 4. Modes, PvP & Standings
        if (selectedSection == GuideSection.ALL || selectedSection == GuideSection.MODES) {
            item {
                GuideSectionCard(
                    title = "SOLO, LIVE PVP & STANDINGS",
                    subtitle = "Climb the global leaderboard",
                    icon = Icons.Filled.Groups,
                    accent = EmeraldNitro
                ) {
                    GuideBullet(
                        title = "Solo Championship",
                        body = "Select any circuit on the Race tab and battle 3 AI racers. Your best lap time, total drift score, and wins are saved automatically.",
                        accent = ElectricCoral
                    )
                    GuideBullet(
                        title = "Live PvP Multiplayer",
                        body = "Open the Multiplayer tab to Create a Lobby (up to 4 players) or join via 6-character Room Code. Every driver taps READY, then the Host launches the race!",
                        accent = NeonCyan
                    )
                    GuideBullet(
                        title = "Garage & Standings",
                        body = "Set your driver callsign, car chassis, and custom paint in Garage. Check Standings to compare fastest lap records per circuit.",
                        accent = EmeraldNitro
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = SodiumAmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Tip: Finishing a Solo or PvP race updates your global track record automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SodiumAmber
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Vice Drift v${BuildConfig.VERSION_NAME} • LibGDX + Box2D",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GuideSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    }
                }
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun KeycapBadge(label: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.18f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ControlRow(
    badge: String,
    accent: Color,
    title: String,
    detail: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(modifier = Modifier.width(66.dp)) {
            KeycapBadge(badge, accent)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GuideBullet(
    title: String,
    body: String,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MiniStatBar(
    label: String,
    value: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            color = color,
            trackColor = AsphaltSurface,
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}
