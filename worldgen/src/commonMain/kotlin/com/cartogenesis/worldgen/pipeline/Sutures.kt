package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.LongMinHeap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Arcs of great circles on the unit sphere, each from one unit vector to another (one place, where
 * the two are the same), and for each the lattice points a flood first hears it at: the sources of
 * [FibonacciSphere.distanceFlood]'s second form, a line that lies between the lattice's points rather
 * than on them.
 */
internal class GreatCircleArcs private constructor(
    val count: Int,
    /** Each arc's two ends, the start's x, y, z and then the end's, six to an arc. */
    private val ends: DoubleArray,
    /** Arc `a`'s first points are `seedPoints[seedStart[a] until seedStart[a + 1]]`. */
    val seedStart: IntArray,
    val seedPoints: IntArray
) {
    /** Each arc's unit normal, three to an arc, and whether it is one place rather than an arc. */
    private val normals = DoubleArray(3 * count)
    private val onePlace = BooleanArray(count)

    init {
        for (arc in 0 until count) {
            val a = 6 * arc
            val nx = ends[a + 1] * ends[a + 5] - ends[a + 2] * ends[a + 4]
            val ny = ends[a + 2] * ends[a + 3] - ends[a] * ends[a + 5]
            val nz = ends[a] * ends[a + 4] - ends[a + 1] * ends[a + 3]
            val length = sqrt(nx * nx + ny * ny + nz * nz)
            if (length < SHORTEST_ARC_RADIANS) {
                onePlace[arc] = true
            } else {
                normals[3 * arc] = nx / length
                normals[3 * arc + 1] = ny / length
                normals[3 * arc + 2] = nz / length
            }
        }
    }

    /**
     * The angle at the sphere's center from the unit vector ([px], [py], [pz]) to the nearest place on
     * [arc], radians: to the great circle itself where the place's foot on it lies between the ends,
     * and to the nearer end where it does not.
     */
    fun angleTo(arc: Int, px: Double, py: Double, pz: Double): Double {
        val a = 6 * arc
        val ax = ends[a]; val ay = ends[a + 1]; val az = ends[a + 2]
        if (onePlace[arc]) return angleBetween(px, py, pz, ax, ay, az)
        val nx = normals[3 * arc]; val ny = normals[3 * arc + 1]; val nz = normals[3 * arc + 2]
        if (footLiesBetweenEnds(arc, px, py, pz)) return asin(abs(px * nx + py * ny + pz * nz).coerceAtMost(1.0))
        return min(angleBetween(px, py, pz, ax, ay, az), angleBetween(px, py, pz, ends[a + 3], ends[a + 4], ends[a + 5]))
    }

    /**
     * Whether [angleTo] measures the unit vector ([px], [py], [pz]) to one of [arc]'s ends rather
     * than to the great circle between them: the place's foot falls off the arc, or the arc is one
     * place. Where it does, the distance's level sets about that end are circles.
     */
    fun measuresToAnEnd(arc: Int, px: Double, py: Double, pz: Double): Boolean =
        onePlace[arc] || !footLiesBetweenEnds(arc, px, py, pz)

    /**
     * The foot lies between the ends where the place is on the end's side of the start's
     * perpendicular plane and on the start's side of the end's: (a x p) . n and (p x b) . n.
     */
    private fun footLiesBetweenEnds(arc: Int, px: Double, py: Double, pz: Double): Boolean {
        val a = 6 * arc
        val ax = ends[a]; val ay = ends[a + 1]; val az = ends[a + 2]
        val bx = ends[a + 3]; val by = ends[a + 4]; val bz = ends[a + 5]
        val nx = normals[3 * arc]; val ny = normals[3 * arc + 1]; val nz = normals[3 * arc + 2]
        val afterStart = (ay * pz - az * py) * nx + (az * px - ax * pz) * ny + (ax * py - ay * px) * nz
        val beforeEnd = (py * bz - pz * by) * nx + (pz * bx - px * bz) * ny + (px * by - py * bx) * nz
        return afterStart >= 0.0 && beforeEnd >= 0.0
    }

    /** [arc]'s start, where [end] is 0, or its end, where it is 1: a unit vector, copied. */
    fun endOf(arc: Int, end: Int): DoubleArray = ends.copyOfRange(6 * arc + 3 * end, 6 * arc + 3 * end + 3)

    /** Whether [arc] is one place, its ends closer than [SHORTEST_ARC_RADIANS]. */
    fun isOnePlace(arc: Int): Boolean = onePlace[arc]

    /** Arcs gathered one at a time, each with the points it is first heard at. */
    class Builder {
        private var ends = DoubleArray(6 * 64)
        private var seedStart = IntArray(65)
        private var seedPoints = IntArray(256)
        var count = 0
            private set
        private var seeds = 0

        /** Adds the arc from [start] to [end] (unit vectors), first heard at [points]; returns its number. */
        fun add(start: DoubleArray, end: DoubleArray, vararg points: Int): Int {
            if (6 * (count + 1) > ends.size) ends = ends.copyOf(ends.size * 2)
            if (count + 2 > seedStart.size) seedStart = seedStart.copyOf(seedStart.size * 2)
            start.copyInto(ends, 6 * count)
            end.copyInto(ends, 6 * count + 3)
            for (point in points) {
                if (seeds == seedPoints.size) seedPoints = seedPoints.copyOf(seedPoints.size * 2)
                seedPoints[seeds++] = point
            }
            seedStart[count + 1] = seeds
            return count++
        }

        fun build(): GreatCircleArcs = GreatCircleArcs(count, ends.copyOf(6 * count), seedStart.copyOf(count + 1), seedPoints.copyOf(seeds))
    }

    companion object {
        /**
         * An arc whose ends lie closer than this, radians, is one place: a millionth of a radian is
         * six meters on Earth, far under any lattice's spacing, and above the rounding of a cross
         * product of unit vectors.
         */
        const val SHORTEST_ARC_RADIANS = 1e-6

        /** The angle between two unit vectors, from their cross and dot products, which keeps its digits at small angles. */
        fun angleBetween(ax: Double, ay: Double, az: Double, bx: Double, by: Double, bz: Double): Double {
            val cx = ay * bz - az * by
            val cy = az * bx - ax * bz
            val cz = ax * by - ay * bx
            return atan2(sqrt(cx * cx + cy * cy + cz * cz), ax * bx + ay * by + az * bz)
        }

        /** The unit vector [share] of the way from [first] to [second], along the chord and back onto the sphere. */
        fun between(first: DoubleArray, second: DoubleArray, share: Double): DoubleArray {
            val x = first[0] + share * (second[0] - first[0])
            val y = first[1] + share * (second[1] - first[1])
            val z = first[2] + share * (second[2] - first[2])
            val length = sqrt(x * x + y * y + z * z)
            return doubleArrayOf(x / length, y / length, z / length)
        }
    }
}

/**
 * The cratons' domains: each point's nearest seed along a path whose every step between neighbors
 * costs its length times the mean of [roughness] at its two ends, a Dijkstra flood across the
 * lattice's neighbors that enters only the [allowed] points. Seeds start at cost nothing, the heap
 * orders by cost and then by point so ties go the same way every run, and a point is taken over
 * only by a strictly cheaper path.
 *
 * [label] is the label of the seed each point is reached from, -1 where none reaches; [cost] the
 * path's cost, km of the rough metric. A seed need not be allowed: it holds its own label and cost
 * and passes them on, and nothing enters it. [costFrom] asks how cheaply another domain reaches a
 * point across its edge, which is what places the boundary between two lattice points
 * ([SutureField]).
 */
internal class CratonFlood(
    private val sphere: FibonacciSphere,
    allowed: BooleanArray,
    /** The rough metric at every point, the noise [stepCostKm] reads; defined on the whole sphere. */
    val roughness: DoubleArray,
    seedCells: IntArray,
    seedLabels: IntArray
) {
    /** The cratons' own flood: each seed labeled by its index in [seeds]. */
    constructor(sphere: FibonacciSphere, allowed: BooleanArray, roughness: DoubleArray, seeds: List<Int>) :
        this(sphere, allowed, roughness, seeds.toIntArray(), IntArray(seeds.size) { it })

    val label = IntArray(sphere.cellCount) { -1 }
    val cost = DoubleArray(sphere.cellCount) { Double.MAX_VALUE }

    init {
        val heap = LongMinHeap(sphere.cellCount)
        for (index in seedCells.indices) {
            val cell = seedCells[index]
            cost[cell] = 0.0
            label[cell] = seedLabels[index]
            heap.push(floodKey(0.0, cell))
        }
        while (!heap.isEmpty()) {
            val key = heap.pop()
            val cell = (key and 0xFFFFFFFFL).toInt()
            // An entry is stale when its point has since been reached more cheaply. The key holds
            // the cost rounded to a float, so it is compared with the point's cost rounded the same
            // way: compared with the cost itself, an entry rounded up was taken for stale, and that
            // point never passed its cost on.
            if (Float.fromBits((key ushr 32).toInt()) != cost[cell].toFloat()) continue
            val here = cost[cell]
            for (index in sphere.neighborStart[cell] until sphere.neighborStart[cell + 1]) {
                val next = sphere.neighbors[index]
                if (!allowed[next]) continue
                val step = stepCostKm(cell, next)
                if (here + step < cost[next]) {
                    cost[next] = here + step
                    label[next] = label[cell]
                    heap.push(floodKey(cost[next], next))
                }
            }
        }
    }

    /** What the step between two neighbors costs: its length times the mean roughness at its ends, never under a tenth. */
    fun stepCostKm(from: Int, to: Int): Double =
        sphere.distanceKm(from, to) * 0.5 * (roughness[from] + roughness[to]).coerceAtLeast(MIN_ROUGHNESS_SUM)

    /**
     * The cheapest the domain [other] reaches [cell] in one step from its own points: the least of
     * a neighbor of [other]'s cost and the step from it, or [Double.MAX_VALUE] where no neighbor is
     * [other]'s. Every neighbor carrying the label counts: a point carries one only where the flood
     * reached it or seeded it, so on the cratons' own flood these are its allowed points, and on the
     * shores' they include the seeds on land.
     */
    fun costFrom(cell: Int, other: Int): Double {
        var best = Double.MAX_VALUE
        for (index in sphere.neighborStart[cell] until sphere.neighborStart[cell + 1]) {
            val next = sphere.neighbors[index]
            if (label[next] != other) continue
            best = min(best, cost[next] + stepCostKm(next, cell))
        }
        return best
    }

    private fun floodKey(costKm: Double, cell: Int): Long =
        (costKm.toFloat().toRawBits().toLong() shl 32) or cell.toLong()

    private companion object {
        /** The least the two ends' roughness may sum to, so no step costs nothing. */
        const val MIN_ROUGHNESS_SUM = 0.1
    }
}

/**
 * The supercontinent's sutures as continuous lines: where two cratons' domains meet, or two
 * docked blocks' covers, placed between the lattice's points by interpolation and joined into arcs,
 * each carrying the pair it parts (docs/DESIGN_LEDGER.md, CA1).
 *
 * A boundary drawn on the lattice's cells is a staircase: where it runs within some fifteen degrees
 * of one of the spiral's local axes it sits on one row of points for hundreds of kilometers, and a
 * distance measured from those points is a line parallel to the row (docs/CONVENTIONS.md, rule 13).
 * So the line is placed on every edge between neighbors of two domains, at the zero of a quantity
 * that changes sign across it, and the flood measures from the line itself.
 *
 * - **Between two cratons' domains**, labels A and B on edge (i, j): `g_i = costFrom_B(i) - cost(i)`
 *   and `g_j = costFrom_A(j) - cost(j)`, each how much dearer the other domain reaches the point, nothing
 *   on the boundary itself; the crossing lies at `t = g_i / (g_i + g_j)` from i. A missing
 *   `costFrom`, or both nothing, puts it halfway.
 * - **Between two blocks' covers**, the second family: a point belongs to the earliest block whose
 *   reach covers it, so the boundary is the zero of the earlier block's reach less the cover's
 *   threshold, `h`, and the crossing lies at `t = h_i / (h_i - h_j)`, halfway where the two are equal.
 * - Where an edge crosses both, the two crossings are ordered along it, so each parts the labels on
 *   its two sides: the region between them has the one's craton and the other's block.
 *
 * A boundary on a sphere has no free end: it closes, or meets others at a junction. So the domains
 * are carried off the coast ([shoreOf]): the sea beside a coast belongs to that coast's domain, as a
 * passive margin's basement does to the craton behind it, and where two shores of different labels
 * face each other the boundary runs between them, equidistant in the cratons' own metric. On an edge
 * with an end off the supercontinent the crossing lies at `t = g_i / (g_i + g_j)` on the shores'
 * flood, keyed by the two full labels facing each other, and is a crossing of each family whose part
 * of the label changes there, one place for both. A line of the land that reaches the coast runs on
 * from it, and ends only where a third domain meets it.
 *
 * Crossings are joined per triangle of the neighbor graph, each family apart: two crossings make an
 * arc between them, three meet at their centroid. A crossing no triangle joins is a place of its own,
 * heard at its edge's ends. An arc whose two ends part different pairs carries each pair over its own
 * half. Each arc is first heard at its triangle's corners.
 *
 * Only a pair that touched on land is a collision: an arc of any other pair, two shores facing across
 * a strait, keeps the partition closed and is read as no suture at all ([measure]).
 *
 * Built without the shores' flood, the sutures stop at the coast as they once did ([openEnds]): a
 * triangle with a corner off the supercontinent holds one crossing and makes it a place of its own,
 * and the flood is held to the supercontinent. Kept for the guards' controls alone.
 */
internal class SutureField private constructor(
    val arcs: GreatCircleArcs,
    /** Each arc's pair, `low * labelCount + high` of the two labels it parts. */
    val pairKey: IntArray,
    /**
     * Per arc, whether the pair it parts ever touched on land: the two labels faced each other across
     * an edge between two supercontinent points, or a crossing there carried the pair.
     */
    val touchesOnLand: BooleanArray,
    /** The crossings the arcs were joined from, for the guards ([SutureCrossings]). */
    val crossings: SutureCrossings,
    /**
     * What each arc's two ends are, two to an arc, start first: [END_AT_CROSSING], [END_AT_MIDDLE]
     * or [END_AT_CENTROID]. An arc always starts at a crossing; the guards read where a line's pair
     * changes from this.
     */
    val endKinds: ByteArray,
    /** Whether the sutures stop at the coast, as they were once built: the guards' control alone. */
    val openEnds: Boolean
) {

    /**
     * Every [reported] point's distance from the nearest suture, km, and that suture's pair key, -1
     * and [Double.MAX_VALUE] where none reaches ([measure]).
     */
    fun distances(sphere: FibonacciSphere, reported: BooleanArray, reachKm: Double = Double.MAX_VALUE): Pair<DoubleArray, IntArray> =
        measure(sphere, reported, reachKm).let { it.distanceKm to it.pair }

    /**
     * Every [reported] point's distance from its nearest suture, km, and that suture's pair key,
     * with each point's nearest arc and its distance beside them, before any point is withheld
     * ([SutureDistances]).
     *
     * The flood crosses the whole sphere, so an arc whose triangle lies wholly off the
     * supercontinent is heard on the land across a bay from it, and land the supercontinent's own
     * outline cuts off from the rest hears the arcs between; each reported point's nearest arc is
     * then read exactly ([readExactly]). A point whose nearest arc parts a pair that never touched on
     * land reads no suture, as a point beyond every suture's reach does: the partition stays closed,
     * and no collision is invented where two shores face each other across the sea. With [openEnds]
     * the flood is held to the [reported] points and its reading is kept, as it once was.
     */
    fun measure(sphere: FibonacciSphere, reported: BooleanArray, reachKm: Double = Double.MAX_VALUE): SutureDistances {
        if (arcs.count == 0) {
            val none = DoubleArray(sphere.cellCount) { Double.MAX_VALUE }
            val noArc = IntArray(sphere.cellCount) { -1 }
            return SutureDistances(none, noArc.copyOf(), none.copyOf(), noArc)
        }
        val (distanceKm, arc) = sphere.distanceFlood(arcs, if (openEnds) reported else null, reachKm)
        if (!openEnds) readExactly(sphere, reported, reachKm, distanceKm, arc)
        fun reads(point: Int) = reported[point] && arc[point] >= 0 && touchesOnLand[arc[point]]
        return SutureDistances(
            DoubleArray(sphere.cellCount) { if (reads(it)) distanceKm[it] else Double.MAX_VALUE },
            IntArray(sphere.cellCount) { if (reads(it)) pairKey[arc[it]] else -1 },
            distanceKm,
            arc
        )
    }

    /**
     * Each [reported] point's nearest arc read exactly, in place of the flood's [distanceKm] and
     * [arc]: the least `angleTo * radiusKm` over every arc, ties to the lower arc, the flood's own
     * rule put to all arcs. The flood hears an arc only where it won next to a point, so where the
     * lines' many short arcs pinch one another's nearest points thinner than the lattice's step it
     * gives a point a neighbor of its nearest arc, a few meters to kilometers farther, or a tie to
     * whichever arc reached it first: on the guards' worlds a third of the supercontinent's points,
     * and near as many where every point's arc is offered two and three steps out
     * (docs/DESIGN_LEDGER.md, CA1b).
     *
     * The flood's reading bounds the search. Each arc is filed under the first lattice point it is
     * heard at, a corner of its triangle or an end of its edge; its start lies on an edge of that
     * triangle, so within two neighbor reaches ([FibonacciSphere.NEIGHBOR_REACH_SPACINGS]) of the
     * point it is filed under, and an arc nearer a point than the bound has its start within the
     * bound and its own length of the point. So every arc that could be nearer, or tie, is filed
     * under a lattice point within the bound, the longest arc's length and two reaches, and all of
     * those are read.
     */
    private fun readExactly(sphere: FibonacciSphere, reported: BooleanArray, reachKm: Double, distanceKm: DoubleArray, arc: IntArray) {
        val filedStart = IntArray(sphere.cellCount + 1)
        for (each in 0 until arcs.count) filedStart[arcs.seedPoints[arcs.seedStart[each]] + 1]++
        for (cell in 0 until sphere.cellCount) filedStart[cell + 1] += filedStart[cell]
        val filed = IntArray(arcs.count)
        val cursor = filedStart.copyOf()
        for (each in 0 until arcs.count) filed[cursor[arcs.seedPoints[arcs.seedStart[each]]]++] = each
        var longestRadians = 0.0
        for (each in 0 until arcs.count) {
            val start = arcs.endOf(each, 0)
            val end = arcs.endOf(each, 1)
            longestRadians = max(longestRadians, GreatCircleArcs.angleBetween(start[0], start[1], start[2], end[0], end[1], end[2]))
        }
        val paddingRadians = longestRadians + 2 * FibonacciSphere.NEIGHBOR_REACH_SPACINGS * sphere.spacingRadians + ROUNDING_RADIANS
        val radiusKm = sphere.radiusKm
        parallelChunks(0, sphere.cellCount) { from, to ->
            for (point in from until to) {
                if (!reported[point]) continue
                val px = sphere.x[point]; val py = sphere.y[point]; val pz = sphere.z[point]
                var bestKm = distanceKm[point]
                var bestArc = arc[point]
                val boundKm = if (bestArc >= 0) bestKm else reachKm
                val searchRadians = if (boundKm >= PI * radiusKm) PI else min(PI, boundKm / radiusKm + paddingRadians)
                sphere.forEachWithin(px, py, pz, searchRadians) { cell, _ ->
                    for (index in filedStart[cell] until filedStart[cell + 1]) {
                        val candidate = filed[index]
                        val km = arcs.angleTo(candidate, px, py, pz) * radiusKm
                        if (km > reachKm) continue
                        if (km < bestKm || (km == bestKm && (bestArc < 0 || candidate < bestArc))) {
                            bestKm = km
                            bestArc = candidate
                        }
                    }
                }
                distanceKm[point] = bestKm
                arc[point] = bestArc
            }
        }
    }

    companion object {
        /** Which kind of boundary a crossing is on. */
        private const val CRATON_FAMILY = 0
        private const val BLOCK_FAMILY = 1
        private const val FAMILIES = 2

        /** What an arc's end is ([endKinds]): a crossing's own place, the middle between two crossings of different pairs, a triangle's centroid. */
        const val END_AT_CROSSING: Byte = 0
        const val END_AT_MIDDLE: Byte = 1
        const val END_AT_CENTROID: Byte = 2

        /** Where a crossing lies along its edge when the two ends cannot place it: halfway. */
        private const val HALFWAY = 0.5

        /**
         * What the exact reading adds to an angle for the rounding of the angles it bounds by,
         * radians: a nanoradian, six millimeters on Earth, far above the rounding of an angle
         * between unit vectors and far below any distance that decides a nearest arc.
         */
        private const val ROUNDING_RADIANS = 1e-9

        /**
         * The domains carried off the supercontinent, the [allowed] points: a second flood of the
         * cratons' own metric seeded at every supercontinent point a craton reaches, at cost
         * nothing and carrying its full label (its craton plus its block, [blockOf] where given,
         * times [cratonCount]), that enters only the points off the supercontinent, so no land
         * label or cost moves. Every point off it ends labeled by the shore it is nearest in that
         * metric, holes inside the continent as the open sea; its [CratonFlood.cost] there is the
         * distance from that shore, and nothing on land.
         */
        fun shoreOf(sphere: FibonacciSphere, allowed: BooleanArray, cratons: CratonFlood, cratonCount: Int, blockOf: IntArray?): CratonFlood {
            val seeds = (0 until sphere.cellCount).filter { allowed[it] && cratons.label[it] >= 0 }
            val labels = IntArray(seeds.size) { cratons.label[seeds[it]] + blockOfCell(blockOf, seeds[it]) * cratonCount }
            return CratonFlood(sphere, BooleanArray(sphere.cellCount) { !allowed[it] }, cratons.roughness, seeds.toIntArray(), labels)
        }

        /** A point's block where [blockOf] names one, 0 where it does not or is not given. */
        private fun blockOfCell(blockOf: IntArray?, cell: Int) = if (blockOf == null) 0 else max(0, blockOf[cell])

        /**
         * The sutures of [cratons]' domains on the [allowed] points, and of the blocks [blockOf] names
         * where it is given: [blockMargin] is a block's reach at a point less the cover's threshold,
         * positive where the block covers it. A point's label is its craton plus its block times
         * [cratonCount], and a pair's key `low * labelCount + high`. [shore], the domains carried off
         * the supercontinent ([shoreOf]), closes every line; null, they stop at the coast
         * ([openEnds]).
         */
        fun of(
            sphere: FibonacciSphere,
            allowed: BooleanArray,
            cratons: CratonFlood,
            cratonCount: Int,
            labelCount: Int,
            blockOf: IntArray?,
            blockMargin: ((cell: Int, block: Int) -> Double)?,
            shore: CratonFlood?
        ): SutureField {
            fun blockAt(cell: Int) = blockOfCell(blockOf, cell)
            fun labelOf(craton: Int, block: Int) = craton + block * cratonCount
            fun keyOf(first: Int, second: Int) = min(first, second) * labelCount + max(first, second)
            fun onLand(cell: Int) = allowed[cell] && cratons.label[cell] >= 0
            val positions = ArrayList<DoubleArray>()
            val keys = ArrayList<Int>()
            val edgeEnds = ArrayList<Long>()
            val familyMasks = ArrayList<Int>()
            val crossingOn = Array(FAMILIES) { HashMap<Long, Int>() }
            // The pairs that touch on land: every land edge's facing labels and every land crossing's key.
            val landPairs = HashSet<Int>()
            // One crossing, a crossing of every family [familyMask] names.
            fun placeCrossing(familyMask: Int, i: Int, j: Int, share: Double, key: Int) {
                val edge = (i.toLong() shl 32) or j.toLong()
                for (family in 0 until FAMILIES) if (familyMask and (1 shl family) != 0) crossingOn[family][edge] = positions.size
                positions.add(GreatCircleArcs.between(pointOf(sphere, i), pointOf(sphere, j), share.coerceIn(0.0, 1.0)))
                keys.add(key)
                edgeEnds.add(edge)
                familyMasks.add(familyMask)
            }
            fun place(family: Int, i: Int, j: Int, share: Double, key: Int) {
                placeCrossing(1 shl family, i, j, share, key)
                landPairs.add(key)
            }
            for (i in 0 until sphere.cellCount) {
                if (shore == null && !onLand(i)) continue
                for (index in sphere.neighborStart[i] until sphere.neighborStart[i + 1]) {
                    val j = sphere.neighbors[index]
                    if (j <= i) continue
                    if (!onLand(i) || !onLand(j)) {
                        if (shore != null) placeOffTheCoast(shore, i, j, cratonCount, ::keyOf, ::placeCrossing)
                        continue
                    }
                    val cratonI = cratons.label[i]
                    val cratonJ = cratons.label[j]
                    val blockI = blockAt(i)
                    val blockJ = blockAt(j)
                    val cratonShare = if (cratonI == cratonJ) Double.NaN else {
                        val gapI = cratons.costFrom(i, cratonJ).let { if (it == Double.MAX_VALUE) Double.NaN else (it - cratons.cost[i]).coerceAtLeast(0.0) }
                        val gapJ = cratons.costFrom(j, cratonI).let { if (it == Double.MAX_VALUE) Double.NaN else (it - cratons.cost[j]).coerceAtLeast(0.0) }
                        if (gapI.isNaN() || gapJ.isNaN() || gapI + gapJ <= 0.0) HALFWAY else gapI / (gapI + gapJ)
                    }
                    val blockShare = if (blockI == blockJ || blockMargin == null) Double.NaN else {
                        val earlier = min(blockI, blockJ)
                        val marginI = blockMargin(i, earlier)
                        val marginJ = blockMargin(j, earlier)
                        if (marginI == marginJ) HALFWAY else marginI / (marginI - marginJ)
                    }
                    if (cratonI != cratonJ || blockI != blockJ) landPairs.add(keyOf(labelOf(cratonI, blockI), labelOf(cratonJ, blockJ)))
                    when {
                        cratonShare.isNaN() && blockShare.isNaN() -> {}
                        blockShare.isNaN() ->
                            place(CRATON_FAMILY, i, j, cratonShare, keyOf(labelOf(cratonI, blockI), labelOf(cratonJ, blockI)))
                        cratonShare.isNaN() ->
                            place(BLOCK_FAMILY, i, j, blockShare, keyOf(labelOf(cratonI, blockI), labelOf(cratonI, blockJ)))
                        cratonShare < blockShare -> {
                            // From i: the craton changes first, then the block.
                            place(CRATON_FAMILY, i, j, cratonShare, keyOf(labelOf(cratonI, blockI), labelOf(cratonJ, blockI)))
                            place(BLOCK_FAMILY, i, j, blockShare, keyOf(labelOf(cratonJ, blockI), labelOf(cratonJ, blockJ)))
                        }
                        else -> {
                            place(BLOCK_FAMILY, i, j, blockShare, keyOf(labelOf(cratonI, blockI), labelOf(cratonI, blockJ)))
                            place(CRATON_FAMILY, i, j, cratonShare, keyOf(labelOf(cratonI, blockJ), labelOf(cratonJ, blockJ)))
                        }
                    }
                }
            }
            val builder = GreatCircleArcs.Builder()
            val arcKeys = ArrayList<Int>()
            val endKinds = ArrayList<Byte>()
            val joined = BooleanArray(positions.size)
            fun arc(start: Int, end: DoubleArray, endKind: Byte, key: Int, vararg points: Int) {
                builder.add(positions[start], end, *points)
                arcKeys.add(key)
                endKinds.add(END_AT_CROSSING)
                endKinds.add(endKind)
            }
            val found = IntArray(3)
            sphere.forEachTriangle { first, second, third ->
                if (shore == null && !allowed[first] && !allowed[second] && !allowed[third]) return@forEachTriangle
                for (family in 0 until FAMILIES) {
                    var crossings = 0
                    for ((low, high) in TRIANGLE_EDGES) {
                        val a = if (low == 0) first else if (low == 1) second else third
                        val b = if (high == 1) second else third
                        val crossing = crossingOn[family][(a.toLong() shl 32) or b.toLong()] ?: continue
                        found[crossings++] = crossing
                    }
                    when (crossings) {
                        0 -> {}
                        // With every corner labeled a triangle holds no lone crossing: one is left
                        // for the other triangles its edge lies in.
                        1 -> if (shore == null) arc(found[0], positions[found[0]], END_AT_CROSSING, keys[found[0]], first, second, third) else continue
                        2 -> {
                            val start = found[0]
                            val end = found[1]
                            if (keys[start] == keys[end]) {
                                arc(start, positions[end], END_AT_CROSSING, keys[start], first, second, third)
                            } else {
                                val middle = GreatCircleArcs.between(positions[start], positions[end], HALFWAY)
                                arc(start, middle, END_AT_MIDDLE, keys[start], first, second, third)
                                arc(end, middle, END_AT_MIDDLE, keys[end], first, second, third)
                            }
                        }
                        else -> {
                            val centroid = centroidOf(positions[found[0]], positions[found[1]], positions[found[2]])
                            for (index in 0 until crossings) arc(found[index], centroid, END_AT_CENTROID, keys[found[index]], first, second, third)
                        }
                    }
                    for (index in 0 until crossings) joined[found[index]] = true
                }
            }
            // A crossing on an edge no triangle holds is a place of its own, heard at its edge's ends.
            for (crossing in positions.indices) {
                if (joined[crossing]) continue
                val edge = edgeEnds[crossing]
                arc(crossing, positions[crossing], END_AT_CROSSING, keys[crossing], (edge ushr 32).toInt(), (edge and 0xFFFFFFFFL).toInt())
            }
            val record = SutureCrossings(
                DoubleArray(3 * positions.size) { positions[it / 3][it % 3] },
                edgeEnds.toLongArray(), keys.toIntArray(), familyMasks.toIntArray()
            )
            return SutureField(
                builder.build(), arcKeys.toIntArray(), BooleanArray(arcKeys.size) { arcKeys[it] in landPairs }, record, endKinds.toByteArray(),
                openEnds = shore == null
            )
        }

        /**
         * The crossing on edge ([i], [j]) where an end lies off the supercontinent, on the [shore]
         * flood: `g = costFrom(other label) - cost` at each end, the crossing at `g_i / (g_i + g_j)`
         * from i, halfway should both be nothing. A land end has cost nothing and a gap of a step or
         * more, an offshore end a gap of nothing or more, the flood being a true Dijkstra's, so the
         * crossing lies on the edge. Keyed by the two full labels facing each other, whatever parts
         * of them change, and a crossing of each family whose part does: one place for both, where
         * on land the two would stand apart about the sliver between them.
         */
        private fun placeOffTheCoast(
            shore: CratonFlood,
            i: Int,
            j: Int,
            cratonCount: Int,
            keyOf: (Int, Int) -> Int,
            place: (familyMask: Int, i: Int, j: Int, share: Double, key: Int) -> Unit
        ) {
            val labelI = shore.label[i]
            val labelJ = shore.label[j]
            if (labelI < 0 || labelJ < 0 || labelI == labelJ) return
            val gapI = shore.costFrom(i, labelJ) - shore.cost[i]
            val gapJ = shore.costFrom(j, labelI) - shore.cost[j]
            val share = if (gapI + gapJ <= 0.0) HALFWAY else gapI / (gapI + gapJ)
            val cratonChanges = labelI % cratonCount != labelJ % cratonCount
            val blockChanges = labelI / cratonCount != labelJ / cratonCount
            val familyMask = (if (cratonChanges) 1 shl CRATON_FAMILY else 0) or (if (blockChanges) 1 shl BLOCK_FAMILY else 0)
            place(familyMask, i, j, share, keyOf(labelI, labelJ))
        }

        /**
         * The sutures as the lattice's cells drew them: every allowed point with a neighbor of
         * another label is a source in its own place, keyed by the first such neighbor's pair. A
         * staircase, kept for the guards' controls, which must see it (docs/DESIGN_LEDGER.md, CA1).
         */
        fun ofLatticeCells(sphere: FibonacciSphere, allowed: BooleanArray, labelOf: IntArray, labelCount: Int): SutureField {
            val builder = GreatCircleArcs.Builder()
            val keys = ArrayList<Int>()
            for (cell in 0 until sphere.cellCount) {
                if (!allowed[cell]) continue
                for (index in sphere.neighborStart[cell] until sphere.neighborStart[cell + 1]) {
                    val next = sphere.neighbors[index]
                    if (!allowed[next] || labelOf[next] == labelOf[cell] || labelOf[next] < 0) continue
                    val place = pointOf(sphere, cell)
                    builder.add(place, place, cell)
                    keys.add(min(labelOf[cell], labelOf[next]) * labelCount + max(labelOf[cell], labelOf[next]))
                    break
                }
            }
            return SutureField(
                builder.build(), keys.toIntArray(), BooleanArray(keys.size) { true }, SutureCrossings.NONE, ByteArray(2 * keys.size) { END_AT_CROSSING },
                openEnds = true
            )
        }

        /** A triangle's three edges as its corners' places, lower first: (0, 1), (0, 2), (1, 2). */
        private val TRIANGLE_EDGES = listOf(0 to 1, 0 to 2, 1 to 2)

        private fun pointOf(sphere: FibonacciSphere, cell: Int) = doubleArrayOf(sphere.x[cell], sphere.y[cell], sphere.z[cell])

        private fun centroidOf(first: DoubleArray, second: DoubleArray, third: DoubleArray): DoubleArray {
            val x = first[0] + second[0] + third[0]
            val y = first[1] + second[1] + third[1]
            val z = first[2] + second[2] + third[2]
            val length = sqrt(x * x + y * y + z * z)
            return doubleArrayOf(x / length, y / length, z / length)
        }
    }
}

/**
 * The crossings a [SutureField] joined into its arcs, for the guards: each crossing's place, three to
 * a crossing (a unit vector); the edge it lies on, the lower point in the high half and the higher
 * in the low; the pair it parts; and which families it is a crossing of, one bit each, the cratons'
 * first.
 */
internal class SutureCrossings(val positions: DoubleArray, val edges: LongArray, val keys: IntArray, val familyMasks: IntArray) {
    val count: Int get() = keys.size

    companion object {
        val NONE = SutureCrossings(DoubleArray(0), LongArray(0), IntArray(0), IntArray(0))
    }
}

/**
 * What [SutureField.measure] reads: every reported point's distance from its suture, km, and the
 * suture's pair key, [Double.MAX_VALUE] and -1 where it reads none; and every point's nearest arc
 * and its distance, km, before any point is withheld (read exactly on the reported points, the
 * flood's elsewhere), -1 and [Double.MAX_VALUE] where the flood never reached.
 */
internal class SutureDistances(val distanceKm: DoubleArray, val pair: IntArray, val nearestArcKm: DoubleArray, val nearestArc: IntArray)
