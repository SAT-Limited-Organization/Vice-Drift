package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.badlogic.gdx.backends.android.AndroidFragmentApplication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.CarClass
import com.example.data.RacingRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.MainTab
import com.example.ui.MainViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DriverGuideScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MultiplayerLobbyScreen
import com.example.ui.screens.RaceScreen
import com.example.ui.theme.AsphaltNight
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ViceDriftTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : FragmentActivity(), AndroidFragmentApplication.Callbacks {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ViceDriftTheme {
                AppContent()
            }
        }
    }

    override fun exit() {
        // LibGDX exit callback handled cleanly via Compose navigation
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedRoot(
                currentUserId = user.uid,
                defaultDisplayName = user.displayName
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedRoot(
    currentUserId: String,
    defaultDisplayName: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = RacingRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName
                )
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val selectedTrack by viewModel.selectedTrack.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val waitingRoomsState by viewModel.waitingRoomsState.collectAsStateWithLifecycle()
    val activeRoomState by viewModel.activeRoomState.collectAsStateWithLifecycle()
    val activeRacersState by viewModel.activeRacersState.collectAsStateWithLifecycle()
    val activeRace by viewModel.activeRace.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    // Automatically enter race when host starts a multiplayer room
    val activeRoom = (activeRoomState as? UiState.Success)?.data
    LaunchedEffect(activeRoom?.id, activeRoom?.status) {
        if (activeRoom != null && (activeRoom.status == "racing" || activeRoom.status == "countdown") && activeRace == null) {
            viewModel.launchMultiplayerRace(activeRoom)
        }
    }

    val profile = (profileState as? UiState.Success)?.data ?: UserProfile(
        id = currentUserId,
        userId = currentUserId,
        driverName = defaultDisplayName?.take(24)?.ifBlank { "StreetRacer" } ?: "StreetRacer"
    )

    val currentRace = activeRace
    if (currentRace != null) {
        val racers = (activeRacersState as? UiState.Success)?.data.orEmpty()
        RaceScreen(
            currentUserId = currentUserId,
            profile = profile,
            trackId = currentRace.trackId,
            totalLaps = currentRace.totalLaps,
            roomId = currentRace.roomId,
            remoteRacers = racers,
            onPublishTelemetry = { rId, state -> viewModel.publishLiveTelemetry(rId, state) },
            onRaceFinished = { bestLap, totalRace, driftScore, won ->
                viewModel.submitRaceResult(
                    trackId = currentRace.trackId,
                    carClass = CarClass.fromId(profile.selectedCarId),
                    bestLapMs = bestLap,
                    totalRaceMs = totalRace,
                    driftScore = driftScore,
                    won = won,
                    roomId = currentRace.roomId
                )
            },
            onExitRace = { viewModel.exitRaceScreen() }
        )
        return
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.RACE) }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    if (showGuide) {
        DriverGuideScreen(
            onBack = { showGuide = false },
            onStartQuickRace = {
                showGuide = false
                viewModel.launchSoloRace(selectedTrack)
            }
        )
        return
    }

    if (currentTab != MainTab.RACE) {
        BackHandler { currentTab = MainTab.RACE }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = AsphaltNight,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "VICE DRIFT",
                                style = MaterialTheme.typography.headlineMedium,
                                color = ElectricCoral
                            )
                            Surface(
                                color = NeonCyan.copy(alpha = 0.16f),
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
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AsphaltNight),
                    actions = {
                        IconButton(
                            onClick = { showGuide = true },
                            modifier = Modifier.testTag("open_guide_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = "How to Play Guide",
                                tint = NeonCyan
                            )
                        }
                        IconButton(
                            onClick = { signOutUser(credentialManager, scope) },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign Out",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { TabIcon(tab) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { TabIcon(tab) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (profileState is UiState.Loading && activeRoom == null) {
                        CircularProgressIndicator(
                            color = NeonCyan,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        when (currentTab) {
                            MainTab.RACE -> HomeHubScreen(
                                profile = profile,
                                selectedTrack = selectedTrack,
                                onSelectTrack = viewModel::selectTrack,
                                onLaunchSolo = { viewModel.launchSoloRace(it) },
                                onOpenMultiplayer = { currentTab = MainTab.MULTIPLAYER },
                                onOpenGarage = { currentTab = MainTab.GARAGE },
                                onOpenGuide = { showGuide = true }
                            )
                            MainTab.MULTIPLAYER -> MultiplayerLobbyScreen(
                                currentUserId = currentUserId,
                                selectedTrack = selectedTrack,
                                onSelectTrack = viewModel::selectTrack,
                                waitingRoomsState = waitingRoomsState,
                                activeRoomState = activeRoomState,
                                activeRacersState = activeRacersState,
                                isBusy = isBusy,
                                onCreateRoom = viewModel::createMultiplayerRoom,
                                onJoinRoom = viewModel::joinRoom,
                                onJoinByCode = viewModel::joinRoomByCode,
                                onLeaveRoom = viewModel::leaveActiveRoom,
                                onToggleReady = viewModel::toggleReady,
                                onStartRace = viewModel::startMultiplayerRoom
                            )
                            MainTab.GARAGE -> GarageScreen(
                                profile = profile,
                                isSaving = isBusy,
                                onSaveGarage = viewModel::saveGarage
                            )
                            MainTab.STANDINGS -> LeaderboardScreen(
                                selectedTrack = selectedTrack,
                                onSelectTrack = viewModel::selectTrack,
                                leaderboardState = leaderboardState
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: MainTab) {
    val icon = when (tab) {
        MainTab.RACE -> Icons.Filled.Flag
        MainTab.MULTIPLAYER -> Icons.Filled.Groups
        MainTab.GARAGE -> Icons.Filled.DirectionsCar
        MainTab.STANDINGS -> Icons.Filled.EmojiEvents
    }
    Icon(icon, contentDescription = tab.label)
}
