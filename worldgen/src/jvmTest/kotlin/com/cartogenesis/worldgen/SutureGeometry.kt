package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.ArcAcceptance
import com.cartogenesis.worldgen.pipeline.AssemblyView
import com.cartogenesis.worldgen.pipeline.FibonacciSphere
import com.cartogenesis.worldgen.pipeline.GreatCircleArcs
import com.cartogenesis.worldgen.pipeline.SutureField
import com.cartogenesis.worldgen.pipeline.SutureMarking
import com.cartogenesis.worldgen.pipeline.TectonicHistory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The assembly's sutures read as geometry, for `SutureFieldTest`'s guards and their printed figures
 * (docs/DESIGN_LEDGER.md, CA1b): which ends no other line continues, which places stand alone, every
 * supercontinent point's nearest arc found exhaustively, the turn at every vertex, and where a line's
 * pair changes. Every tolerance is the arcs' own, [GreatCircleArcs.SHORTEST_ARC_RADIANS], the angle
 * under which the class itself takes two ends for one place.
 */
internal object SutureGeometry {

    private const val TOLERANCE = GreatCircleArcs.SHORTEST_ARC_RADIANS

    /** How far from the supercontinent a line's geometry is read, km: as far as any reader of it cuts. */
    const val REACH_KM = TectonicHistory.ASSEMBLY_MARK_REACH_KM

    /**
     * Every arc's two ends, indexed by place: an end is `2 * arc + which`, `which` 0 for the start.
     * Ends are bucketed on a cube of four tolerances a side, so a search of the 27 buckets about a
     * place holds every end within the tolerance of it.
     */
    class Ends(val arcs: GreatCircleArcs) {
        val places = DoubleArray(6 * arcs.count)
        private val buckets = HashMap<Long, IntArrayList>()

        init {
            for (arc in 0 until arcs.count) for (which in 0..1) {
                arcs.endOf(arc, which).copyInto(places, 6 * arc + 3 * which)
                val end = 2 * arc + which
                buckets.getOrPut(bucketOf(cellOf(places[3 * end]), cellOf(places[3 * end + 1]), cellOf(places[3 * end + 2]))) { IntArrayList() }.add(end)
            }
        }

        fun x(end: Int) = places[3 * end]
        fun y(end: Int) = places[3 * end + 1]
        fun z(end: Int) = places[3 * end + 2]

        /** Calls [visit] with every end within the tolerance of the unit vector ([px], [py], [pz]). */
        inline fun forEachMatching(px: Double, py: Double, pz: Double, visit: (end: Int) -> Unit) {
            val cx = cellOf(px); val cy = cellOf(py); val cz = cellOf(pz)
            for (dx in -1..1) for (dy in -1..1) for (dz in -1..1) {
                val list = bucketAt(cx + dx, cy + dy, cz + dz) ?: continue
                for (index in 0 until list.size) {
                    val end = list[index]
                    if (GreatCircleArcs.angleBetween(px, py, pz, x(end), y(end), z(end)) < TOLERANCE) visit(end)
                }
            }
        }

        fun bucketAt(cx: Int, cy: Int, cz: Int): IntArrayList? = buckets[bucketOf(cx, cy, cz)]

        fun cellOf(coordinate: Double): Int = floor(coordinate / BUCKET).toInt()

        private fun bucketOf(cx: Int, cy: Int, cz: Int): Long =
            ((cx + OFFSET).toLong() shl 42) or ((cy + OFFSET).toLong() shl 21) or (cz + OFFSET).toLong()

        private companion object {
            const val BUCKET = 4 * TOLERANCE
            const val OFFSET = 1 shl 20
        }
    }

    /** A growable list of ints. */
    class IntArrayList {
        private var values = IntArray(4)
        var size = 0
            private set

        fun add(value: Int) {
            if (size == values.size) values = values.copyOf(size * 2)
            values[size++] = value
        }

        operator fun get(index: Int): Int = values[index]
    }

    /**
     * The arcs as lines: each nondegenerate arc's canonical twin (the lowest-numbered arc whose two
     * ends match its own, either way round; itself where it has none), so a pair of coincident arcs,
     * which the two families make where a line parts both a craton and a block, counts once.
     */
    class Lines(val view: AssemblyView) {
        val arcs = view.sutures.arcs
        val ends = Ends(arcs)
        val canonical = IntArray(arcs.count) { it }

        init {
            for (arc in 0 until arcs.count) {
                if (arcs.isOnePlace(arc)) continue
                val start = 2 * arc
                val end = 2 * arc + 1
                ends.forEachMatching(ends.x(start), ends.y(start), ends.z(start)) { other ->
                    val twin = other / 2
                    if (twin >= arc || arcs.isOnePlace(twin)) return@forEachMatching
                    val twinOther = other xor 1
                    if (GreatCircleArcs.angleBetween(ends.x(end), ends.y(end), ends.z(end), ends.x(twinOther), ends.y(twinOther), ends.z(twinOther)) < TOLERANCE) {
                        canonical[arc] = min(canonical[arc], canonical[twin])
                    }
                }
            }
        }

        /** Whether [arc] is a line of its own: nondegenerate and nobody's later twin. */
        fun isLine(arc: Int) = !arcs.isOnePlace(arc) && canonical[arc] == arc

        /** The lines other than [arc]'s own with an end within the tolerance of [end]'s place, as their arcs. */
        fun linesSharing(end: Int): List<Int> {
            val arc = end / 2
            val found = ArrayList<Int>()
            ends.forEachMatching(ends.x(end), ends.y(end), ends.z(end)) { other ->
                val line = other / 2
                if (line != arc && isLine(line) && line !in found) found.add(line)
            }
            return found
        }
    }

    /** Whether the unit vector given lies within [REACH_KM] of a supercontinent point. */
    fun withinReachOfLand(view: AssemblyView, x: Double, y: Double, z: Double): Boolean {
        var found = false
        view.sphere.forEachWithin(x, y, z, REACH_KM / view.sphere.radiusKm) { point, _ -> if (view.supercontinent[point]) found = true }
        return found
    }

    /**
     * Whether [arc] lies by the coast, as the night trace read it: a corner of the triangle it is
     * heard from is off the supercontinent, or has a neighbor that is.
     */
    fun isCoastal(view: AssemblyView, arc: Int): Boolean {
        val arcs = view.sutures.arcs
        val sphere = view.sphere
        for (index in arcs.seedStart[arc] until arcs.seedStart[arc + 1]) {
            val point = arcs.seedPoints[index]
            if (!view.supercontinent[point]) return true
            for (n in sphere.neighborStart[point] until sphere.neighborStart[point + 1]) if (!view.supercontinent[sphere.neighbors[n]]) return true
        }
        return false
    }

    /** A place on the sphere as latitude and longitude, degrees, for a printout. */
    fun latLon(x: Double, y: Double, z: Double): String =
        "(%.2f, %.2f)".format(java.util.Locale.ROOT, Math.toDegrees(asin(z.coerceIn(-1.0, 1.0))), Math.toDegrees(atan2(y, x)))

    /** What G6 counts: free line ends and isolated places within reach of land, coastal and interior, with where the first few lie. */
    class EndCensus(
        val freeCoastal: Int, val freeInterior: Int, val isolatedCoastal: Int, val isolatedInterior: Int,
        val freeBeyondReach: Int, val isolatedBeyondReach: Int, val where: List<String>,
        /** The free ends and isolated places within reach, as unit vectors, coastal ones first in each. */
        val freeEnds: List<DoubleArray>, val isolatedPlaces: List<DoubleArray>
    ) {
        val free get() = freeCoastal + freeInterior
        val isolated get() = isolatedCoastal + isolatedInterior
    }

    /**
     * G6's census. A *free end* is an end of a line no other line has an end matching; an *isolated
     * place* is a degenerate arc's place, places that match counted once, farther than the tolerance
     * from every nondegenerate arc: another place beside it continues nothing.
     */
    fun endCensus(view: AssemblyView, lines: Lines = Lines(view)): EndCensus {
        val arcs = lines.arcs
        val ends = lines.ends
        var freeCoastal = 0; var freeInterior = 0; var freeBeyond = 0
        var isolatedCoastal = 0; var isolatedInterior = 0; var isolatedBeyond = 0
        val where = ArrayList<String>()
        val freeEnds = ArrayList<DoubleArray>()
        val isolatedPlaces = ArrayList<DoubleArray>()
        for (arc in 0 until arcs.count) {
            if (!lines.isLine(arc)) continue
            for (which in 0..1) {
                val end = 2 * arc + which
                if (lines.linesSharing(end).isNotEmpty()) continue
                if (!withinReachOfLand(view, ends.x(end), ends.y(end), ends.z(end))) { freeBeyond++; continue }
                if (isCoastal(view, arc)) freeCoastal++ else freeInterior++
                val place = doubleArrayOf(ends.x(end), ends.y(end), ends.z(end))
                if (isCoastal(view, arc)) freeEnds.add(0, place) else freeEnds.add(place)
                if (where.size < WHERE_LISTED) where.add("free end ${latLon(ends.x(end), ends.y(end), ends.z(end))}${if (isCoastal(view, arc)) " coastal" else ""}")
            }
        }
        // Places, each counted once, then held against every nondegenerate arc.
        val counted = BooleanArray(arcs.count)
        for (arc in 0 until arcs.count) {
            if (!arcs.isOnePlace(arc) || counted[arc]) continue
            val start = 2 * arc
            ends.forEachMatching(ends.x(start), ends.y(start), ends.z(start)) { other -> if (arcs.isOnePlace(other / 2)) counted[other / 2] = true }
            val px = ends.x(start); val py = ends.y(start); val pz = ends.z(start)
            var onALine = false
            for (line in 0 until arcs.count) {
                if (arcs.isOnePlace(line)) continue
                val near = ends.x(2 * line) * px + ends.y(2 * line) * py + ends.z(2 * line) * pz
                if (near < NEAR_COSINE) continue
                if (arcs.angleTo(line, px, py, pz) <= TOLERANCE) { onALine = true; break }
            }
            if (onALine) continue
            if (!withinReachOfLand(view, px, py, pz)) { isolatedBeyond++; continue }
            if (isCoastal(view, arc)) isolatedCoastal++ else isolatedInterior++
            if (isCoastal(view, arc)) isolatedPlaces.add(0, doubleArrayOf(px, py, pz)) else isolatedPlaces.add(doubleArrayOf(px, py, pz))
            if (where.size < WHERE_LISTED) where.add("isolated place ${latLon(px, py, pz)}${if (isCoastal(view, arc)) " coastal" else ""}")
        }
        return EndCensus(freeCoastal, freeInterior, isolatedCoastal, isolatedInterior, freeBeyond, isolatedBeyond, where, freeEnds, isolatedPlaces)
    }

    /**
     * Every supercontinent point's nearest arc read exhaustively: the least of
     * `angleTo(arc, point) * radiusKm` over every arc [accepts] lets the point read (every arc,
     * where it is null), ties to the lower arc, which is the flood's own rule
     * ([FibonacciSphere.distanceFlood]) put to all arcs at once; and whether every arc tied nearest
     * measures the point to one of its ends; for the supercontinent's points, or the [points] given,
     * -1 and [Double.MAX_VALUE] elsewhere.
     *
     * An arc is passed over only where it cannot be nearer: its start lies farther from the point
     * than the running least, its own length and a nanoradian together, so by the triangle
     * inequality the arc lies beyond the least however it runs. The running least starts at
     * [startFrom], the build's own reading: where that is an acceptable arc's computed distance it
     * is never below the true least, and where it is not, the arcs passed over leave the oracle
     * another arc or none, either way not the build's, so a wrong start is caught and never hidden.
     */
    class Nearest(val nearestArc: IntArray, val nearestKm: DoubleArray, val toAnEnd: BooleanArray)

    fun exhaustiveNearest(
        view: AssemblyView,
        arcs: GreatCircleArcs = view.sutures.arcs,
        startFrom: DoubleArray? = view.nearestArcKm,
        points: List<Int> = (0 until view.sphere.cellCount).filter { view.supercontinent[it] },
        accepts: ArcAcceptance? = null
    ): Nearest {
        val sphere = view.sphere
        val count = arcs.count
        val startX = DoubleArray(count); val startY = DoubleArray(count); val startZ = DoubleArray(count)
        val lengthRadians = DoubleArray(count); val lengthCosine = DoubleArray(count); val lengthSine = DoubleArray(count)
        for (arc in 0 until count) {
            val start = arcs.endOf(arc, 0)
            val end = arcs.endOf(arc, 1)
            startX[arc] = start[0]; startY[arc] = start[1]; startZ[arc] = start[2]
            lengthRadians[arc] = GreatCircleArcs.angleBetween(start[0], start[1], start[2], end[0], end[1], end[2]) + PASS_MARGIN_RADIANS
            lengthCosine[arc] = cos(lengthRadians[arc]); lengthSine[arc] = sin(lengthRadians[arc])
        }
        val nearestArc = IntArray(sphere.cellCount) { -1 }
        val nearestKm = DoubleArray(sphere.cellCount) { Double.MAX_VALUE }
        val toAnEnd = BooleanArray(sphere.cellCount)
        points.parallelStream().forEach { point ->
            val px = sphere.x[point]; val py = sphere.y[point]; val pz = sphere.z[point]
            var bestKm = Double.MAX_VALUE
            var bestArc = -1
            var allToAnEnd = false
            var boundRadians = (startFrom?.get(point) ?: Double.MAX_VALUE) / sphere.radiusKm
            var boundCosine = cos(boundRadians.coerceAtMost(PI)); var boundSine = sin(boundRadians.coerceAtMost(PI))
            for (arc in 0 until count) {
                if (accepts != null && !accepts.accepts(point, arc)) continue
                // Passed over where its start lies beyond the bound and its length: the angle is read by
                // its cosine, cos(bound + length), only where that angle is large enough for the cosine to
                // resolve it far inside the margin.
                val passAngle = boundRadians + lengthRadians[arc]
                if (passAngle < PI && passAngle > SMALLEST_PASS_RADIANS) {
                    val threshold = boundCosine * lengthCosine[arc] - boundSine * lengthSine[arc]
                    if (startX[arc] * px + startY[arc] * py + startZ[arc] * pz < threshold) continue
                }
                val km = arcs.angleTo(arc, px, py, pz) * sphere.radiusKm
                if (km < bestKm) {
                    bestKm = km; bestArc = arc; allToAnEnd = arcs.measuresToAnEnd(arc, px, py, pz)
                    val radians = km / sphere.radiusKm
                    if (radians < boundRadians) { boundRadians = radians; boundCosine = cos(radians); boundSine = sin(radians) }
                } else if (km == bestKm) {
                    allToAnEnd = allToAnEnd && arcs.measuresToAnEnd(arc, px, py, pz)
                }
            }
            nearestArc[point] = bestArc
            nearestKm[point] = bestKm
            toAnEnd[point] = allToAnEnd
        }
        return Nearest(nearestArc, nearestKm, toAnEnd)
    }

    /**
     * The cap signature: of the supercontinent points within [REACH_KM] of the suture they read
     * ([marked]), those whose every nearest arc measures them to one of its ends ([toAnEnd]: bends
     * and caps alike), and of those, the ones read to a free end or an isolated place as
     * [endCensus] finds them ([toAFreeEnd]: the caps).
     */
    class Caps(val marked: Int, val toAnEnd: Int, val toAFreeEnd: Int)

    fun caps(view: AssemblyView, lines: Lines, nearest: Nearest): Caps {
        val sphere = view.sphere
        val census = endCensus(view, lines)
        val capCenters = census.freeEnds + census.isolatedPlaces
        var marked = 0; var toAnEnd = 0; var toAFreeEnd = 0
        for (cell in 0 until sphere.cellCount) {
            if (!view.supercontinent[cell] || view.sutureDistanceKm[cell] >= REACH_KM) continue
            marked++
            if (!nearest.toAnEnd[cell]) continue
            toAnEnd++
            val arc = nearest.nearestArc[cell]
            val start = view.sutures.arcs.endOf(arc, 0)
            val end = view.sutures.arcs.endOf(arc, 1)
            val px = sphere.x[cell]; val py = sphere.y[cell]; val pz = sphere.z[cell]
            val measured = if (GreatCircleArcs.angleBetween(px, py, pz, start[0], start[1], start[2]) <= GreatCircleArcs.angleBetween(px, py, pz, end[0], end[1], end[2])) start else end
            if (capCenters.any { GreatCircleArcs.angleBetween(it[0], it[1], it[2], measured[0], measured[1], measured[2]) < TOLERANCE }) toAFreeEnd++
        }
        return Caps(marked, toAnEnd, toAFreeEnd)
    }

    /** Whether the pair [key] parts two labels that differ in craton and in block both. */
    fun partsBoth(view: AssemblyView, key: Int): Boolean {
        val low = key / view.labelCount
        val high = key % view.labelCount
        return low % view.cratonCount != high % view.cratonCount && low / view.cratonCount != high / view.cratonCount
    }

    /** The collision's own thickening at [distanceKm] from its suture, km: the build's law. */
    fun thickeningKm(distanceKm: Double): Double = TectonicHistory.TIBET_EXCESS_KM * exp(-distanceKm / TectonicHistory.BELT_EFOLD_KM)

    /**
     * A vertex where two or more lines meet: its place, the sector its distance reads to it alone,
     * degrees, whether it straddles the coast, and the arcs of the lines that meet there.
     */
    class Vertex(val x: Double, val y: Double, val z: Double, val exposedDegrees: Double, val lines: Int, val coastal: Boolean, val lineArcs: List<Int>)

    /**
     * Every vertex within reach of land, and the sector about it whose points read their distance
     * to the vertex itself: the widest wedge between the lines leaving it, less a half turn. At a
     * bend between two lines that is the bend's turn; at a junction of three it is zero unless one
     * wedge is wider than a half turn. A vertex straddles the coast where the triangles its lines
     * are heard from hold points both on and off the supercontinent.
     */
    fun vertices(view: AssemblyView, lines: Lines = Lines(view)): List<Vertex> {
        val arcs = lines.arcs
        val ends = lines.ends
        val found = ArrayList<Vertex>()
        for (arc in 0 until arcs.count) {
            if (!lines.isLine(arc)) continue
            for (which in 0..1) {
                val end = 2 * arc + which
                val sharing = lines.linesSharing(end)
                if (sharing.isEmpty()) continue
                // Each vertex once: from its lowest line's end.
                if (sharing.any { it < arc }) continue
                val vx = ends.x(end); val vy = ends.y(end); val vz = ends.z(end)
                if (!withinReachOfLand(view, vx, vy, vz)) continue
                // A frame in the plane tangent at the vertex.
                var ex = -vy; var ey = vx; var ez = 0.0
                var length = sqrt(ex * ex + ey * ey + ez * ez)
                if (length < 1e-6) { ex = 1.0; ey = 0.0; ez = 0.0; length = 1.0 }
                ex /= length; ey /= length; ez /= length
                val nx = vy * ez - vz * ey; val ny = vz * ex - vx * ez; val nz = vx * ey - vy * ex
                val bearings = ArrayList<Double>()
                var on = false; var off = false
                for (line in listOf(arc) + sharing) {
                    // The line's other end: the one that does not match the vertex.
                    val start = 2 * line
                    val atStart = GreatCircleArcs.angleBetween(vx, vy, vz, ends.x(start), ends.y(start), ends.z(start)) < TOLERANCE
                    val far = if (atStart) start + 1 else start
                    val dot = ends.x(far) * vx + ends.y(far) * vy + ends.z(far) * vz
                    val tx = ends.x(far) - dot * vx; val ty = ends.y(far) - dot * vy; val tz = ends.z(far) - dot * vz
                    bearings.add(atan2(tx * nx + ty * ny + tz * nz, tx * ex + ty * ey + tz * ez))
                    for (index in arcs.seedStart[line] until arcs.seedStart[line + 1]) {
                        if (view.supercontinent[arcs.seedPoints[index]]) on = true else off = true
                    }
                }
                bearings.sort()
                var widest = 0.0
                for (index in bearings.indices) {
                    val next = if (index + 1 < bearings.size) bearings[index + 1] else bearings[0] + 2 * PI
                    widest = maxOf(widest, next - bearings[index])
                }
                found.add(Vertex(vx, vy, vz, Math.toDegrees((widest - PI).coerceAtLeast(0.0)), bearings.size, on && off, listOf(arc) + sharing))
            }
        }
        return found
    }

    /**
     * Which families each arc's line is of, one bit each, the cratons' first: the families of the
     * crossing it starts at, every arc starting at a crossing's own place copied to the bit.
     */
    fun familyMasks(view: AssemblyView): (Int) -> Int {
        val crossings = view.sutures.crossings
        val masks = HashMap<List<Long>, Int>()
        for (index in 0 until crossings.count) masks.merge(List(3) { crossings.positions[3 * index + it].toRawBits() }, crossings.familyMasks[index], Int::or)
        val arcs = view.sutures.arcs
        return { arc -> arcs.endOf(arc, 0).let { start -> masks[List(3) { start[it].toRawBits() }] ?: 0 } }
    }

    /**
     * An end where a collision's line ends ([SutureField.endsACollision]): its place; the lines that
     * leave it and their bearings counterclockwise off the collision's own, degrees; on each side of
     * the collision's line the sector of that side's wedge beyond the line's normal plane, degrees,
     * counterclockwise and clockwise, where a point of the side reads its distance to the end itself;
     * and whether a line leaves straight on, on the collision's own great circle beyond the end
     * within the arcs' own tolerance, as a split middle's two halves do.
     */
    class CollisionEnd(
        val end: Int, val x: Double, val y: Double, val z: Double, val lines: Int,
        val otherBearingsDegrees: List<Double>, val sectorCcwDegrees: Double, val sectorCwDegrees: Double,
        val straightOn: Boolean, val straightOnArcs: List<Int>
    )

    /** Every collision's end under [marking] within [REACH_KM] of land, each line's once ([Lines]). */
    fun collisionEnds(view: AssemblyView, marking: SutureMarking, lines: Lines = Lines(view)): List<CollisionEnd> {
        val arcs = lines.arcs
        val ends = lines.ends
        val ending = view.sutures.endsACollision(marking)
        val found = ArrayList<CollisionEnd>()
        for (arc in 0 until arcs.count) {
            if (!lines.isLine(arc)) continue
            for (which in 0..1) {
                val end = 2 * arc + which
                if (!ending[end]) continue
                val vx = ends.x(end); val vy = ends.y(end); val vz = ends.z(end)
                if (!withinReachOfLand(view, vx, vy, vz)) continue
                val frame = TangentFrame(vx, vy, vz)
                fun farOf(line: Int): Int {
                    val atStart = GreatCircleArcs.angleBetween(vx, vy, vz, ends.x(2 * line), ends.y(2 * line), ends.z(2 * line)) < TOLERANCE
                    return if (atStart) 2 * line + 1 else 2 * line
                }
                fun bearingOf(line: Int) = farOf(line).let { far -> frame.bearingOf(ends.x(far), ends.y(far), ends.z(far)) }
                val own = bearingOf(arc)
                val sharing = lines.linesSharing(end)
                val others = sharing.map { (bearingOf(it) - own).mod(2 * PI) }
                // The next line about the end either way round, a whole turn where there is none.
                val ccw = others.minOrNull() ?: (2 * PI)
                val cw = others.maxOrNull()?.let { 2 * PI - it } ?: (2 * PI)
                fun beyondNormal(wedge: Double) = Math.toDegrees((min(wedge, 1.5 * PI) - 0.5 * PI).coerceAtLeast(0.0))
                // Straight on: the line's far end on the collision's own great circle, on the far side of the end.
                val normal = arcNormal(arcs, arc)
                val ownFar = farOf(arc)
                val straight = sharing.filter { line ->
                    val far = farOf(line)
                    val offCircle = asin(abs(ends.x(far) * normal[0] + ends.y(far) * normal[1] + ends.z(far) * normal[2]).coerceAtMost(1.0))
                    val beyond = (ends.x(far) - vx) * (ends.x(ownFar) - vx) + (ends.y(far) - vy) * (ends.y(ownFar) - vy) + (ends.z(far) - vz) * (ends.z(ownFar) - vz) < 0.0
                    offCircle < TOLERANCE && beyond
                }
                found.add(CollisionEnd(end, vx, vy, vz, sharing.size + 1, others.map { Math.toDegrees(it) }, beyondNormal(ccw), beyondNormal(cw), straight.isNotEmpty(), straight))
            }
        }
        return found
    }

    /** [arc]'s unit normal, its start crossed with its end; the arc must not be one place. */
    fun arcNormal(arcs: GreatCircleArcs, arc: Int): DoubleArray {
        val a = arcs.endOf(arc, 0)
        val b = arcs.endOf(arc, 1)
        val nx = a[1] * b[2] - a[2] * b[1]; val ny = a[2] * b[0] - a[0] * b[2]; val nz = a[0] * b[1] - a[1] * b[0]
        val length = sqrt(nx * nx + ny * ny + nz * nz)
        return doubleArrayOf(nx / length, ny / length, nz / length)
    }

    /** The end of [arc] the unit vector given reads its distance to, `2 * arc + which`, or null where its foot lies on the arc. */
    fun endRead(arcs: GreatCircleArcs, arc: Int, px: Double, py: Double, pz: Double): Int? {
        if (!arcs.measuresToAnEnd(arc, px, py, pz)) return null
        val start = arcs.endOf(arc, 0)
        val end = arcs.endOf(arc, 1)
        val toStart = GreatCircleArcs.angleBetween(px, py, pz, start[0], start[1], start[2])
        val toEnd = GreatCircleArcs.angleBetween(px, py, pz, end[0], end[1], end[2])
        return 2 * arc + if (toStart <= toEnd) 0 else 1
    }

    /** The two cratons the pair [key] parts, by its two labels modulo the craton count. */
    fun cratonsOf(view: AssemblyView, key: Int): Pair<Int, Int> =
        (key / view.labelCount) % view.cratonCount to (key % view.labelCount) % view.cratonCount

    /** Whether the point [cell]'s craton is one of the two the pair of [arc] parts. */
    fun cratonOfPair(view: AssemblyView, cell: Int, arc: Int): Boolean {
        val label = view.label[cell]
        if (label < 0) return false
        val (low, high) = cratonsOf(view, view.sutures.pairKey[arc])
        val craton = label % view.cratonCount
        return craton == low || craton == high
    }

    /** A frame in the plane tangent at a unit vector, for bearings about it. */
    class TangentFrame(private val vx: Double, private val vy: Double, private val vz: Double) {
        private val ex: Double; private val ey: Double; private val ez: Double
        private val nx: Double; private val ny: Double; private val nz: Double

        init {
            var x = -vy; var y = vx; var z = 0.0
            var length = sqrt(x * x + y * y + z * z)
            if (length < POLE_GUARD) { x = 1.0; y = 0.0; z = 0.0; length = 1.0 }
            ex = x / length; ey = y / length; ez = z / length
            nx = vy * ez - vz * ey; ny = vz * ex - vx * ez; nz = vx * ey - vy * ex
        }

        /** The bearing of the unit vector given about the frame's place, radians. */
        fun bearingOf(x: Double, y: Double, z: Double): Double {
            val dot = x * vx + y * vy + z * vz
            val tx = x - dot * vx; val ty = y - dot * vy; val tz = z - dot * vz
            return atan2(tx * nx + ty * ny + tz * nz, tx * ex + ty * ey + tz * ez)
        }

        private companion object {
            /** Within this of the pole the east direction is taken along x, where the meridians meet. */
            const val POLE_GUARD = 1e-6
        }
    }

    /**
     * Where a line's pair changes: every vertex whose lines carry more than one pair, by what the
     * vertex is: a triangle's centroid, a split middle, a middle where a pair that parts both a
     * craton and a block meets one that parts one of them (the two families' lines merging off the
     * coast), or anything else.
     */
    class KeyChanges(val atCentroids: Int, val atMiddles: Int, val atBothChangeMerges: Int, val elsewhere: Int, val elsewhereAt: List<String>)

    fun keyChanges(view: AssemblyView, lines: Lines = Lines(view)): KeyChanges {
        val arcs = lines.arcs
        val ends = lines.ends
        val keys = view.sutures.pairKey
        val kinds = view.sutures.endKinds
        var centroids = 0; var middles = 0; var merges = 0; var elsewhere = 0
        val elsewhereAt = ArrayList<String>()
        for (arc in 0 until arcs.count) {
            if (!lines.isLine(arc)) continue
            for (which in 0..1) {
                val end = 2 * arc + which
                val sharing = lines.linesSharing(end)
                if (sharing.isEmpty() || sharing.any { it < arc }) continue
                val group = listOf(arc) + sharing
                val pairs = group.map { keys[it] }.toSet()
                if (pairs.size < 2) continue
                val vx = ends.x(end); val vy = ends.y(end); val vz = ends.z(end)
                if (!withinReachOfLand(view, vx, vy, vz)) continue
                // The kinds of every end at the vertex.
                val vertexKinds = HashSet<Byte>()
                ends.forEachMatching(vx, vy, vz) { other -> vertexKinds.add(kinds[other]) }
                when {
                    SutureField.END_AT_CENTROID in vertexKinds -> centroids++
                    SutureField.END_AT_MIDDLE in vertexKinds ->
                        if (pairs.any { partsBoth(view, it) } && pairs.any { !partsBoth(view, it) }) merges++ else middles++
                    else -> {
                        elsewhere++
                        if (elsewhereAt.size < WHERE_LISTED) elsewhereAt.add(latLon(vx, vy, vz))
                    }
                }
            }
        }
        return KeyChanges(centroids, middles, merges, elsewhere, elsewhereAt)
    }

    /** How many distinct crossed edges the neighbor graph's triangles hold none, one, two, or three and more times; all, and those within reach of land. */
    class EdgeIncidence(val all: IntArray, val withinReach: IntArray, val oneTriangleWithinReachAt: List<String>)

    fun edgeIncidence(view: AssemblyView): EdgeIncidence {
        val sphere = view.sphere
        val crossings = view.sutures.crossings
        val held = HashMap<Long, Int>()
        for (index in 0 until crossings.count) held[crossings.edges[index]] = 0
        sphere.forEachTriangle { first, second, third ->
            for (edge in longArrayOf(edgeKey(first, second), edgeKey(first, third), edgeKey(second, third))) {
                val count = held[edge] ?: continue
                held[edge] = count + 1
            }
        }
        val all = IntArray(INCIDENCE_BINS)
        val within = IntArray(INCIDENCE_BINS)
        val oneAt = ArrayList<String>()
        for ((edge, count) in held) {
            val bin = min(count, INCIDENCE_BINS - 1)
            all[bin]++
            val i = (edge ushr 32).toInt()
            val j = (edge and 0xFFFFFFFFL).toInt()
            val near = withinReachOfLand(view, sphere.x[i], sphere.y[i], sphere.z[i]) || withinReachOfLand(view, sphere.x[j], sphere.y[j], sphere.z[j])
            if (near) {
                within[bin]++
                if (count == 1 && oneAt.size < WHERE_LISTED) oneAt.add(latLon(sphere.x[i], sphere.y[i], sphere.z[i]))
            }
        }
        return EdgeIncidence(all, within, oneAt)
    }

    private fun edgeKey(low: Int, high: Int): Long = (low.toLong() shl 32) or high.toLong()

    /**
     * The coastal crossings (one end of the edge on the supercontinent, one off) that lie farther
     * than one neighbor's reach ([FibonacciSphere.NEIGHBOR_REACH_SPACINGS]) from every land crossing
     * of their families: lines born in straits, where two shores face each other and no line of the
     * land continues out. Their places, unit vectors, and the count of coastal crossings.
     */
    fun straitBorn(view: AssemblyView): Pair<List<DoubleArray>, Int> {
        val sphere = view.sphere
        val crossings = view.sutures.crossings
        val reachRadians = FibonacciSphere.NEIGHBOR_REACH_SPACINGS * sphere.spacingRadians
        fun endsOf(index: Int) = (crossings.edges[index] ushr 32).toInt() to (crossings.edges[index] and 0xFFFFFFFFL).toInt()
        val land = (0 until crossings.count).filter { endsOf(it).let { (i, j) -> view.supercontinent[i] && view.supercontinent[j] } }
        val coastal = (0 until crossings.count).filter { endsOf(it).let { (i, j) -> view.supercontinent[i] != view.supercontinent[j] } }
        val born = ArrayList<DoubleArray>()
        for (index in coastal) {
            val px = crossings.positions[3 * index]; val py = crossings.positions[3 * index + 1]; val pz = crossings.positions[3 * index + 2]
            val continued = land.any { other ->
                crossings.familyMasks[other] and crossings.familyMasks[index] != 0 &&
                    GreatCircleArcs.angleBetween(px, py, pz, crossings.positions[3 * other], crossings.positions[3 * other + 1], crossings.positions[3 * other + 2]) <= reachRadians
            }
            if (!continued) born.add(doubleArrayOf(px, py, pz))
        }
        return born to coastal.size
    }

    /** How many end-listings a printout carries. */
    private const val WHERE_LISTED = 8

    /** A line's start this near a place, by cosine, is all that can reach it: a tenth of a radian, against arcs under a fiftieth. */
    private val NEAR_COSINE = cos(0.1)

    /**
     * What an arc's length is taken to be in the exhaustive reading's test for passing an arc over: a
     * nanoradian more than its own, six millimeters on Earth, far above the rounding of an angle
     * between unit vectors and far below anything that could decide a nearest arc.
     */
    private const val PASS_MARGIN_RADIANS = 1e-9

    /**
     * The least angle an arc is passed over at by its cosine, radians: a cosine's rounding of a few
     * parts in 1e16 is an angle of that over the angle's sine, which at a ten-thousandth of a radian
     * is a few picoradians, a thousandth of [PASS_MARGIN_RADIANS].
     */
    private const val SMALLEST_PASS_RADIANS = 1e-4

    /** Crossed edges are counted held by none, one, two, or three and more triangles. */
    const val INCIDENCE_BINS = 4
}
