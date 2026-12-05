package com.example.game.gdx

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.graphics.Color
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.badlogic.gdx.backends.android.AndroidFragmentApplication
import com.example.data.CarClass
import com.example.data.RacerState
import com.example.data.TrackId
import com.example.game.ControlInput

/**
 * Shared session bridge connecting the Compose HUD / Firestore sync layer
 * to the LibGDX OpenGL + Box2D fragment instance.
 */
object RaceGdxBridge {
    @Volatile
    var config: Config? = null

    @Volatile
    var activeGame: ViceDriftGdxGame? = null

    data class Config(
        val currentUserId: String,
        val driverName: String,
        val carClass: CarClass,
        val paintColor: Color,
        val trackId: TrackId,
        val totalLaps: Int,
        val roomId: String?,
        val initialRemoteRacers: List<RacerState>,
        val onPublishTelemetry: (String, RacerState) -> Unit,
        val onRaceFinished: (Long, Long, Long, Boolean) -> Unit,
        val onHapticImpact: () -> Unit,
        val onHudSnapshot: (RaceHudSnapshot) -> Unit
    )

    fun updateControls(input: ControlInput) {
        activeGame?.updateControls(input)
    }

    fun setPaused(paused: Boolean) {
        activeGame?.setPaused(paused)
    }

    fun requestReset() {
        activeGame?.requestReset()
    }

    fun pushRemoteRacers(racers: List<RacerState>) {
        activeGame?.pushRemoteRacers(racers)
    }
}

class RaceGdxFragment : AndroidFragmentApplication() {

    private var gameInstance: ViceDriftGdxGame? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val cfg = checkNotNull(RaceGdxBridge.config) {
            "RaceGdxBridge.config must be initialized before creating RaceGdxFragment"
        }
        val gdxConfig = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useGyroscope = false
            numSamples = 2
            useImmersiveMode = false
        }
        val game = ViceDriftGdxGame(
            currentUserId = cfg.currentUserId,
            driverName = cfg.driverName,
            selectedCarClass = cfg.carClass,
            playerPaintColor = cfg.paintColor,
            trackId = cfg.trackId,
            totalLaps = cfg.totalLaps,
            roomId = cfg.roomId,
            initialRemoteRacers = cfg.initialRemoteRacers,
            onPublishTelemetry = cfg.onPublishTelemetry,
            onRaceFinished = cfg.onRaceFinished,
            onHapticImpact = cfg.onHapticImpact,
            onHudSnapshot = cfg.onHudSnapshot
        )
        gameInstance = game
        RaceGdxBridge.activeGame = game
        return initializeForView(game, gdxConfig)
    }

    override fun onDestroyView() {
        if (RaceGdxBridge.activeGame === gameInstance) {
            RaceGdxBridge.activeGame = null
        }
        gameInstance = null
        super.onDestroyView()
    }
}
