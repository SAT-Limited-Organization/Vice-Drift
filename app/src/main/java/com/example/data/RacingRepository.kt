package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class RacingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun sanitizeDriverName(raw: String?): String {
        val cleaned = (raw ?: "StreetRacer").trim().replace(Regex("\\s+"), " ")
        return when {
            cleaned.length < 2 -> "StreetRacer"
            cleaned.length > 24 -> cleaned.take(24)
            else -> cleaned
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, defaultDriverName: String?): Result<UserProfile> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile write" }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) return Result.success(existing)
            }
            val safeName = sanitizeDriverName(defaultDriverName)
            val payload = mapOf(
                "userId" to uid,
                "driverName" to safeName,
                "selectedCarId" to CarClass.BANSHEE_GT.id,
                "primaryPaintHex" to "#FF3B30",
                "wins" to 0L,
                "racesCompleted" to 0L,
                "totalDriftScore" to 0L,
                "bestLapMs" to 0L,
                "credits" to 250L,
                "loginStreak" to 0L,
                "longestStreak" to 0L,
                "lastRewardClaimEpochDay" to 0L,
                "totalRewardsClaimed" to 0L,
                "unlockedCarIds" to listOf(CarClass.BANSHEE_GT.id),
                "dailyReminderEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    driverName = safeName,
                    selectedCarId = CarClass.BANSHEE_GT.id,
                    primaryPaintHex = "#FF3B30"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimDailyReward(userId: String): Result<DailyClaimReceipt> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user daily reward claim" }
            val userRef = db.collection("users").document(uid)
            val today = DailyRewardCatalog.currentLocalEpochDay()

            val receipt = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val profile = if (snap.exists()) {
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
                val current = profile ?: throw IllegalStateException("Driver profile not ready yet.")
                val status = DailyRewardCatalog.evaluate(current)
                if (!status.canClaimToday) {
                    throw IllegalStateException("Today's daily reward has already been claimed.")
                }

                val newBalance = (current.credits + status.totalClaimCredits).coerceIn(0L, 100_000_000L)
                val nextLongest = maxOf(current.longestStreak, status.nextClaimStreak).coerceIn(0L, 10_000L)
                val nextTotalClaimed = (current.totalRewardsClaimed + 1L).coerceIn(0L, 10_000L)

                tx.update(
                    userRef,
                    mapOf(
                        "credits" to newBalance,
                        "loginStreak" to status.nextClaimStreak.coerceIn(0L, 10_000L),
                        "longestStreak" to nextLongest,
                        "lastRewardClaimEpochDay" to today,
                        "totalRewardsClaimed" to nextTotalClaimed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                DailyClaimReceipt(
                    newStreak = status.nextClaimStreak,
                    baseCredits = status.baseCredits,
                    streakBonusCredits = status.streakBonusCredits,
                    totalCreditsAwarded = status.totalClaimCredits,
                    newBalance = newBalance
                )
            }.await()

            Result.success(receipt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unlockCar(userId: String, carClass: CarClass): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user car unlock" }
            val userRef = db.collection("users").document(uid)

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val current = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Driver profile not found.")
                val unlocked = current.unlockedCarIds.ifEmpty { listOf(CarClass.BANSHEE_GT.id) }.toMutableList()
                if (!unlocked.contains(current.selectedCarId)) {
                    unlocked.add(current.selectedCarId)
                }
                if (unlocked.contains(carClass.id)) {
                    tx.update(
                        userRef,
                        mapOf(
                            "selectedCarId" to carClass.id,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction
                }

                if (current.credits < carClass.unlockCostCredits) {
                    throw IllegalStateException(
                        "Need ${carClass.unlockCostCredits - current.credits} more Street Credits to unlock ${carClass.displayName}."
                    )
                }

                unlocked.add(carClass.id)
                val remainingCredits = (current.credits - carClass.unlockCostCredits).coerceAtLeast(0L)
                tx.update(
                    userRef,
                    mapOf(
                        "credits" to remainingCredits,
                        "unlockedCarIds" to unlocked.distinct().take(4),
                        "selectedCarId" to carClass.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setDailyReminderEnabled(userId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user preference update" }
            db.collection("users").document(uid).update(
                mapOf(
                    "dailyReminderEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGarageSetup(
        userId: String,
        driverName: String,
        carClass: CarClass,
        paintHex: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user garage update" }
            val safeName = sanitizeDriverName(driverName)
            require(paintHex.matches(Regex("^#[0-9a-fA-F]{6,8}$"))) { "Invalid paint hex" }
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val current = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val unlocked = current?.unlockedCarIds.orEmpty().ifEmpty { listOf(CarClass.BANSHEE_GT.id) }
            val allowed = carClass.unlockCostCredits == 0L ||
                unlocked.contains(carClass.id) ||
                current?.selectedCarId == carClass.id
            require(allowed) { "Unlock ${carClass.displayName} with Street Credits first." }

            userRef.update(
                mapOf(
                    "driverName" to safeName,
                    "selectedCarId" to carClass.id,
                    "primaryPaintHex" to paintHex,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordRaceCompletion(
        userId: String,
        driverName: String,
        trackId: TrackId,
        carClass: CarClass,
        bestLapMs: Long,
        totalRaceMs: Long,
        driftScore: Long,
        won: Boolean,
        multiplayer: Boolean
    ): Result<RaceCreditBreakdown> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user race completion write" }
            val safeName = sanitizeDriverName(driverName)
            val safeBestLap = bestLapMs.coerceIn(1000L, 3_600_000L)
            val safeTotalRace = totalRaceMs.coerceIn(1000L, 7_200_000L)
            val safeDrift = driftScore.coerceIn(0L, 10_000_000L)

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val profile = userSnap.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val effectiveStreak = profile?.let { DailyRewardCatalog.evaluate(it).currentStreak } ?: 0L
            val payout = DailyRewardCatalog.calculateRacePayout(
                won = won,
                multiplayer = multiplayer,
                driftScore = safeDrift,
                loginStreak = effectiveStreak
            )

            if (userSnap.exists()) {
                val prevBest = userSnap.getLong("bestLapMs") ?: 0L
                val nextBest = if (prevBest <= 0L || safeBestLap < prevBest) safeBestLap else prevBest
                userRef.update(
                    mapOf(
                        "wins" to FieldValue.increment(if (won) 1L else 0L),
                        "racesCompleted" to FieldValue.increment(1L),
                        "totalDriftScore" to FieldValue.increment(safeDrift),
                        "credits" to FieldValue.increment(payout.totalEarned),
                        "bestLapMs" to nextBest,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val lbDoc = db.collection("leaderboard").document()
            val lbPayload = mapOf(
                "userId" to uid,
                "driverName" to safeName,
                "trackId" to trackId.id,
                "carId" to carClass.id,
                "bestLapMs" to safeBestLap,
                "totalRaceMs" to safeTotalRace,
                "driftScore" to safeDrift,
                "raceMode" to if (multiplayer) "multiplayer" else "solo",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            lbDoc.set(lbPayload).await()
            Result.success(payout)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    fun observeTrackLeaderboard(trackId: TrackId): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("trackId", trackId.id)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.bestLapMs }.take(25)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWaitingRooms(): Flow<List<RaceRoom>> = flow {
        val uid = requireUserId()
        val path = "race_rooms"
        emitAll(
            db.collection("race_rooms")
                .whereEqualTo("status", "waiting")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RaceRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<RaceRoom?> = flow {
        val uid = requireUserId()
        val path = "race_rooms/$roomId"
        emitAll(
            db.collection("race_rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            RaceRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRacers(roomId: String): Flow<List<RacerState>> = flow {
        val uid = requireUserId()
        val path = "race_rooms/$roomId/racers"
        emitAll(
            db.collection("race_rooms").document(roomId)
                .collection("racers")
                .whereEqualTo("roomId", roomId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RacerState::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(6) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }

    suspend fun createRoom(
        profile: UserProfile,
        trackId: TrackId,
        totalLaps: Int = 3
    ): Result<RaceRoom> {
        var path = "race_rooms"
        return try {
            val uid = requireUserId()
            val safeName = sanitizeDriverName(profile.driverName)
            val roomCode = generateRoomCode()
            val safeLaps = totalLaps.coerceIn(1, 5).toLong()
            val roomRef = db.collection("race_rooms").document()
            path = roomRef.path

            val roomPayload = mapOf(
                "roomCode" to roomCode,
                "hostId" to uid,
                "hostName" to safeName,
                "trackId" to trackId.id,
                "status" to "waiting",
                "maxPlayers" to 4L,
                "totalLaps" to safeLaps,
                "playerIds" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(roomPayload).await()

            val racerRef = roomRef.collection("racers").document(uid)
            racerRef.set(
                buildRacerCreateMap(
                    userId = uid,
                    roomId = roomRef.id,
                    driverName = safeName,
                    carId = profile.selectedCarId,
                    paintHex = profile.primaryPaintHex,
                    ready = true
                )
            ).await()

            Result.success(
                RaceRoom(
                    id = roomRef.id,
                    roomCode = roomCode,
                    hostId = uid,
                    hostName = safeName,
                    trackId = trackId.id,
                    status = "waiting",
                    maxPlayers = 4L,
                    totalLaps = safeLaps,
                    playerIds = listOf(uid)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(roomId: String, profile: UserProfile): Result<Unit> {
        val path = "race_rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(roomId.isNotBlank()) { "Room ID cannot be blank" }
            val safeName = sanitizeDriverName(profile.driverName)
            val roomRef = db.collection("race_rooms").document(roomId)
            val snap = roomRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Race room not found."))
            }
            val room = snap.toObject(RaceRoom::class.java)
                ?: return Result.failure(IllegalStateException("Invalid room data."))
            if (room.status != "waiting") {
                return Result.failure(IllegalStateException("Race already started."))
            }
            if (!room.playerIds.contains(uid)) {
                if (room.playerIds.size >= room.maxPlayers) {
                    return Result.failure(IllegalStateException("Room is full."))
                }
                val updatedPlayers = room.playerIds + uid
                roomRef.update(
                    mapOf(
                        "playerIds" to updatedPlayers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val racerRef = roomRef.collection("racers").document(uid)
            val racerSnap = racerRef.get().await()
            if (!racerSnap.exists()) {
                racerRef.set(
                    buildRacerCreateMap(
                        userId = uid,
                        roomId = roomId,
                        driverName = safeName,
                        carId = profile.selectedCarId,
                        paintHex = profile.primaryPaintHex,
                        ready = false
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(roomCode: String, profile: UserProfile): Result<String> {
        val path = "race_rooms"
        return try {
            requireUserId()
            val normalized = roomCode.trim().uppercase()
            require(normalized.matches(Regex("^[A-Z0-9]{6}$"))) {
                "Enter a valid 6-character room code."
            }
            val waitingSnap = db.collection("race_rooms")
                .whereEqualTo("status", "waiting")
                .get()
                .await()
            val targetDoc = waitingSnap.documents.firstOrNull {
                it.getString("roomCode") == normalized
            } ?: return Result.failure(IllegalStateException("No open lobby found for code $normalized."))

            val joinResult = joinRoom(targetDoc.id, profile)
            if (joinResult.isSuccess) {
                Result.success(targetDoc.id)
            } else {
                Result.failure(joinResult.exceptionOrNull() ?: IllegalStateException("Could not join lobby."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String, userId: String): Result<Unit> {
        val path = "race_rooms/$roomId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user leave" }
            val roomRef = db.collection("race_rooms").document(roomId)
            val snap = roomRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val room = snap.toObject(RaceRoom::class.java) ?: return Result.success(Unit)

            if (room.hostId == uid) {
                if (room.status == "waiting") {
                    roomRef.collection("racers").document(uid).delete().await()
                    roomRef.delete().await()
                }
            } else {
                roomRef.collection("racers").document(uid).delete().await()
                if (room.status == "waiting" && room.playerIds.contains(uid)) {
                    roomRef.update(
                        mapOf(
                            "playerIds" to room.playerIds.filterNot { it == uid },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomStatus(
        roomId: String,
        status: String,
        winnerId: String? = null,
        winnerName: String? = null
    ): Result<Unit> {
        val path = "race_rooms/$roomId"
        return try {
            requireUserId()
            require(status in listOf("waiting", "countdown", "racing", "finished"))
            val updates = mutableMapOf<String, Any?>(
                "status" to status,
                "winnerId" to winnerId,
                "winnerName" to winnerName?.let { sanitizeDriverName(it) },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            db.collection("race_rooms").document(roomId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRacerReady(roomId: String, userId: String, ready: Boolean): Result<Unit> {
        val path = "race_rooms/$roomId/racers/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("race_rooms").document(roomId)
                .collection("racers").document(uid)
                .update(
                    mapOf(
                        "ready" to ready,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishRacerTelemetry(roomId: String, state: RacerState): Result<Unit> {
        val path = "race_rooms/$roomId/racers/${state.userId}"
        return try {
            val uid = requireUserId()
            check(uid == state.userId)
            val safePayload = mapOf(
                "driverName" to sanitizeDriverName(state.driverName),
                "carId" to CarClass.fromId(state.carId).id,
                "paintHex" to state.paintHex,
                "posX" to state.posX.coerceIn(-99000.0, 99000.0),
                "posY" to state.posY.coerceIn(-99000.0, 99000.0),
                "headingRad" to state.headingRad.coerceIn(-99.0, 99.0),
                "velX" to state.velX.coerceIn(-4900.0, 4900.0),
                "velY" to state.velY.coerceIn(-4900.0, 4900.0),
                "speedKmh" to state.speedKmh.coerceIn(0L, 500L),
                "drifting" to state.drifting,
                "lap" to state.lap.coerceIn(0L, 20L),
                "checkpointIndex" to state.checkpointIndex.coerceIn(0L, 100L),
                "progressScore" to state.progressScore.coerceIn(0.0, 999999.0),
                "ready" to state.ready,
                "finished" to state.finished,
                "finishTimeMs" to state.finishTimeMs.coerceIn(0L, 7_200_000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("race_rooms").document(roomId)
                .collection("racers").document(uid)
                .update(safePayload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun buildRacerCreateMap(
        userId: String,
        roomId: String,
        driverName: String,
        carId: String,
        paintHex: String,
        ready: Boolean
    ): Map<String, Any> = mapOf(
        "userId" to userId,
        "roomId" to roomId,
        "driverName" to sanitizeDriverName(driverName),
        "carId" to CarClass.fromId(carId).id,
        "paintHex" to paintHex,
        "posX" to 0.0,
        "posY" to 0.0,
        "headingRad" to 0.0,
        "velX" to 0.0,
        "velY" to 0.0,
        "speedKmh" to 0L,
        "drifting" to false,
        "lap" to 1L,
        "checkpointIndex" to 0L,
        "progressScore" to 0.0,
        "ready" to ready,
        "finished" to false,
        "finishTimeMs" to 0L,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
