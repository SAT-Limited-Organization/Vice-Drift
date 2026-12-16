package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TrackId(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val difficulty: String,
    val defaultLaps: Int
) {
    DOWNTOWN_GRID(
        id = "downtown_grid",
        displayName = "Downtown Grid",
        subtitle = "Skyscraper canyons & 90° apexes",
        difficulty = "PRO",
        defaultLaps = 3
    ),
    VICE_HARBOR(
        id = "vice_harbor",
        displayName = "Vice Harbor",
        subtitle = "Neon boardwalk & coastal hairpins",
        difficulty = "FAST",
        defaultLaps = 3
    ),
    NEON_CROSSTOWN(
        id = "neon_crosstown",
        displayName = "Neon Crosstown",
        subtitle = "Wide drift sweepers & industrial S-curves",
        difficulty = "DRIFT",
        defaultLaps = 3
    );

    companion object {
        fun fromId(raw: String): TrackId =
            entries.firstOrNull { it.id == raw } ?: DOWNTOWN_GRID
    }
}

enum class CarClass(
    val id: String,
    val displayName: String,
    val tagline: String,
    val maxSpeedPx: Float,      // World units per second
    val accelPx: Float,         // Engine acceleration
    val handlingRate: Float,    // Steering responsiveness
    val lateralGrip: Float,     // Normal tire lateral grip
    val driftSlipFactor: Float, // Rear-end drift control
    val nitroBoostMultiplier: Float,
    val statSpeed: Float,       // 0..1 UI bar
    val statAccel: Float,
    val statHandling: Float,
    val statDrift: Float,
    val unlockCostCredits: Long
) {
    BANSHEE_GT(
        id = "banshee_gt",
        displayName = "Banshee GT",
        tagline = "Twin-stripe V10 muscle coupe",
        maxSpeedPx = 940f,
        accelPx = 680f,
        handlingRate = 3.25f,
        lateralGrip = 7.4f,
        driftSlipFactor = 0.88f,
        nitroBoostMultiplier = 1.38f,
        statSpeed = 0.84f,
        statAccel = 0.80f,
        statHandling = 0.78f,
        statDrift = 0.86f,
        unlockCostCredits = 0L
    ),
    INFERNUS_V8(
        id = "infernus_v8",
        displayName = "Infernus V8",
        tagline = "Mid-engine wedge supercar",
        maxSpeedPx = 1040f,
        accelPx = 740f,
        handlingRate = 3.05f,
        lateralGrip = 8.1f,
        driftSlipFactor = 0.82f,
        nitroBoostMultiplier = 1.44f,
        statSpeed = 0.96f,
        statAccel = 0.90f,
        statHandling = 0.82f,
        statDrift = 0.74f,
        unlockCostCredits = 2000L
    ),
    COMET_RS(
        id = "comet_rs",
        displayName = "Comet RS",
        tagline = "Rear-engine drift specialist",
        maxSpeedPx = 900f,
        accelPx = 710f,
        handlingRate = 3.65f,
        lateralGrip = 6.9f,
        driftSlipFactor = 0.95f,
        nitroBoostMultiplier = 1.36f,
        statSpeed = 0.78f,
        statAccel = 0.85f,
        statHandling = 0.94f,
        statDrift = 0.97f,
        unlockCostCredits = 600L
    ),
    TURISMO_X(
        id = "turismo_x",
        displayName = "Turismo X",
        tagline = "Widebody endurance hypercar",
        maxSpeedPx = 1000f,
        accelPx = 770f,
        handlingRate = 3.45f,
        lateralGrip = 8.6f,
        driftSlipFactor = 0.85f,
        nitroBoostMultiplier = 1.42f,
        statSpeed = 0.92f,
        statAccel = 0.95f,
        statHandling = 0.90f,
        statDrift = 0.80f,
        unlockCostCredits = 1200L
    );

    companion object {
        fun fromId(raw: String): CarClass =
            entries.firstOrNull { it.id == raw } ?: BANSHEE_GT
    }
}

val PaintSwatches = listOf(
    "#FF3B30" to "Vice Crimson",
    "#00E5FF" to "Electric Cyan",
    "#FFB800" to "Sodium Gold",
    "#FF2A85" to "Miami Magenta",
    "#00E676" to "Nitro Emerald",
    "#F4F6FB" to "Pearl Chrome",
    "#7C4DFF" to "Midnight Violet",
    "#FF6D00" to "Sunset Orange"
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val driverName: String = "StreetRacer",
    val selectedCarId: String = CarClass.BANSHEE_GT.id,
    val primaryPaintHex: String = "#FF3B30",
    val wins: Long = 0L,
    val racesCompleted: Long = 0L,
    val totalDriftScore: Long = 0L,
    val bestLapMs: Long = 0L,
    val credits: Long = 250L,
    val loginStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val lastRewardClaimEpochDay: Long = 0L,
    val totalRewardsClaimed: Long = 0L,
    val unlockedCarIds: List<String> = listOf(CarClass.BANSHEE_GT.id),
    val dailyReminderEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val driverName: String = "",
    val trackId: String = TrackId.DOWNTOWN_GRID.id,
    val carId: String = CarClass.BANSHEE_GT.id,
    val bestLapMs: Long = 0L,
    val totalRaceMs: Long = 0L,
    val driftScore: Long = 0L,
    val raceMode: String = "solo",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RaceRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val trackId: String = TrackId.DOWNTOWN_GRID.id,
    val status: String = "waiting",
    val maxPlayers: Long = 4L,
    val totalLaps: Long = 3L,
    val playerIds: List<String> = emptyList(),
    val winnerId: String? = null,
    val winnerName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RacerState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val driverName: String = "",
    val carId: String = CarClass.BANSHEE_GT.id,
    val paintHex: String = "#FF3B30",
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val headingRad: Double = 0.0,
    val velX: Double = 0.0,
    val velY: Double = 0.0,
    val speedKmh: Long = 0L,
    val drifting: Boolean = false,
    val lap: Long = 1L,
    val checkpointIndex: Long = 0L,
    val progressScore: Double = 0.0,
    val ready: Boolean = false,
    val finished: Boolean = false,
    val finishTimeMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
