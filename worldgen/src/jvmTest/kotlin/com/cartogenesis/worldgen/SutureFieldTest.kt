package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.AssemblySeam
import com.cartogenesis.worldgen.pipeline.AssemblyView
import com.cartogenesis.worldgen.pipeline.CratonFlood
import com.cartogenesis.worldgen.pipeline.FibonacciSphere
import com.cartogenesis.worldgen.pipeline.GreatCircleArcs
import com.cartogenesis.worldgen.pipeline.SutureField
import com.cartogenesis.worldgen.pipeline.TectonicHistory
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue

/**
 * The assembly's sutures are lines between the lattice's points and not rows of them
 * (docs/DESIGN_LEDGER.md, CA1; docs/CONVENTIONS.md, rule 13), on a real lattice: Earth's radius,
 * the history's 80 km, at 24 degrees, where the night trace found seed 7's straight-sided belt. A
 * line is laid 3 degrees off the spiral's local axis of index step 233, and again 33 degrees off
 * it, as far from the axes as they let a line lie, and wandered by the cratons' own noise
 * ([TectonicHistory.cratonRoughnessAt]); the noise turns with the line, so the two are the same
 * ground turned, and any difference between them is the lattice's.
 */
class SutureFieldTest {

    /**
     * A boundary whose true line is known, the zero of a smooth field: the distance from a great
     * circle plus the cratons' noise times [WANDER_KM]. Each lattice point takes the field's sign for
     * its label, as the blocks' covers do, and [SutureField] places the line on the edges between
     * by the field's zero, as it places a docking suture. Its 300 km distance contour, read exactly
     * on a raster, may stand off the true line's own 300 km contour by no more than a quarter of a
     * spacing at either bearing, and the two bearings' worst may differ by no more than an eighth.
     * A cell stands up to half a spacing off the line it borders, so a line drawn on the lattice's
     * cells stands that far off and moves with the lattice's turn; a quarter is half of it, and an
     * eighth half again. What the operator leaves is second order and the same at every bearing: a
     * crossing lies on the field's zero to its curvature along one edge, and the chord joining two
     * crossings in a triangle stands off the curve by `s^2 / (8 R)` (printed with the line's
     * tightest radius `R` over chords of a neighbor's distance `s`).
     *
     * The control is the sutures as the lattice's cells drew them ([SutureField.ofLatticeCells]): a
     * cell stands up to half a spacing off the line it borders, and 3 degrees off an axis the cells
     * lie on one row for 1,500 km.
     *
     * The domains are carried off the cap as the build carries them off the supercontinent
     * ([SutureField.shoreOf]); the line's continuation beyond the cap lies far outside the window
     * the contour is read in.
     */
    @Test
    fun `the suture's distance contour stands where the true line's does`() {
        val sphere = FibonacciSphere.forCellKm(EARTH_RADIUS_KM, HISTORY_CELL_KM)
        val center = sphere.nearest(unit(CENTER_LATITUDE_DEGREES, CENTER_LONGITUDE_DEGREES))
        val origin = point(sphere, center)
        val axis = axisAt(sphere, center)
        val neighborKm = NEIGHBOR_SPACINGS * sphere.spacingKm
        val bar = QUARTER * sphere.spacingKm
        val agreement = EIGHTH * sphere.spacingKm
        val lines = DoubleArray(OFFSETS_DEGREES.size)
        val cells = DoubleArray(OFFSETS_DEGREES.size)
        OFFSETS_DEGREES.forEachIndexed { index, offset ->
            val (worst, tightestKm) = offTheTrueLineKm(sphere, axis, origin, offset, cells = false, chordKm = neighborKm)
            lines[index] = worst
            cells[index] = offTheTrueLineKm(sphere, axis, origin, offset, cells = true, chordKm = neighborKm).first
            println(
                ("SUTURE the 300 km contour off the true line's at %d degrees off the axis, km at worst: between the points %.2f, the lattice's cells %.2f " +
                    "(bar %.1f); the line's tightest radius %.0f km, a chord's sagitta there %.2f; exactly %s and %s")
                    .format(Locale.ROOT, offset.toInt(), lines[index], cells[index], bar, tightestKm, neighborKm * neighborKm / (8 * tightestKm),
                        lines[index].toString(), cells[index].toString())
            )
        }
        fun holds(worst: DoubleArray) = worst.all { it <= bar } && abs(worst[0] - worst[1]) <= agreement
        println("SUTURE the two bearings' worst differ by %.2f between the points and %.2f on the cells (bar %.1f)"
            .format(Locale.ROOT, abs(lines[0] - lines[1]), abs(cells[0] - cells[1]), agreement))
        assertTrue("the suture's contour stands off the true line's: ${lines.toList()} km against $bar, or by bearing", holds(lines))
        assertTrue("the control, the lattice's cells, passes: ${cells.toList()} km", !holds(cells))
    }

    /**
     * Printed, not held: the design's fixture, two cratons' seeds 1,500 km apart across the line
     * and their rough metric between them, its 300 km contour walked by Douglas and Peucker at a
     * quarter of the spacing, with the same contour on a lattice four times finer and the lattice's
     * cells. On the sphere, with the flood a true Dijkstra, the boundary bends so gently that its
     * contour runs straight for a thousand kilometers and more whatever draws it, and the walk's
     * longest run does not tell the cells from the line (docs/DESIGN_LEDGER.md, CA1).
     */
    @Test
    fun `the two cratons' contour's longest straight runs, printed`() {
        val coarse = FibonacciSphere.forCellKm(EARTH_RADIUS_KM, HISTORY_CELL_KM)
        val fine = FibonacciSphere(fineCount(), EARTH_RADIUS_KM)
        val center = coarse.nearest(unit(CENTER_LATITUDE_DEGREES, CENTER_LONGITUDE_DEGREES))
        val origin = point(coarse, center)
        val axis = axisAt(coarse, center)
        val readings = HashMap<String, Double>()
        for (offset in OFFSETS_DEGREES) {
            readings["lines $offset"] = longestRunKm(coarse, axis, origin, offset, cells = false)
            readings["cells $offset"] = longestRunKm(coarse, axis, origin, offset, cells = true)
            readings["fine $offset"] = longestRunKm(fine, axis, origin, offset, cells = false)
        }
        val spacing = coarse.spacingKm
        val (near, far) = OFFSETS_DEGREES
        fun reading(kind: String, offset: Double) = readings.getValue("$kind $offset")
        println(
            "SUTURE contour's longest straight run, km, at %d and %d degrees off the axis: between the points %.0f and %.0f; the smooth line's %.0f and %.0f; the lattice's cells %.0f and %.0f; a spacing %.0f"
                .format(Locale.ROOT, near.toInt(), far.toInt(), reading("lines", near), reading("lines", far), reading("fine", near), reading("fine", far),
                    reading("cells", near), reading("cells", far), spacing)
        )
    }

    /**
     * How far, km at worst, the 300 km distance contour of the sutures [SutureField] places for the
     * known line [offsetDegrees] off [axis] stands from the true line's own: both distances read
     * exactly on a raster of [RASTER_KM] in the plane gnomonic about [origin], the true line traced
     * from the field there by marching squares, and compared where the true distance lies within
     * [CONTOUR_BAND_KM] of the contour.
     */
    private fun offTheTrueLineKm(
        sphere: FibonacciSphere, axis: DoubleArray, origin: DoubleArray, offsetDegrees: Double, cells: Boolean, chordKm: Double
    ): Pair<Double, Double> {
        val across = cross(origin, turned(origin, axis, offsetDegrees))
        val noise = TectonicHistory.cratonNoiseOf(FIXTURE_SEED)
        // The signed distance from the line, km, wandered by the noise read on the ground turned back.
        fun field(place: DoubleArray): Double {
            val back = rotate(place, origin, -Math.toRadians(offsetDegrees))
            val wander = TectonicHistory.cratonRoughnessAt(noise, back[0], back[1], back[2], EARTH_RADIUS_KM, TRUE_LINE_OCTAVES) - 1.0
            return kotlin.math.asin(dot(place, across).coerceIn(-1.0, 1.0)) * EARTH_RADIUS_KM + WANDER_KM * wander
        }
        val allowed = capOf(sphere, sphere.nearest(origin), CAP_KM)
        val values = DoubleArray(sphere.cellCount) { if (allowed[it]) field(point(sphere, it)) else 0.0 }
        val side = BooleanArray(sphere.cellCount) { values[it] < 0.0 }
        val blockOf = IntArray(sphere.cellCount) { if (side[it]) 1 else 0 }
        val one = CratonFlood(sphere, allowed, DoubleArray(sphere.cellCount) { 1.0 }, listOf(sphere.nearest(origin)))
        val sutures = if (cells) SutureField.ofLatticeCells(sphere, allowed, blockOf, LABELS)
        else SutureField.of(sphere, allowed, one, 1, LABELS, blockOf, { cell, _ -> values[cell] }, SutureField.shoreOf(sphere, allowed, one, 1, blockOf))
        val east = normalized(cross(doubleArrayOf(0.0, 0.0, 1.0), origin))
        val north = cross(origin, east)
        val count = (2 * WINDOW_KM / RASTER_KM).toInt() + 1
        fun placeAt(x: Double, y: Double): DoubleArray = normalized(DoubleArray(3) { origin[it] + (x * east[it] + y * north[it]) / EARTH_RADIUS_KM })
        val places = Array(count * count) { placeAt(-WINDOW_KM + (it % count) * RASTER_KM, -WINDOW_KM + (it / count) * RASTER_KM) }
        // The true line: the field's zero traced on the raster, as arcs between its crossings.
        val trueLine = marchingSquares(DoubleArray(count * count) { field(places[it]) }, count, 0.0)
        val builder = com.cartogenesis.worldgen.pipeline.GreatCircleArcs.Builder()
        for (line in trueLine) for (index in 1 until line.size) {
            builder.add(
                placeAt(-WINDOW_KM + line[index - 1].first * RASTER_KM, -WINDOW_KM + line[index - 1].second * RASTER_KM),
                placeAt(-WINDOW_KM + line[index].first * RASTER_KM, -WINDOW_KM + line[index].second * RASTER_KM)
            )
        }
        val truth = builder.build()
        val arcs = sutures.arcs
        var worst = 0.0
        // Read only where the true line's nearest stretch lies inside the raster it was traced on.
        val readKm = WINDOW_KM - CONTOUR_KM - 2 * CONTOUR_BAND_KM
        for ((index, place) in places.withIndex()) {
            if (abs(-WINDOW_KM + (index % count) * RASTER_KM) > readKm || abs(-WINDOW_KM + (index / count) * RASTER_KM) > readKm) continue
            var trueKm = Double.MAX_VALUE
            for (arc in 0 until truth.count) trueKm = minOf(trueKm, truth.angleTo(arc, place[0], place[1], place[2]) * EARTH_RADIUS_KM)
            if (abs(trueKm - CONTOUR_KM) > CONTOUR_BAND_KM) continue
            var drawnKm = Double.MAX_VALUE
            for (arc in 0 until arcs.count) drawnKm = minOf(drawnKm, arcs.angleTo(arc, place[0], place[1], place[2]) * EARTH_RADIUS_KM)
            worst = max(worst, abs(drawnKm - trueKm))
        }
        // The true line's least radius over chords of [chordKm], where it is read: the circle through
        // each three points that far apart along it, in the gnomonic plane.
        var tightestKm = Double.MAX_VALUE
        for (line in trueLine) {
            val xs = ArrayList<Double>()
            val ys = ArrayList<Double>()
            var carried = 0.0
            for (index in line.indices) {
                val x = -WINDOW_KM + line[index].first * RASTER_KM
                val y = -WINDOW_KM + line[index].second * RASTER_KM
                if (index > 0) carried += sqrt((x - (-WINDOW_KM + line[index - 1].first * RASTER_KM)).let { it * it } + (y - (-WINDOW_KM + line[index - 1].second * RASTER_KM)).let { it * it })
                if (index == 0 || carried >= chordKm) {
                    xs.add(x); ys.add(y); carried = 0.0
                }
            }
            for (index in 2 until xs.size) {
                if (listOf(index - 2, index - 1, index).any { abs(xs[it]) > readKm || abs(ys[it]) > readKm }) continue
                val a = sqrt((xs[index - 1] - xs[index - 2]).let { it * it } + (ys[index - 1] - ys[index - 2]).let { it * it })
                val b = sqrt((xs[index] - xs[index - 1]).let { it * it } + (ys[index] - ys[index - 1]).let { it * it })
                val c = sqrt((xs[index] - xs[index - 2]).let { it * it } + (ys[index] - ys[index - 2]).let { it * it })
                val twiceArea = abs((xs[index - 1] - xs[index - 2]) * (ys[index] - ys[index - 2]) - (ys[index - 1] - ys[index - 2]) * (xs[index] - xs[index - 2]))
                if (twiceArea > 0.0) tightestKm = minOf(tightestKm, a * b * c / (2 * twiceArea))
            }
        }
        return worst to tightestKm
    }

    /** The suture field built twice from the same flood is the same field, to the bit. */
    @Test
    fun `the same flood makes the same sutures`() {
        val sphere = FibonacciSphere.forCellKm(EARTH_RADIUS_KM, HISTORY_CELL_KM)
        val center = sphere.nearest(unit(CENTER_LATITUDE_DEGREES, CENTER_LONGITUDE_DEGREES))
        val axis = axisAt(sphere, center)
        val allowed = capOf(sphere, center, CAP_KM)
        val (first, firstPairs) = suturesOf(sphere, axis, point(sphere, center), OFFSETS_DEGREES[0], cells = false).distances(sphere, allowed)
        val (second, secondPairs) = suturesOf(sphere, axis, point(sphere, center), OFFSETS_DEGREES[0], cells = false).distances(sphere, allowed)
        assertArrayEquals(first, second, 0.0)
        assertTrue(firstPairs.contentEquals(secondPairs))
    }

    /**
     * Printed, not held: how far the lattice's graph metric, a path's cost summed over neighbors'
     * steps, stands from the distance on the ground, by bearing off the local axis. The cratons'
     * domains are grown on it, so it is how much of their boundary's shape is the lattice's; the
     * rough metric's own spread, 0.8 either way, is the shape's larger part.
     */
    @Test
    fun `the graph metric's dependence on bearing, printed`() {
        val sphere = FibonacciSphere.forCellKm(EARTH_RADIUS_KM, HISTORY_CELL_KM)
        val center = sphere.nearest(unit(CENTER_LATITUDE_DEGREES, CENTER_LONGITUDE_DEGREES))
        val axis = axisAt(sphere, center)
        val allowed = capOf(sphere, center, CAP_KM)
        val flood = CratonFlood(sphere, allowed, DoubleArray(sphere.cellCount) { 1.0 }, listOf(center))
        val line = StringBuilder()
        for (degrees in 0..60 step METRIC_BEARING_STEP_DEGREES) {
            val target = sphere.nearest(stepAlong(point(sphere, center), turned(point(sphere, center), axis, degrees.toDouble()), METRIC_REACH_KM))
            val ratio = flood.cost[target] / sphere.distanceKm(center, target)
            line.append(" %d deg %.4f".format(Locale.ROOT, degrees, ratio))
        }
        println("SUTURE the graph metric over the ground's distance, 1,500 km out, by bearing off the axis:$line")
    }

    /**
     * G6: no suture ends where no other continues it, and no place stands alone, on the real worlds'
     * own sutures (docs/DESIGN_LEDGER.md, CA1b). A suture is the boundary between two domains, and a
     * boundary on a sphere closes or meets others; an end no line continues reads its distance to a
     * point, so the categorical mark (`TectonicHistory`'s [TectonicHistory.ASSEMBLY_MARK_REACH_KM])
     * draws a half-disc about it and the thickening's level sets are half-circles there, and a place
     * no line runs through draws whole discs. Counted within the mark's reach of the supercontinent,
     * where a reader sees them, with [SutureGeometry]'s tolerances, the arcs' own.
     */
    @Test
    fun `no suture ends where none continues it, and no place stands alone`() {
        val failing = ArrayList<String>()
        for (seed in SEEDS) {
            val census = SutureGeometry.endCensus(assemblyOf(seed))
            println(
                ("SUTURE ENDS seed %d: free ends %d (coastal %d, interior %d), isolated places %d (coastal %d, interior %d) within %.0f km of the supercontinent; " +
                    "beyond it %d and %d; %s")
                    .format(Locale.ROOT, seed, census.free, census.freeCoastal, census.freeInterior, census.isolated, census.isolatedCoastal,
                        census.isolatedInterior, SutureGeometry.REACH_KM, census.freeBeyondReach, census.isolatedBeyondReach, census.where)
            )
            if (census.free + census.isolated > 0) failing.add("seed $seed: ${census.free} free ends, ${census.isolated} isolated places")
        }
        // The control: the same world with its sutures stopped at the coast, as they once were.
        val control = SutureGeometry.endCensus(assemblyOf(CONTROL_SEED, AssemblySeam(openEnds = true)))
        println(
            "SUTURE ENDS control, seed %d with its sutures stopped at the coast: free ends %d (coastal %d, interior %d), isolated places %d (coastal %d, interior %d)"
                .format(Locale.ROOT, CONTROL_SEED, control.free, control.freeCoastal, control.freeInterior, control.isolated, control.isolatedCoastal, control.isolatedInterior)
        )
        assertTrue("sutures end where no other continues them: $failing", failing.isEmpty())
        assertTrue("the control, the sutures stopped at the coast, passes", control.free + control.isolated > 0)
    }

    /**
     * G7: every supercontinent point reads its nearest arc exactly. The flood carries only the arc
     * winning at each point to its neighbors, so it is not given that a point ever hears of its
     * nearest, and it does not: the build reads each point's arc exactly after it
     * ([SutureField.measure]). Here every point's arc and distance are held against the exhaustive
     * reading, the least `angleTo * radiusKm` over every arc with ties to the lower arc, the flood's
     * own rule put to all arcs ([SutureGeometry.exhaustiveNearest]). The two are the same expression
     * of the same inputs, so nothing is tolerated: the arc is the same, and the distance to the bit.
     *
     * The control is the flood alone on the same arcs, which must miss; it is printed beside the
     * flood held to the supercontinent and the head's operator whole (docs/DESIGN_LEDGER.md, CA1b).
     */
    @Test
    fun `every supercontinent point reads its nearest arc exactly`() {
        val failing = ArrayList<String>()
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            val missed = missedNearest(view, view.nearestArc, view.nearestArcKm)
            println(
                ("SUTURE NEAREST seed %d: %d of %d supercontinent points read another arc than their nearest: %d at the same distance, a tie the flood gave to a higher arc, " +
                    "%d farther (%d by over a kilometer, %d never reached), %d nearer; the largest excess %.3f km; %d of them across the %.0f km mark, %d of another pair")
                    .format(Locale.ROOT, seed, missed.points, missed.of, missed.ties, missed.farther, missed.fartherByAKilometer, missed.unreached, missed.nearer,
                        missed.largestExcessKm, missed.acrossMark, SutureGeometry.REACH_KM, missed.otherPair)
            )
            if (missed.points > 0) failing.add("seed $seed: ${missed.points}")
        }
        // The control: the same arcs read by the flood alone, over the whole sphere and over the
        // supercontinent alone as the flood was once held, where an arc whose triangle lies wholly
        // off it is never heard and land across a bay from a line down its middle reads another.
        var controlMissed = 0
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            for (held in listOf(false, true)) {
                val (km, arc) = view.sphere.distanceFlood(view.sutures.arcs, if (held) view.supercontinent else null)
                val missed = missedNearest(view, arc, km)
                println(
                    ("SUTURE NEAREST control, seed %d, the flood alone %s: %d of %d points read another arc than their nearest: %d ties, %d farther " +
                        "(%d by over a kilometer, %d never reached), %d nearer; the largest excess %.3f km; %d across the mark, %d of another pair")
                        .format(Locale.ROOT, seed, if (held) "held to the supercontinent" else "over the sphere", missed.points, missed.of, missed.ties,
                            missed.farther, missed.fartherByAKilometer, missed.unreached, missed.nearer, missed.largestExcessKm, missed.acrossMark, missed.otherPair)
                )
                if (!held) controlMissed += missed.points
            }
        }
        // The base's witness, read again: the sutures stopped at the coast and the flood held to the
        // supercontinent, the head's operator whole.
        val head = assemblyOf(CONTROL_SEED, AssemblySeam(openEnds = true))
        val headMissed = missedNearest(head, head.nearestArc, head.nearestArcKm)
        println(
            "SUTURE NEAREST the head's operator, seed %d: %d of %d points read another arc than their nearest: %d ties, %d farther (%d by over a kilometer, %d never reached), %d nearer; the largest excess %.3f km"
                .format(Locale.ROOT, CONTROL_SEED, headMissed.points, headMissed.of, headMissed.ties, headMissed.farther, headMissed.fartherByAKilometer,
                    headMissed.unreached, headMissed.nearer, headMissed.largestExcessKm)
        )
        assertTrue("the flood misses supercontinent points' nearest arcs: $failing", failing.isEmpty())
        assertTrue("the control, the flood alone, finds every nearest arc", controlMissed > 0)
    }

    /**
     * Printed, not held: what the closed sutures leave and what they withhold, per world
     * (docs/DESIGN_LEDGER.md, CA1b). The turn at every vertex within the mark's reach of land, where
     * the points whose foot falls off both lines read their distance to the vertex over a sector of
     * the turn's extent; the points whose nearest arcs all measure them to an end; the crossed
     * edges by the triangles holding them, since an edge in one triangle is the one way an end can
     * stay free; the points the shore flood leaves unlabeled; the lines born in straits and the arcs
     * whose pair touches nowhere on land; the land those arcs shadow from a collision's thickening;
     * the land marked by a pair that parts a craton and a block at once; and the land newly within
     * the mark's reach against the open-ended sutures of the same build.
     */
    @Test
    fun `the assembly's bends, shadows and strait lines, printed`() {
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            val lines = SutureGeometry.Lines(view)
            val vertices = SutureGeometry.vertices(view, lines)
            val turns = vertices.map { it.exposedDegrees }.sorted()
            fun quartile(share: Double) = if (turns.isEmpty()) Double.NaN else turns[((turns.size - 1) * share).toInt()]
            val sharpest = vertices.maxByOrNull { it.exposedDegrees }
            val sharpestCoastal = vertices.filter { it.coastal }.maxByOrNull { it.exposedDegrees }
            println(
                "SUTURE BENDS seed %d: vertices whose sector exceeds 30, 60, 90 and 120 degrees: %s; at the coast %s"
                    .format(Locale.ROOT, seed, TURN_TAILS_DEGREES.map { tail -> vertices.count { it.exposedDegrees > tail } },
                        TURN_TAILS_DEGREES.map { tail -> vertices.count { it.coastal && it.exposedDegrees > tail } })
            )
            println(
                "SUTURE BENDS seed %d: %d vertices within %.0f km of land; the sector read to the vertex, degrees: quartiles %.1f, %.1f, %.1f, sharpest %.1f at %s (%d lines); at the coast %d vertices, sharpest %.1f at %s"
                    .format(Locale.ROOT, seed, vertices.size, SutureGeometry.REACH_KM, quartile(0.25), quartile(0.5), quartile(0.75),
                        sharpest?.exposedDegrees ?: Double.NaN, sharpest?.let { SutureGeometry.latLon(it.x, it.y, it.z) }, sharpest?.lines ?: 0,
                        vertices.count { it.coastal }, sharpestCoastal?.exposedDegrees ?: Double.NaN,
                        sharpestCoastal?.let { SutureGeometry.latLon(it.x, it.y, it.z) })
            )
            val changes = SutureGeometry.keyChanges(view, lines)
            println(
                "SUTURE PAIRS seed %d: vertices where the pair changes: at centroids %d, at split middles %d, at merges of a both-part pair %d, elsewhere %d %s"
                    .format(Locale.ROOT, seed, changes.atCentroids, changes.atMiddles, changes.atBothChangeMerges, changes.elsewhere, changes.elsewhereAt)
            )
            val nearest = SutureGeometry.exhaustiveNearest(view)
            val sphere = view.sphere
            val caps = SutureGeometry.caps(view, lines, nearest)
            val marked = caps.marked
            val toAnEnd = caps.toAnEnd
            val toAFreeEnd = caps.toAFreeEnd
            println(
                "SUTURE CAPS seed %d: %d of the %d marked supercontinent points (%.4f) read their distance to an end of every nearest arc; %d of them (%.4f) to a free end or an isolated place, the caps"
                    .format(Locale.ROOT, seed, toAnEnd, marked, toAnEnd.toDouble() / marked.coerceAtLeast(1), toAFreeEnd, toAFreeEnd.toDouble() / marked.coerceAtLeast(1))
            )
            val incidence = SutureGeometry.edgeIncidence(view)
            println(
                "SUTURE EDGES seed %d: crossed edges held by 0, 1, 2, 3+ triangles: %s; within %.0f km of land %s; one-triangle edges near land at %s"
                    .format(Locale.ROOT, seed, incidence.all.toList(), SutureGeometry.REACH_KM, incidence.withinReach.toList(), incidence.oneTriangleWithinReachAt)
            )
            val unlabeledLand = (0 until sphere.cellCount).count { view.supercontinent[it] && view.label[it] < 0 }
            val unlabeledSea = (0 until sphere.cellCount).count { !view.supercontinent[it] && view.label[it] < 0 }
            println("SUTURE LABELS seed %d: unlabeled supercontinent points %d, unlabeled points off it %d".format(Locale.ROOT, seed, unlabeledLand, unlabeledSea))
            printShoreFigures(seed, view, lines, nearest, marked)
            println("SUTURE TIME seed %d: build fields ms %s".format(Locale.ROOT, seed, buildFieldsMs[seed]))
        }
    }

    /** The figures of the sea's lines: strait-born, unmarking, the shadow, the both-part marks, and the land against the open ends. */
    private fun printShoreFigures(seed: Long, view: AssemblyView, lines: SutureGeometry.Lines, nearest: SutureGeometry.Nearest, marked: Int) {
        val sphere = view.sphere
        val sutures = view.sutures
        fun onLand(cell: Int) = view.supercontinent[cell]
        val (straitBorn, coastal) = SutureGeometry.straitBorn(view)
        var arcsNear = 0
        var unmarkingNear = 0
        for (arc in 0 until sutures.arcs.count) {
            if (!lines.isLine(arc) && !sutures.arcs.isOnePlace(arc)) continue
            val start = sutures.arcs.endOf(arc, 0)
            val end = sutures.arcs.endOf(arc, 1)
            if (!SutureGeometry.withinReachOfLand(view, start[0], start[1], start[2]) && !SutureGeometry.withinReachOfLand(view, end[0], end[1], end[2])) continue
            arcsNear++
            if (!sutures.touchesOnLand[arc]) unmarkingNear++
        }
        println(
            "SUTURE STRAITS seed %d: %d coastal crossings, %d of them farther than %.1f spacings from any land crossing of their family; arcs within %.0f km of land %d, %d (%.4f) of a pair that touches nowhere on land"
                .format(Locale.ROOT, seed, coastal, straitBorn.size, FibonacciSphere.NEIGHBOR_REACH_SPACINGS, SutureGeometry.REACH_KM, arcsNear, unmarkingNear,
                    unmarkingNear.toDouble() / arcsNear.coerceAtLeast(1))
        )
        // The shadow: land whose nearest arc parts a pair that never touched on land, within reach of one that did.
        val shadowed = (0 until sphere.cellCount).filter { onLand(it) && nearest.nearestArc[it] >= 0 && !sutures.touchesOnLand[nearest.nearestArc[it]] }
        val markingOnly = SutureGeometry.exhaustiveNearest(view, markingArcsOf(view), startFrom = null, points = shadowed)
        var shadow = 0
        var withheldKm = 0.0
        for (cell in shadowed) {
            val markingKm = markingOnly.nearestKm[cell]
            if (markingKm < SutureGeometry.REACH_KM) {
                shadow++
                withheldKm += SutureGeometry.thickeningKm(markingKm)
            }
        }
        val bothMarked = (0 until sphere.cellCount).count {
            onLand(it) && view.suturePair[it] >= 0 && view.sutureDistanceKm[it] < SutureGeometry.REACH_KM && SutureGeometry.partsBoth(view, view.suturePair[it])
        }
        println(
            "SUTURE SHADOW seed %d: %d supercontinent points within %.0f km of a marking arc read no suture, nearer one that does not mark (%.4f of the %d marked); thickening withheld %.0f km summed; %d marked points read a pair that parts a craton and a block at once"
                .format(Locale.ROOT, seed, shadow, SutureGeometry.REACH_KM, shadow.toDouble() / marked.coerceAtLeast(1), marked, withheldKm, bothMarked)
        )
        // Against the open-ended sutures of the same build: the head's operator on the same inputs.
        val open = SutureField.of(sphere, view.supercontinent, view.cratons, view.cratonCount, view.labelCount, view.blockOf, view.blockMargin, null)
            .distances(sphere, view.supercontinent)
        var newlyMarked = 0; var noLongerMarked = 0
        var thickeningChangeKm = 0.0
        for (cell in 0 until sphere.cellCount) {
            if (!onLand(cell)) continue
            val now = view.suturePair[cell] >= 0 && view.sutureDistanceKm[cell] < SutureGeometry.REACH_KM
            val before = open.second[cell] >= 0 && open.first[cell] < SutureGeometry.REACH_KM
            if (now && !before) newlyMarked++
            if (before && !now) noLongerMarked++
            val nowKm = if (view.suturePair[cell] >= 0) SutureGeometry.thickeningKm(view.sutureDistanceKm[cell]) else 0.0
            val beforeKm = if (open.second[cell] >= 0) SutureGeometry.thickeningKm(open.first[cell]) else 0.0
            thickeningChangeKm += nowKm - beforeKm
        }
        println(
            "SUTURE AGAINST OPEN ENDS seed %d: %d supercontinent points newly within %.0f km of a marking suture, %d no longer; the thickening summed over the supercontinent moves %.1f km"
                .format(Locale.ROOT, seed, newlyMarked, SutureGeometry.REACH_KM, noLongerMarked, thickeningChangeKm)
        )
    }

    /** The arcs of [view]'s sutures whose pair touched on land, alone. */
    private fun markingArcsOf(view: AssemblyView): GreatCircleArcs {
        val arcs = view.sutures.arcs
        val builder = GreatCircleArcs.Builder()
        for (arc in 0 until arcs.count) if (view.sutures.touchesOnLand[arc]) builder.add(arcs.endOf(arc, 0), arcs.endOf(arc, 1))
        return builder.build()
    }

    /** How many of [view]'s supercontinent points the flood's [arcOf] and [kmOf] put on another arc, or at another distance, than the exhaustive reading. */
    private class Missed(
        val points: Int, val of: Int, val ties: Int, val farther: Int, val fartherByAKilometer: Int, val unreached: Int, val nearer: Int,
        val largestExcessKm: Double, val acrossMark: Int, val otherPair: Int
    )

    private fun missedNearest(view: AssemblyView, arcOf: IntArray, kmOf: DoubleArray): Missed {
        val exhaustive = SutureGeometry.exhaustiveNearest(view, view.sutures.arcs, startFrom = kmOf)
        var points = 0; var of = 0; var largest = 0.0; var across = 0; var otherPair = 0
        var ties = 0; var farther = 0; var fartherByAKilometer = 0; var unreached = 0; var nearer = 0
        for (cell in 0 until view.sphere.cellCount) {
            if (!view.supercontinent[cell]) continue
            of++
            val arc = exhaustive.nearestArc[cell]
            if (arcOf[cell] == arc && kmOf[cell] == exhaustive.nearestKm[cell]) continue
            points++
            when {
                kmOf[cell] == Double.MAX_VALUE -> unreached++
                kmOf[cell] == exhaustive.nearestKm[cell] -> ties++
                kmOf[cell] > exhaustive.nearestKm[cell] -> { farther++; if (kmOf[cell] - exhaustive.nearestKm[cell] > 1.0) fartherByAKilometer++ }
                else -> nearer++
            }
            largest = maxOf(largest, if (kmOf[cell] == Double.MAX_VALUE) Double.POSITIVE_INFINITY else kmOf[cell] - exhaustive.nearestKm[cell])
            if ((kmOf[cell] < SutureGeometry.REACH_KM) != (exhaustive.nearestKm[cell] < SutureGeometry.REACH_KM)) across++
            val pairNow = if (arcOf[cell] < 0) -1 else view.sutures.pairKey[arcOf[cell]]
            if (arc >= 0 && pairNow != view.sutures.pairKey[arc]) otherPair++
        }
        return Missed(points, of, ties, farther, fartherByAKilometer, unreached, nearer, largest, across, otherPair)
    }

    /**
     * The longest Douglas-Peucker run of the 300 km contour of the sutures, km, for one bearing. The
     * contour is the exact distance from the sutures' arcs, read on a raster of [RASTER_KM] in the
     * plane gnomonic about [origin], where a great circle is straight, and traced by marching
     * squares: what is measured is the line the sutures are, and nothing of the lattice the flood
     * later carries the distance across.
     */
    private fun longestRunKm(sphere: FibonacciSphere, axis: DoubleArray, origin: DoubleArray, offsetDegrees: Double, cells: Boolean): Double {
        val arcs = suturesOf(sphere, axis, origin, offsetDegrees, cells).arcs
        val east = normalized(cross(doubleArrayOf(0.0, 0.0, 1.0), origin))
        val north = cross(origin, east)
        val side = (2 * WINDOW_KM / RASTER_KM).toInt() + 1
        fun placeAt(x: Double, y: Double): DoubleArray =
            normalized(DoubleArray(3) { origin[it] + (x * east[it] + y * north[it]) / EARTH_RADIUS_KM })
        val distanceKm = DoubleArray(side * side) { index ->
            val place = placeAt(-WINDOW_KM + (index % side) * RASTER_KM, -WINDOW_KM + (index / side) * RASTER_KM)
            var nearest = Double.MAX_VALUE
            for (arc in 0 until arcs.count) nearest = minOf(nearest, arcs.angleTo(arc, place[0], place[1], place[2]))
            nearest * EARTH_RADIUS_KM
        }
        val lines = marchingSquares(distanceKm, side, CONTOUR_KM)
        val toleranceKm = QUARTER * HISTORY_CELL_KM
        var longest = 0.0
        for (line in lines) {
            val xs = DoubleArray(line.size) { -WINDOW_KM + line[it].first * RASTER_KM }
            val ys = DoubleArray(line.size) { -WINDOW_KM + line[it].second * RASTER_KM }
            val kept = douglasPeucker(xs, ys, toleranceKm)
            for (index in 1 until kept.size) {
                val from = kept[index - 1]
                val to = kept[index]
                longest = max(longest, angle(placeAt(xs[from], ys[from]), placeAt(xs[to], ys[to])) * EARTH_RADIUS_KM)
            }
        }
        return longest
    }

    /**
     * The two cratons' sutures on [sphere] for the line through [origin] [offsetDegrees] off [axis],
     * as lines between the points or, where [cells], as the lattice's cells.
     */
    private fun suturesOf(sphere: FibonacciSphere, axis: DoubleArray, origin: DoubleArray, offsetDegrees: Double, cells: Boolean): SutureField {
        val bisector = turned(origin, axis, offsetDegrees)
        val across = cross(origin, bisector)
        val seeds = listOf(-1.0, 1.0).map { side -> sphere.nearest(stepAlong(origin, DoubleArray(3) { side * across[it] }, SEED_APART_KM / 2)) }
        val allowed = capOf(sphere, sphere.nearest(origin), CAP_KM)
        val noise = TectonicHistory.cratonNoiseOf(FIXTURE_SEED)
        // The rough metric read where the ground was before the line turned, so every bearing's
        // ground is the same ground turned with its line.
        val roughness = DoubleArray(sphere.cellCount) { cell ->
            if (!allowed[cell]) 1.0 else {
                val back = rotate(point(sphere, cell), origin, -Math.toRadians(offsetDegrees))
                TectonicHistory.cratonRoughnessAt(noise, back[0], back[1], back[2], EARTH_RADIUS_KM, NOISE_OCTAVES)
            }
        }
        val flood = CratonFlood(sphere, allowed, roughness, seeds)
        return if (cells) SutureField.ofLatticeCells(sphere, allowed, flood.label, LABELS)
        else SutureField.of(sphere, allowed, flood, LABELS, LABELS, null, null, SutureField.shoreOf(sphere, allowed, flood, LABELS, null))
    }

    /**
     * The level line of [field], a [side] by [side] raster, at [level], as polylines in raster units
     * (column, row): each square's crossings joined, a saddle's by its middle's value, and the
     * crossings chained by the edges they share, which no more than two squares do.
     */
    private fun marchingSquares(field: DoubleArray, side: Int, level: Double): List<List<Pair<Double, Double>>> {
        fun value(column: Int, row: Int) = field[row * side + column]
        fun above(column: Int, row: Int) = value(column, row) >= level
        // An edge's key: across, from (c, r) to (c + 1, r), or down, from (c, r) to (c, r + 1).
        fun acrossKey(column: Int, row: Int) = 2L * (row.toLong() * side + column)
        fun downKey(column: Int, row: Int) = 2L * (row.toLong() * side + column) + 1
        val placeOf = HashMap<Long, Pair<Double, Double>>()
        val joins = HashMap<Long, MutableList<Long>>()
        fun crossing(key: Long, column: Int, row: Int, across: Boolean): Long {
            placeOf.getOrPut(key) {
                val a = value(column, row)
                val b = if (across) value(column + 1, row) else value(column, row + 1)
                val share = (level - a) / (b - a)
                if (across) (column + share) to row.toDouble() else column.toDouble() to (row + share)
            }
            return key
        }
        fun join(first: Long, second: Long) {
            joins.getOrPut(first) { ArrayList() }.add(second)
            joins.getOrPut(second) { ArrayList() }.add(first)
        }
        for (row in 0 until side - 1) for (column in 0 until side - 1) {
            val found = ArrayList<Long>()
            if (above(column, row) != above(column + 1, row)) found.add(crossing(acrossKey(column, row), column, row, true))
            if (above(column + 1, row) != above(column + 1, row + 1)) found.add(crossing(downKey(column + 1, row), column + 1, row, false))
            if (above(column, row + 1) != above(column + 1, row + 1)) found.add(crossing(acrossKey(column, row + 1), column, row + 1, true))
            if (above(column, row) != above(column, row + 1)) found.add(crossing(downKey(column, row), column, row, false))
            when (found.size) {
                2 -> join(found[0], found[1])
                4 -> {
                    // A saddle: the corner at (c, r) joins its two edges' crossings where the middle
                    // stands on the other side of the level from it, and the opposite pairs otherwise.
                    val middle = 0.25 * (value(column, row) + value(column + 1, row) + value(column, row + 1) + value(column + 1, row + 1))
                    if ((middle >= level) != above(column, row)) {
                        join(found[0], found[3]); join(found[1], found[2])
                    } else {
                        join(found[0], found[1]); join(found[2], found[3])
                    }
                }
            }
        }
        val used = HashSet<Long>()
        val lines = ArrayList<List<Pair<Double, Double>>>()
        // Open lines from their ends first, then the closed rings left.
        val starts = joins.keys.sorted().sortedBy { if (joins.getValue(it).size == 1) 0 else 1 }
        for (start in starts) {
            if (start in used) continue
            val line = ArrayList<Pair<Double, Double>>()
            var current: Long? = start
            var previous: Long? = null
            while (current != null && current !in used) {
                used.add(current)
                line.add(placeOf.getValue(current))
                val next = joins.getValue(current).firstOrNull { it != previous && it !in used }
                previous = current
                current = next
            }
            if (line.size >= 2) lines.add(line)
        }
        return lines
    }

    /** The indices Douglas and Peucker keep of the line through ([xs], [ys]), km in a plane, at [toleranceKm]. */
    private fun douglasPeucker(xs: DoubleArray, ys: DoubleArray, toleranceKm: Double): List<Int> {
        val keep = BooleanArray(xs.size)
        keep[0] = true
        keep[xs.size - 1] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to xs.size - 1)
        while (stack.isNotEmpty()) {
            val (from, to) = stack.removeLast()
            if (to - from < 2) continue
            val dx = xs[to] - xs[from]
            val dy = ys[to] - ys[from]
            val length = sqrt(dx * dx + dy * dy)
            var worst = -1.0
            var worstAt = -1
            for (index in from + 1 until to) {
                val offset = if (length == 0.0) sqrt((xs[index] - xs[from]) * (xs[index] - xs[from]) + (ys[index] - ys[from]) * (ys[index] - ys[from]))
                else abs(dx * (ys[from] - ys[index]) - dy * (xs[from] - xs[index])) / length
                if (offset > worst) { worst = offset; worstAt = index }
            }
            if (worst > toleranceKm) {
                keep[worstAt] = true
                stack.addLast(from to worstAt)
                stack.addLast(worstAt to to)
            }
        }
        return keep.indices.filter { keep[it] }
    }

    /** The unit tangent at [center] toward its neighbor [AXIS_INDEX_STEP] points along the spiral. */
    private fun axisAt(sphere: FibonacciSphere, center: Int): DoubleArray {
        val neighbor = listOf(center + AXIS_INDEX_STEP, center - AXIS_INDEX_STEP).first { it in 0 until sphere.cellCount && sphere.areNeighbors(center, it) }
        val origin = point(sphere, center)
        val toward = point(sphere, neighbor)
        val along = dot(toward, origin)
        return normalized(DoubleArray(3) { toward[it] - along * origin[it] })
    }

    private fun capOf(sphere: FibonacciSphere, center: Int, radiusKm: Double): BooleanArray {
        val cap = BooleanArray(sphere.cellCount)
        sphere.forEachWithin(sphere.x[center], sphere.y[center], sphere.z[center], radiusKm / EARTH_RADIUS_KM) { cell, _ -> cap[cell] = true }
        return cap
    }

    private fun fineCount(): Int = (4.0 * PI * EARTH_RADIUS_KM * EARTH_RADIUS_KM / (FINE_CELL_KM * FINE_CELL_KM)).roundToInt()

    private fun point(sphere: FibonacciSphere, cell: Int) = doubleArrayOf(sphere.x[cell], sphere.y[cell], sphere.z[cell])
    private fun FibonacciSphere.nearest(unit: DoubleArray): Int = nearest(unit[0], unit[1], unit[2])
    private fun unit(latitudeDegrees: Double, longitudeDegrees: Double): DoubleArray {
        val latitude = Math.toRadians(latitudeDegrees)
        val longitude = Math.toRadians(longitudeDegrees)
        return doubleArrayOf(cos(latitude) * cos(longitude), cos(latitude) * sin(longitude), sin(latitude))
    }
    private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    private fun normalized(v: DoubleArray): DoubleArray { val length = sqrt(dot(v, v)); return DoubleArray(3) { v[it] / length } }
    private fun angle(a: DoubleArray, b: DoubleArray): Double { val c = cross(a, b); return atan2(sqrt(dot(c, c)), dot(a, b)) }

    /** [tangent] at [origin] turned by [degrees] about [origin]. */
    private fun turned(origin: DoubleArray, tangent: DoubleArray, degrees: Double): DoubleArray = rotate(tangent, origin, Math.toRadians(degrees))

    /** [vector] turned by [radians] about the unit [axis] (Rodrigues). */
    private fun rotate(vector: DoubleArray, axis: DoubleArray, radians: Double): DoubleArray {
        val c = cos(radians)
        val s = sin(radians)
        val k = cross(axis, vector)
        val along = dot(axis, vector)
        return DoubleArray(3) { vector[it] * c + k[it] * s + axis[it] * along * (1 - c) }
    }

    /** The place [distanceKm] along the great circle leaving [origin] along the unit tangent [tangent]. */
    private fun stepAlong(origin: DoubleArray, tangent: DoubleArray, distanceKm: Double): DoubleArray {
        val radians = distanceKm / EARTH_RADIUS_KM
        return DoubleArray(3) { cos(radians) * origin[it] + sin(radians) * tangent[it] }
    }

    private companion object {
        /** The standard seeds the rest of the suite reads, plus the author's own world, as `TectonicHistoryTest` has them. */
        val SEEDS = SharedWorlds.STANDARD_SEEDS + 718106L

        private val assemblies = HashMap<Long, AssemblyView>()
        val buildFieldsMs = HashMap<Long, String>()

        private val controls = HashMap<Long, AssemblyView>()

        /**
         * The assembly of [seed]'s history, its build observed; each world's history run once for the
         * class and kept. With [seam], the guards' control of that world ([AssemblySeam]).
         */
        @Synchronized
        fun assemblyOf(seed: Long, seam: AssemblySeam? = null): AssemblyView = (if (seam == null) assemblies else controls).getOrPut(seed) {
            var view: AssemblyView? = null
            TectonicHistory.run(
                WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS),
                trace = { line -> if (seam == null && line.startsWith(BUILD_FIELDS_TRACE)) buildFieldsMs[seed] = line.removePrefix(BUILD_FIELDS_TRACE).trim() },
                buildObserver = { view = it },
                assemblySeam = seam
            )
            view!!
        }

        /** The world the controls are run on: one of the night trace's three. */
        const val CONTROL_SEED = 1234L

        /** The bends whose sector is counted apart, degrees: up to the census's own arc bar of 120 degrees of a fitted circle. */
        val TURN_TAILS_DEGREES = listOf(30.0, 60.0, 90.0, 120.0)

        /** The build's trace line for the time its fields take. */
        const val BUILD_FIELDS_TRACE = "build fields ms"

        const val EARTH_RADIUS_KM = 6_371.0
        const val HISTORY_CELL_KM = 80.0

        /** The smooth line's lattice: four times finer, so its points lie a quarter of the coarse spacing apart, the walk's tolerance. */
        const val FINE_CELL_KM = HISTORY_CELL_KM / 4

        /** Where the night trace found seed 7's belt, and a longitude anywhere. */
        const val CENTER_LATITUDE_DEGREES = 24.0
        const val CENTER_LONGITUDE_DEGREES = 40.0

        /** The spiral's index step to the neighbor along the axis the line is set against: a Fibonacci number, a neighbor's at 24 degrees. */
        const val AXIS_INDEX_STEP = 233

        /** Near the axis, and as far from the axes as a line can lie, their sixty degrees apart halved, past a few degrees' room. */
        val OFFSETS_DEGREES = listOf(3.0, 33.0)

        /** The seeds stand this far apart across the line, km: the design's flat experiment's (docs/DESIGN_LEDGER.md, CA1). */
        const val SEED_APART_KM = 1_500.0

        /** The ground the cratons grow over and the window their contour is read in, km. */
        const val CAP_KM = 3_000.0
        const val WINDOW_KM = 1_500.0

        /** The contour, km from the suture: where the belt was once cut. */
        const val CONTOUR_KM = TectonicHistory.ASSEMBLY_MARK_REACH_KM

        const val QUARTER = 0.25
        const val EIGHTH = 0.125

        /** A neighbor's distance in spacings: a hexagonal lattice's, `sqrt(2 / sqrt 3)`. */
        val NEIGHBOR_SPACINGS = sqrt(2.0 / sqrt(3.0))

        /**
         * How far the known line wanders, km per unit of the cratons' noise: half the seeds' apart,
         * the distance a boundary between two such seeds moves as one side's ground costs that much
         * more than the other's.
         */
        const val WANDER_KM = SEED_APART_KM / 2

        /** The band either side of the contour the two distances are compared in, km: half a spacing. */
        const val CONTOUR_BAND_KM = HISTORY_CELL_KM / 2

        /** The raster the contour is read on, km: an eighth of the spacing, well under the walk's tolerance. */
        const val RASTER_KM = HISTORY_CELL_KM / 8

        /** The rough metric's world, and its octaves on the 80 km lattice: from 1,500 km down to the spacing. */
        const val FIXTURE_SEED = 7L
        const val NOISE_OCTAVES = 5

        /**
         * The known line's noise stops three octaves down, at 375 km, nearly five spacings: a bend
         * finer than the lattice's spacing is no line the lattice can place, so the truth is held
         * to what it resolves.
         */
        const val TRUE_LINE_OCTAVES = 3

        /** Two cratons: their labels are 0 and 1. */
        const val LABELS = 2

        const val METRIC_BEARING_STEP_DEGREES = 10
        const val METRIC_REACH_KM = 1_500.0
    }
}
