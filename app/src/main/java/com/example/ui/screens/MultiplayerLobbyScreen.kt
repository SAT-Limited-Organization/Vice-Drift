package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CarClass
import com.example.data.RaceRoom
import com.example.data.RacerState
import com.example.data.TrackId
import com.example.data.UiState
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.AsphaltNight
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldNitro
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SodiumAmber

@Composable
fun MultiplayerLobbyScreen(
    currentUserId: String,
    selectedTrack: TrackId,
    onSelectTrack: (TrackId) -> Unit,
    waitingRoomsState: UiState<List<RaceRoom>>,
    activeRoomState: UiState<RaceRoom?>,
    activeRacersState: UiState<List<RacerState>>,
    isBusy: Boolean,
    onCreateRoom: (TrackId, Int) -> Unit,
    onJoinRoom: (String) -> Unit,
    onJoinByCode: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onToggleReady: (Boolean) -> Unit,
    onStartRace: () -> Unit
) {
    val activeRoom = (activeRoomState as? UiState.Success)?.data
    val activeRacers = (activeRacersState as? UiState.Success)?.data.orEmpty()

    if (activeRoom != null) {
        ActiveRoomView(
            currentUserId = currentUserId,
            room = activeRoom,
            racers = activeRacers,
            isBusy = isBusy,
            onLeaveRoom = onLeaveRoom,
            onToggleReady = onToggleReady,
            onStartRace = onStartRace
        )
        return
    }

    var joinCodeInput by remember { mutableStateOf("") }
    var selectedLaps by remember { mutableIntStateOf(3) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Host New Lobby Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("HOST COMPETITIVE LOBBY", style = MaterialTheme.typography.titleLarge)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrackId.entries.forEach { track ->
                            FilterChip(
                                selected = track == selectedTrack,
                                onClick = { onSelectTrack(track) },
                                label = { Text(track.displayName.substringBefore(" ")) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Laps:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf(2, 3, 5).forEach { laps ->
                            FilterChip(
                                selected = selectedLaps == laps,
                                onClick = { selectedLaps = laps },
                                label = { Text("$laps") }
                            )
                        }
                    }

                    Button(
                        onClick = { onCreateRoom(selectedTrack, selectedLaps) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("create_room_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("CREATE ROOM", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Join via 6-Character Room Code
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("JOIN BY ROOM CODE", style = MaterialTheme.typography.titleLarge)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { if (it.length <= 6) joinCodeInput = it.uppercase() },
                            placeholder = { Text("E.G. VICE99") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("room_code_input")
                        )
                        Button(
                            onClick = { onJoinByCode(joinCodeInput) },
                            enabled = !isBusy && joinCodeInput.trim().length == 6,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = AsphaltNight),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("join_code_button")
                        ) {
                            Text("JOIN", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text("OPEN LOBBIES", style = MaterialTheme.typography.titleLarge)
        }

        when (waitingRoomsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NeonCyan)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = waitingRoomsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            is UiState.Success -> {
                val rooms = waitingRoomsState.data
                if (rooms.isEmpty()) {
                    item {
                        Surface(
                            color = AsphaltSurface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(32.dp))
                                Text("No open rooms right now", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Create a room above and share the 6-character code to race live!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(rooms, key = { it.id }) { room ->
                        val trackName = TrackId.fromId(room.trackId).displayName
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AsphaltElevated),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .clickable { onJoinRoom(room.id) }
                                .testTag("waiting_room_${room.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${room.hostName}'s Room • ${room.roomCode}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$trackName • ${room.totalLaps} Laps • ${room.playerIds.size}/${room.maxPlayers} Drivers",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onJoinRoom(room.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = AsphaltNight),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("ENTER", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveRoomView(
    currentUserId: String,
    room: RaceRoom,
    racers: List<RacerState>,
    isBusy: Boolean,
    onLeaveRoom: () -> Unit,
    onToggleReady: (Boolean) -> Unit,
    onStartRace: () -> Unit
) {
    val isHost = room.hostId == currentUserId
    val me = racers.firstOrNull { it.userId == currentUserId }
    val trackName = TrackId.fromId(room.trackId).displayName

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = AsphaltElevated),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("LOBBY CODE: ${room.roomCode}", style = MaterialTheme.typography.headlineMedium, color = NeonCyan)
                Text(
                    "$trackName • ${room.totalLaps} Laps • ${racers.size}/${room.maxPlayers} Drivers",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Text("STARTING GRID", style = MaterialTheme.typography.titleLarge)

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(racers, key = { it.userId }) { racer ->
                val carName = CarClass.fromId(racer.carId).displayName
                val paint = parsePaintColor(racer.paintHex)
                Surface(
                    color = AsphaltSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(paint)
                            )
                            Column {
                                Text(
                                    text = if (racer.userId == room.hostId) "${racer.driverName} (HOST)" else racer.driverName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(carName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(
                            color = if (racer.ready) EmeraldNitro.copy(alpha = 0.2f) else SodiumAmber.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (racer.ready) "READY" else "WAITING",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (racer.ready) EmeraldNitro else SodiumAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onLeaveRoom,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("leave_room_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("LEAVE")
            }

            if (isHost) {
                Button(
                    onClick = onStartRace,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(54.dp)
                        .testTag("start_multiplayer_race_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("START RACE", fontWeight = FontWeight.Bold)
                }
            } else {
                val readyNow = me?.ready == true
                Button(
                    onClick = { onToggleReady(!readyNow) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (readyNow) EmeraldNitro else NeonCyan,
                        contentColor = AsphaltNight
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(54.dp)
                        .testTag("toggle_ready_button")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (readyNow) "READY!" else "MARK READY", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
