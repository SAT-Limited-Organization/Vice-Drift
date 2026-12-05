package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import com.example.data.TrackId
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class BuildingBlock(
    val rect: Rect,
    val height: Float,
    val roofColor: Color,
    val wallColor: Color,
    val neonText: String? = null,
    val neonColor: Color = Color(0xFF00E5FF),
    val hasHelipad: Boolean = false,
    val hasAcUnits: Boolean = true
)

data class RoadSegment(
    val start: Offset,
    val end: Offset,
    val width: Float
)

data class StreetLamp(
    val pos: Offset,
    val glowColor: Color
)

data class PalmTree(
    val pos: Offset,
    val radius: Float
)

data class TrackDefinition(
    val trackId: TrackId,
    val worldWidth: Float,
    val worldHeight: Float,
    val roadWidth: Float,
    val waypoints: List<Offset>,
    val buildings: List<BuildingBlock>,
    val waterRects: List<Rect>,
    val lamps: List<StreetLamp>,
    val trees: List<PalmTree>,
    val ambientTint: Color,
    val asphaltColor: Color,
    val curbColorA: Color,
    val curbColorB: Color
) {
    val startLineCenter: Offset get() = waypoints.first()
    val startDirectionAngle: Float
        get() {
            val a = waypoints[0]
            val b = waypoints[1]
            return atan2(b.y - a.y, b.x - a.x)
        }

    fun gridSlotTransform(slotIndex: Int): Pair<Offset, Float> {
        val dir = startDirectionAngle
        val fwd = Offset(cos(dir), sin(dir))
        val right = Offset(-sin(dir), cos(dir))
        val row = slotIndex / 2
        val col = if (slotIndex % 2 == 0) -1f else 1f
        val pos = startLineCenter - fwd * (75f + row * 95f) + right * (col * 46f)
        return pos to dir
    }

    /**
     * Distance from a point to the nearest road segment centerline.
     * Used for off-road surface grip & boundary curbs.
     */
    fun distanceToRoadCenterline(p: Offset): Float {
        var minDist = Float.MAX_VALUE
        for (i in waypoints.indices) {
            val a = waypoints[i]
            val b = waypoints[(i + 1) % waypoints.size]
            val d = pointToSegmentDistance(p, a, b)
            if (d < minDist) minDist = d
        }
        return minDist
    }
}

fun pointToSegmentDistance(p: Offset, a: Offset, b: Offset): Float {
    val abX = b.x - a.x
    val abY = b.y - a.y
    val lenSq = abX * abX + abY * abY
    if (lenSq <= 0.0001f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * abX + (p.y - a.y) * abY) / lenSq).coerceIn(0f, 1f)
    val projX = a.x + t * abX
    val projY = a.y + t * abY
    return hypot(p.x - projX, p.y - projY)
}

object TrackCatalog {

    fun getTrack(trackId: TrackId): TrackDefinition = when (trackId) {
        TrackId.DOWNTOWN_GRID -> downtownGrid
        TrackId.VICE_HARBOR -> viceHarbor
        TrackId.NEON_CROSSTOWN -> neonCrosstown
    }

    private val downtownGrid: TrackDefinition by lazy {
        // Classic GTA 1 Liberty/Downtown Manhattan block circuit (clockwise)
        val waypoints = listOf(
            Offset(900f, 520f),
            Offset(1950f, 520f),
            Offset(2880f, 520f),
            Offset(3080f, 760f),
            Offset(3080f, 1520f),
            Offset(2480f, 1520f),
            Offset(2300f, 1780f),
            Offset(2980f, 2120f),
            Offset(2980f, 2660f),
            Offset(2120f, 2660f),
            Offset(1560f, 2440f),
            Offset(1020f, 2660f),
            Offset(520f, 2500f),
            Offset(520f, 1650f),
            Offset(860f, 1340f),
            Offset(520f, 980f),
            Offset(600f, 580f)
        )
        val roadWidth = 310f
        val candidateBuildings = listOf(
            // Central skyscraper blocks safely inside the circuit
            BuildingBlock(Rect(1020f, 820f, 1460f, 1220f), 260f, Color(0xFF282E42), Color(0xFF1A1F2E), "LIBERTY BANK", Color(0xFF00E5FF), hasHelipad = true),
            BuildingBlock(Rect(1560f, 820f, 2060f, 1220f), 320f, Color(0xFF332B3E), Color(0xFF211B29), "APEX CORP", Color(0xFFFF2A85), hasHelipad = true),
            BuildingBlock(Rect(2160f, 820f, 2720f, 1200f), 210f, Color(0xFF26333D), Color(0xFF182229), "CLUB VICE", Color(0xFFFFB800)),
            BuildingBlock(Rect(1220f, 1360f, 1880f, 1980f), 360f, Color(0xFF2A2D3D), Color(0xFF191C26), "SKYTOWER 99", Color(0xFF00E5FF), hasHelipad = true),
            BuildingBlock(Rect(880f, 1760f, 1140f, 2240f), 170f, Color(0xFF3A2D2B), Color(0xFF261C1B), "AUTO FIX", Color(0xFFFF4D2E)),
            BuildingBlock(Rect(1980f, 2020f, 2560f, 2320f), 230f, Color(0xFF2A3245), Color(0xFF1A202E), "ARCADE", Color(0xFFFF2A85)),
            // Outer perimeter skyline framing the streets
            BuildingBlock(Rect(120f, 140f, 540f, 400f), 240f, Color(0xFF272E40), Color(0xFF171C29), "HOTEL METRO", Color(0xFFFFB800)),
            BuildingBlock(Rect(760f, 80f, 1420f, 260f), 290f, Color(0xFF2C3144), Color(0xFF1A1E2B), "PLAZA", Color(0xFF00E5FF)),
            BuildingBlock(Rect(1600f, 80f, 2340f, 260f), 220f, Color(0xFF342B39), Color(0xFF201924), "DINER 24H", Color(0xFFFF4D2E)),
            BuildingBlock(Rect(2500f, 80f, 3260f, 280f), 310f, Color(0xFF26303D), Color(0xFF171E26), "NEWS HQ", Color(0xFF00E5FF), hasHelipad = true),
            BuildingBlock(Rect(3340f, 420f, 3540f, 1180f), 270f, Color(0xFF2B3042), Color(0xFF1B1E2B)),
            BuildingBlock(Rect(3340f, 1340f, 3540f, 2140f), 330f, Color(0xFF352C3D), Color(0xFF221A28), "SYNDICATE", Color(0xFFFF2A85)),
            BuildingBlock(Rect(3260f, 2240f, 3540f, 2940f), 210f, Color(0xFF28333C), Color(0xFF172027)),
            BuildingBlock(Rect(1840f, 2920f, 2820f, 3140f), 250f, Color(0xFF2B2F40), Color(0xFF191C28), "METRO TAXI", Color(0xFFFFB800)),
            BuildingBlock(Rect(700f, 2920f, 1640f, 3140f), 280f, Color(0xFF273140), Color(0xFF171E29)),
            BuildingBlock(Rect(80f, 1820f, 260f, 2720f), 260f, Color(0xFF322C3C), Color(0xFF1F1A26), "GARAGE", Color(0xFFFF4D2E)),
            BuildingBlock(Rect(80f, 800f, 260f, 1620f), 210f, Color(0xFF28323F), Color(0xFF18202A))
        ).filterSafelyOutsideRoad(waypoints, roadWidth * 0.56f)

        val lamps = generateTrackLamps(waypoints, roadWidth)
        val trees = listOf(
            PalmTree(Offset(1520f, 1320f), 38f),
            PalmTree(Offset(1160f, 1680f), 34f),
            PalmTree(Offset(2120f, 1280f), 40f),
            PalmTree(Offset(680f, 2760f), 36f),
            PalmTree(Offset(3160f, 340f), 42f)
        )

        TrackDefinition(
            trackId = TrackId.DOWNTOWN_GRID,
            worldWidth = 3600f,
            worldHeight = 3200f,
            roadWidth = roadWidth,
            waypoints = waypoints,
            buildings = candidateBuildings,
            waterRects = emptyList(),
            lamps = lamps,
            trees = trees,
            ambientTint = Color(0xFF10131C),
            asphaltColor = Color(0xFF1B1F2A),
            curbColorA = Color(0xFFFF3B30),
            curbColorB = Color(0xFFF4F6FB)
        )
    }

    private val viceHarbor: TrackDefinition by lazy {
        // Coastal Vice City boardwalk & port circuit
        val waypoints = listOf(
            Offset(860f, 480f),
            Offset(1820f, 480f),
            Offset(2680f, 620f),
            Offset(3040f, 1080f),
            Offset(2920f, 1780f),
            Offset(2400f, 2120f),
            Offset(2740f, 2560f),
            Offset(2140f, 2780f),
            Offset(1320f, 2660f),
            Offset(760f, 2320f),
            Offset(480f, 1720f),
            Offset(680f, 1140f),
            Offset(480f, 680f)
        )
        val roadWidth = 325f
        val water = listOf(
            Rect(0f, 2860f, 3600f, 3200f),
            Rect(3220f, 0f, 3600f, 3200f)
        )
        val candidateBuildings = listOf(
            BuildingBlock(Rect(1020f, 840f, 1620f, 1280f), 230f, Color(0xFF392B40), Color(0xFF231A29), "OCEAN CLUB", Color(0xFFFF2A85), hasHelipad = true),
            BuildingBlock(Rect(1800f, 880f, 2460f, 1440f), 280f, Color(0xFF283747), Color(0xFF18222D), "MARINA TOWER", Color(0xFF00E5FF), hasHelipad = true),
            BuildingBlock(Rect(1080f, 1500f, 1780f, 2180f), 200f, Color(0xFF3A3032), Color(0xFF261E20), "MALIBU", Color(0xFFFFB800)),
            BuildingBlock(Rect(1880f, 1640f, 2240f, 1980f), 150f, Color(0xFF2A3B3D), Color(0xFF1A2628), "CARGO", Color(0xFF00E676)),
            BuildingBlock(Rect(880f, 80f, 1760f, 240f), 260f, Color(0xFF2B3247), Color(0xFF1A1F2D), "PALM PLAZA", Color(0xFF00E5FF)),
            BuildingBlock(Rect(1940f, 80f, 2820f, 300f), 240f, Color(0xFF3C2B3A), Color(0xFF261A25), "SUNSET", Color(0xFFFF4D2E)),
            BuildingBlock(Rect(60f, 900f, 240f, 1960f), 210f, Color(0xFF2A3344), Color(0xFF19202B), "BOATHOUSE", Color(0xFF00E5FF))
        ).filterSafelyOutsideRoad(waypoints, roadWidth * 0.56f)

        val lamps = generateTrackLamps(waypoints, roadWidth)
        val trees = listOf(
            PalmTree(Offset(940f, 760f), 42f),
            PalmTree(Offset(1700f, 760f), 40f),
            PalmTree(Offset(2520f, 940f), 44f),
            PalmTree(Offset(1020f, 2380f), 42f),
            PalmTree(Offset(1680f, 2420f), 38f),
            PalmTree(Offset(2440f, 2360f), 40f),
            PalmTree(Offset(3120f, 2420f), 46f)
        )

        TrackDefinition(
            trackId = TrackId.VICE_HARBOR,
            worldWidth = 3600f,
            worldHeight = 3200f,
            roadWidth = roadWidth,
            waypoints = waypoints,
            buildings = candidateBuildings,
            waterRects = water,
            lamps = lamps,
            trees = trees,
            ambientTint = Color(0xFF0E1520),
            asphaltColor = Color(0xFF1D2230),
            curbColorA = Color(0xFF00E5FF),
            curbColorB = Color(0xFFFF2A85)
        )
    }

    private val neonCrosstown: TrackDefinition by lazy {
        // Wide drift sweepers & industrial S-curves
        val waypoints = listOf(
            Offset(760f, 560f),
            Offset(1740f, 440f),
            Offset(2840f, 640f),
            Offset(3080f, 1260f),
            Offset(2380f, 1480f),
            Offset(2040f, 1880f),
            Offset(2960f, 2240f),
            Offset(2760f, 2760f),
            Offset(1820f, 2600f),
            Offset(1180f, 2760f),
            Offset(520f, 2460f),
            Offset(920f, 1840f),
            Offset(480f, 1280f)
        )
        val roadWidth = 340f
        val candidateBuildings = listOf(
            BuildingBlock(Rect(1020f, 780f, 1740f, 1240f), 250f, Color(0xFF2B2D3E), Color(0xFF1A1B27), "TURBO DYNO", Color(0xFFFF4D2E)),
            BuildingBlock(Rect(1920f, 820f, 2580f, 1180f), 300f, Color(0xFF33293E), Color(0xFF201928), "NEON LABS", Color(0xFF00E5FF), hasHelipad = true),
            BuildingBlock(Rect(1220f, 1460f, 1740f, 2260f), 290f, Color(0xFF283440), Color(0xFF182028), "FOUNDRY", Color(0xFFFFB800)),
            BuildingBlock(Rect(2300f, 1760f, 2660f, 1960f), 180f, Color(0xFF3B2D2D), Color(0xFF261C1C), "DRIFT PIT", Color(0xFFFF2A85)),
            BuildingBlock(Rect(120f, 120f, 520f, 440f), 220f, Color(0xFF283142), Color(0xFF171E29)),
            BuildingBlock(Rect(1200f, 60f, 2200f, 220f), 260f, Color(0xFF32293A), Color(0xFF1F1824), "SPEEDWAY", Color(0xFF00E676)),
            BuildingBlock(Rect(3280f, 480f, 3540f, 1780f), 280f, Color(0xFF293040), Color(0xFF191D29), "POWER CO", Color(0xFFFFB800)),
            BuildingBlock(Rect(60f, 1660f, 440f, 2040f), 190f, Color(0xFF342C3D), Color(0xFF201A26), "NITRO BAR", Color(0xFFFF2A85))
        ).filterSafelyOutsideRoad(waypoints, roadWidth * 0.56f)

        val lamps = generateTrackLamps(waypoints, roadWidth)
        val trees = listOf(
            PalmTree(Offset(1860f, 1340f), 38f),
            PalmTree(Offset(1020f, 2120f), 36f),
            PalmTree(Offset(2140f, 2320f), 40f)
        )

        TrackDefinition(
            trackId = TrackId.NEON_CROSSTOWN,
            worldWidth = 3600f,
            worldHeight = 3200f,
            roadWidth = roadWidth,
            waypoints = waypoints,
            buildings = candidateBuildings,
            waterRects = emptyList(),
            lamps = lamps,
            trees = trees,
            ambientTint = Color(0xFF12101A),
            asphaltColor = Color(0xFF1B1A26),
            curbColorA = Color(0xFFFFB800),
            curbColorB = Color(0xFF1D2335)
        )
    }

    private fun List<BuildingBlock>.filterSafelyOutsideRoad(
        waypoints: List<Offset>,
        clearance: Float
    ): List<BuildingBlock> = filter { block ->
        val r = block.rect
        val samples = listOf(
            r.topLeft, r.topRight, r.bottomLeft, r.bottomRight, r.center,
            Offset(r.center.x, r.top), Offset(r.center.x, r.bottom),
            Offset(r.left, r.center.y), Offset(r.right, r.center.y)
        )
        samples.all { pt ->
            var minDist = Float.MAX_VALUE
            for (i in waypoints.indices) {
                val d = pointToSegmentDistance(pt, waypoints[i], waypoints[(i + 1) % waypoints.size])
                if (d < minDist) minDist = d
            }
            minDist >= clearance
        }
    }

    private fun generateTrackLamps(waypoints: List<Offset>, roadWidth: Float): List<StreetLamp> {
        val result = mutableListOf<StreetLamp>()
        val offsetDist = roadWidth * 0.54f
        for (i in waypoints.indices) {
            val a = waypoints[i]
            val b = waypoints[(i + 1) % waypoints.size]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val nx = -dy / len
            val ny = dx / len
            val mid = Offset((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f)
            val color = if (i % 2 == 0) Color(0xFFFFB800) else Color(0xFF00E5FF)
            result.add(StreetLamp(Offset(mid.x + nx * offsetDist, mid.y + ny * offsetDist), color))
        }
        return result
    }
}
