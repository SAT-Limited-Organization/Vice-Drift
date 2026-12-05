package com.example.game.gdx

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector3
import com.example.data.CarClass
import com.example.data.RacerState
import com.example.data.TrackId
import com.example.game.CarEntity
import com.example.game.ControlInput
import com.example.game.TrackCatalog
import com.example.game.TrackDefinition
import com.example.ui.screens.parsePaintColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import com.badlogic.gdx.graphics.Color as GdxColor

data class RacerRadarDot(
    val xNorm: Float,
    val yNorm: Float,
    val isPlayer: Boolean,
    val color: Color
)

data class StandingRow(
    val id: String,
    val name: String,
    val isPlayer: Boolean,
    val finished: Boolean,
    val finishTimeMs: Long
)

data class RaceHudSnapshot(
    val countdownSeconds: Int = 3,
    val raceElapsedMs: Long = 0L,
    val playerRank: Int = 1,
    val totalCars: Int = 4,
    val playerLap: Int = 1,
    val speedKmh: Int = 0,
    val nitroCharge: Float = 1f,
    val isBoosting: Boolean = false,
    val isDrifting: Boolean = false,
    val driftPointsCurrent: Int = 0,
    val totalDriftScore: Int = 0,
    val bestLapMs: Long = 0L,
    val finished: Boolean = false,
    val finishTimeMs: Long = 0L,
    val won: Boolean = false,
    val radarDots: List<RacerRadarDot> = emptyList(),
    val standings: List<StandingRow> = emptyList()
)

/**
 * LibGDX ApplicationAdapter running OpenGL ES 3D/2.5D rendering (ModelBatch + PerspectiveCamera
 * + ShapeRenderer + SpriteBatch) and Box2D rigid-body physics at 60Hz.
 *
 * Coordinate Convention in 3D OpenGL Space:
 * - World X = Track X, World Y = -Track Y (Y-up in OpenGL so clockwise track stays intuitive),
 *   World Z = Elevation (0 = asphalt, >0 = 3D extruded GTA skyscrapers, rooftops, vehicles).
 */
class ViceDriftGdxGame(
    private val currentUserId: String,
    private val driverName: String,
    private val selectedCarClass: CarClass,
    private val playerPaintColor: Color,
    private val trackId: TrackId,
    private val totalLaps: Int,
    private val roomId: String?,
    private val initialRemoteRacers: List<RacerState>,
    private val onPublishTelemetry: (String, RacerState) -> Unit,
    private val onRaceFinished: (bestLapMs: Long, totalRaceMs: Long, driftScore: Long, won: Boolean) -> Unit,
    private val onHapticImpact: () -> Unit,
    private val onHudSnapshot: (RaceHudSnapshot) -> Unit
) : ApplicationAdapter() {

    private lateinit var track: TrackDefinition
    private lateinit var physics: Box2dPhysicsWorld
    private lateinit var cam3d: PerspectiveCamera
    private lateinit var modelBatch: ModelBatch
    private lateinit var shapeRenderer: ShapeRenderer
    private lateinit var spriteBatch: SpriteBatch
    private lateinit var font: BitmapFont
    private lateinit var environment: Environment
    private lateinit var modelBuilder: ModelBuilder

    private val disposableModels = mutableListOf<Model>()
    private val buildingInstances = mutableListOf<ModelInstance>()
    private val carModels = HashMap<String, Car3DModels>()
    private val cars = mutableListOf<CarEntity>()

    private val pendingRemoteUpdates = mutableListOf<RacerState>()
    private val remoteLock = Any()

    @Volatile
    private var currentInput = ControlInput()

    @Volatile
    private var paused = false

    @Volatile
    private var resetRequested = false

    private var accumulator = 0f
    private var countdownTimer = 3.0f
    private var raceElapsedMs = 0L
    private var lastPublishMs = 0L
    private var lastHudEmitMs = 0L
    private var timeSeconds = 0f
    private var camPos = Vector3(0f, 0f, 520f)
    private var lastHapticSignal = 0
    private var resultSubmitted = false

    private data class Car3DModels(
        val chassisModel: Model,
        val chassisInstance: ModelInstance,
        val cabinInstance: ModelInstance,
        val spoilerInstance: ModelInstance,
        val wheelInstances: List<ModelInstance>
    )

    fun updateControls(input: ControlInput) {
        currentInput = input
    }

    fun setPaused(pause: Boolean) {
        paused = pause
    }

    fun requestReset() {
        resetRequested = true
    }

    fun pushRemoteRacers(racers: List<RacerState>) {
        synchronized(remoteLock) {
            pendingRemoteUpdates.clear()
            pendingRemoteUpdates.addAll(racers)
        }
    }

    override fun create() {
        track = TrackCatalog.getTrack(trackId)
        physics = Box2dPhysicsWorld(track, totalLaps)

        cam3d = PerspectiveCamera(56f, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat()).apply {
            near = 25f
            far = 3600f
        }
        modelBatch = ModelBatch()
        shapeRenderer = ShapeRenderer()
        spriteBatch = SpriteBatch()
        font = BitmapFont().apply {
            data.setScale(1.6f)
        }
        modelBuilder = ModelBuilder()

        environment = Environment().apply {
            set(ColorAttribute(ColorAttribute.AmbientLight, 0.56f, 0.58f, 0.68f, 1f))
            add(DirectionalLight().set(0.85f, 0.88f, 1.0f, -0.45f, 0.35f, -0.82f))
        }

        build3DBuildings()
        initializeRaceGrid()
        if (initialRemoteRacers.isNotEmpty()) {
            pushRemoteRacers(initialRemoteRacers)
        }
    }

    private fun build3DBuildings() {
        buildingInstances.clear()
        for (block in track.buildings) {
            val r = block.rect
            val w = r.width
            val h = r.height
            val depth = block.height

            // Building body box in 3D space
            val wallGdx = block.wallColor.toGdx()
            val bodyModel = modelBuilder.createBox(
                w, h, depth,
                Material(ColorAttribute.createDiffuse(wallGdx)),
                (Usage.Position or Usage.Normal).toLong()
            )
            disposableModels.add(bodyModel)
            val bodyInst = ModelInstance(bodyModel).apply {
                transform.setToTranslation(r.center.x, -r.center.y, depth * 0.5f)
            }
            buildingInstances.add(bodyInst)

            // Rooftop cap slab (slightly inset/raised for classic GTA rooftop parapet look)
            val roofGdx = block.roofColor.toGdx()
            val roofModel = modelBuilder.createBox(
                w * 0.94f, h * 0.94f, 8f,
                Material(ColorAttribute.createDiffuse(roofGdx)),
                (Usage.Position or Usage.Normal).toLong()
            )
            disposableModels.add(roofModel)
            val roofInst = ModelInstance(roofModel).apply {
                transform.setToTranslation(r.center.x, -r.center.y, depth + 4f)
            }
            buildingInstances.add(roofInst)

            // 3D Rooftop AC / PentHouse props
            if (w > 130f && h > 130f) {
                val acModel = modelBuilder.createBox(
                    32f, 26f, 18f,
                    Material(ColorAttribute.createDiffuse(0.16f, 0.19f, 0.27f, 1f)),
                    (Usage.Position or Usage.Normal).toLong()
                )
                disposableModels.add(acModel)
                buildingInstances.add(
                    ModelInstance(acModel).apply {
                        transform.setToTranslation(r.center.x - w * 0.18f, -r.center.y + h * 0.16f, depth + 16f)
                    }
                )
            }

            // Glowing neon sign strip along front facade
            if (block.neonText != null) {
                val neonModel = modelBuilder.createBox(
                    (w * 0.55f).coerceAtMost(200f), 8f, 14f,
                    Material(ColorAttribute.createEmissive(block.neonColor.toGdx())),
                    (Usage.Position or Usage.Normal).toLong()
                )
                disposableModels.add(neonModel)
                buildingInstances.add(
                    ModelInstance(neonModel).apply {
                        transform.setToTranslation(r.center.x, -r.bottom - 3f, depth * 0.75f)
                    }
                )
            }
        }
    }

    private fun initializeRaceGrid() {
        cars.clear()
        carModels.clear()
        physics.skidMarks.clear()
        physics.particles.clear()
        countdownTimer = 3.0f
        raceElapsedMs = 0L
        lastPublishMs = 0L
        resultSubmitted = false
        paused = false

        if (roomId == null) {
            val (pPos, pAng) = track.gridSlotTransform(0)
            addCarAndPhysics(
                CarEntity(
                    id = currentUserId,
                    name = driverName,
                    carClass = selectedCarClass,
                    paintColor = playerPaintColor,
                    isPlayer = true,
                    pos = pPos,
                    angleRad = pAng
                )
            )
            val aiRoster = listOf(
                Triple("Maverick", CarClass.INFERNUS_V8, Color(0xFF00E5FF)),
                Triple("Kobra", CarClass.COMET_RS, Color(0xFFFF2A85)),
                Triple("Blaze", CarClass.TURISMO_X, Color(0xFFFFB800))
            )
            aiRoster.forEachIndexed { idx, (aiName, aiClass, aiColor) ->
                val (pos, ang) = track.gridSlotTransform(idx + 1)
                addCarAndPhysics(
                    CarEntity(
                        id = "ai_$idx",
                        name = aiName,
                        carClass = aiClass,
                        paintColor = aiColor,
                        isPlayer = false,
                        pos = pos,
                        angleRad = ang
                    )
                )
            }
        } else {
            val (pPos, pAng) = track.gridSlotTransform(0)
            addCarAndPhysics(
                CarEntity(
                    id = currentUserId,
                    name = driverName,
                    carClass = selectedCarClass,
                    paintColor = playerPaintColor,
                    isPlayer = true,
                    pos = pPos,
                    angleRad = pAng
                )
            )
        }

        val player = cars.firstOrNull { it.isPlayer }
        if (player != null) {
            camPos.set(player.pos.x, -player.pos.y, 500f)
        }
    }

    private fun addCarAndPhysics(car: CarEntity) {
        cars.add(car)
        physics.registerCar(car)
        carModels[car.id] = buildCar3DModel(car.paintColor)
    }

    private fun buildCar3DModel(paint: Color): Car3DModels {
        val gdxPaint = paint.toGdx()
        val chassisModel = modelBuilder.createBox(
            50f, 26f, 11f,
            Material(ColorAttribute.createDiffuse(gdxPaint)),
            (Usage.Position or Usage.Normal).toLong()
        )
        val cabinModel = modelBuilder.createBox(
            24f, 20f, 9f,
            Material(ColorAttribute.createDiffuse(0.08f, 0.11f, 0.17f, 1f)),
            (Usage.Position or Usage.Normal).toLong()
        )
        val spoilerModel = modelBuilder.createBox(
            5f, 25f, 5f,
            Material(ColorAttribute.createDiffuse(0.07f, 0.08f, 0.12f, 1f)),
            (Usage.Position or Usage.Normal).toLong()
        )
        val wheelModel = modelBuilder.createBox(
            11f, 5f, 7f,
            Material(ColorAttribute.createDiffuse(0.05f, 0.05f, 0.07f, 1f)),
            (Usage.Position or Usage.Normal).toLong()
        )
        disposableModels.addAll(listOf(chassisModel, cabinModel, spoilerModel, wheelModel))
        return Car3DModels(
            chassisModel = chassisModel,
            chassisInstance = ModelInstance(chassisModel),
            cabinInstance = ModelInstance(cabinModel),
            spoilerInstance = ModelInstance(spoilerModel),
            wheelInstances = List(4) { ModelInstance(wheelModel) }
        )
    }

    private fun syncRemoteRacers() {
        if (roomId == null) return
        val remoteList: List<RacerState>
        synchronized(remoteLock) {
            if (pendingRemoteUpdates.isEmpty()) return
            remoteList = pendingRemoteUpdates.toList()
            pendingRemoteUpdates.clear()
        }
        for (remote in remoteList) {
            if (remote.userId == currentUserId) continue
            val existing = cars.firstOrNull { it.id == remote.userId }
            if (existing == null) {
                val (fallbackPos, fallbackAng) = track.gridSlotTransform(cars.size)
                val spawnPos = if (remote.posX == 0.0 && remote.posY == 0.0) {
                    fallbackPos
                } else {
                    Offset(remote.posX.toFloat(), remote.posY.toFloat())
                }
                val spawnAng = if (remote.posX == 0.0 && remote.posY == 0.0) fallbackAng else remote.headingRad.toFloat()
                addCarAndPhysics(
                    CarEntity(
                        id = remote.userId,
                        name = remote.driverName.ifBlank { "Rival" },
                        carClass = CarClass.fromId(remote.carId),
                        paintColor = parsePaintColor(remote.paintHex),
                        isPlayer = false,
                        isRemoteHuman = true,
                        pos = spawnPos,
                        angleRad = spawnAng,
                        targetPos = spawnPos,
                        targetAngleRad = spawnAng
                    )
                )
            } else {
                if (remote.posX != 0.0 || remote.posY != 0.0) {
                    existing.targetPos = Offset(remote.posX.toFloat(), remote.posY.toFloat())
                    existing.targetVel = Offset(remote.velX.toFloat(), remote.velY.toFloat())
                    existing.targetAngleRad = remote.headingRad.toFloat()
                }
                existing.isDrifting = remote.drifting
                existing.lap = remote.lap.toInt().coerceAtLeast(1)
                existing.finished = remote.finished
                existing.finishTimeMs = remote.finishTimeMs
                existing.remoteProgressScore = remote.progressScore
            }
        }
    }

    override fun resize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        cam3d.viewportWidth = width.toFloat()
        cam3d.viewportHeight = height.toFloat()
        cam3d.update()
        spriteBatch.projectionMatrix.setToOrtho2D(0f, 0f, width.toFloat(), height.toFloat())
    }

    override fun render() {
        if (resetRequested) {
            resetRequested = false
            physics.dispose()
            physics = Box2dPhysicsWorld(track, totalLaps)
            initializeRaceGrid()
        }

        val rawDt = Gdx.graphics.deltaTime.coerceIn(0f, 0.05f)
        timeSeconds += rawDt
        syncRemoteRacers()

        if (!paused) {
            if (countdownTimer > 0f) {
                countdownTimer = (countdownTimer - rawDt).coerceAtLeast(0f)
            } else {
                raceElapsedMs += (rawDt * 1000f).toLong()
                accumulator += rawDt
                val fixedDt = 1f / 60f
                while (accumulator >= fixedDt) {
                    physics.stepSimulation(cars, currentInput, raceElapsedMs, fixedDt)
                    accumulator -= fixedDt
                }
            }
        }

        if (physics.impactHapticSignal != lastHapticSignal) {
            lastHapticSignal = physics.impactHapticSignal
            onHapticImpact()
        }

        val player = cars.firstOrNull { it.isPlayer }
        if (player != null) {
            val lookAhead = player.pos + player.vel * 0.22f
            val targetZ = 470f + (player.speedPx / 1100f) * 320f
            val lerp = 1f - kotlin.math.exp(-8.5f * rawDt)
            camPos.x += (lookAhead.x - camPos.x) * lerp
            camPos.y += (-lookAhead.y - camPos.y) * lerp
            camPos.z += (targetZ - camPos.z) * (5f * rawDt).coerceAtMost(1f)

            if (roomId != null && (raceElapsedMs - lastPublishMs >= 120L || (player.finished && !resultSubmitted))) {
                lastPublishMs = raceElapsedMs
                onPublishTelemetry(
                    roomId,
                    RacerState(
                        userId = currentUserId,
                        roomId = roomId,
                        driverName = driverName,
                        carId = selectedCarClass.id,
                        paintHex = "#%06X".format(0xFFFFFF and playerPaintColor.toArgbInt()),
                        posX = player.pos.x.toDouble(),
                        posY = player.pos.y.toDouble(),
                        headingRad = player.angleRad.toDouble(),
                        velX = player.vel.x.toDouble(),
                        velY = player.vel.y.toDouble(),
                        speedKmh = player.speedKmh.toLong(),
                        drifting = player.isDrifting,
                        lap = player.lap.toLong(),
                        checkpointIndex = player.nextWaypointIndex.toLong(),
                        progressScore = player.computeProgressScore(track.waypoints),
                        ready = true,
                        finished = player.finished,
                        finishTimeMs = player.finishTimeMs
                    )
                )
            }

            if (player.finished && !resultSubmitted) {
                resultSubmitted = true
                val sorted = cars.sortedByDescending { it.computeProgressScore(track.waypoints) }
                val won = sorted.firstOrNull()?.id == player.id
                val bestLap = if (player.bestLapMs > 0L) player.bestLapMs else (player.finishTimeMs / totalLaps.coerceAtLeast(1))
                onRaceFinished(
                    bestLap.coerceAtLeast(1000L),
                    player.finishTimeMs.coerceAtLeast(1000L),
                    player.totalDriftScore.toLong(),
                    won
                )
            }
        }

        // Update 3D Perspective Camera with slight GTA-style forward tilt & impact shake
        val shakeX = if (physics.cameraShake > 0.2f) sin(timeSeconds * 75f) * physics.cameraShake else 0f
        val shakeY = if (physics.cameraShake > 0.2f) cos(timeSeconds * 83f) * physics.cameraShake else 0f
        cam3d.position.set(camPos.x + shakeX, camPos.y + shakeY, camPos.z)
        cam3d.lookAt(camPos.x + shakeX, camPos.y + shakeY + 28f, 0f)
        cam3d.up.set(0f, 1f, 0f)
        cam3d.update()

        // Clear color & depth buffer
        val bg = track.ambientTint
        Gdx.gl.glViewport(0, 0, Gdx.graphics.width, Gdx.graphics.height)
        Gdx.gl.glClearColor(bg.red, bg.green, bg.blue, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)

        // 1. 2D/Ground OpenGL Pass (Water, Roads, Curbs, Skidmarks, Headlights, Particles)
        renderGroundAndEffects(player)

        // 2. Hardware Z-Buffered 3D Pass (GTA 2.5D/3D Extruded Buildings & Multi-part 3D Cars)
        render3DMeshes()

        // 3. Screen-Space Projected Driver Callsigns
        renderFloatingLabels()

        // 4. Emit HUD snapshot to Compose (~30Hz)
        if (raceElapsedMs - lastHudEmitMs >= 32L || countdownTimer > 0f || resultSubmitted) {
            lastHudEmitMs = raceElapsedMs
            emitHudSnapshot(player)
        }
    }

    private fun renderGroundAndEffects(player: CarEntity?) {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

        shapeRenderer.projectionMatrix = cam3d.combined
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)

        // Harbor Water Zones
        for (w in track.waterRects) {
            shapeRenderer.color = GdxColor(0.04f, 0.16f, 0.26f, 1f)
            shapeRenderer.rect(w.left, -w.bottom, w.width, w.height)
        }

        // Sidewalks & Curbs + Asphalt Roads
        val wps = track.waypoints
        val sidewalkW = track.roadWidth + 44f
        val curbW = track.roadWidth + 16f
        val asphalt = track.asphaltColor.toGdx()
        val curbA = track.curbColorA.toGdx()

        for (i in wps.indices) {
            val a = wps[i]
            val b = wps[(i + 1) % wps.size]
            shapeRenderer.color = GdxColor(0.20f, 0.23f, 0.30f, 1f)
            shapeRenderer.rectLine(a.x, -a.y, b.x, -b.y, sidewalkW)
            shapeRenderer.circle(a.x, -a.y, sidewalkW * 0.5f, 16)
        }
        for (i in wps.indices) {
            val a = wps[i]
            val b = wps[(i + 1) % wps.size]
            shapeRenderer.color = curbA
            shapeRenderer.rectLine(a.x, -a.y, b.x, -b.y, curbW)
            shapeRenderer.circle(a.x, -a.y, curbW * 0.5f, 16)
        }
        for (i in wps.indices) {
            val a = wps[i]
            val b = wps[(i + 1) % wps.size]
            shapeRenderer.color = asphalt
            shapeRenderer.rectLine(a.x, -a.y, b.x, -b.y, track.roadWidth)
            shapeRenderer.circle(a.x, -a.y, track.roadWidth * 0.5f, 16)
        }
        // Centerline dashes
        shapeRenderer.color = GdxColor(1f, 0.76f, 0.03f, 0.65f)
        for (i in wps.indices) {
            val a = wps[i]
            val b = wps[(i + 1) % wps.size]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / len
            val uy = dy / len
            var d = 0f
            while (d < len - 40f) {
                val p1x = a.x + ux * d
                val p1y = a.y + uy * d
                val p2x = a.x + ux * (d + 42f).coerceAtMost(len)
                val p2y = a.y + uy * (d + 42f).coerceAtMost(len)
                shapeRenderer.rectLine(p1x, -p1y, p2x, -p2y, 5f)
                d += 84f
            }
        }

        // Start/Finish Checkered Strip
        val sPos = track.startLineCenter
        val sAng = track.startDirectionAngle
        val fwd = Offset(cos(sAng), sin(sAng))
        val right = Offset(-sin(sAng), cos(sAng))
        val squares = 10
        val sqSize = track.roadWidth / squares
        for (col in 0 until squares) {
            val isWhite = col % 2 == 0
            shapeRenderer.color = if (isWhite) GdxColor(0.96f, 0.96f, 0.98f, 1f) else GdxColor(0.06f, 0.07f, 0.1f, 1f)
            val offsetAlong = -track.roadWidth * 0.5f + (col + 0.5f) * sqSize
            val cPt = sPos + right * offsetAlong
            shapeRenderer.rectLine(
                cPt.x - fwd.x * 12f, -(cPt.y - fwd.y * 12f),
                cPt.x + fwd.x * 12f, -(cPt.y + fwd.y * 12f),
                sqSize * 0.95f
            )
        }

        // Streetlamp ambient glow pools
        for (lamp in track.lamps) {
            shapeRenderer.color = lamp.glowColor.toGdx().apply { a = 0.18f }
            shapeRenderer.circle(lamp.pos.x, -lamp.pos.y, 130f, 18)
            shapeRenderer.color = lamp.glowColor.toGdx()
            shapeRenderer.circle(lamp.pos.x, -lamp.pos.y, 5f, 8)
        }

        // Persistent Rear-Tire Skidmarks
        for (mark in physics.skidMarks) {
            shapeRenderer.color = GdxColor(0.02f, 0.02f, 0.03f, mark.alpha)
            shapeRenderer.rectLine(mark.start.x, -mark.start.y, mark.end.x, -mark.end.y, 6f)
        }

        // Next Checkpoint Pulse Ring for Player
        if (player != null && !player.finished) {
            val wp = wps[player.nextWaypointIndex % wps.size]
            val pulse = 0.20f + 0.14f * sin(timeSeconds * 5.5f)
            shapeRenderer.color = GdxColor(0f, 0.9f, 1f, pulse)
            shapeRenderer.circle(wp.x, -wp.y, track.roadWidth * 0.34f, 24)
        }

        // Dynamic Headlight Cones & Brake / Nitro Glows
        for (car in cars) {
            val cf = Offset(cos(car.angleRad), sin(car.angleRad))
            val cr = Offset(-sin(car.angleRad), cos(car.angleRad))
            val nose = car.pos + cf * 24f
            val tipL = car.pos + cf * 185f - cr * 48f
            val tipR = car.pos + cf * 185f + cr * 48f
            shapeRenderer.color = GdxColor(1f, 0.95f, 0.72f, 0.18f)
            shapeRenderer.triangle(nose.x, -nose.y, tipL.x, -tipL.y, tipR.x, -tipR.y)

            if (car.isBraking || car.isDrifting) {
                val tail = car.pos - cf * 26f
                shapeRenderer.color = GdxColor(1f, 0.15f, 0.15f, 0.65f)
                shapeRenderer.circle(tail.x, -tail.y, 14f, 10)
            }
            if (car.isBoosting) {
                val ex = car.pos - cf * 32f
                shapeRenderer.color = GdxColor(0f, 0.9f, 1f, 0.85f)
                shapeRenderer.circle(ex.x, -ex.y, 11f, 10)
            }
        }

        // Smoke & Spark Particles
        for (p in physics.particles) {
            shapeRenderer.color = p.color.toGdx().apply { a = p.alpha }
            shapeRenderer.circle(p.pos.x, -p.pos.y, p.radius, 10)
        }

        shapeRenderer.end()
    }

    private fun render3DMeshes() {
        modelBatch.begin(cam3d)
        for (inst in buildingInstances) {
            modelBatch.render(inst, environment)
        }
        for (car in cars) {
            val models = carModels[car.id] ?: continue
            val deg = -car.angleRad * (180f / PI.toFloat())
            val cx = car.pos.x
            val cy = -car.pos.y

            models.chassisInstance.transform
                .idt()
                .translate(cx, cy, 8f)
                .rotate(Vector3.Z, deg)
            models.cabinInstance.transform
                .idt()
                .translate(cx, cy, 17f)
                .rotate(Vector3.Z, deg)
                .translate(-2f, 0f, 0f)
            models.spoilerInstance.transform
                .idt()
                .translate(cx, cy, 15f)
                .rotate(Vector3.Z, deg)
                .translate(-22f, 0f, 0f)

            val steerDeg = -car.steerVisualRad * (180f / PI.toFloat())
            val wheelOffsets = listOf(
                Pair(14f, 13.5f) to steerDeg,
                Pair(14f, -13.5f) to steerDeg,
                Pair(-15f, 13.5f) to 0f,
                Pair(-15f, -13.5f) to 0f
            )
            models.wheelInstances.forEachIndexed { idx, wInst ->
                val (xy, wRot) = wheelOffsets[idx]
                wInst.transform
                    .idt()
                    .translate(cx, cy, 5f)
                    .rotate(Vector3.Z, deg)
                    .translate(xy.first, xy.second, 0f)
                    .rotate(Vector3.Z, wRot)
                modelBatch.render(wInst, environment)
            }

            modelBatch.render(models.chassisInstance, environment)
            modelBatch.render(models.cabinInstance, environment)
            modelBatch.render(models.spoilerInstance, environment)
        }
        modelBatch.end()
    }

    private fun renderFloatingLabels() {
        spriteBatch.begin()
        val proj = Vector3()
        for (car in cars) {
            if (car.isPlayer) continue
            proj.set(car.pos.x, -car.pos.y, 34f)
            cam3d.project(proj)
            if (proj.z in 0f..1f) {
                font.color = GdxColor.WHITE
                font.draw(spriteBatch, car.name, proj.x - 32f, proj.y + 22f)
            }
        }
        spriteBatch.end()
    }

    private fun emitHudSnapshot(player: CarEntity?) {
        val sorted = cars.sortedByDescending { it.computeProgressScore(track.waypoints) }
        val rank = (sorted.indexOfFirst { it.isPlayer } + 1).coerceAtLeast(1)
        val dots = cars.map { c ->
            RacerRadarDot(
                xNorm = (c.pos.x / track.worldWidth).coerceIn(0f, 1f),
                yNorm = (c.pos.y / track.worldHeight).coerceIn(0f, 1f),
                isPlayer = c.isPlayer,
                color = c.paintColor
            )
        }
        val standingRows = sorted.map { c ->
            StandingRow(
                id = c.id,
                name = c.name,
                isPlayer = c.isPlayer,
                finished = c.finished,
                finishTimeMs = c.finishTimeMs
            )
        }
        onHudSnapshot(
            RaceHudSnapshot(
                countdownSeconds = kotlin.math.ceil(countdownTimer).toInt().coerceAtLeast(0),
                raceElapsedMs = raceElapsedMs,
                playerRank = rank,
                totalCars = cars.size.coerceAtLeast(1),
                playerLap = player?.lap ?: 1,
                speedKmh = player?.speedKmh ?: 0,
                nitroCharge = player?.nitroCharge ?: 1f,
                isBoosting = player?.isBoosting == true,
                isDrifting = player?.isDrifting == true,
                driftPointsCurrent = player?.driftPointsCurrent?.toInt() ?: 0,
                totalDriftScore = player?.totalDriftScore ?: 0,
                bestLapMs = player?.bestLapMs ?: 0L,
                finished = player?.finished == true,
                finishTimeMs = player?.finishTimeMs ?: 0L,
                won = sorted.firstOrNull()?.isPlayer == true,
                radarDots = dots,
                standings = standingRows
            )
        )
    }

    override fun dispose() {
        modelBatch.dispose()
        shapeRenderer.dispose()
        spriteBatch.dispose()
        font.dispose()
        disposableModels.forEach { it.dispose() }
        disposableModels.clear()
        physics.dispose()
    }

    private fun Color.toGdx(): GdxColor = GdxColor(red, green, blue, alpha)

    private fun Color.toArgbInt(): Int {
        val a = (alpha * 255).toInt().coerceIn(0, 255)
        val r = (red * 255).toInt().coerceIn(0, 255)
        val g = (green * 255).toInt().coerceIn(0, 255)
        val b = (blue * 255).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
