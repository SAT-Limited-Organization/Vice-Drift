package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.data.CarClass
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun GtaTopDownCanvas(
    track: TrackDefinition,
    cars: List<CarEntity>,
    playerCar: CarEntity?,
    skidMarks: ArrayDeque<SkidMark>,
    particles: List<GameParticle>,
    cameraPos: Offset,
    cameraZoom: Float,
    cameraShake: Float,
    timeSeconds: Float,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, android.graphics.Color.BLACK)
        }
    }
    val neonTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val shakeX = if (cameraShake > 0.2f) sin(timeSeconds * 75f) * cameraShake else 0f
        val shakeY = if (cameraShake > 0.2f) cos(timeSeconds * 83f) * cameraShake else 0f
        val effectiveCam = Offset(cameraPos.x + shakeX, cameraPos.y + shakeY)

        // Base city block concrete background
        drawRect(color = track.ambientTint)

        val halfW = size.width * 0.5f
        val halfH = size.height * 0.5f

        withTransform({
            translate(left = halfW, top = halfH)
            scale(scaleX = cameraZoom, scaleY = cameraZoom, pivot = Offset.Zero)
            translate(left = -effectiveCam.x, top = -effectiveCam.y)
        }) {
            // 1. Harbor Water (on Vice Harbor)
            drawWaterZones(track, timeSeconds)

            // 2. City Grid Sidewalks & Road Surfaces
            drawRoadNetwork(track)

            // 3. Streetlamp Ambient Pools
            drawStreetLampPools(track)

            // 4. Persistent Rear-Tire Skidmarks
            for (mark in skidMarks) {
                drawLine(
                    color = Color(0xFF07080B).copy(alpha = mark.alpha),
                    start = mark.start,
                    end = mark.end,
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }

            // 5. Next Checkpoint Indicator Ring for Player
            if (playerCar != null && !playerCar.finished) {
                val targetWp = track.waypoints[playerCar.nextWaypointIndex % track.waypoints.size]
                val pulse = 0.55f + 0.35f * sin(timeSeconds * 5.5f)
                drawCircle(
                    color = Color(0xFF00E5FF).copy(alpha = pulse * 0.32f),
                    radius = track.roadWidth * 0.44f,
                    center = targetWp,
                    style = Stroke(width = 6f)
                )
                drawCircle(
                    color = Color(0xFF00E5FF).copy(alpha = pulse * 0.10f),
                    radius = track.roadWidth * 0.36f,
                    center = targetWp
                )
            }

            // 6. Dynamic Headlight Cones (under cars, over asphalt)
            for (car in cars) {
                drawHeadlightBeams(car)
            }

            // 7. Cars
            for (car in cars) {
                drawTopDownCar(car)
            }

            // 8. Smoke & Spark Particles
            for (p in particles) {
                drawCircle(
                    color = p.color.copy(alpha = p.alpha),
                    radius = p.radius,
                    center = p.pos
                )
            }

            // 9. Palm Trees & Foliage Canopies
            for (tree in track.trees) {
                drawPalmTree(tree, effectiveCam)
            }

            // 10. Classic Original GTA 2.5D Perspective-Extruded Buildings (sorted back-to-front)
            draw25DBuildings(track.buildings, effectiveCam, size, cameraZoom, neonTextPaint)

            // 11. Floating Driver Callsigns above Cars
            for (car in cars) {
                if (!car.isPlayer) {
                    drawContext.canvas.nativeCanvas.drawText(
                        car.name,
                        car.pos.x,
                        car.pos.y - 36f,
                        labelPaint
                    )
                }
            }
        }

        // 12. Offscreen Rival Directional Arrows
        if (playerCar != null) {
            drawOffscreenRivalIndicators(cars, playerCar, effectiveCam, cameraZoom)
        }
    }
}

private fun DrawScope.drawWaterZones(track: TrackDefinition, timeSeconds: Float) {
    for (w in track.waterRects) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF092338), Color(0xFF0D3554)),
                startY = w.top,
                endY = w.bottom
            ),
            topLeft = w.topLeft,
            size = w.size
        )
        // Animated specular water ripples
        var y = w.top + 40f
        var row = 0
        while (y < w.bottom - 20f) {
            var x = w.left + 40f + (row % 2) * 80f
            while (x < w.right - 60f) {
                val wave = sin(timeSeconds * 2.2f + x * 0.01f + y * 0.015f) * 14f
                drawLine(
                    color = Color(0xFF4ADFFF).copy(alpha = 0.22f),
                    start = Offset(x + wave, y),
                    end = Offset(x + 48f + wave, y),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                x += 180f
            }
            y += 90f
            row++
        }
        // Seawall concrete barrier
        drawRect(
            color = Color(0xFF424A5C),
            topLeft = w.topLeft,
            size = w.size,
            style = Stroke(width = 16f)
        )
    }
}

private fun DrawScope.drawRoadNetwork(track: TrackDefinition) {
    val wps = track.waypoints
    val roadPath = Path().apply {
        moveTo(wps[0].x, wps[0].y)
        for (i in 1 until wps.size) {
            lineTo(wps[i].x, wps[i].y)
        }
        close()
    }

    // Sidewalk / Shoulder Curb Outer Border
    drawPath(
        path = roadPath,
        color = Color(0xFF33394D),
        style = Stroke(
            width = track.roadWidth + 46f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // Red/White or Cyan/Magenta Racing Apex Border
    drawPath(
        path = roadPath,
        color = track.curbColorA,
        style = Stroke(
            width = track.roadWidth + 16f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    drawPath(
        path = roadPath,
        color = track.curbColorB,
        style = Stroke(
            width = track.roadWidth + 16f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(38f, 38f), 0f)
        )
    )

    // Wet Asphalt Driving Surface
    drawPath(
        path = roadPath,
        color = track.asphaltColor,
        style = Stroke(
            width = track.roadWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // Inner Asphalt Subtle Track Texture Line
    drawPath(
        path = roadPath,
        color = Color(0xFF252B3B),
        style = Stroke(
            width = track.roadWidth * 0.56f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // Dashed Yellow Centerline
    drawPath(
        path = roadPath,
        color = Color(0xFFFFC107).copy(alpha = 0.65f),
        style = Stroke(
            width = 5f,
            cap = StrokeCap.Butt,
            join = StrokeJoin.Round,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(46f, 40f), 0f)
        )
    )

    // Start / Finish Checkered Gantry Line
    val startPos = track.startLineCenter
    val angle = track.startDirectionAngle
    withTransform({
        translate(left = startPos.x, top = startPos.y)
        rotate(degrees = angle * (180f / PI.toFloat()), pivot = Offset.Zero)
    }) {
        val squares = 10
        val sqSize = track.roadWidth / squares
        for (row in 0..1) {
            for (col in 0 until squares) {
                val isWhite = (row + col) % 2 == 0
                drawRect(
                    color = if (isWhite) Color(0xFFF4F6FB) else Color(0xFF10131C),
                    topLeft = Offset(-sqSize + row * sqSize, -track.roadWidth * 0.5f + col * sqSize),
                    size = Size(sqSize, sqSize)
                )
            }
        }
        // Overhead neon start gantry bar
        drawRect(
            color = Color(0xFFFF4D2E),
            topLeft = Offset(-6f, -track.roadWidth * 0.52f),
            size = Size(12f, track.roadWidth * 1.04f),
            style = Stroke(width = 3f)
        )
    }
}

private fun DrawScope.drawStreetLampPools(track: TrackDefinition) {
    for (lamp in track.lamps) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(lamp.glowColor.copy(alpha = 0.22f), Color.Transparent),
                center = lamp.pos,
                radius = 180f
            ),
            radius = 180f,
            center = lamp.pos
        )
        drawCircle(
            color = lamp.glowColor,
            radius = 5f,
            center = lamp.pos
        )
    }
}

private fun DrawScope.drawHeadlightBeams(car: CarEntity) {
    withTransform({
        translate(left = car.pos.x, top = car.pos.y)
        rotate(degrees = car.angleRad * (180f / PI.toFloat()), pivot = Offset.Zero)
    }) {
        val beam = Path().apply {
            moveTo(22f, -10f)
            lineTo(185f, -52f)
            lineTo(185f, 52f)
            lineTo(22f, 10f)
            close()
        }
        drawPath(
            path = beam,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFFFFF3C4).copy(alpha = 0.26f),
                    Color(0xFFFFF3C4).copy(alpha = 0.0f)
                ),
                startX = 22f,
                endX = 185f
            )
        )
    }
}

fun DrawScope.drawTopDownCar(car: CarEntity, scaleFactor: Float = 1f) {
    withTransform({
        translate(left = car.pos.x, top = car.pos.y)
        rotate(degrees = car.angleRad * (180f / PI.toFloat()), pivot = Offset.Zero)
        scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero)
    }) {
        // Soft ground shadow
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.48f),
            topLeft = Offset(-24f, -12f),
            size = Size(52f, 30f),
            cornerRadius = CornerRadius(9f, 9f)
        )

        // Four wheels (front wheels visibly rotate with steering!)
        val steerDeg = car.steerVisualRad * (180f / PI.toFloat())
        // Rear wheels
        drawRoundRect(Color(0xFF0A0B0F), Offset(-20f, -15f), Size(11f, 4.5f), CornerRadius(1.5f, 1.5f))
        drawRoundRect(Color(0xFF0A0B0F), Offset(-20f, 10.5f), Size(11f, 4.5f), CornerRadius(1.5f, 1.5f))
        // Front left wheel
        withTransform({
            translate(left = 13f, top = -13f)
            rotate(degrees = steerDeg, pivot = Offset.Zero)
        }) {
            drawRoundRect(Color(0xFF0A0B0F), Offset(-5.5f, -2.2f), Size(11f, 4.5f), CornerRadius(1.5f, 1.5f))
        }
        // Front right wheel
        withTransform({
            translate(left = 13f, top = 13f)
            rotate(degrees = steerDeg, pivot = Offset.Zero)
        }) {
            drawRoundRect(Color(0xFF0A0B0F), Offset(-5.5f, -2.2f), Size(11f, 4.5f), CornerRadius(1.5f, 1.5f))
        }

        // Main painted chassis
        val bodyColor = car.paintColor
        val darkerBody = Color(
            red = (bodyColor.red * 0.58f).coerceIn(0f, 1f),
            green = (bodyColor.green * 0.58f).coerceIn(0f, 1f),
            blue = (bodyColor.blue * 0.58f).coerceIn(0f, 1f),
            alpha = 1f
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(bodyColor, darkerBody),
                startY = -13f,
                endY = 13f
            ),
            topLeft = Offset(-25f, -13f),
            size = Size(50f, 26f),
            cornerRadius = CornerRadius(7f, 7f)
        )

        // Racing Stripes / Class Silhouette Accent
        when (car.carClass) {
            CarClass.BANSHEE_GT -> {
                drawRect(Color.White.copy(alpha = 0.88f), Offset(-24f, -4.5f), Size(48f, 3f))
                drawRect(Color.White.copy(alpha = 0.88f), Offset(-24f, 1.5f), Size(48f, 3f))
            }
            CarClass.INFERNUS_V8 -> {
                // Mid-engine louvers & aggressive nose vent
                drawRect(Color(0xFF141824), Offset(-18f, -7f), Size(10f, 14f))
                drawRect(Color(0xFFFFB800).copy(alpha = 0.85f), Offset(14f, -5f), Size(7f, 10f))
            }
            CarClass.COMET_RS -> {
                drawRect(Color(0xFF0C0E14), Offset(-23f, -2.5f), Size(46f, 5f))
            }
            CarClass.TURISMO_X -> {
                drawRect(Color(0xFF00E5FF).copy(alpha = 0.85f), Offset(-23f, -11.5f), Size(46f, 2.2f))
                drawRect(Color(0xFF00E5FF).copy(alpha = 0.85f), Offset(-23f, 9.3f), Size(46f, 2.2f))
            }
        }

        // Front Windshield & Cabin Glass
        drawRoundRect(
            color = Color(0xFF0E1422),
            topLeft = Offset(-11f, -9.5f),
            size = Size(22f, 19f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Roof panel
        drawRoundRect(
            color = bodyColor.copy(alpha = 0.95f),
            topLeft = Offset(-9f, -7.5f),
            size = Size(13f, 15f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        // Specular windshield gleam
        drawLine(
            color = Color.White.copy(alpha = 0.35f),
            start = Offset(7f, -7f),
            end = Offset(10f, 4f),
            strokeWidth = 2f
        )

        // Rear Spoiler Wing
        drawRoundRect(
            color = Color(0xFF11141E),
            topLeft = Offset(-25.5f, -12.5f),
            size = Size(4.5f, 25f),
            cornerRadius = CornerRadius(1.5f, 1.5f)
        )

        // Headlights
        drawCircle(Color(0xFFFFF8D6), radius = 2.6f, center = Offset(23.5f, -8.5f))
        drawCircle(Color(0xFFFFF8D6), radius = 2.6f, center = Offset(23.5f, 8.5f))

        // Taillights / Brake Glow
        val tailAlpha = if (car.isBraking || car.isDrifting) 1f else 0.55f
        val tailRadius = if (car.isBraking || car.isDrifting) 3.8f else 2.4f
        drawCircle(Color(0xFFFF2424).copy(alpha = tailAlpha), radius = tailRadius, center = Offset(-24.5f, -8.5f))
        drawCircle(Color(0xFFFF2424).copy(alpha = tailAlpha), radius = tailRadius, center = Offset(-24.5f, 8.5f))

        // Nitrous Twin Exhaust Flames
        if (car.isBoosting) {
            drawOval(
                color = Color(0xFF00E5FF),
                topLeft = Offset(-36f, -9f),
                size = Size(12f, 4.5f)
            )
            drawOval(
                color = Color(0xFF00E5FF),
                topLeft = Offset(-36f, 4.5f),
                size = Size(12f, 4.5f)
            )
        }

        // Player highlight ring for instant visual tracking
        if (car.isPlayer) {
            drawRoundRect(
                color = Color(0xFF00E5FF).copy(alpha = 0.45f),
                topLeft = Offset(-28f, -16f),
                size = Size(56f, 32f),
                cornerRadius = CornerRadius(9f, 9f),
                style = Stroke(width = 1.6f)
            )
        }
    }
}

private fun DrawScope.drawPalmTree(tree: PalmTree, cam: Offset) {
    val swayOffset = Offset(
        (tree.pos.x - cam.x) * 0.08f,
        (tree.pos.y - cam.y) * 0.08f
    )
    val crownCenter = tree.pos + swayOffset
    drawCircle(Color.Black.copy(alpha = 0.3f), radius = tree.radius * 0.85f, center = tree.pos + Offset(8f, 8f))
    drawLine(Color(0xFF5D4037), start = tree.pos, end = crownCenter, strokeWidth = 9f, cap = StrokeCap.Round)
    val fronds = 7
    for (i in 0 until fronds) {
        val a = (i.toFloat() / fronds) * 2f * PI.toFloat()
        val tip = Offset(crownCenter.x + cos(a) * tree.radius, crownCenter.y + sin(a) * tree.radius)
        drawLine(
            color = if (i % 2 == 0) Color(0xFF1F7A4C) else Color(0xFF28965A),
            start = crownCenter,
            end = tip,
            strokeWidth = 11f,
            cap = StrokeCap.Round
        )
    }
    drawCircle(Color(0xFF33B56E), radius = 10f, center = crownCenter)
}

/**
 * Classic Original GTA 2.5D Extruded Building Renderer:
 * Projects rooftop corners radially away from camera center based on building height,
 * draws shaded visible side walls, rooftop parapets, AC units, helipads, and neon storefront signs.
 */
private fun DrawScope.draw25DBuildings(
    buildings: List<BuildingBlock>,
    cam: Offset,
    canvasSize: Size,
    zoom: Float,
    neonPaint: Paint
) {
    val camAltitude = 1050f
    val viewHalfW = (canvasSize.width * 0.5f) / zoom + 450f
    val viewHalfH = (canvasSize.height * 0.5f) / zoom + 450f

    // Viewport cull + back-to-front painter's sort (furthest from camera drawn first)
    val visible = buildings.filter { b ->
        b.rect.right > cam.x - viewHalfW &&
            b.rect.left < cam.x + viewHalfW &&
            b.rect.bottom > cam.y - viewHalfH &&
            b.rect.top < cam.y + viewHalfH
    }.sortedByDescending { b ->
        val dx = b.rect.center.x - cam.x
        val dy = b.rect.center.y - cam.y
        dx * dx + dy * dy
    }

    for (b in visible) {
        val r = b.rect
        val factor = b.height / camAltitude

        fun project(p: Offset): Offset = Offset(
            p.x + (p.x - cam.x) * factor,
            p.y + (p.y - cam.y) * factor
        )

        val bTL = r.topLeft
        val bTR = r.topRight
        val bBR = r.bottomRight
        val bBL = r.bottomLeft

        val rTL = project(bTL)
        val rTR = project(bTR)
        val rBR = project(bBR)
        val rBL = project(bBL)

        val darkerWall = Color(
            red = (b.wallColor.red * 0.72f).coerceIn(0f, 1f),
            green = (b.wallColor.green * 0.72f).coerceIn(0f, 1f),
            blue = (b.wallColor.blue * 0.72f).coerceIn(0f, 1f),
            alpha = 1f
        )

        // Draw visible side walls depending on camera side relative to footprint
        if (cam.y < r.top) {
            drawQuad(bTL, bTR, rTR, rTL, b.wallColor)
        }
        if (cam.y > r.bottom) {
            drawQuad(bBL, bBR, rBR, rBL, darkerWall)
        }
        if (cam.x < r.left) {
            drawQuad(bTL, bBL, rBL, rTL, b.wallColor)
        }
        if (cam.x > r.right) {
            drawQuad(bTR, bBR, rBR, rTR, darkerWall)
        }

        // Rooftop polygon
        drawQuad(rTL, rTR, rBR, rBL, b.roofColor)

        // Rooftop parapet border
        val roofBorder = Path().apply {
            moveTo(rTL.x, rTL.y)
            lineTo(rTR.x, rTR.y)
            lineTo(rBR.x, rBR.y)
            lineTo(rBL.x, rBL.y)
            close()
        }
        drawPath(roofBorder, color = Color(0xFF444D6B), style = Stroke(width = 4f))

        // Rooftop details (Helipad or AC vents)
        val roofCenter = Offset((rTL.x + rBR.x) * 0.5f, (rTL.y + rBR.y) * 0.5f)
        val roofW = rTR.x - rTL.x
        val roofH = rBL.y - rTL.y
        if (b.hasHelipad && roofW > 140f && roofH > 140f) {
            drawCircle(
                color = Color(0xFFFFB800).copy(alpha = 0.65f),
                radius = minOf(roofW, roofH) * 0.28f,
                center = roofCenter,
                style = Stroke(width = 4f)
            )
            neonPaint.color = Color(0xFFFFB800).copy(alpha = 0.75f).toArgb()
            neonPaint.textSize = 36f
            drawContext.canvas.nativeCanvas.drawText("H", roofCenter.x, roofCenter.y + 12f, neonPaint)
        } else if (b.hasAcUnits && roofW > 120f && roofH > 120f) {
            drawRect(
                color = Color(0xFF191D2B),
                topLeft = roofCenter - Offset(28f, 18f),
                size = Size(24f, 24f)
            )
            drawRect(
                color = Color(0xFF191D2B),
                topLeft = roofCenter + Offset(10f, -14f),
                size = Size(20f, 20f)
            )
        }

        // Neon roof billboard sign
        if (b.neonText != null) {
            neonPaint.color = b.neonColor.toArgb()
            neonPaint.textSize = 24f
            neonPaint.setShadowLayer(12f, 0f, 0f, b.neonColor.toArgb())
            drawContext.canvas.nativeCanvas.drawText(
                b.neonText,
                roofCenter.x,
                rBL.y - 18f,
                neonPaint
            )
            neonPaint.clearShadowLayer()
        }
    }
}

private fun DrawScope.drawQuad(p1: Offset, p2: Offset, p3: Offset, p4: Offset, color: Color) {
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        lineTo(p4.x, p4.y)
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawOffscreenRivalIndicators(
    cars: List<CarEntity>,
    player: CarEntity,
    cam: Offset,
    zoom: Float
) {
    val halfW = size.width * 0.5f
    val halfH = size.height * 0.5f
    val margin = 42f

    for (car in cars) {
        if (car.id == player.id) continue
        val sx = halfW + (car.pos.x - cam.x) * zoom
        val sy = halfH + (car.pos.y - cam.y) * zoom
        if (sx < 0f || sx > size.width || sy < 0f || sy > size.height) {
            val clampedX = sx.coerceIn(margin, size.width - margin)
            val clampedY = sy.coerceIn(margin + 64f, size.height - margin)
            val angle = kotlin.math.atan2(sy - halfH, sx - halfW)
            withTransform({
                translate(left = clampedX, top = clampedY)
                rotate(degrees = angle * (180f / PI.toFloat()), pivot = Offset.Zero)
            }) {
                val arrow = Path().apply {
                    moveTo(14f, 0f)
                    lineTo(-8f, -9f)
                    lineTo(-4f, 0f)
                    lineTo(-8f, 9f)
                    close()
                }
                drawPath(arrow, color = car.paintColor)
            }
        }
    }
}

@Composable
fun CarPreviewCanvas(
    carClass: CarClass,
    paintColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val previewCar = CarEntity(
            id = "preview",
            name = carClass.displayName,
            carClass = carClass,
            paintColor = paintColor,
            isPlayer = false,
            pos = center,
            angleRad = -0.35f,
            steerVisualRad = 0.28f,
            isBoosting = true
        )
        drawHeadlightBeams(previewCar)
        drawTopDownCar(previewCar, scaleFactor = 2.4f)
    }
}
