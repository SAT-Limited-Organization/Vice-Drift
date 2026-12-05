package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import com.example.data.CarClass
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

data class ControlInput(
    val throttle: Float = 0f,     // 0..1
    val brakeReverse: Float = 0f, // 0..1
    val steer: Float = 0f,        // -1 (left) .. +1 (right)
    val handbrake: Boolean = false,
    val nitro: Boolean = false
)

data class SkidMark(
    val start: Offset,
    val end: Offset,
    val alpha: Float
)

data class GameParticle(
    var pos: Offset,
    var vel: Offset,
    var radius: Float,
    var alpha: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color
)

data class CarEntity(
    val id: String,
    val name: String,
    val carClass: CarClass,
    val paintColor: Color,
    val isPlayer: Boolean,
    val isRemoteHuman: Boolean = false,
    var pos: Offset,
    var vel: Offset = Offset.Zero,
    var angleRad: Float,
    var angularVel: Float = 0f,
    var steerVisualRad: Float = 0f,
    var nitroCharge: Float = 1.0f, // 0..1
    var isBoosting: Boolean = false,
    var isDrifting: Boolean = false,
    var isBraking: Boolean = false,
    var driftPointsCurrent: Float = 0f,
    var totalDriftScore: Int = 0,
    var lap: Int = 1,
    var nextWaypointIndex: Int = 1,
    var checkpointsClearedInLap: Int = 0,
    var finished: Boolean = false,
    var finishTimeMs: Long = 0L,
    var currentLapStartMs: Long = 0L,
    var bestLapMs: Long = 0L,
    var lastLapMs: Long = 0L,
    var lastRearLeftPos: Offset? = null,
    var lastRearRightPos: Offset? = null,
    // Dead-reckoning target for remote multiplayer cars
    var targetPos: Offset = pos,
    var targetVel: Offset = Offset.Zero,
    var targetAngleRad: Float = angleRad,
    var remoteProgressScore: Double = 0.0
) {
    val speedPx: Float get() = hypot(vel.x, vel.y)
    val speedKmh: Int get() = (speedPx * 0.24f).toInt().coerceIn(0, 399)

    fun computeProgressScore(waypoints: List<Offset>): Double {
        if (isRemoteHuman && remoteProgressScore > 0.0) return remoteProgressScore
        if (finished) return 100_000.0 - finishTimeMs.toDouble() / 1000.0
        val wp = waypoints[nextWaypointIndex % waypoints.size]
        val distToNext = hypot(pos.x - wp.x, pos.y - wp.y).toDouble()
        return lap * 10000.0 + checkpointsClearedInLap * 400.0 - distToNext * 0.05
    }
}

class VehiclePhysicsEngine(
    val track: TrackDefinition,
    val totalLaps: Int
) {
    val skidMarks = ArrayDeque<SkidMark>(MAX_SKIDS)
    val particles = mutableListOf<GameParticle>()
    var cameraShake: Float = 0f
    var impactHapticSignal: Int = 0
        private set

    fun stepSimulation(
        cars: List<CarEntity>,
        playerInput: ControlInput,
        raceElapsedMs: Long,
        dt: Float
    ) {
        cameraShake = (cameraShake - dt * 28f).coerceAtLeast(0f)

        for (i in cars.indices) {
            val car = cars[i]
            if (car.isRemoteHuman) {
                stepRemoteDeadReckoning(car, dt)
                emitCarEffects(car, dt)
                continue
            }

            val input = when {
                car.finished -> ControlInput(brakeReverse = 0.5f)
                car.isPlayer -> playerInput
                else -> computeAiInput(car, track, i)
            }

            stepSingleCarPhysics(car, input, dt)
            resolveWorldBoundsAndBuildings(car)
            updateWaypointsAndLaps(car, raceElapsedMs)
            emitCarEffects(car, dt)
        }

        // Car-to-car elastic collisions
        for (i in 0 until cars.size) {
            for (j in i + 1 until cars.size) {
                resolveCarCollision(cars[i], cars[j])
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
                p.vel *= (1f - 2.5f * dt).coerceAtLeast(0.1f)
                p.radius += dt * 16f
                p.alpha = (p.life / p.maxLife).coerceIn(0f, 1f) * 0.55f
            }
        }
    }

    private fun stepRemoteDeadReckoning(car: CarEntity, dt: Float) {
        // Advance target smoothly using its latest network velocity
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
        val angleDiff = normalizeAngle(car.targetAngleRad - car.angleRad)
        car.angleRad = normalizeAngle(car.angleRad + angleDiff * blend)
    }

    private fun stepSingleCarPhysics(car: CarEntity, input: ControlInput, dt: Float) {
        val spec = car.carClass
        val fwd = Offset(cos(car.angleRad), sin(car.angleRad))
        val right = Offset(-sin(car.angleRad), cos(car.angleRad))

        var vForward = car.vel.x * fwd.x + car.vel.y * fwd.y
        var vLateral = car.vel.x * right.x + car.vel.y * right.y

        // Surface grip check (road vs off-road shoulder)
        val roadDist = track.distanceToRoadCenterline(car.pos)
        val offRoad = roadDist > track.roadWidth * 0.52f
        val surfaceGripMultiplier = if (offRoad) 0.70f else 1.0f
        val surfaceDragMultiplier = if (offRoad) 2.2f else 1.0f

        // Nitro boost logic
        val canBoost = input.nitro && car.nitroCharge > 0.03f && input.throttle > 0.1f
        car.isBoosting = canBoost
        if (canBoost) {
            car.nitroCharge = (car.nitroCharge - dt * 0.28f).coerceAtLeast(0f)
        } else {
            val recharge = if (car.isDrifting) 0.14f else 0.045f
            car.nitroCharge = (car.nitroCharge + dt * recharge).coerceAtMost(1f)
        }

        val maxSpeed = spec.maxSpeedPx * (if (canBoost) spec.nitroBoostMultiplier else 1f) * (if (offRoad) 0.72f else 1f)
        val engineAccel = spec.accelPx * (if (canBoost) 1.55f else 1f)

        // Longitudinal forces
        car.isBraking = false
        if (input.throttle > 0f) {
            // Torque curve drops slightly near top speed
            val speedRatio = (abs(vForward) / maxSpeed).coerceIn(0f, 1.2f)
            val torqueScale = (1.15f - 0.55f * speedRatio).coerceAtLeast(0.18f)
            vForward += input.throttle * engineAccel * torqueScale * dt
        }
        if (input.brakeReverse > 0f) {
            if (vForward > 35f) {
                car.isBraking = true
                vForward -= input.brakeReverse * spec.accelPx * 1.45f * dt
            } else {
                vForward -= input.brakeReverse * spec.accelPx * 0.58f * dt
            }
        }
        if (input.handbrake) {
            car.isBraking = true
            vForward *= (1f - 0.85f * dt).coerceAtLeast(0.5f)
        }

        // Aerodynamic drag + rolling resistance
        val rollingDrag = 0.42f * surfaceDragMultiplier
        val aeroDrag = 0.00058f * abs(vForward) * surfaceDragMultiplier
        vForward -= vForward * (rollingDrag + aeroDrag) * dt
        vForward = vForward.coerceIn(-spec.maxSpeedPx * 0.36f, maxSpeed * 1.05f)

        // Steering physics (speed-sensitive Ackermann curve)
        val speedNorm = (abs(vForward) / 280f).coerceIn(0f, 1f)
        val highSpeedDamp = (1f - (abs(vForward) / (spec.maxSpeedPx * 2.2f))).coerceIn(0.45f, 1f)
        val reverseFlip = if (vForward >= -10f) 1f else -1f
        val driftTurnBonus = if (input.handbrake) 1.32f else 1f
        val targetSteer = input.steer * 0.52f
        car.steerVisualRad += (targetSteer - car.steerVisualRad) * (12f * dt).coerceAtMost(1f)

        val targetYawRate = input.steer * spec.handlingRate * speedNorm * highSpeedDamp * reverseFlip * driftTurnBonus
        car.angularVel += (targetYawRate - car.angularVel) * (14f * dt).coerceAtMost(1f)
        car.angleRad = normalizeAngle(car.angleRad + car.angularVel * dt)

        // Tire lateral grip & drift slip dynamics
        val effectiveGrip = if (input.handbrake) {
            spec.lateralGrip * 0.24f * surfaceGripMultiplier
        } else {
            spec.lateralGrip * surfaceGripMultiplier
        }
        val lateralDecay = kotlin.math.exp(-effectiveGrip * dt)
        vLateral *= lateralDecay

        // When drifting under throttle, convert a fraction of slip into forward slide momentum
        val slipAngleSpeed = abs(vLateral)
        val driftingNow = (slipAngleSpeed > 88f || (input.handbrake && abs(vForward) > 160f)) && abs(vForward) > 120f
        if (driftingNow && !car.isDrifting) {
            car.driftPointsCurrent = 0f
        }
        if (driftingNow) {
            val driftGain = (slipAngleSpeed * 0.14f + abs(vForward) * 0.03f) * dt * 2.4f
            car.driftPointsCurrent += driftGain
        } else if (car.isDrifting && car.driftPointsCurrent >= 10f) {
            car.totalDriftScore += car.driftPointsCurrent.toInt()
            car.driftPointsCurrent = 0f
        } else if (!driftingNow) {
            car.driftPointsCurrent = 0f
        }
        car.isDrifting = driftingNow

        // Reconstruct world velocity using updated heading
        val newFwd = Offset(cos(car.angleRad), sin(car.angleRad))
        val newRight = Offset(-sin(car.angleRad), cos(car.angleRad))
        car.vel = Offset(
            newFwd.x * vForward + newRight.x * vLateral,
            newFwd.y * vForward + newRight.y * vLateral
        )
        car.pos += car.vel * dt
    }

    private fun resolveWorldBoundsAndBuildings(car: CarEntity) {
        val carRadius = 24f
        val margin = 56f

        // Keep inside world perimeter
        var hit = false
        var hitSpeed = 0f
        if (car.pos.x < margin) {
            hitSpeed = maxOf(hitSpeed, abs(car.vel.x))
            car.pos = car.pos.copy(x = margin)
            car.vel = car.vel.copy(x = abs(car.vel.x) * 0.45f)
            hit = true
        } else if (car.pos.x > track.worldWidth - margin) {
            hitSpeed = maxOf(hitSpeed, abs(car.vel.x))
            car.pos = car.pos.copy(x = track.worldWidth - margin)
            car.vel = car.vel.copy(x = -abs(car.vel.x) * 0.45f)
            hit = true
        }
        if (car.pos.y < margin) {
            hitSpeed = maxOf(hitSpeed, abs(car.vel.y))
            car.pos = car.pos.copy(y = margin)
            car.vel = car.vel.copy(y = abs(car.vel.y) * 0.45f)
            hit = true
        } else if (car.pos.y > track.worldHeight - margin) {
            hitSpeed = maxOf(hitSpeed, abs(car.vel.y))
            car.pos = car.pos.copy(y = track.worldHeight - margin)
            car.vel = car.vel.copy(y = -abs(car.vel.y) * 0.45f)
            hit = true
        }

        // Building footprint circle-vs-AABB impulse collisions
        for (block in track.buildings) {
            val r = block.rect
            val closestX = car.pos.x.coerceIn(r.left, r.right)
            val closestY = car.pos.y.coerceIn(r.top, r.bottom)
            val dx = car.pos.x - closestX
            val dy = car.pos.y - closestY
            val distSq = dx * dx + dy * dy
            if (distSq < carRadius * carRadius) {
                val dist = kotlin.math.sqrt(distSq).coerceAtLeast(0.001f)
                val nx = dx / dist
                val ny = dy / dist
                val overlap = carRadius - dist
                car.pos = Offset(car.pos.x + nx * overlap, car.pos.y + ny * overlap)

                val vn = car.vel.x * nx + car.vel.y * ny
                if (vn < 0f) {
                    hitSpeed = maxOf(hitSpeed, -vn)
                    val restitution = 0.42f
                    car.vel = Offset(
                        (car.vel.x - (1f + restitution) * vn * nx) * 0.86f,
                        (car.vel.y - (1f + restitution) * vn * ny) * 0.86f
                    )
                    car.angularVel += (nx * car.vel.y - ny * car.vel.x) * 0.0012f
                    hit = true
                }
            }
        }

        if (hit && hitSpeed > 130f) {
            spawnImpactSparks(car.pos, hitSpeed)
            if (car.isPlayer) {
                cameraShake = (hitSpeed / 45f).coerceIn(3f, 16f)
                impactHapticSignal++
            }
        }
    }

    private fun resolveCarCollision(a: CarEntity, b: CarEntity) {
        val minDist = 42f
        val dx = b.pos.x - a.pos.x
        val dy = b.pos.y - a.pos.y
        val dist = hypot(dx, dy)
        if (dist in 0.01f..minDist) {
            val nx = dx / dist
            val ny = dy / dist
            val overlap = (minDist - dist) * 0.5f
            if (!a.isRemoteHuman) a.pos = Offset(a.pos.x - nx * overlap, a.pos.y - ny * overlap)
            if (!b.isRemoteHuman) b.pos = Offset(b.pos.x + nx * overlap, b.pos.y + ny * overlap)

            val rvx = b.vel.x - a.vel.x
            val rvy = b.vel.y - a.vel.y
            val velAlongNormal = rvx * nx + rvy * ny
            if (velAlongNormal < 0f) {
                val j = -(1f + 0.55f) * velAlongNormal * 0.5f
                if (!a.isRemoteHuman) a.vel = Offset(a.vel.x - j * nx, a.vel.y - j * ny)
                if (!b.isRemoteHuman) b.vel = Offset(b.vel.x + j * nx, b.vel.y + j * ny)
                if (abs(velAlongNormal) > 120f) {
                    val mid = Offset((a.pos.x + b.pos.x) * 0.5f, (a.pos.y + b.pos.y) * 0.5f)
                    spawnImpactSparks(mid, abs(velAlongNormal))
                    if (a.isPlayer || b.isPlayer) {
                        cameraShake = (abs(velAlongNormal) / 55f).coerceIn(2f, 12f)
                        impactHapticSignal++
                    }
                }
            }
        }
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

    private fun emitCarEffects(car: CarEntity, dt: Float) {
        val fwd = Offset(cos(car.angleRad), sin(car.angleRad))
        val right = Offset(-sin(car.angleRad), cos(car.angleRad))
        val rearLeft = car.pos - fwd * 18f - right * 11f
        val rearRight = car.pos - fwd * 18f + right * 11f

        if (car.isDrifting) {
            car.lastRearLeftPos?.let { prev ->
                if (hypot(rearLeft.x - prev.x, rearLeft.y - prev.y) < 60f) {
                    addSkidMark(SkidMark(prev, rearLeft, 0.52f))
                }
            }
            car.lastRearRightPos?.let { prev ->
                if (hypot(rearRight.x - prev.x, rearRight.y - prev.y) < 60f) {
                    addSkidMark(SkidMark(prev, rearRight, 0.52f))
                }
            }
            if (particles.size < 180) {
                val smokeVel = Offset(-car.vel.x * 0.15f, -car.vel.y * 0.15f)
                particles.add(
                    GameParticle(
                        pos = if ((particles.size % 2) == 0) rearLeft else rearRight,
                        vel = smokeVel,
                        radius = 7f,
                        alpha = 0.42f,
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
                    vel = -fwd * 140f,
                    radius = 6f,
                    alpha = 0.7f,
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

    private fun computeAiInput(car: CarEntity, track: TrackDefinition, aiIndex: Int): ControlInput {
        val wps = track.waypoints
        val lookAheadIdx = (car.nextWaypointIndex + 1) % wps.size
        val currWp = wps[car.nextWaypointIndex % wps.size]
        val nextWp = wps[lookAheadIdx]

        // Racing lane offset per AI so they fan out naturally instead of single-file
        val laneOffset = ((aiIndex % 3) - 1) * 44f
        val segDx = nextWp.x - currWp.x
        val segDy = nextWp.y - currWp.y
        val segLen = hypot(segDx, segDy).coerceAtLeast(1f)
        val lanePoint = Offset(
            currWp.x + (-segDy / segLen) * laneOffset,
            currWp.y + (segDx / segLen) * laneOffset
        )

        val desiredAngle = atan2(lanePoint.y - car.pos.y, lanePoint.x - car.pos.x)
        val angleError = normalizeAngle(desiredAngle - car.angleRad)
        val steer = (angleError * 1.9f).coerceIn(-1f, 1f)

        // Check corner sharpness ahead to modulate speed realistically
        val nextSegAngle = atan2(nextWp.y - currWp.y, nextWp.x - currWp.x)
        val turnSharpness = abs(normalizeAngle(nextSegAngle - car.angleRad))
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

    companion object {
        private const val MAX_SKIDS = 520

        fun normalizeAngle(a: Float): Float {
            var res = a
            while (res > PI) res -= (2f * PI.toFloat())
            while (res < -PI) res += (2f * PI.toFloat())
            return res
        }
    }
}
