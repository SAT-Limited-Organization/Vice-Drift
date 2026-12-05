package com.example.game.gdx

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.Box2D
import com.badlogic.gdx.physics.box2d.Contact
import com.badlogic.gdx.physics.box2d.ContactImpulse
import com.badlogic.gdx.physics.box2d.ContactListener
import com.badlogic.gdx.physics.box2d.FixtureDef
import com.badlogic.gdx.physics.box2d.Manifold
import com.badlogic.gdx.physics.box2d.PolygonShape
import com.badlogic.gdx.physics.box2d.World
import com.example.game.CarEntity
import com.example.game.ControlInput
import com.example.game.GameParticle
import com.example.game.SkidMark
import com.example.game.TrackDefinition
import com.example.game.VehiclePhysicsEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Hardware-backed LibGDX Box2D rigid-body physics world with top-down
 * tire slip-angle dynamics, handbrake drift mechanics, nitro thrust,
 * static building/boundary colliders, and car-to-car contact impulse callbacks.
 */
class Box2dPhysicsWorld(
    val track: TrackDefinition,
    val totalLaps: Int
) {
    companion object {
        const val PPM = 18f // Pixels per meter for Box2D scale accuracy
        private const val MAX_SKIDS = 560
    }

    val world: World
    val skidMarks = ArrayDeque<SkidMark>(MAX_SKIDS)
    val particles = mutableListOf<GameParticle>()

    private val carBodies = HashMap<String, Body>()
    private val pendingCollisions = mutableListOf<Pair<Offset, Float>>()

    var cameraShake: Float = 0f
    var impactHapticSignal: Int = 0
        private set

    init {
        Box2D.init()
        world = World(Vector2(0f, 0f), true)
        buildStaticTrackGeometry()
        attachContactListener()
    }

    private fun buildStaticTrackGeometry() {
        val wM = track.worldWidth / PPM
        val hM = track.worldHeight / PPM
        val wallThickM = 2.5f

        // Perimeter boundaries
        createStaticBox(wM * 0.5f, wallThickM * 0.5f, wM * 0.5f, wallThickM * 0.5f)
        createStaticBox(wM * 0.5f, hM - wallThickM * 0.5f, wM * 0.5f, wallThickM * 0.5f)
        createStaticBox(wallThickM * 0.5f, hM * 0.5f, wallThickM * 0.5f, hM * 0.5f)
        createStaticBox(wM - wallThickM * 0.5f, hM * 0.5f, wallThickM * 0.5f, hM * 0.5f)

        // Building footprints as Box2D static colliders
        for (block in track.buildings) {
            val r = block.rect
            val cxM = r.center.x / PPM
            val cyM = r.center.y / PPM
            val hwM = (r.width * 0.5f) / PPM
            val hhM = (r.height * 0.5f) / PPM
            createStaticBox(cxM, cyM, hwM, hhM, userData = "building")
        }
    }

    private fun createStaticBox(cxM: Float, cyM: Float, halfWM: Float, halfHM: Float, userData: Any? = "wall") {
        val bodyDef = BodyDef().apply {
            type = BodyDef.BodyType.StaticBody
            position.set(cxM, cyM)
        }
        val body = world.createBody(bodyDef)
        val shape = PolygonShape().apply { setAsBox(halfWM, halfHM) }
        val fixtureDef = FixtureDef().apply {
            this.shape = shape
            friction = 0.25f
            restitution = 0.35f
        }
        body.createFixture(fixtureDef).userData = userData
        shape.dispose()
    }

    fun registerCar(car: CarEntity) {
        if (carBodies.containsKey(car.id)) return
        val bodyDef = BodyDef().apply {
            type = if (car.isRemoteHuman) BodyDef.BodyType.KinematicBody else BodyDef.BodyType.DynamicBody
            position.set(car.pos.x / PPM, car.pos.y / PPM)
            angle = car.angleRad
            linearDamping = 0.35f
            angularDamping = 2.6f
            bullet = true
        }
        val body = world.createBody(bodyDef)
        val shape = PolygonShape().apply {
            // 50x26 px chassis in meters
            setAsBox(25f / PPM, 13f / PPM)
        }
        val fixtureDef = FixtureDef().apply {
            this.shape = shape
            density = 1.6f
            friction = 0.18f
            restitution = 0.42f
        }
        body.createFixture(fixtureDef).userData = car.id
        shape.dispose()
        carBodies[car.id] = body
    }

    private fun attachContactListener() {
        world.setContactListener(object : ContactListener {
            override fun beginContact(contact: Contact?) = Unit
            override fun endContact(contact: Contact?) = Unit
            override fun preSolve(contact: Contact?, oldManifold: Manifold?) = Unit

            override fun postSolve(contact: Contact?, impulse: ContactImpulse?) {
                if (contact == null || impulse == null) return
                val maxNormal = impulse.normalImpulses.maxOrNull() ?: 0f
                if (maxNormal > 8f) {
                    val wm = contact.worldManifold
                    val pt = wm.points.firstOrNull() ?: return
                    val worldPx = Offset(pt.x * PPM, pt.y * PPM)
                    synchronized(pendingCollisions) {
                        pendingCollisions.add(worldPx to maxNormal)
                    }
                }
            }
        })
    }

    fun stepSimulation(
        cars: List<CarEntity>,
        playerInput: ControlInput,
        raceElapsedMs: Long,
        dt: Float
    ) {
        cameraShake = (cameraShake - dt * 28f).coerceAtLeast(0f)

        for (i in cars.indices) {
            val car = cars[i]
            val body = carBodies[car.id] ?: continue

            if (car.isRemoteHuman) {
                stepRemoteKinematicBody(car, body, dt)
                emitCarEffects(car)
                continue
            }

            val input = when {
                car.finished -> ControlInput(brakeReverse = 0.45f)
                car.isPlayer -> playerInput
                else -> computeAiInput(car, i)
            }

            applyVehicleDynamics(car, body, input, dt)
        }

        // Step Box2D physics solver
        world.step(dt, 6, 2)

        // Read resolved Box2D transforms back to CarEntity & update race progress
        for (car in cars) {
            val body = carBodies[car.id] ?: continue
            if (!car.isRemoteHuman) {
                val p = body.position
                val v = body.linearVelocity
                car.pos = Offset(p.x * PPM, p.y * PPM)
                car.vel = Offset(v.x * PPM, v.y * PPM)
                car.angleRad = VehiclePhysicsEngine.normalizeAngle(body.angle)
                car.angularVel = body.angularVelocity
                updateWaypointsAndLaps(car, raceElapsedMs)
                emitCarEffects(car)
            }
        }

        // Flush Box2D impact sparks & shake
        val collisionsSnapshot: List<Pair<Offset, Float>>
        synchronized(pendingCollisions) {
            collisionsSnapshot = pendingCollisions.toList()
            pendingCollisions.clear()
        }
        val player = cars.firstOrNull { it.isPlayer }
        for ((pt, impulse) in collisionsSnapshot) {
            spawnImpactSparks(pt, impulse * 4.5f)
            if (player != null && hypot(pt.x - player.pos.x, pt.y - player.pos.y) < 95f) {
                cameraShake = (impulse * 0.16f).coerceIn(3f, 16f)
                impactHapticSignal++
            }
        }

        // Update particles
        val iterator = particles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.life -= dt
            if (p.life <= 0f) {
                iterator.remove()
            } else {
                p.pos += p.vel * dt
                p.vel *= (1f - 2.4f * dt).coerceAtLeast(0.1f)
                p.radius += dt * 16f
                p.alpha = (p.life / p.maxLife).coerceIn(0f, 1f) * 0.62f
            }
        }
    }

    private fun stepRemoteKinematicBody(car: CarEntity, body: Body, dt: Float) {
        car.targetPos += car.targetVel * dt
        val blend = (1f - kotlin.math.exp(-12f * dt)).coerceIn(0.05f, 1f)
        car.pos = Offset(
            car.pos.x + (car.targetPos.x - car.pos.x) * blend,
            car.pos.y + (car.targetPos.y - car.pos.y) * blend
        )
        car.vel = Offset(
            car.vel.x + (car.targetVel.x - car.vel.x) * blend,
            car.vel.y + (car.targetVel.y - car.vel.y) * blend
        )
        val angleDiff = VehiclePhysicsEngine.normalizeAngle(car.targetAngleRad - car.angleRad)
        car.angleRad = VehiclePhysicsEngine.normalizeAngle(car.angleRad + angleDiff * blend)
        body.setTransform(car.pos.x / PPM, car.pos.y / PPM, car.angleRad)
        body.setLinearVelocity(car.vel.x / PPM, car.vel.y / PPM)
    }

    private fun applyVehicleDynamics(car: CarEntity, body: Body, input: ControlInput, dt: Float) {
        val spec = car.carClass
        val mass = body.mass

        val angle = body.angle
        val fwd = Vector2(cos(angle), sin(angle))
        val right = Vector2(-sin(angle), cos(angle))

        val worldPos = Offset(body.position.x * PPM, body.position.y * PPM)
        val roadDist = track.distanceToRoadCenterline(worldPos)
        val offRoad = roadDist > track.roadWidth * 0.52f
        val surfaceGrip = if (offRoad) 0.68f else 1.0f
        val surfaceDrag = if (offRoad) 2.3f else 1.0f

        val vel = body.linearVelocity
        val vForwardM = vel.dot(fwd)
        val vLateralM = vel.dot(right)
        val vForwardPx = vForwardM * PPM
        val vLateralPx = vLateralM * PPM

        // Nitrous boost management
        val canBoost = input.nitro && car.nitroCharge > 0.03f && input.throttle > 0.1f
        car.isBoosting = canBoost
        if (canBoost) {
            car.nitroCharge = (car.nitroCharge - dt * 0.28f).coerceAtLeast(0f)
        } else {
            val recharge = if (car.isDrifting) 0.14f else 0.045f
            car.nitroCharge = (car.nitroCharge + dt * recharge).coerceAtMost(1f)
        }

        val maxSpeedM = (spec.maxSpeedPx / PPM) *
            (if (canBoost) spec.nitroBoostMultiplier else 1f) *
            (if (offRoad) 0.72f else 1f)
        val accelM = (spec.accelPx / PPM) * (if (canBoost) 1.55f else 1f)

        // Drive & Brake forces
        car.isBraking = false
        var driveForce = 0f
        if (input.throttle > 0f && vForwardM < maxSpeedM) {
            val speedRatio = (abs(vForwardM) / maxSpeedM).coerceIn(0f, 1.15f)
            val torqueCurve = (1.18f - 0.55f * speedRatio).coerceAtLeast(0.18f)
            driveForce += input.throttle * accelM * torqueCurve * mass
        }
        if (input.brakeReverse > 0f) {
            if (vForwardPx > 35f) {
                car.isBraking = true
                driveForce -= input.brakeReverse * accelM * 1.48f * mass
            } else if (vForwardM > -maxSpeedM * 0.36f) {
                driveForce -= input.brakeReverse * accelM * 0.60f * mass
            }
        }
        if (input.handbrake) {
            car.isBraking = true
            driveForce -= vForwardM * 0.9f * mass
        }

        // Aerodynamic & surface drag
        val dragForce = -vForwardM * (0.38f + 0.012f * abs(vForwardM)) * surfaceDrag * mass
        body.applyForceToCenter(
            fwd.x * (driveForce + dragForce),
            fwd.y * (driveForce + dragForce),
            true
        )

        // Pacejka-inspired lateral tire grip impulse (cancels lateral slip)
        val gripRate = if (input.handbrake) {
            spec.lateralGrip * 0.22f * surfaceGrip
        } else {
            spec.lateralGrip * surfaceGrip
        }
        val lateralCancelFactor = (1f - kotlin.math.exp(-gripRate * dt)).coerceIn(0f, 1f)
        val impulseMag = -vLateralM * mass * lateralCancelFactor
        body.applyLinearImpulse(
            right.x * impulseMag,
            right.y * impulseMag,
            body.worldCenter.x,
            body.worldCenter.y,
            true
        )

        // Speed-sensitive Ackermann steering
        val speedNorm = (abs(vForwardPx) / 260f).coerceIn(0f, 1f)
        val highSpeedDamp = (1f - abs(vForwardPx) / (spec.maxSpeedPx * 2.2f)).coerceIn(0.45f, 1f)
        val reverseSign = if (vForwardPx >= -10f) 1f else -1f
        val driftTurnBonus = if (input.handbrake) 1.32f else 1f

        val targetSteer = input.steer * 0.52f
        car.steerVisualRad += (targetSteer - car.steerVisualRad) * (12f * dt).coerceAtMost(1f)

        val desiredAngularVel = input.steer * spec.handlingRate * speedNorm * highSpeedDamp * reverseSign * driftTurnBonus
        val angularImpulse = body.inertia * (desiredAngularVel - body.angularVelocity) * (12f * dt).coerceAtMost(1f)
        body.applyAngularImpulse(angularImpulse, true)

        // Drift detection & combo scoring
        val driftingNow = (abs(vLateralPx) > 85f || (input.handbrake && abs(vForwardPx) > 160f)) && abs(vForwardPx) > 115f
        if (driftingNow && !car.isDrifting) {
            car.driftPointsCurrent = 0f
        }
        if (driftingNow) {
            val driftGain = (abs(vLateralPx) * 0.14f + abs(vForwardPx) * 0.03f) * dt * 2.4f
            car.driftPointsCurrent += driftGain
        } else if (car.isDrifting && car.driftPointsCurrent >= 10f) {
            car.totalDriftScore += car.driftPointsCurrent.toInt()
            car.driftPointsCurrent = 0f
        } else if (!driftingNow) {
            car.driftPointsCurrent = 0f
        }
        car.isDrifting = driftingNow
    }

    private fun updateWaypointsAndLaps(car: CarEntity, raceElapsedMs: Long) {
        if (car.finished) return
        val wps = track.waypoints
        val targetWp = wps[car.nextWaypointIndex % wps.size]
        val dist = hypot(car.pos.x - targetWp.x, car.pos.y - targetWp.y)
        val gateRadius = track.roadWidth * 0.72f
        if (dist <= gateRadius) {
            val clearedStartLine = (car.nextWaypointIndex % wps.size == 0)
            car.nextWaypointIndex = (car.nextWaypointIndex + 1) % wps.size
            car.checkpointsClearedInLap++

            if (clearedStartLine && car.checkpointsClearedInLap >= wps.size / 2) {
                val lapDuration = (raceElapsedMs - car.currentLapStartMs).coerceAtLeast(1000L)
                car.lastLapMs = lapDuration
                if (car.bestLapMs == 0L || lapDuration < car.bestLapMs) {
                    car.bestLapMs = lapDuration
                }
                car.currentLapStartMs = raceElapsedMs
                car.checkpointsClearedInLap = 0

                if (car.lap >= totalLaps) {
                    car.finished = true
                    car.finishTimeMs = raceElapsedMs.coerceAtLeast(1000L)
                    if (car.driftPointsCurrent >= 10f) {
                        car.totalDriftScore += car.driftPointsCurrent.toInt()
                        car.driftPointsCurrent = 0f
                    }
                } else {
                    car.lap++
                }
            }
        }
    }

    private fun emitCarEffects(car: CarEntity) {
        val fwd = Offset(cos(car.angleRad), sin(car.angleRad))
        val right = Offset(-sin(car.angleRad), cos(car.angleRad))
        val rearLeft = car.pos - fwd * 18f - right * 11f
        val rearRight = car.pos - fwd * 18f + right * 11f

        if (car.isDrifting) {
            car.lastRearLeftPos?.let { prev ->
                if (hypot(rearLeft.x - prev.x, rearLeft.y - prev.y) < 60f) {
                    addSkidMark(SkidMark(prev, rearLeft, 0.56f))
                }
            }
            car.lastRearRightPos?.let { prev ->
                if (hypot(rearRight.x - prev.x, rearRight.y - prev.y) < 60f) {
                    addSkidMark(SkidMark(prev, rearRight, 0.56f))
                }
            }
            if (particles.size < 180) {
                val smokeVel = Offset(-car.vel.x * 0.15f, -car.vel.y * 0.15f)
                particles.add(
                    GameParticle(
                        pos = if ((particles.size % 2) == 0) rearLeft else rearRight,
                        vel = smokeVel,
                        radius = 7f,
                        alpha = 0.45f,
                        life = 0.42f,
                        maxLife = 0.42f,
                        color = Color(0xFFD5DCE8)
                    )
                )
            }
        }
        car.lastRearLeftPos = rearLeft
        car.lastRearRightPos = rearRight

        if (car.isBoosting && particles.size < 180) {
            val exhaust = car.pos - fwd * 25f
            particles.add(
                GameParticle(
                    pos = exhaust,
                    vel = -fwd * 150f,
                    radius = 6f,
                    alpha = 0.72f,
                    life = 0.18f,
                    maxLife = 0.18f,
                    color = if ((particles.size % 2) == 0) Color(0xFF00E5FF) else Color(0xFFFFB800)
                )
            )
        }
    }

    private fun spawnImpactSparks(origin: Offset, impactSpeed: Float) {
        val count = ((impactSpeed / 55f).toInt()).coerceIn(4, 14)
        repeat(count) { idx ->
            if (particles.size < 200) {
                val a = (idx.toFloat() / count) * (2f * PI.toFloat())
                val spd = 120f + (idx % 3) * 75f
                particles.add(
                    GameParticle(
                        pos = origin,
                        vel = Offset(cos(a) * spd, sin(a) * spd),
                        radius = 3.5f,
                        alpha = 0.9f,
                        life = 0.25f,
                        maxLife = 0.25f,
                        color = if (idx % 2 == 0) Color(0xFFFFB800) else Color(0xFFFF4D2E)
                    )
                )
            }
        }
    }

    private fun addSkidMark(mark: SkidMark) {
        if (skidMarks.size >= MAX_SKIDS) {
            skidMarks.removeFirst()
        }
        skidMarks.addLast(mark)
    }

    private fun computeAiInput(car: CarEntity, aiIndex: Int): ControlInput {
        val wps = track.waypoints
        val lookAheadIdx = (car.nextWaypointIndex + 1) % wps.size
        val currWp = wps[car.nextWaypointIndex % wps.size]
        val nextWp = wps[lookAheadIdx]

        val laneOffset = ((aiIndex % 3) - 1) * 44f
        val segDx = nextWp.x - currWp.x
        val segDy = nextWp.y - currWp.y
        val segLen = hypot(segDx, segDy).coerceAtLeast(1f)
        val lanePoint = Offset(
            currWp.x + (-segDy / segLen) * laneOffset,
            currWp.y + (segDx / segLen) * laneOffset
        )

        val desiredAngle = atan2(lanePoint.y - car.pos.y, lanePoint.x - car.pos.x)
        val angleError = VehiclePhysicsEngine.normalizeAngle(desiredAngle - car.angleRad)
        val steer = (angleError * 1.9f).coerceIn(-1f, 1f)

        val nextSegAngle = atan2(nextWp.y - currWp.y, nextWp.x - currWp.x)
        val turnSharpness = abs(VehiclePhysicsEngine.normalizeAngle(nextSegAngle - car.angleRad))
        val targetCornerSpeed = if (turnSharpness > 0.75f) 460f else 880f

        val shouldBrake = car.speedPx > targetCornerSpeed && abs(angleError) > 0.45f
        val shouldDrift = car.speedPx > 520f && abs(angleError) > 0.72f
        val shouldBoost = !shouldBrake && abs(angleError) < 0.18f && car.nitroCharge > 0.65f

        return ControlInput(
            throttle = if (shouldBrake) 0.25f else 0.96f,
            brakeReverse = if (shouldBrake) 0.6f else 0f,
            steer = steer,
            handbrake = shouldDrift,
            nitro = shouldBoost
        )
    }

    fun dispose() {
        world.dispose()
    }
}
