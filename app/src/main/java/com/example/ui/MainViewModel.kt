package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CarClass
import com.example.data.DailyClaimReceipt
import com.example.data.LeaderboardEntry
import com.example.data.RaceCreditBreakdown
import com.example.data.RaceRoom
import com.example.data.RacerState
import com.example.data.RacingRepository
import com.example.data.TrackId
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    RACE("Race"),
    MULTIPLAYER("Multiplayer"),
    GARAGE("Garage"),
    STANDINGS("Standings")
}

data class RaceLaunchConfig(
    val trackId: TrackId,
    val totalLaps: Int,
    val roomId: String? = null
)

class MainViewModel(
    private val repository: RacingRepository,
    val currentUserId: String,
    defaultDisplayName: String?
) : ViewModel() {

    private val _selectedTrack = MutableStateFlow(TrackId.DOWNTOWN_GRID)
    val selectedTrack: StateFlow<TrackId> = _selectedTrack.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    private val _activeRace = MutableStateFlow<RaceLaunchConfig?>(null)
    val activeRace: StateFlow<RaceLaunchConfig?> = _activeRace.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastClaimReceipt = MutableStateFlow<DailyClaimReceipt?>(null)
    val lastClaimReceipt: StateFlow<DailyClaimReceipt?> = _lastClaimReceipt.asStateFlow()

    private val _lastRacePayout = MutableStateFlow<RaceCreditBreakdown?>(null)
    val lastRacePayout: StateFlow<RaceCreditBreakdown?> = _lastRacePayout.asStateFlow()

    init {
        viewModelScope.launch {
            val res = repository.ensureUserProfile(currentUserId, defaultDisplayName)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to load driver profile"
            }
        }
    }

    val userProfileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map { profile ->
            if (profile != null) {
                UiState.Success(profile)
            } else {
                UiState.Loading
            }
        }
        .catchFirestoreUiState("Failed to observe driver profile")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = _selectedTrack
        .flatMapLatest { track ->
            repository.observeTrackLeaderboard(track)
                .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
                .catchFirestoreUiState("Failed to load track standings")
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val waitingRoomsState: StateFlow<UiState<List<RaceRoom>>> = repository.observeWaitingRooms()
        .map<List<RaceRoom>, UiState<List<RaceRoom>>> { UiState.Success(it) }
        .catchFirestoreUiState("Failed to load open lobbies")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRoomState: StateFlow<UiState<RaceRoom?>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId == null) {
                flowOf(UiState.Success(null))
            } else {
                repository.observeRoom(roomId)
                    .map<RaceRoom?, UiState<RaceRoom?>> { UiState.Success(it) }
                    .catchFirestoreUiState("Failed to observe lobby")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(null)
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRacersState: StateFlow<UiState<List<RacerState>>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeRacers(roomId)
                    .map<List<RacerState>, UiState<List<RacerState>>> { UiState.Success(it) }
                    .catchFirestoreUiState("Failed to observe racers")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList())
        )

    fun selectTrack(trackId: TrackId) {
        _selectedTrack.value = trackId
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun clearClaimReceipt() {
        _lastClaimReceipt.value = null
    }

    fun claimDailyReward(onClaimed: (DailyClaimReceipt) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.claimDailyReward(currentUserId)
            _isBusy.value = false
            res.onSuccess { receipt ->
                _lastClaimReceipt.value = receipt
                _actionMessage.value = "Day ${receipt.newStreak} Streak Claimed: +${receipt.totalCreditsAwarded} SC!"
                onClaimed(receipt)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not claim daily reward"
            }
        }
    }

    fun unlockCar(carClass: CarClass) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.unlockCar(currentUserId, carClass)
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) {
                "${carClass.displayName} unlocked & equipped!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Could not unlock ${carClass.displayName}"
            }
        }
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.setDailyReminderEnabled(currentUserId, enabled)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update reminder preference"
            }
        }
    }

    fun saveGarage(driverName: String, carClass: CarClass, paintHex: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateGarageSetup(currentUserId, driverName, carClass, paintHex)
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) {
                "Garage setup saved!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save garage"
            }
        }
    }

    fun launchSoloRace(trackId: TrackId, totalLaps: Int = trackId.defaultLaps) {
        _lastRacePayout.value = null
        _activeRace.value = RaceLaunchConfig(trackId = trackId, totalLaps = totalLaps, roomId = null)
    }

    fun launchMultiplayerRace(room: RaceRoom) {
        _lastRacePayout.value = null
        _activeRace.value = RaceLaunchConfig(
            trackId = TrackId.fromId(room.trackId),
            totalLaps = room.totalLaps.toInt().coerceIn(1, 5),
            roomId = room.id
        )
    }

    fun exitRaceScreen() {
        val roomId = _activeRace.value?.roomId
        _activeRace.value = null
        if (roomId != null) {
            _activeRoomId.value = null
            viewModelScope.launch {
                repository.leaveRoom(roomId, currentUserId)
            }
        }
    }

    fun createMultiplayerRoom(trackId: TrackId, totalLaps: Int) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createRoom(profile, trackId, totalLaps)
            _isBusy.value = false
            res.onSuccess { room ->
                _activeRoomId.value = room.id
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not create room"
            }
        }
    }

    fun joinRoom(roomId: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinRoom(roomId, profile)
            _isBusy.value = false
            res.onSuccess {
                _activeRoomId.value = roomId
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not join room"
            }
        }
    }

    fun joinRoomByCode(code: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinRoomByCode(code, profile)
            _isBusy.value = false
            res.onSuccess { roomId ->
                _activeRoomId.value = roomId
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Room code not found"
            }
        }
    }

    fun leaveActiveRoom() {
        val roomId = _activeRoomId.value ?: return
        _activeRoomId.value = null
        viewModelScope.launch {
            repository.leaveRoom(roomId, currentUserId)
        }
    }

    fun toggleReady(ready: Boolean) {
        val roomId = _activeRoomId.value ?: return
        viewModelScope.launch {
            val res = repository.toggleRacerReady(roomId, currentUserId, ready)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update ready state"
            }
        }
    }

    fun startMultiplayerRoom() {
        val roomId = _activeRoomId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateRoomStatus(roomId, "racing")
            _isBusy.value = false
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Could not start race"
            }
        }
    }

    fun publishLiveTelemetry(roomId: String, state: RacerState) {
        viewModelScope.launch {
            repository.publishRacerTelemetry(roomId, state)
        }
    }

    fun submitRaceResult(
        trackId: TrackId,
        carClass: CarClass,
        bestLapMs: Long,
        totalRaceMs: Long,
        driftScore: Long,
        won: Boolean,
        roomId: String?
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val driverName = profile?.driverName ?: "StreetRacer"
        viewModelScope.launch {
            if (roomId != null && won) {
                repository.updateRoomStatus(
                    roomId = roomId,
                    status = "finished",
                    winnerId = currentUserId,
                    winnerName = driverName
                )
            }
            val res = repository.recordRaceCompletion(
                userId = currentUserId,
                driverName = driverName,
                trackId = trackId,
                carClass = carClass,
                bestLapMs = bestLapMs,
                totalRaceMs = totalRaceMs,
                driftScore = driftScore,
                won = won,
                multiplayer = roomId != null
            )
            res.onSuccess { payout ->
                _lastRacePayout.value = payout
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save race record"
            }
        }
    }

    private fun <T> Flow<UiState<T>>.catchFirestoreUiState(fallbackMsg: String): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, fallbackMsg, rootError)
            emit(UiState.Error(rootError.localizedMessage ?: fallbackMsg))
        }

    private companion object {
        const val TAG = "MainViewModel"
    }
}
