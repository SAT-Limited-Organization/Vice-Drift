package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.badlogic.gdx.backends.android.AndroidFragmentApplication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MonetizationOn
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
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
import com.example.data.DailyRewardCatalog
import com.example.data.RacingRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.notifications.DailyRewardNotifier
import com.example.ui.MainTab
import com.example.ui.MainViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DailyRewardsDialog
import com.example.ui.screens.DriverGuideScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MultiplayerLobbyScreen
import com.example.ui.screens.RaceScreen
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.AsphaltNight
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SodiumAmber
import com.example.ui.theme.ViceDriftTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : FragmentActivity(), AndroidFragmentApplication.Callbacks {
    private var openDailyRewardsFromIntent by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DailyRewardNotifier.ensureChannel(this)
        openDailyRewardsFromIntent =
            intent?.getBooleanExtra(DailyRewardNotifier.EXTRA_OPEN_DAILY_REWARDS, false) == true
        setContent {
            ViceDriftTheme {
                AppContent(
                    openDailyRewardsTrigger = openDailyRewardsFromIntent,
                    onConsumeDailyRewardsTrigger = { openDailyRewardsFromIntent = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(DailyRewardNotifier.EXTRA_OPEN_DAILY_REWARDS, false)) {
            openDailyRewardsFromIntent = true
        }
    }

    override fun exit() {
        // LibGDX exit callback handled cleanly via Compose navigation
    }
}

@Composable
fun AppContent(
    openDailyRewardsTrigger: Boolean = false,
    onConsumeDailyRewardsTrigger: () -> Unit = {}
) {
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
                defaultDisplayName = user.displayName,
                openDailyRewardsTrigger = openDailyRewardsTrigger,
                onConsumeDailyRewardsTrigger = onConsumeDailyRewardsTrigger
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedRoot(
    currentUserId: String,
    defaultDisplayName: String?,
    openDailyRewardsTrigger: Boolean,
    onConsumeDailyRewardsTrigger: () -> Unit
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
    val lastClaimReceipt by viewModel.lastClaimReceipt.collectAsStateWithLifecycle()
    val lastRacePayout by viewModel.lastRacePayout.collectAsStateWithLifecycle()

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
    val streakStatus = remember(profile) { DailyRewardCatalog.evaluate(profile) }

    var showDailyRewards by rememberSaveable { mutableStateOf(false) }
    var autoPromptedToday by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(profileState) {
        val loaded = (profileState as? UiState.Success)?.data ?: return@LaunchedEffect
        val eval = DailyRewardCatalog.evaluate(loaded)
        if (eval.canClaimToday && !autoPromptedToday && activeRace == null) {
            autoPromptedToday = true
            showDailyRewards = true
        }
        if (loaded.dailyReminderEnabled && DailyRewardNotifier.hasNotificationPermission(context)) {
            val (remDay, remCredits) = DailyRewardCatalog.upcomingReminderPreview(eval)
            DailyRewardNotifier.scheduleDailyReminder(
                context = context,
                delayMs = DailyRewardCatalog.msUntilNextLocalMidnight() + 9 * 3_600_000L,
                nextStreakDay = remDay,
                nextRewardCredits = remCredits
            )
        }
    }

    LaunchedEffect(openDailyRewardsTrigger) {
        if (openDailyRewardsTrigger) {
            showDailyRewards = true
            onConsumeDailyRewardsTrigger()
        }
    }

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
            racePayout = lastRacePayout,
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
                        Surface(
                            color = AsphaltElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, SodiumAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .clickable { showDailyRewards = true }
                                .testTag("credits_balance_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.MonetizationOn,
                                    contentDescription = "Street Credits",
                                    tint = SodiumAmber,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${profile.credits}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SodiumAmber
                                )
                            }
                        }
                        IconButton(
                            onClick = { showDailyRewards = true },
                            modifier = Modifier.testTag("open_daily_rewards_button")
                        ) {
                            Box {
                                Icon(
                                    Icons.Filled.CardGiftcard,
                                    contentDescription = "Daily Login Rewards",
                                    tint = if (streakStatus.canClaimToday) SodiumAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (streakStatus.canClaimToday) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .align(Alignment.TopEnd)
                                            .clip(CircleShape)
                                            .background(ElectricCoral)
                                    )
                                }
                            }
                        }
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
                                onOpenGuide = { showGuide = true },
                                onOpenDailyRewards = { showDailyRewards = true }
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
                                onSaveGarage = viewModel::saveGarage,
                                onUnlockCar = viewModel::unlockCar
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

    if (showDailyRewards) {
        DailyRewardsDialog(
            profile = profile,
            isBusy = isBusy,
            lastClaimReceipt = lastClaimReceipt,
            onClaimReward = {
                viewModel.claimDailyReward { receipt ->
                    if (profile.dailyReminderEnabled && DailyRewardNotifier.hasNotificationPermission(context)) {
                        val nextCycleDay = ((receipt.newStreak % 7L).toInt()) + 1
                        val nextBase = DailyRewardCatalog.tiers[nextCycleDay - 1].baseCredits
                        val nextStreakBonus = (receipt.newStreak * 50L).coerceAtMost(1000L)
                        DailyRewardNotifier.scheduleDailyReminder(
                            context = context,
                            delayMs = DailyRewardCatalog.msUntilNextLocalMidnight() + 9 * 3_600_000L,
                            nextStreakDay = receipt.newStreak + 1L,
                            nextRewardCredits = nextBase + nextStreakBonus
                        )
                    }
                }
            },
            onToggleReminder = viewModel::setDailyReminderEnabled,
            onDismiss = {
                viewModel.clearClaimReceipt()
                showDailyRewards = false
            }
        )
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
