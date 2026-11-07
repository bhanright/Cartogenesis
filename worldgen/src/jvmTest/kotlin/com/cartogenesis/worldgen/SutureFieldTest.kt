package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ArcAcceptance
import com.cartogenesis.worldgen.pipeline.AssemblySeam
import com.cartogenesis.worldgen.pipeline.AssemblyView
import com.cartogenesis.worldgen.pipeline.CratonFlood
import com.cartogenesis.worldgen.pipeline.CrustHistory
import com.cartogenesis.worldgen.pipeline.FibonacciSphere
import com.cartogenesis.worldgen.pipeline.GreatCircleArcs
import com.cartogenesis.worldgen.pipeline.SutureDistances
import com.cartogenesis.worldgen.pipeline.SutureField
import com.cartogenesis.worldgen.pipeline.SutureMarking
import com.cartogenesis.worldgen.pipeline.SutureReading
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
        val (first, firstPairs) = fixtureOf(sphere, axis, point(sphere, center), OFFSETS_DEGREES[0], cells = false).let { it.sutures.distances(sphere, allowed, it.labelOf) }
        val (second, secondPairs) = fixtureOf(sphere, axis, point(sphere, center), OFFSETS_DEGREES[0], cells = false).let { it.sutures.distances(sphere, allowed, it.labelOf) }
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
     * A1, G7 re-proven: every supercontinent point reads the nearest arc its craton may read, exactly.
     * A point reads only the collisions of its own craton ([SutureReading.CRATONS_OF_THE_PAIR]): an arc
     * that marks ([SutureMarking.CRATON_PAIRS]) and parts the point's craton from another. The flood
     * carries only the arc winning at each point to its neighbors, so it is not given that a point
     * ever hears of its nearest, and it does not: the build reads each point's arc exactly after it
     * ([SutureField.measure]). Here every point's arc and distance are held against the exhaustive
     * reading over the same acceptable arcs, the least `angleTo * radiusKm` with ties to the lower
     * arc, the flood's own rule put to all of them ([SutureGeometry.exhaustiveNearest]). The two are
     * the same expression of the same inputs, so nothing is tolerated: the arc is the same, and the
     * distance to the bit. What the build goes on to read is held to the same oracle: each point's
     * suture pair is the pair key of the oracle's arc and its suture distance the oracle's, -1 and
     * [Double.MAX_VALUE] where the oracle finds no arc ([AssemblyView.suturePair],
     * [AssemblyView.sutureDistanceKm]), so a change confined to what `measure` hands the build is
     * caught as one in the nearest arc is. The age, excess, reworked share and mark the build sets
     * from that pair and distance are its own functions of them and are not asserted here. The
     * eligible points, those with an acceptable arc within the mark's reach, are counted and must be
     * there on every world, so the clause cannot pass on a reading that reads nothing.
     *
     * The control is the flood alone with the same test, which must miss; it is printed beside the
     * flood held to the supercontinent and the head's operator whole (docs/DESIGN_LEDGER.md, CA1b).
     * Two mutation controls leave the nearest arcs alone and change what the build reads, a pair and
     * a distance each: the nearest-arc clause alone passes them and the clause as written fails them.
     */
    @Test
    fun `every supercontinent point reads the nearest arc its craton may read, exactly`() {
        val failing = ArrayList<String>()
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            val missed = missedNearest(view, view.nearestArc, view.nearestArcKm, acceptanceOf(view), view.suturePair, view.sutureDistanceKm)
            println(
                ("SUTURE NEAREST seed %d: %d of %d supercontinent points read another arc than their nearest acceptable one: %d at the same distance, a tie the flood gave to a higher arc, " +
                    "%d farther (%d by over a kilometer, %d never reached), %d nearer; the largest excess %.3f km; %d of them across the %.0f km mark, %d of another pair; " +
                    "eligible, an acceptable arc within %.0f km, %d; %d whose pair or distance the build reads is not the oracle's")
                    .format(Locale.ROOT, seed, missed.points, missed.of, missed.ties, missed.farther, missed.fartherByAKilometer, missed.unreached, missed.nearer,
                        missed.largestExcessKm, missed.acrossMark, SutureGeometry.REACH_KM, missed.otherPair, SutureGeometry.REACH_KM, missed.eligible, missed.buildOff)
            )
            if (missed.points > 0 || missed.buildOff > 0 || missed.eligible == 0) failing.add("seed $seed: ${missed.points} off, ${missed.buildOff} read by the build otherwise, ${missed.eligible} eligible")
        }
        // The control: the same arcs and the same test read by the flood alone, over the whole sphere
        // and over the supercontinent alone as the flood was once held, where an arc whose triangle
        // lies wholly off it is never heard and land across a bay from a line down its middle reads another.
        var controlMissed = 0
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            val accepts = acceptanceOf(view)
            for (held in listOf(false, true)) {
                val (km, arc) = view.sphere.distanceFlood(view.sutures.arcs, if (held) view.supercontinent else null, accepts = accepts)
                val missed = missedNearest(view, arc, km, accepts)
                println(
                    ("SUTURE NEAREST control, seed %d, the flood alone %s: %d of %d points read another arc than their nearest acceptable one: %d ties, %d farther " +
                        "(%d by over a kilometer, %d never reached), %d nearer; the largest excess %.3f km; %d across the mark, %d of another pair")
                        .format(Locale.ROOT, seed, if (held) "held to the supercontinent" else "over the sphere", missed.points, missed.of, missed.ties,
                            missed.farther, missed.fartherByAKilometer, missed.unreached, missed.nearer, missed.largestExcessKm, missed.acrossMark, missed.otherPair)
                )
                if (!held) controlMissed += missed.points
            }
        }
        // The mutation controls: what the build reads changed at one eligible point, the nearest arcs untouched.
        val mutated = assemblyOf(CONTROL_SEED)
        val accepts = acceptanceOf(mutated)
        val changed = (0 until mutated.sphere.cellCount).first { mutated.supercontinent[it] && mutated.suturePair[it] >= 0 && mutated.sutureDistanceKm[it] < SutureGeometry.REACH_KM }
        val nextPair = mutated.suturePair.copyOf().also { it[changed] += 1 }
        val longer = mutated.sutureDistanceKm.copyOf().also { it[changed] += 1.0 }
        val pairControl = missedNearest(mutated, mutated.nearestArc, mutated.nearestArcKm, accepts, nextPair, mutated.sutureDistanceKm)
        val distanceControl = missedNearest(mutated, mutated.nearestArc, mutated.nearestArcKm, accepts, mutated.suturePair, longer)
        println(
            ("SUTURE NEAREST mutation controls, seed %d, the point at %s with its pair read as the next key, and its distance a kilometer longer: nearest arcs off %d and %d (the nearest-arc clause alone), " +
                "the build's pair or distance off %d and %d")
                .format(Locale.ROOT, CONTROL_SEED, SutureGeometry.latLon(mutated.sphere.x[changed], mutated.sphere.y[changed], mutated.sphere.z[changed]),
                    pairControl.points, distanceControl.points, pairControl.buildOff, distanceControl.buildOff)
        )
        // The base's witness, read again: the sutures stopped at the coast and the flood held to the
        // supercontinent, the head's operator whole, every arc weighed as it weighed them.
        val head = assemblyOf(CONTROL_SEED, AssemblySeam(openEnds = true))
        val headMissed = missedNearest(head, head.nearestArc, head.nearestArcKm, acceptanceOf(head))
        println(
            "SUTURE NEAREST the head's operator, seed %d: %d of %d points read another arc than their nearest: %d ties, %d farther (%d by over a kilometer, %d never reached), %d nearer; the largest excess %.3f km"
                .format(Locale.ROOT, CONTROL_SEED, headMissed.points, headMissed.of, headMissed.ties, headMissed.farther, headMissed.fartherByAKilometer,
                    headMissed.unreached, headMissed.nearer, headMissed.largestExcessKm)
        )
        assertTrue("the reading misses supercontinent points' nearest acceptable arcs, reads them to the build otherwise, or has none to read: $failing", failing.isEmpty())
        assertTrue("the control, the flood alone, finds every nearest acceptable arc", controlMissed > 0)
        assertTrue(
            "the mutation controls leave the nearest arcs alone, and the clause as written catches what the build reads changed: ${pairControl.points}, ${distanceControl.points}, ${pairControl.buildOff}, ${distanceControl.buildOff}",
            pairControl.points == 0 && distanceControl.points == 0 && pairControl.buildOff > 0 && distanceControl.buildOff > 0
        )
    }

    /**
     * A2: no land edge cuts the suture's reading. A distance to a set of lines changes along an edge
     * by no more than the edge's own length on the ground, so where two neighbors on the
     * supercontinent read the same lines, or the line between them, the reading is continuous; a
     * cut is an edge where one end reads a suture and the other, with an arc it may read within the
     * mark's reach, reads none, or where the two readings differ by more than the edge (plus the
     * reading's rounding margin, [SutureField.ROUNDING_RADIANS] of the radius). The cratons' own
     * reading makes none: two neighbors of one craton weigh the same lines, and two of different
     * cratons both weigh the line between them, within the edge of each.
     *
     * Which arcs a point may read is decided apart from the reading judged: an exhaustive search over
     * the arcs the build's own law accepts at the point ([SutureGeometry.exhaustiveNearest] with no
     * bound from any reading), so a reading that drops a point whose acceptable arc is in reach, with
     * no arc at all, is a cut as any other silent end is, and a reading that measures to an arc the
     * point may not read, a strait's, does not excuse its silence.
     *
     * The control is the reading the sutures were first carried off the coast with, every arc
     * weighed and the point withheld where the nearest marks nothing, an arc marking only where its
     * own two labels touched on land ([SutureReading.NEAREST_OF_ALL], [SutureMarking.FULL_KEYS]), on
     * the same build: the marked region's edge there is the bisector between a collision's line and a
     * strait's, and the edges across it are cuts. Printed on every world, held on one
     * (docs/DESIGN_LEDGER.md, CA1b). A second control drops one eligible point's reading from the
     * build's own, its arc and its pair gone: the eligibility read from the judged reading itself, as
     * the clause once read it, sees no arc there and passes the dropped point; the clause as written
     * holds it a cut.
     */
    @Test
    fun `no land edge cuts the suture's reading`() {
        val failing = ArrayList<String>()
        var controlCuts = 0
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            val mayRead = mayReadKmOf(seed)
            val cuts = landCuts(view.sphere, view.supercontinent, view.suturePair, view.sutureDistanceKm, mayRead)
            println("SUTURE CUTS seed %d: %d land edges where one end reads and the other, an arc it may read within %.0f km, reads none; %d where the readings differ by more than the edge; %s"
                .format(Locale.ROOT, seed, cuts.silent, SutureGeometry.REACH_KM, cuts.jumps, cuts.at))
            if (cuts.silent + cuts.jumps > 0) failing.add("seed $seed: ${cuts.silent} and ${cuts.jumps}")
            val first = view.sutures.measure(view.sphere, view.supercontinent, view.label, SutureReading.NEAREST_OF_ALL, SutureMarking.FULL_KEYS)
            val firstCuts = landCuts(view.sphere, view.supercontinent, first.pair, first.distanceKm, mayRead)
            println("SUTURE CUTS control, seed %d read nearest of all and withheld where the nearest marks nothing by its own labels: %d and %d (land edges where one end reads and the other not, whatever its arc, %d); %s"
                .format(Locale.ROOT, seed, firstCuts.silent, firstCuts.jumps, firstCuts.oneReads, firstCuts.at))
            if (seed == CONTROL_SEED) controlCuts = firstCuts.silent + firstCuts.jumps
        }
        // The dropped winner: an eligible point, a neighbor of a point that reads, with its reading removed.
        val view = assemblyOf(CONTROL_SEED)
        val sphere = view.sphere
        val mayRead = mayReadKmOf(CONTROL_SEED)
        fun readsNeighbor(cell: Int) = (sphere.neighborStart[cell] until sphere.neighborStart[cell + 1]).any { view.supercontinent[sphere.neighbors[it]] && view.suturePair[sphere.neighbors[it]] >= 0 }
        val dropped = (0 until sphere.cellCount).first { view.supercontinent[it] && view.suturePair[it] >= 0 && mayRead[it] < SutureGeometry.REACH_KM && readsNeighbor(it) }
        val pairWithout = view.suturePair.copyOf().also { it[dropped] = -1 }
        val distanceWithout = view.sutureDistanceKm.copyOf().also { it[dropped] = Double.MAX_VALUE }
        val arcKmWithout = view.nearestArcKm.copyOf().also { it[dropped] = Double.MAX_VALUE }
        val seen = landCuts(sphere, view.supercontinent, pairWithout, distanceWithout, mayRead)
        val trusting = landCuts(sphere, view.supercontinent, pairWithout, distanceWithout, arcKmWithout)
        println(
            "SUTURE CUTS dropped winner, seed %d, the eligible point at %s read as none: %d silent ends by an independent eligibility, %d by the judged reading's own"
                .format(Locale.ROOT, CONTROL_SEED, SutureGeometry.latLon(sphere.x[dropped], sphere.y[dropped], sphere.z[dropped]), seen.silent, trusting.silent)
        )
        assertTrue("land edges cut the suture's reading: $failing", failing.isEmpty())
        assertTrue("the control, the strait's bisector, cuts nothing on seed $CONTROL_SEED", controlCuts > 0)
        assertTrue(
            "the dropped winner is a cut by the independent eligibility, and none by the reading's own: ${seen.silent} and ${trusting.silent}",
            seen.silent > 0 && trusting.silent == 0
        )
    }

    /**
     * A2's census: the land edges that cut a reading, and where the first lie; and every land edge
     * where one end reads and the other does not, whatever arc the other has.
     */
    private class Cuts(val silent: Int, val jumps: Int, val at: List<String>, val oneReads: Int)

    /**
     * The census of [pair] and [distanceKm], a reading's, over the supercontinent's land edges.
     * [mayReadWithinKm] is each point's distance to the nearest arc it may read, read apart from the
     * reading judged: a silent end is one at which that is within the mark's reach.
     */
    private fun landCuts(sphere: FibonacciSphere, supercontinent: BooleanArray, pair: IntArray, distanceKm: DoubleArray, mayReadWithinKm: DoubleArray): Cuts {
        var silent = 0; var jumps = 0; var oneReads = 0
        val at = ArrayList<String>()
        for (i in 0 until sphere.cellCount) {
            if (!supercontinent[i]) continue
            for (index in sphere.neighborStart[i] until sphere.neighborStart[i + 1]) {
                val j = sphere.neighbors[index]
                if (j <= i || !supercontinent[j]) continue
                val readsI = pair[i] >= 0
                val readsJ = pair[j] >= 0
                val place = SutureGeometry.latLon(sphere.x[i], sphere.y[i], sphere.z[i])
                if (readsI != readsJ) {
                    oneReads++
                    val quiet = if (readsI) j else i
                    if (mayReadWithinKm[quiet] < SutureGeometry.REACH_KM) {
                        silent++
                        if (at.size < WHERE_LISTED) at.add("silent %s %.1f km".format(Locale.ROOT, place, distanceKm[if (readsI) i else j]))
                    }
                } else if (readsI) {
                    val bound = sphere.distanceKm(i, j) + SutureField.ROUNDING_RADIANS * sphere.radiusKm
                    if (abs(distanceKm[i] - distanceKm[j]) > bound) {
                        jumps++
                        if (at.size < WHERE_LISTED) at.add("jump %s %.1f and %.1f km".format(Locale.ROOT, place, distanceKm[i], distanceKm[j]))
                    }
                }
            }
        }
        return Cuts(silent, jumps, at, oneReads)
    }

    /**
     * B: no collision's end is read across a strait (B1), and none stops where a line of its own two
     * cratons runs on (B2).
     *
     * Where a collision's line ends, an end no other collision continues
     * ([SutureField.endsACollision]), the points past it whose foot falls off the line read their
     * distance to the end, in circles. A point of one of the pair's cratons does so within the sector
     * of its craton's wedge beyond the line's normal plane, which the next line about the end bounds,
     * and a point of any other craton never does, since that line is a boundary of its domain. B1
     * holds the points of another craton reading such an end to none, and the points of the pair's
     * cratons reading one to the exhaustive reading's own set, so the clause cannot pass by a reading
     * that leaves the ends unread. B2 holds the ends where a line of the same two cratons continues
     * the collision's to none, since the collision of two cratons is one event whatever block either
     * side carries ([SutureMarking]), and the ends whose readers on land stand on both sides of a line
     * leaving straight on, at a half turn, to none: such an end reads a half-disc. An arc that parts
     * two blocks of one craton has no two cratons and is left out of B2.
     *
     * B1's control reads the marking arcs whatever the point's craton, an arc marking only where its
     * own two labels touched on land ([SutureReading.MARKING_ALONE], [SutureMarking.FULL_KEYS]), on the
     * same build, and must fail on seed 1234; B2's is that marking itself, whose ends where the same
     * two cratons' line runs on are the clause's population, counted on every world. The head's
     * operator, whose lines stopped at the coast, is printed with no claim made of it
     * (docs/DESIGN_LEDGER.md, CA1b).
     */
    @Test
    fun `no collision's end is read across a strait, and none stops where its own cratons' line runs on`() {
        val failing = ArrayList<String>()
        var populated = 0
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            val readers = endReaders(view, view.nearestArc, view.marking) { view.suturePair[it] >= 0 }
            val oracle = SutureGeometry.exhaustiveNearest(view, accepts = acceptanceOf(view))
            val oracleReaders = endReaders(view, oracle.nearestArc, view.marking) { oracle.nearestArc[it] >= 0 }
            val ends = endFigures(view, view.marking, readers)
            println(
                ("SUTURE COLLISION ENDS seed %d: %d ends within %.0f km of land (%d of two cratons' lines); %d supercontinent points read one, %d of a craton not of the pair (%d within %.0f km); " +
                    "the exhaustive reading's set %d, the same %s; ends where a line of the same two cratons runs on %d; ends read on both sides of a line leaving straight on %d")
                    .format(Locale.ROOT, seed, ends.size, SutureGeometry.REACH_KM, ends.count { it.ofTwoCratons }, readers.all.size, readers.notOfPair,
                        readers.notOfPairWithinReach, SutureGeometry.REACH_KM, oracleReaders.all.size, oracleReaders.all == readers.all,
                        ends.count { it.sameCratonsRunOn }, ends.count { it.readOnBothSidesOfAStraightLine })
            )
            for (end in ends.filter { it.readers > 0 }) println("SUTURE COLLISION ENDS seed %d: %s".format(Locale.ROOT, seed, end.line))
            val sameCratons = ends.count { it.sameCratonsRunOn }
            val bothSides = ends.count { it.readOnBothSidesOfAStraightLine }
            if (readers.notOfPair > 0 || oracleReaders.all != readers.all || sameCratons > 0 || bothSides > 0) {
                failing.add("seed $seed: ${readers.notOfPair} across a strait, the oracle's set the same ${oracleReaders.all == readers.all}, $sameCratons where the same cratons run on, $bothSides read on both sides")
            }
            // B2's population: the same build with an arc marking only where its own two labels touched on land.
            val first = viewReadAs(view, SutureReading.CRATONS_OF_THE_PAIR, SutureMarking.FULL_KEYS)
            val firstEnds = endFigures(first, SutureMarking.FULL_KEYS, endReaders(first, first.nearestArc, SutureMarking.FULL_KEYS) { first.suturePair[it] >= 0 })
            println(
                "SUTURE COLLISION ENDS control, seed %d marked by full labels alone: %d ends within %.0f km of land, %d where a line of the same two cratons runs on, %d with land readers, %d read on both sides of a line leaving straight on"
                    .format(Locale.ROOT, seed, firstEnds.size, SutureGeometry.REACH_KM, firstEnds.count { it.sameCratonsRunOn }, firstEnds.count { it.readers > 0 },
                        firstEnds.count { it.readOnBothSidesOfAStraightLine })
            )
            populated += firstEnds.count { it.sameCratonsRunOn }
        }
        val view = assemblyOf(CONTROL_SEED)
        val control = viewReadAs(view, SutureReading.MARKING_ALONE, SutureMarking.FULL_KEYS)
        val controlReaders = endReaders(control, control.nearestArc, SutureMarking.FULL_KEYS) { control.suturePair[it] >= 0 }
        println("SUTURE COLLISION ENDS control, seed %d read by the collisions' lines alone, marked by full labels alone: %d points read an end, %d of another craton (%d within %.0f km) at %s"
            .format(Locale.ROOT, CONTROL_SEED, controlReaders.all.size, controlReaders.notOfPair, controlReaders.notOfPairWithinReach, SutureGeometry.REACH_KM, controlReaders.notOfPairAt))
        val head = assemblyOf(CONTROL_SEED, AssemblySeam(openEnds = true))
        val headReaders = endReaders(head, head.nearestArc, head.marking) { head.suturePair[it] >= 0 }
        println("SUTURE COLLISION ENDS the head's operator, seed %d: %d points read a free end, %d of a craton not of the pair (%d within %.0f km)"
            .format(Locale.ROOT, CONTROL_SEED, headReaders.all.size, headReaders.notOfPair, headReaders.notOfPairWithinReach, SutureGeometry.REACH_KM))
        assertTrue("collisions' ends are read across a strait, or not as the exhaustive reading reads them, or stop where their cratons' line runs on: $failing", failing.isEmpty())
        assertTrue("B1's control, the collisions' lines read by every craton, reads no end across a strait", controlReaders.notOfPair > 0)
        assertTrue("B2's control, the full labels' marking, stops no collision where its cratons' line runs on", populated > 0)
    }

    /** B's census: the supercontinent points whose reading measures them to a collision's end, by the end's place. */
    private class EndReaders(val all: Set<Int>, val byPlace: Map<Int, List<Int>>, val notOfPair: Int, val notOfPairWithinReach: Int, val notOfPairAt: List<String>)

    private fun endReaders(view: AssemblyView, arcOf: IntArray, marking: SutureMarking, reads: (Int) -> Boolean): EndReaders {
        val sphere = view.sphere
        val arcs = view.sutures.arcs
        val ending = view.sutures.endsACollision(marking)
        val ends = SutureGeometry.Ends(arcs)
        val all = HashSet<Int>()
        val byPlace = HashMap<Int, MutableList<Int>>()
        var notOfPair = 0; var within = 0
        val at = ArrayList<String>()
        for (cell in 0 until sphere.cellCount) {
            if (!view.supercontinent[cell] || !reads(cell)) continue
            val arc = arcOf[cell]
            if (arc < 0) continue
            val px = sphere.x[cell]; val py = sphere.y[cell]; val pz = sphere.z[cell]
            val end = SutureGeometry.endRead(arcs, arc, px, py, pz) ?: continue
            if (!ending[end]) continue
            all.add(cell)
            byPlace.getOrPut(placeOf(ends, end)) { ArrayList() }.add(cell)
            if (!SutureGeometry.cratonOfPair(view, cell, arc)) {
                notOfPair++
                if (arcs.angleTo(arc, px, py, pz) * sphere.radiusKm < SutureGeometry.REACH_KM) {
                    within++
                    if (at.size < WHERE_LISTED) at.add(SutureGeometry.latLon(px, py, pz))
                }
            }
        }
        return EndReaders(all, byPlace, notOfPair, within, at)
    }

    /** The lowest end at [end]'s place, so ends that are one place, a line's and its duplicate's, count once. */
    private fun placeOf(ends: SutureGeometry.Ends, end: Int): Int {
        var lowest = end
        ends.forEachMatching(ends.x(end), ends.y(end), ends.z(end)) { other -> if (other < lowest) lowest = other }
        return lowest
    }

    /**
     * One collision's end within reach of land, as B reads it: whether it is of two cratons' line,
     * whether a line of the same two cratons runs on from it, its land readers and whether they stand
     * on both sides of a line leaving straight on, and its printout (bearings, the two sides' sectors
     * beyond the normal plane, readers on each side, and the span of their bearings about it).
     */
    private class EndFigure(val ofTwoCratons: Boolean, val sameCratonsRunOn: Boolean, val readers: Int, val readOnBothSidesOfAStraightLine: Boolean, val spanDegrees: Double, val line: String)

    private fun endFigures(view: AssemblyView, marking: SutureMarking, readers: EndReaders): List<EndFigure> {
        val sphere = view.sphere
        val lines = SutureGeometry.Lines(view)
        val arcs = lines.arcs
        val found = ArrayList<EndFigure>()
        for (end in SutureGeometry.collisionEnds(view, marking, lines)) {
            val arc = end.end / 2
            val (low, high) = SutureGeometry.cratonsOf(view, view.sutures.pairKey[arc])
            val ofTwoCratons = low != high
            val sharing = lines.linesSharing(end.end)
            val sameCratonsRunOn = ofTwoCratons && sharing.any { other ->
                SutureGeometry.cratonsOf(view, view.sutures.pairKey[other]).let { (a, b) -> minOf(a, b) == minOf(low, high) && maxOf(a, b) == maxOf(low, high) }
            }
            val ownReaders = readers.byPlace[placeOf(lines.ends, end.end)].orEmpty()
            val normal = SutureGeometry.arcNormal(arcs, arc)
            var left = 0; var right = 0
            val frame = SutureGeometry.TangentFrame(end.x, end.y, end.z)
            val ownFar = if (end.end % 2 == 0) end.end + 1 else end.end - 1
            val own = frame.bearingOf(lines.ends.x(ownFar), lines.ends.y(ownFar), lines.ends.z(ownFar))
            val bearings = ArrayList<Double>()
            for (cell in ownReaders) {
                val side = sphere.x[cell] * normal[0] + sphere.y[cell] * normal[1] + sphere.z[cell] * normal[2]
                if (side >= 0.0) left++ else right++
                bearings.add((frame.bearingOf(sphere.x[cell], sphere.y[cell], sphere.z[cell]) - own).mod(2 * PI))
            }
            val spanDegrees = if (bearings.isEmpty()) 0.0 else Math.toDegrees(bearings.max() - bearings.min())
            val bothSides = end.straightOn && left > 0 && right > 0
            val familyOf = SutureGeometry.familyMasks(view)
            fun describe(line: Int) = "%s families %d %s".format(Locale.ROOT, labelsOf(view, view.sutures.pairKey[line]), familyOf(line), if (view.sutures.marksUnder(marking)[line]) "marking" else "not marking")
            val line = ("end at %s (%s), %d lines, bearings off the collision's %s deg, a line straight on %s; sectors beyond the normal plane %.1f (ccw) and %.1f (cw) deg; " +
                "land readers %d (%d and %d either side of the collision's circle), their bearings span %.1f deg; the collision %s; the line straight on %s")
                .format(Locale.ROOT, SutureGeometry.latLon(end.x, end.y, end.z), endKindName(view.sutures.endKinds[end.end]), end.lines,
                    end.otherBearingsDegrees.map { "%.1f".format(Locale.ROOT, it) }, end.straightOn, end.sectorCcwDegrees, end.sectorCwDegrees,
                    ownReaders.size, left, right, spanDegrees, describe(arc), end.straightOnArcs.map { describe(it) })
            found.add(EndFigure(ofTwoCratons, sameCratonsRunOn, ownReaders.size, bothSides, spanDegrees, line))
        }
        return found
    }

    /**
     * C: every supercontinent point has a craton, and the points no craton reaches are the nearest
     * shore's. The cratons' flood enters only the supercontinent, so an island of it that holds no
     * craton's seed is reached by none; the shores' flood enters it from the sea round it
     * ([SutureField.shoreOf]), and the build gives it that shore's label, age and terrane. Held: no
     * supercontinent point unlabeled after both floods, and each point the cratons' flood leaves
     * unreached owned by the nearest shore: its label is the shores' flood's own label at the point
     * ([AssemblyView.shore]), and the crust sample the build makes there carries that label as its
     * terrane and the formation age that label gives ([TectonicHistory.cratonFormedMyrAgo]), read
     * from the simulation's own build ([HistoryReach.builtCrust]). Some world must have such a point,
     * so the clause cannot pass on a world with none. Printed: each such point with its place, its
     * reading and label under the sutures as they were first carried off the coast and now, and its
     * formation age both ways.
     *
     * The controls: the shores' flood that entered the points off the supercontinent alone, on the
     * same build of seed 99, which must leave its island unlabeled (docs/DESIGN_LEDGER.md, CA1b); and
     * two mutations the ownership clause alone must catch, an orphan given another craton's label,
     * and an orphan whose built sample carries another terrane.
     */
    @Test
    fun `every supercontinent point has a craton, an island no craton reaches the nearest shore's`() {
        val failing = ArrayList<String>()
        var orphans = 0
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            val sphere = view.sphere
            val unlabeled = (0 until sphere.cellCount).count { view.supercontinent[it] && view.label[it] < 0 }
            val unreached = (0 until sphere.cellCount).filter { view.supercontinent[it] && view.cratons.label[it] < 0 }
            orphans += unreached.size
            val recovered = unreached.filter { view.label[it] >= 0 }
            val first = firstClosedOf(seed)
            val each = recovered.map { cell ->
                "%s: label %d now %d, formed %.1f now %.1f Myr ago; read pair %d at %.1f km, now pair %d at %.1f km".format(
                    Locale.ROOT, SutureGeometry.latLon(sphere.x[cell], sphere.y[cell], sphere.z[cell]), first.label[cell], view.label[cell],
                    TectonicHistory.cratonFormedMyrAgo(seed, first.label[cell]), TectonicHistory.cratonFormedMyrAgo(seed, view.label[cell]),
                    first.suturePair[cell], kmOrNone(first.sutureDistanceKm[cell]), view.suturePair[cell], kmOrNone(view.sutureDistanceKm[cell])
                )
            }
            val built = if (unreached.isEmpty()) null else HistoryReach.builtCrust(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            val notOwned = if (built == null) emptyList() else orphansNotOwnedByTheNearestShore(seed, view, view.label, built, unreached)
            println("SUTURE ORPHANS seed %d: %d supercontinent points unlabeled; %d no craton reaches, %d of them the nearest shore's %s; not owned by the nearest shore: %s"
                .format(Locale.ROOT, seed, unlabeled, unreached.size, recovered.size, each, notOwned))
            if (unlabeled > 0 || recovered.size != unreached.size || notOwned.isNotEmpty()) failing.add("seed $seed: $unlabeled unlabeled, ${recovered.size} of ${unreached.size} recovered, not owned by the nearest shore $notOwned")
        }
        val view = assemblyOf(ORPHAN_CONTROL_SEED)
        val firstShore = SutureField.shoreOf(view.sphere, view.supercontinent, view.cratons, view.cratonCount, view.blockOf, entersUnreachedLand = false)
        val controlUnlabeled = (0 until view.sphere.cellCount).count { view.supercontinent[it] && view.cratons.label[it] < 0 && firstShore.label[it] < 0 }
        println("SUTURE ORPHANS control, seed %d with the shores' flood held off the supercontinent: %d supercontinent points unlabeled".format(Locale.ROOT, ORPHAN_CONTROL_SEED, controlUnlabeled))
        // The mutations: each orphan given the next label, a craton's other than its nearest shore's; and each orphan's built sample given the next terrane.
        val unreached = (0 until view.sphere.cellCount).filter { view.supercontinent[it] && view.cratons.label[it] < 0 }
        val built = HistoryReach.builtCrust(WorldGenConfig.forRows(ORPHAN_CONTROL_SEED, SharedWorlds.DETAIL_ROWS))
        val otherLabel = view.label.copyOf().also { labels -> for (cell in unreached) labels[cell] = (labels[cell] + 1) % view.labelCount }
        val otherTerrane = BuiltCrustCopy(built).also { copy -> for (cell in unreached) copy.terrane[cell] = (copy.terrane[cell] + 1) % view.labelCount }.asBuiltCrust()
        val mislabeled = orphansNotOwnedByTheNearestShore(ORPHAN_CONTROL_SEED, view, otherLabel, built, unreached)
        val misbuilt = orphansNotOwnedByTheNearestShore(ORPHAN_CONTROL_SEED, view, view.label, otherTerrane, unreached)
        println("SUTURE ORPHANS mutation controls, seed %d: an orphan given another craton's label: %s; its built sample given another terrane: %s".format(Locale.ROOT, ORPHAN_CONTROL_SEED, mislabeled, misbuilt))
        assertTrue("supercontinent points have no craton, or an island no craton reaches is not the nearest shore's: $failing", failing.isEmpty())
        assertTrue("no world has a supercontinent point no craton reaches, so the clause tests nothing", orphans > 0)
        assertTrue("the control, the shores' flood held off the supercontinent, leaves every point labeled", controlUnlabeled > 0)
        assertTrue("an orphan given another craton's label is not caught: $mislabeled", mislabeled.any { it.contains("the nearest shore") })
        assertTrue("an orphan whose built sample carries another terrane is not caught: $misbuilt", misbuilt.any { it.contains("terrane") } && misbuilt.none { it.contains("the nearest shore") })
    }

    /**
     * What is wrong with the ownership of each of [unreached], the supercontinent points no craton
     * reaches, whose labels are [labelOf]: a label that is not the shores' flood's own at the point,
     * or a sample [built] there that is not continental, carries another terrane than the label, or
     * was formed at another age than the label gives.
     */
    private fun orphansNotOwnedByTheNearestShore(seed: Long, view: AssemblyView, labelOf: IntArray, built: HistoryReach.BuiltCrust, unreached: List<Int>): List<String> {
        val found = ArrayList<String>()
        for (cell in unreached) {
            val place = SutureGeometry.latLon(view.sphere.x[cell], view.sphere.y[cell], view.sphere.z[cell])
            val nearestShore = view.shore!!.label[cell]
            if (labelOf[cell] != nearestShore) found.add("$place label ${labelOf[cell]}, the nearest shore's ${nearestShore}")
            if (labelOf[cell] < 0) continue
            if (!built.continental[cell]) found.add("$place built sample not continental")
            if (built.terrane[cell] != labelOf[cell]) found.add("$place terrane ${built.terrane[cell]}, the label ${labelOf[cell]}")
            val expectedAge = TectonicHistory.cratonFormedMyrAgo(seed, labelOf[cell])
            if (built.formedMyrAgo[cell] != expectedAge) found.add("$place formed ${built.formedMyrAgo[cell]} Myr ago, the label's age $expectedAge")
        }
        return found
    }

    /** A built crust's arrays, copied so that a mutation control may change one. */
    private class BuiltCrustCopy(built: HistoryReach.BuiltCrust) {
        val continental = built.continental.copyOf()
        val terrane = built.terrane.copyOf()
        val formedMyrAgo = built.formedMyrAgo.copyOf()
        fun asBuiltCrust() = HistoryReach.BuiltCrust(continental, terrane, formedMyrAgo)
    }

    /**
     * D: the arcs newly marking are the same cratons' collisions (D1), and no other reading moves
     * (D2). The build marks an arc that parts two cratons where those two cratons touched on land
     * ([SutureMarking.CRATON_PAIRS]), beside every arc whose own two labels did. D1 builds the set it
     * adds from the view alone, independently of the operator: every arc whose own pair touches on
     * land nowhere, its two labels never facing across a land edge nor carried by a land crossing,
     * and whose two cratons face each other across a land edge or are carried by a land crossing of
     * the cratons' family; and holds it equal to the operator's arcs that mark and whose own pair never
     * touched. D2 reads the same build with an arc marking only where its own labels touched
     * ([SutureMarking.FULL_KEYS]) beside it: every supercontinent point whose nearest arc or its
     * distance differ from that reading's reads a newly marking arc at no greater distance, and every
     * other point reads that reading's arc and distance to the bit. What the build reads at each
     * point is held to the same rule, the suture pair and the suture distance
     * ([AssemblyView.suturePair], [AssemblyView.sutureDistanceKm]): at a point whose reading did not
     * move they equal that reading's, and at one that moved they are the moved arc's pair key and
     * distance. With A1 holding every reading to its exhaustive oracle, the pair and the distance are
     * fixed; the age, excess, reworked share and mark the build sets from them are its own functions
     * of them and are not asserted here, and the thickening they make is printed, not held.
     *
     * The controls: D1 must find arcs to add, and fails on an operator's set with one arc dropped
     * and with one arc added; D2's is the clause put to the two readings the other way round, the full
     * labels' as the build's, whose differing points read no newly marking arc, and, for the build's
     * pair and distance, a build reading with one point's pair or distance changed and its nearest
     * arcs left alone, which the clause as it stood (nearest arcs only) passes and this one fails
     * (docs/DESIGN_LEDGER.md, CA1b).
     */
    @Test
    fun `the arcs newly marking are the same cratons' collisions, and no other reading moves`() {
        val failing = ArrayList<String>()
        var expectedArcs = 0
        var controlOffending = 0
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            val sphere = view.sphere
            val sutures = view.sutures
            val expected = expectedNewlyMarking(view)
            val operator = operatorNewlyMarking(sutures, sutures.marks)
            expectedArcs += expected.size
            var lengthNearKm = 0.0
            for (arc in expected) {
                val start = sutures.arcs.endOf(arc, 0); val end = sutures.arcs.endOf(arc, 1)
                if (!SutureGeometry.withinReachOfLand(view, start[0], start[1], start[2]) && !SutureGeometry.withinReachOfLand(view, end[0], end[1], end[2])) continue
                lengthNearKm += GreatCircleArcs.angleBetween(start[0], start[1], start[2], end[0], end[1], end[2]) * sphere.radiusKm
            }
            val control = viewReadAs(view, SutureReading.CRATONS_OF_THE_PAIR, SutureMarking.FULL_KEYS)
            val newly = BooleanArray(sutures.arcs.count) { it in operator }
            val moved = movedReadings(view, control, newly)
            val swapped = movedReadings(control, view, newly)
            controlOffending += swapped.offending
            println(
                ("SUTURE NEWLY MARKING seed %d: D1 %d arcs expected, %d the operator's, the same %s; %.0f km of them with an end within %.0f km of land; " +
                    "D2 %d supercontinent points read otherwise than with full labels' marking, %d of them not on a newly marking arc at no greater distance, or whose pair or distance the build reads is not that arc's; " +
                    "the thickening summed moves %+.1f km; the control, the two readings the other way round: %d of %d offend")
                    .format(Locale.ROOT, seed, expected.size, operator.size, expected == operator, lengthNearKm, SutureGeometry.REACH_KM,
                        moved.differing, moved.offending, moved.thickeningChangeKm, swapped.offending, swapped.differing)
            )
            if (expected != operator || moved.offending > 0) failing.add("seed $seed: D1 the same ${expected == operator}, D2 ${moved.offending} offending")
        }
        // D1's mutations: the operator's set of a world with one arc dropped, and with one added, which the equality must refuse.
        val view = assemblyOf(CONTROL_SEED)
        val sutures = view.sutures
        val expected = expectedNewlyMarking(view)
        val droppedArc = expected.first()
        val addedArc = (0 until sutures.arcs.count).first { !sutures.marks[it] && !sutures.touchesOnLand[it] }
        val droppedMarks = sutures.marks.copyOf().also { it[droppedArc] = false }
        val addedMarks = sutures.marks.copyOf().also { it[addedArc] = true }
        val withOneDropped = operatorNewlyMarking(sutures, droppedMarks)
        val withOneAdded = operatorNewlyMarking(sutures, addedMarks)
        println(
            "SUTURE NEWLY MARKING mutation controls, seed %d: the operator's set with arc %d dropped is the expected %s (%d against %d), with arc %d added %s (%d against %d)"
                .format(Locale.ROOT, CONTROL_SEED, droppedArc, withOneDropped == expected, withOneDropped.size, expected.size, addedArc, withOneAdded == expected, withOneAdded.size, expected.size)
        )
        // D2's mutations: one point's pair, and one point's distance, changed in what the build reads, the nearest arcs the build's own.
        val control = viewReadAs(view, SutureReading.CRATONS_OF_THE_PAIR, SutureMarking.FULL_KEYS)
        val operator = operatorNewlyMarking(sutures, sutures.marks)
        val newly = BooleanArray(sutures.arcs.count) { it in operator }
        val unmoved = (0 until view.sphere.cellCount).first {
            view.supercontinent[it] && view.suturePair[it] >= 0 && view.nearestArc[it] == control.nearestArc[it] && view.nearestArcKm[it] == control.nearestArcKm[it]
        }
        val otherPair = viewWithBuildReading(view, view.suturePair.copyOf().also { it[unmoved] += 1 }, view.sutureDistanceKm)
        val longer = viewWithBuildReading(view, view.suturePair, view.sutureDistanceKm.copyOf().also { it[unmoved] += 1.0 })
        val pairAsItStood = movedReadings(otherPair, control, newly, buildToo = false).offending
        val pairNow = movedReadings(otherPair, control, newly).offending
        val distanceAsItStood = movedReadings(longer, control, newly, buildToo = false).offending
        val distanceNow = movedReadings(longer, control, newly).offending
        println(
            "SUTURE NEWLY MARKING mutation controls, seed %d: the pair of the point at %s changed, then its distance: offending %d and %d by the nearest arcs alone, %d and %d with what the build reads"
                .format(Locale.ROOT, CONTROL_SEED, SutureGeometry.latLon(view.sphere.x[unmoved], view.sphere.y[unmoved], view.sphere.z[unmoved]), pairAsItStood, distanceAsItStood, pairNow, distanceNow)
        )
        assertTrue("the arcs newly marking are not the same cratons' collisions, or another reading moved: $failing", failing.isEmpty())
        assertTrue("D1 finds no arc for the craton pairs to add on any world", expectedArcs > 0)
        assertTrue("D2's control, the full labels' reading put as the build's, offends nowhere", controlOffending > 0)
        assertTrue("D1 accepts an operator's set with an arc dropped, or with one added", withOneDropped != expected && withOneAdded != expected)
        assertTrue(
            "D2's mutations: by the nearest arcs alone they pass ($pairAsItStood, $distanceAsItStood), and the clause as written fails them ($pairNow, $distanceNow)",
            pairAsItStood == 0 && distanceAsItStood == 0 && pairNow > 0 && distanceNow > 0
        )
    }

    /** The arcs that mark under [marks] and whose own two labels never touched on land: the operator's newly marking set. */
    private fun operatorNewlyMarking(sutures: SutureField, marks: BooleanArray): Set<Int> =
        (0 until sutures.arcs.count).filter { marks[it] && !sutures.touchesOnLand[it] }.toSet()

    /** [view] with the pair and the distance the build reads replaced, its nearest arcs and everything else its own. */
    private fun viewWithBuildReading(view: AssemblyView, pair: IntArray, distanceKm: DoubleArray): AssemblyView =
        readAs(view, view.shore, view.label, view.sutures, view.reading, view.marking, SutureDistances(distanceKm, pair, view.nearestArcKm, view.nearestArc))

    /** D1's expected set, from the view alone: arcs whose own pair never touched on land and whose two cratons did. */
    private fun expectedNewlyMarking(view: AssemblyView): Set<Int> {
        val sphere = view.sphere
        val sutures = view.sutures
        fun onLand(cell: Int) = view.supercontinent[cell] && view.cratons.label[cell] >= 0
        fun keyOf(first: Int, second: Int) = minOf(first, second) * view.labelCount + maxOf(first, second)
        fun cratonPairOf(first: Int, second: Int) = minOf(first, second) * view.cratonCount + maxOf(first, second)
        val labelPairs = HashSet<Int>()
        val cratonPairs = HashSet<Int>()
        for (i in 0 until sphere.cellCount) {
            if (!onLand(i)) continue
            for (index in sphere.neighborStart[i] until sphere.neighborStart[i + 1]) {
                val j = sphere.neighbors[index]
                if (!onLand(j) || view.label[i] == view.label[j]) continue
                labelPairs.add(keyOf(view.label[i], view.label[j]))
                if (view.cratons.label[i] != view.cratons.label[j]) cratonPairs.add(cratonPairOf(view.cratons.label[i], view.cratons.label[j]))
            }
        }
        val crossings = sutures.crossings
        for (index in 0 until crossings.count) {
            val i = (crossings.edges[index] ushr 32).toInt()
            val j = (crossings.edges[index] and 0xFFFFFFFFL).toInt()
            if (!onLand(i) || !onLand(j)) continue
            labelPairs.add(crossings.keys[index])
            if (crossings.familyMasks[index] and CRATON_FAMILY_BIT != 0) {
                val (low, high) = SutureGeometry.cratonsOf(view, crossings.keys[index])
                cratonPairs.add(cratonPairOf(low, high))
            }
        }
        return (0 until sutures.arcs.count).filter { arc ->
            val key = sutures.pairKey[arc]
            val (low, high) = SutureGeometry.cratonsOf(view, key)
            key !in labelPairs && low != high && cratonPairOf(low, high) in cratonPairs
        }.toSet()
    }

    /** D2's census of [view]'s reading against [against]'s on the same build. */
    private class Moved(val differing: Int, val offending: Int, val thickeningChangeKm: Double)

    /**
     * Each supercontinent point whose nearest arc or distance differs from [against]'s is counted,
     * and offends where it reads no newly marking arc, or reads a farther one. With [buildToo], what
     * the build reads at the point (its pair and distance) must also be that of the arc the point's
     * nearest arc is, as measure hands it on, and at an unmoved point the same as [against]'s; a point
     * that breaks that offends, and is counted as differing where the nearest arcs did not.
     */
    private fun movedReadings(view: AssemblyView, against: AssemblyView, newly: BooleanArray, buildToo: Boolean = true): Moved {
        var differing = 0; var offending = 0; var changeKm = 0.0
        for (cell in 0 until view.sphere.cellCount) {
            if (!view.supercontinent[cell]) continue
            changeKm += thickeningOf(view, cell) - thickeningOf(against, cell)
            val arc = view.nearestArc[cell]
            val buildFollows = !buildToo || (
                view.suturePair[cell] == (if (arc < 0) -1 else view.sutures.pairKey[arc]) &&
                    view.sutureDistanceKm[cell] == (if (arc < 0) Double.MAX_VALUE else view.nearestArcKm[cell]) &&
                    (!sameNearest(view, against, cell) || (view.suturePair[cell] == against.suturePair[cell] && view.sutureDistanceKm[cell] == against.sutureDistanceKm[cell]))
                )
            if (sameNearest(view, against, cell)) {
                if (!buildFollows) { differing++; offending++ }
                continue
            }
            differing++
            if (arc < 0 || !newly[arc] || view.nearestArcKm[cell] > against.nearestArcKm[cell] || !buildFollows) offending++
        }
        return Moved(differing, offending, changeKm)
    }

    private fun sameNearest(view: AssemblyView, against: AssemblyView, cell: Int) =
        view.nearestArc[cell] == against.nearestArc[cell] && view.nearestArcKm[cell] == against.nearestArcKm[cell]

    private fun thickeningOf(view: AssemblyView, cell: Int) = if (view.suturePair[cell] >= 0) SutureGeometry.thickeningKm(view.sutureDistanceKm[cell]) else 0.0

    /**
     * The seams reach production. The other guards read the build's own inputs another way
     * ([viewReadAs], [firstClosedOf]) and so cannot tell a control flag disconnected from the build:
     * here the history runs through production with each [AssemblySeam] flag set alone, and each must
     * change the world it makes. `sutureReading` and `sutureMarking` move seed 7's crust (thickness,
     * excess and marks) where the cratons' reading and the craton pairs' marking differ from the first
     * closed sutures'; `shoreLeavesUnreachedLand` moves a world only where a supercontinent point no
     * craton reaches exists, seed 99's one, and leaves seed 7's exactly as it is. With all three set
     * the history is the sutures as they were first carried off the coast, c461e937's world: the area
     * and the craton crust worn away behind island arcs the ledger records for it (net -0.1861 of the
     * starting continent on seed 7, 51,200 km2 worn away), and the same samples worn away, sample for
     * sample, as the build's own run makes them. Plates, continental crust and area are the same under
     * both laws, so the three seams together differ from the build in the crust's thickness alone (docs/DESIGN_LEDGER.md, CA1b).
     *
     * The control is a seam with no flag set, what a flag disconnected from production would give:
     * its world is the build's own, to the bit, so the clause that each seam changes the world fails
     * on it.
     */
    @Test
    fun `each seam reaches production, and the three together are the sutures as first carried off the coast`() {
        val reading = AssemblySeam(sutureReading = SutureReading.NEAREST_OF_ALL)
        val marking = AssemblySeam(sutureMarking = SutureMarking.FULL_KEYS)
        val shore = AssemblySeam(shoreLeavesUnreachedLand = true)
        val all = AssemblySeam(sutureReading = SutureReading.NEAREST_OF_ALL, sutureMarking = SutureMarking.FULL_KEYS, shoreLeavesUnreachedLand = true)
        val config7 = WorldGenConfig.forRows(SEAMS_SEED, SharedWorlds.DETAIL_ROWS)
        val base7 = TectonicHistory.run(config7)
        val byReading = TectonicHistory.run(config7, assemblySeam = reading)
        val byMarking = TectonicHistory.run(config7, assemblySeam = marking)
        val byShore = TectonicHistory.run(config7, assemblySeam = shore)
        val byAll = TectonicHistory.run(config7, assemblySeam = all)
        val byNothing = TectonicHistory.run(config7, assemblySeam = AssemblySeam())
        val config99 = WorldGenConfig.forRows(ORPHAN_CONTROL_SEED, SharedWorlds.DETAIL_ROWS)
        val base99 = TectonicHistory.run(config99)
        val byShore99 = TectonicHistory.run(config99, assemblySeam = shore)
        val built99 = HistoryReach.builtCrust(config99)
        val builtShore99 = HistoryReach.builtCrust(config99, shore)
        val orphan = (0 until built99.terrane.size).filter { built99.terrane[it] != builtShore99.terrane[it] || built99.formedMyrAgo[it] != builtShore99.formedMyrAgo[it] }
        val figures = listOf(
            "seed $SEAMS_SEED, the cratons' reading alone" to pointsMoved(base7, byReading),
            "seed $SEAMS_SEED, the full labels' marking alone" to pointsMoved(base7, byMarking),
            "seed $SEAMS_SEED, the shores' flood held off unreached land alone" to pointsMoved(base7, byShore),
            "seed $SEAMS_SEED, all three" to pointsMoved(base7, byAll),
            "seed $SEAMS_SEED, a seam with no flag" to pointsMoved(base7, byNothing),
            "seed $ORPHAN_CONTROL_SEED, the shores' flood held off unreached land alone" to pointsMoved(base99, byShore99)
        )
        for ((name, points) in figures) println("SUTURE SEAMS $name: the history differs at $points points")
        println("SUTURE SEAMS seed $ORPHAN_CONTROL_SEED, the shores' flood held off unreached land alone: the build's sample differs at ${orphan.size} points")
        val tracedAll = HistoryReach.tracedHistory(config7, all, byAll)
        val tracedBase = HistoryReach.tracedHistory(config7, null, base7)
        val netAll = byAll.budget.endingAreaKm2 / byAll.budget.startingAreaKm2 - 1.0
        val netBase = base7.budget.endingAreaKm2 / base7.budget.startingAreaKm2 - 1.0
        println(
            "SUTURE SEAMS seed %d, all three: net %.17g (the build's %.17g), the ending area %.17g km2 (the build's %.17g); %d craton samples worn away behind island arcs %s; the build's %s"
                .format(Locale.ROOT, SEAMS_SEED, netAll, netBase, byAll.budget.endingAreaKm2, base7.budget.endingAreaKm2, tracedAll.wornAway.size,
                    tracedAll.wornAway.map { it.described() }, tracedBase.wornAway.map { it.described() })
        )
        val first = figures.map { it.second }
        assertTrue("the cratons' reading alone leaves seed $SEAMS_SEED's world as it was: ${first[0]}", first[0] > 0)
        assertTrue("the full labels' marking alone leaves seed $SEAMS_SEED's world as it was: ${first[1]}", first[1] > 0)
        assertTrue("the shores' flood held off unreached land changes seed $SEAMS_SEED's world, which has no unreached point: ${first[2]}", first[2] == 0)
        assertTrue("the shores' flood held off unreached land leaves seed $ORPHAN_CONTROL_SEED's world as it was: ${first[5]}, ${orphan.size} samples of the build", first[5] > 0 || orphan.isNotEmpty())
        assertTrue("all three together leave the world as it was: ${first[3]}", first[3] > 0)
        assertTrue("the control, a seam with no flag, changes the world, so a disconnected flag would pass: ${first[4]}", first[4] == 0)
        assertTrue(
            "the three seams do not reproduce c461e937's net area of the starting continent, $FIRST_CLOSED_SEED_7_NET: $netAll",
            abs(netAll - FIRST_CLOSED_SEED_7_NET) < NET_RECORDED_TOLERANCE
        )
        assertTrue(
            "the three seams do not reproduce c461e937's craton crust worn away behind island arcs, $FIRST_CLOSED_SEED_7_WORN_KM2 km2: ${byAll.budget.cratonCrustWornBehindIslandArcsAreaKm2}",
            abs(byAll.budget.cratonCrustWornBehindIslandArcsAreaKm2 - FIRST_CLOSED_SEED_7_WORN_KM2) < AREA_RECORDED_TOLERANCE_KM2
        )
        assertTrue(
            "the three seams do not wear away the samples the build's own run does, sample for sample: ${tracedAll.wornAway.map { it.described() }} against ${tracedBase.wornAway.map { it.described() }}",
            tracedAll.wornAway.map { it.described() } == tracedBase.wornAway.map { it.described() } && tracedAll.wornAway.size == FIRST_CLOSED_SEED_7_WORN_SAMPLES
        )
        assertTrue("the three seams change the ending area, which the two laws' histories share: $netAll against $netBase", netAll == netBase)
    }

    /** How many lattice points [now]'s crust differs from [before]'s at, in any per-point field the history keeps. */
    private fun pointsMoved(before: CrustHistory, now: CrustHistory): Int =
        before.plateOf.indices.count { point ->
            before.plateOf[point] != now.plateOf[point] || before.continental[point] != now.continental[point] ||
                before.baseKm[point].toRawBits() != now.baseKm[point].toRawBits() || before.excessKm[point].toRawBits() != now.excessKm[point].toRawBits() ||
                before.formedMyrAgo[point].toRawBits() != now.formedMyrAgo[point].toRawBits() || before.orogenyMyrAgo[point].toRawBits() != now.orogenyMyrAgo[point].toRawBits() ||
                before.orogenyKind[point] != now.orogenyKind[point] || before.terrane[point] != now.terrane[point] ||
                before.reworkedShare[point].toRawBits() != now.reworkedShare[point].toRawBits()
        }

    /**
     * The hairpins, recorded: the sector a coastal vertex reads its distance over is at most the
     * census's own arc bar, 120 degrees of a fitted circle, past which a bend is a crease and not a
     * bend. Where a craton's land domain thins to one coastal point, the cratons' law puts both land
     * crossings close to it and the shores' law gives it the sea beside it a lattice step out, so the
     * line runs out to the coastal crossing and back; the two laws place the crossing by different
     * costs, and the one law that could not hug the coast, one partition over the sphere, moves the
     * land's own labels (docs/DESIGN_LEDGER.md, CA1b; docs/TODO.md). The clause fails today and is
     * kept running under the finding, its signature every coastal vertex past the bar on every world
     * with its seed, place and sector to a tenth of a degree in a fixed order, so a hairpin that
     * sharpens, moves, appears or heals changes the signature and re-arms it. Held plainly beside it:
     * the coastal census populated on every world, since [SutureGeometry.vertices] counts only ends a
     * line shares, and G6's zero of free ends.
     */
    @Test
    fun `no coastal vertex reads its distance over more than the census's arc bar`() {
        val violations = ArrayList<String>()
        val emptyOrFree = ArrayList<String>()
        for (seed in SEEDS) {
            val view = assemblyOf(seed)
            val coastal = SutureGeometry.vertices(view).filter { it.coastal }
            val census = SutureGeometry.endCensus(view)
            val familyOf = SutureGeometry.familyMasks(view)
            val over = coastal.filter { it.exposedDegrees > ARC_BAR_DEGREES }
                .sortedWith(compareBy({ Math.toDegrees(kotlin.math.asin(it.z.coerceIn(-1.0, 1.0))) }, { Math.toDegrees(atan2(it.y, it.x)) }))
            println(
                "SUTURE COASTAL VERTICES seed %d: %d coastal vertices, %d over %.0f degrees %s; G6's free ends %d"
                    .format(Locale.ROOT, seed, coastal.size, over.size, ARC_BAR_DEGREES,
                        over.map { vertex -> "%.1f at %s (families %d)".format(Locale.ROOT, vertex.exposedDegrees, SutureGeometry.latLon(vertex.x, vertex.y, vertex.z), vertex.lineArcs.fold(0) { mask, arc -> mask or familyOf(arc) }) },
                        census.free)
            )
            if (coastal.isEmpty() || census.free > 0) emptyOrFree.add("seed $seed: ${coastal.size} coastal vertices, ${census.free} free ends")
            for (vertex in over) violations.add("seed %d %s %.1f".format(Locale.ROOT, seed, SutureGeometry.latLon(vertex.x, vertex.y, vertex.z), vertex.exposedDegrees))
        }
        assertTrue("the coastal census is empty, or a suture ends free: $emptyOrFree", emptyOrFree.isEmpty())
        KnownFailures.expect(HAIRPIN_FINDING, HAIRPIN_SIGNATURE) {
            if (violations.isNotEmpty()) throw RecordedViolation("coastal vertices read their distance over more than $ARC_BAR_DEGREES degrees: $violations", violations.joinToString("; "))
        }
    }

    /**
     * Printed, not held: what the closed sutures leave, per world (docs/DESIGN_LEDGER.md, CA1b). The
     * turn at every vertex within the mark's reach of land, where the points whose foot falls off
     * both lines read their distance to the vertex over a sector of the turn's extent; the points
     * whose nearest arcs all measure them to an end; the crossed edges by the triangles holding them,
     * since an edge in one triangle is the one way an end can stay free; the points the shore flood
     * leaves unlabeled; the lines born in straits and the arcs that mark nothing; the land within
     * reach of an arc it may read that reads none or farther, the shadow; the land marked by a pair
     * that parts a craton and a block at once; every collision's end within reach; the readings
     * against the sutures as they were first carried off the coast on the same build, each moved
     * point by why it moved; and the land newly within the mark's reach against the open-ended
     * sutures of the same build.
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
            val nearest = SutureGeometry.exhaustiveNearest(view, accepts = acceptanceOf(view))
            val sphere = view.sphere
            val caps = SutureGeometry.caps(view, lines, nearest)
            val marked = caps.marked
            val toAnEnd = caps.toAnEnd
            val toAFreeEnd = caps.toAFreeEnd
            println(
                "SUTURE CAPS seed %d: %d of the %d marked supercontinent points (%.4f) read their distance to an end of every nearest arc they may read; %d of them (%.4f) to a free end or an isolated place, the caps"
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
            printAgainstTheFirstClosed(seed, view)
            println("SUTURE TIME seed %d: build fields ms %s".format(Locale.ROOT, seed, buildFieldsMs[seed]))
        }
    }

    /** The figures of the sea's lines: strait-born, marking nothing, the shadow, the both-part marks, the ends, and the land against the open ends. */
    private fun printShoreFigures(seed: Long, view: AssemblyView, lines: SutureGeometry.Lines, nearest: SutureGeometry.Nearest, marked: Int) {
        val sphere = view.sphere
        val sutures = view.sutures
        fun onLand(cell: Int) = view.supercontinent[cell]
        val (straitBorn, coastal) = SutureGeometry.straitBorn(view)
        var arcsNear = 0
        var unmarkingNear = 0
        var untouchedNear = 0
        for (arc in 0 until sutures.arcs.count) {
            if (!lines.isLine(arc) && !sutures.arcs.isOnePlace(arc)) continue
            val start = sutures.arcs.endOf(arc, 0)
            val end = sutures.arcs.endOf(arc, 1)
            if (!SutureGeometry.withinReachOfLand(view, start[0], start[1], start[2]) && !SutureGeometry.withinReachOfLand(view, end[0], end[1], end[2])) continue
            arcsNear++
            if (!sutures.touchesOnLand[arc]) untouchedNear++
            if (!sutures.marks[arc]) unmarkingNear++
        }
        println(
            "SUTURE STRAITS seed %d: %d coastal crossings, %d of them farther than %.1f spacings from any land crossing of their family; arcs within %.0f km of land %d, %d of a pair that touches nowhere on land, %d (%.4f) marking nothing"
                .format(Locale.ROOT, seed, coastal, straitBorn.size, FibonacciSphere.NEIGHBOR_REACH_SPACINGS, SutureGeometry.REACH_KM, arcsNear, untouchedNear, unmarkingNear,
                    unmarkingNear.toDouble() / arcsNear.coerceAtLeast(1))
        )
        // The shadow: land within reach of an arc it may read, its foot on that arc, that reads no
        // suture or one farther; and the land whose nearest arc of all marks nothing, which a reading
        // of every arc withheld.
        var onArcUnread = 0
        for (cell in 0 until sphere.cellCount) {
            if (!onLand(cell)) continue
            val arc = nearest.nearestArc[cell]
            if (arc < 0 || nearest.nearestKm[cell] >= SutureGeometry.REACH_KM) continue
            if (sutures.arcs.measuresToAnEnd(arc, sphere.x[cell], sphere.y[cell], sphere.z[cell])) continue
            if (view.suturePair[cell] < 0 || view.sutureDistanceKm[cell] > nearest.nearestKm[cell]) onArcUnread++
        }
        val ofAll = SutureGeometry.exhaustiveNearest(view, accepts = null)
        val strait = (0 until sphere.cellCount).filter { onLand(it) && ofAll.nearestArc[it] >= 0 && !sutures.marks[ofAll.nearestArc[it]] }
        val straitRead = strait.count { view.suturePair[it] >= 0 && view.sutureDistanceKm[it] < SutureGeometry.REACH_KM }
        val straitKm = strait.sumOf { thickeningOf(view, it) }
        val bothMarked = (0 until sphere.cellCount).count {
            onLand(it) && view.suturePair[it] >= 0 && view.sutureDistanceKm[it] < SutureGeometry.REACH_KM && SutureGeometry.partsBoth(view, view.suturePair[it])
        }
        println(
            ("SUTURE SHADOW seed %d: %d supercontinent points within %.0f km of an arc they may read, their foot on it, read none or farther (of the %d marked); " +
                "%d whose nearest arc of all marks nothing, %d of them marked by their own cratons' collisions, %.1f km of thickening summed over them; %d marked points read a pair that parts a craton and a block at once")
                .format(Locale.ROOT, seed, onArcUnread, SutureGeometry.REACH_KM, marked, strait.size, straitRead, straitKm, bothMarked)
        )
        // Every collision's end within reach, with its readers.
        val readers = endReaders(view, view.nearestArc, view.marking) { view.suturePair[it] >= 0 }
        val ends = endFigures(view, view.marking, readers)
        println("SUTURE ENDS READ seed %d: %d collision ends within %.0f km of land, %d with land readers, the widest span of one end's readers %.1f degrees"
            .format(Locale.ROOT, seed, ends.size, SutureGeometry.REACH_KM, ends.count { it.readers > 0 }, ends.maxOfOrNull { it.spanDegrees } ?: 0.0))
        for (end in ends) println("SUTURE ENDS READ seed %d: %s".format(Locale.ROOT, seed, end.line))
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
            val beforeKm = if (open.second[cell] >= 0) SutureGeometry.thickeningKm(open.first[cell]) else 0.0
            thickeningChangeKm += thickeningOf(view, cell) - beforeKm
        }
        println(
            "SUTURE AGAINST OPEN ENDS seed %d: %d supercontinent points newly within %.0f km of a marking suture, %d no longer; the thickening summed over the supercontinent moves %.1f km"
                .format(Locale.ROOT, seed, newlyMarked, SutureGeometry.REACH_KM, noLongerMarked, thickeningChangeKm)
        )
    }

    /**
     * The build's reading against the sutures as they were first carried off the coast, on the same
     * build ([firstClosedOf]): each supercontinent point whose pair or distance moved, by why it
     * moved. A shadow point's first nearest arcs, ties included, hold one that marked nothing by its
     * own labels, so the first reading withheld it or read it past a strait; a cap-region point now
     * reads a collision's end; a continuation point now reads an arc newly marking, the same two
     * cratons' line run on; an orphan is a point no craton reaches. A moved point in none of these is
     * printed with its place. The shores' two floods and the two fields are compared too, since the
     * shores' flood now enters an island no craton reaches.
     */
    private fun printAgainstTheFirstClosed(seed: Long, view: AssemblyView) {
        val sphere = view.sphere
        val radiusKm = sphere.radiusKm
        val first = firstClosedOf(seed)
        val sutures = view.sutures
        val arcs = sutures.arcs
        val ending = sutures.endsACollision(view.marking)
        val newly = BooleanArray(arcs.count) { sutures.marks[it] && !sutures.touchesOnLand[it] }
        var moved = 0; var shadow = 0; var shadowWithin = 0; var cap = 0; var continuation = 0; var orphan = 0; var none = 0
        var newlyWithin = 0; var noLonger = 0; var changeKm = 0.0
        val noneAt = ArrayList<String>()
        for (cell in 0 until sphere.cellCount) {
            if (!view.supercontinent[cell]) continue
            changeKm += thickeningOf(view, cell) - thickeningOf(first, cell)
            val now = view.suturePair[cell] >= 0 && view.sutureDistanceKm[cell] < SutureGeometry.REACH_KM
            val before = first.suturePair[cell] >= 0 && first.sutureDistanceKm[cell] < SutureGeometry.REACH_KM
            if (now && !before) newlyWithin++
            if (before && !now) noLonger++
            if (view.suturePair[cell] == first.suturePair[cell] && view.sutureDistanceKm[cell] == first.sutureDistanceKm[cell]) continue
            moved++
            val px = sphere.x[cell]; val py = sphere.y[cell]; val pz = sphere.z[cell]
            val leastKm = first.nearestArcKm[cell]
            val firstArcs = first.sutures.arcs
            val inShadow = (0 until firstArcs.count).any { !first.sutures.touchesOnLand[it] && firstArcs.angleTo(it, px, py, pz) * radiusKm == leastKm }
            val arc = view.nearestArc[cell]
            val inCap = arc >= 0 && view.suturePair[cell] >= 0 && SutureGeometry.endRead(arcs, arc, px, py, pz)?.let { ending[it] } == true
            val inContinuation = arc >= 0 && newly[arc]
            val inOrphan = view.cratons.label[cell] < 0
            if (inShadow) { shadow++; if (now) shadowWithin++ }
            if (inCap) cap++
            if (inContinuation) continuation++
            if (inOrphan) orphan++
            if (!inShadow && !inCap && !inContinuation && !inOrphan) {
                none++
                if (noneAt.size < WHERE_LISTED) noneAt.add("%s label %d: arc %d pair %d at %.3f km, first arc %d pair %d at %.3f km".format(Locale.ROOT,
                    SutureGeometry.latLon(px, py, pz), view.label[cell], arc, view.suturePair[cell], kmOrNone(view.sutureDistanceKm[cell]),
                    first.nearestArc[cell], first.suturePair[cell], kmOrNone(first.sutureDistanceKm[cell])))
            }
        }
        println(
            ("SUTURE AGAINST THE FIRST CLOSED seed %d: %d supercontinent points moved: shadow %d (%d now within %.0f km), cap region %d, continuation %d, orphan %d, in no class %d %s; " +
                "%d newly within %.0f km, %d no longer; the thickening summed over the supercontinent moves %+.1f km")
                .format(Locale.ROOT, seed, moved, shadow, shadowWithin, SutureGeometry.REACH_KM, cap, continuation, orphan, none, noneAt,
                    newlyWithin, SutureGeometry.REACH_KM, noLonger, changeKm)
        )
        // What the shores' flood entering the islands no craton reaches moved off them.
        val shore = view.shore!!
        val firstShore = first.shore!!
        val labelsDiffer = (0 until sphere.cellCount).count { shore.label[it] != firstShore.label[it] }
        val costsDiffer = (0 until sphere.cellCount).count { shore.cost[it] != firstShore.cost[it] }
        val firstArcs = first.sutures.arcs
        var arcsDiffer = if (firstArcs.count == arcs.count) 0 else -1
        val shifted = BooleanArray(arcs.count)
        var largestShiftKm = 0.0
        var nearestLandKm = Double.MAX_VALUE
        if (arcsDiffer == 0) for (each in 0 until arcs.count) {
            val same = (0..1).all { end -> arcs.endOf(each, end).contentEquals(firstArcs.endOf(each, end)) } && sutures.pairKey[each] == first.sutures.pairKey[each]
            if (same) continue
            arcsDiffer++
            shifted[each] = true
            for (end in 0..1) {
                val now = arcs.endOf(each, end); val before = firstArcs.endOf(each, end)
                largestShiftKm = maxOf(largestShiftKm, GreatCircleArcs.angleBetween(now[0], now[1], now[2], before[0], before[1], before[2]) * radiusKm)
                for (cell in 0 until sphere.cellCount) {
                    if (view.supercontinent[cell]) nearestLandKm = minOf(nearestLandKm, GreatCircleArcs.angleBetween(now[0], now[1], now[2], sphere.x[cell], sphere.y[cell], sphere.z[cell]) * radiusKm)
                }
            }
        }
        // The supercontinent points that read, now or first, an arc that moved.
        val readers = (0 until sphere.cellCount).count { view.supercontinent[it] && ((view.nearestArc[it] >= 0 && shifted[view.nearestArc[it]]) || (first.nearestArc[it] >= 0 && shifted[first.nearestArc[it]])) }
        println("SUTURE AGAINST THE FIRST CLOSED seed %d: the shores' floods differ in label at %d points and in cost at %d; arcs %d and %d, %s, the largest shift of an end %.3f km, the nearest supercontinent point %.0f km off; supercontinent points reading one of them %d"
            .format(Locale.ROOT, seed, labelsDiffer, costsDiffer, arcs.count, firstArcs.count, if (arcsDiffer < 0) "not the same count" else "$arcsDiffer of them differ",
                largestShiftKm, kmOrNone(nearestLandKm), readers))
    }

    /**
     * How many of [view]'s supercontinent points the flood's [arcOf] and [kmOf] put on another arc, or
     * at another distance, than the exhaustive reading over the arcs [accepts] lets each read; and
     * how many points that reading finds an arc for within the mark's reach.
     */
    private class Missed(
        val points: Int, val of: Int, val ties: Int, val farther: Int, val fartherByAKilometer: Int, val unreached: Int, val nearer: Int,
        val largestExcessKm: Double, val acrossMark: Int, val otherPair: Int, val eligible: Int, val buildOff: Int
    )

    private fun missedNearest(
        view: AssemblyView, arcOf: IntArray, kmOf: DoubleArray, accepts: ArcAcceptance?, buildPair: IntArray? = null, buildDistanceKm: DoubleArray? = null
    ): Missed {
        val exhaustive = SutureGeometry.exhaustiveNearest(view, view.sutures.arcs, startFrom = kmOf, accepts = accepts)
        var points = 0; var of = 0; var largest = 0.0; var across = 0; var otherPair = 0; var eligible = 0; var buildOff = 0
        var ties = 0; var farther = 0; var fartherByAKilometer = 0; var unreached = 0; var nearer = 0
        for (cell in 0 until view.sphere.cellCount) {
            if (!view.supercontinent[cell]) continue
            of++
            if (exhaustive.nearestKm[cell] < SutureGeometry.REACH_KM) eligible++
            val arc = exhaustive.nearestArc[cell]
            if (buildPair != null && buildDistanceKm != null) {
                val oraclePair = if (arc < 0) -1 else view.sutures.pairKey[arc]
                val oracleKm = if (arc < 0) Double.MAX_VALUE else exhaustive.nearestKm[cell]
                if (buildPair[cell] != oraclePair || buildDistanceKm[cell] != oracleKm) buildOff++
            }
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
        return Missed(points, of, ties, farther, fartherByAKilometer, unreached, nearer, largest, across, otherPair, eligible, buildOff)
    }

    /** The test [view]'s reading puts to an arc at a point ([SutureField.acceptanceOf]). */
    private fun acceptanceOf(view: AssemblyView): ArcAcceptance? = view.sutures.acceptanceOf(view.reading, view.label, view.marking)

    /** [view]'s build read by [reading] under [marking]: the same inputs and sutures, so every difference is the reading's. */
    private fun viewReadAs(view: AssemblyView, reading: SutureReading, marking: SutureMarking): AssemblyView =
        view.sutures.measure(view.sphere, view.supercontinent, view.label, reading, marking).let { readAs(view, view.shore, view.label, view.sutures, reading, marking, it) }

    /** A distance for a printout, -1 where none is read. */
    private fun kmOrNone(km: Double) = if (km == Double.MAX_VALUE) -1.0 else km

    /** The two full labels a pair key parts, each as craton and block, for a printout. */
    private fun labelsOf(view: AssemblyView, key: Int): String {
        fun label(value: Int) = "c%d b%d".format(Locale.ROOT, value % view.cratonCount, value / view.cratonCount)
        return "%s | %s".format(Locale.ROOT, label(key / view.labelCount), label(key % view.labelCount))
    }

    /** What an arc's end is, for a printout ([SutureField.endKinds]). */
    private fun endKindName(kind: Byte) = when (kind) {
        SutureField.END_AT_CROSSING -> "a crossing"
        SutureField.END_AT_MIDDLE -> "a split middle"
        else -> "a centroid"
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
    private fun suturesOf(sphere: FibonacciSphere, axis: DoubleArray, origin: DoubleArray, offsetDegrees: Double, cells: Boolean): SutureField =
        fixtureOf(sphere, axis, origin, offsetDegrees, cells).sutures

    /** The two cratons' sutures and every point's full label, the cratons' on the cap and the shores' off it. */
    private class Fixture(val sutures: SutureField, val labelOf: IntArray)

    private fun fixtureOf(sphere: FibonacciSphere, axis: DoubleArray, origin: DoubleArray, offsetDegrees: Double, cells: Boolean): Fixture {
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
        if (cells) return Fixture(SutureField.ofLatticeCells(sphere, allowed, flood.label, LABELS), flood.label)
        val shore = SutureField.shoreOf(sphere, allowed, flood, LABELS, null)
        return Fixture(
            SutureField.of(sphere, allowed, flood, LABELS, LABELS, null, null, shore),
            IntArray(sphere.cellCount) { if (allowed[it]) flood.label[it] else shore.label[it] }
        )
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
        private val firstClosed = HashMap<Long, AssemblyView>()

        /**
         * The assembly of [seed]'s history, its build observed; each world's history run once for the
         * class and kept. With [seam], the open-ended control of that world, the only seam these
         * guards run a history with ([AssemblySeam.openEnds]).
         */
        @Synchronized
        fun assemblyOf(seed: Long, seam: AssemblySeam? = null): AssemblyView {
            require(seam == null || seam.openEnds) { "the guards' controls read the build's own inputs another way; only the open ends need a world of their own" }
            return (if (seam == null) assemblies else controls).getOrPut(seed) {
                var view: AssemblyView? = null
                TectonicHistory.run(
                    WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS),
                    trace = { line -> if (seam == null && line.startsWith(BUILD_FIELDS_TRACE)) buildFieldsMs[seed] = line.removePrefix(BUILD_FIELDS_TRACE).trim() },
                    buildObserver = { view = it },
                    assemblySeam = seam
                )
                view!!
            }
        }

        /**
         * [seed]'s build read as its sutures were first carried off the coast: the shores' flood
         * leaving an island no craton reaches unlabeled, an arc marking only where its own two full
         * labels touched on land, and every arc weighed and the point withheld where the nearest marks
         * nothing ([SutureField.shoreOf]'s `entersUnreachedLand`, [SutureMarking.FULL_KEYS],
         * [SutureReading.NEAREST_OF_ALL]). The same inputs as the build's, so every difference is the
         * laws'.
         */
        @Synchronized
        fun firstClosedOf(seed: Long): AssemblyView = firstClosed.getOrPut(seed) {
            val view = assemblyOf(seed)
            val sphere = view.sphere
            val shore = SutureField.shoreOf(sphere, view.supercontinent, view.cratons, view.cratonCount, view.blockOf, entersUnreachedLand = false)
            val field = SutureField.of(sphere, view.supercontinent, view.cratons, view.cratonCount, view.labelCount, view.blockOf, view.blockMargin, shore)
            val labels = IntArray(sphere.cellCount) {
                when {
                    !view.supercontinent[it] -> shore.label[it]
                    view.cratons.label[it] < 0 -> -1
                    else -> view.label[it]
                }
            }
            val reading = SutureReading.NEAREST_OF_ALL
            val marking = SutureMarking.FULL_KEYS
            readAs(view, shore, labels, field, reading, marking, field.measure(sphere, view.supercontinent, labels, reading, marking))
        }

        /** [view]'s inputs with [sutures] read by [reading] under [marking], [measured] being that reading. */
        fun readAs(
            view: AssemblyView, shore: CratonFlood?, labels: IntArray, sutures: SutureField, reading: SutureReading, marking: SutureMarking, measured: SutureDistances
        ): AssemblyView = AssemblyView(
            view.sphere, view.supercontinent, view.blockOf, view.blockMargin, view.cratons, shore, view.cratonCount, view.labelCount, labels,
            sutures, reading, marking, measured.nearestArc, measured.nearestArcKm, measured.distanceKm, measured.pair
        )

        /** The world the controls are run on: one of the night trace's three. */
        const val CONTROL_SEED = 1234L

        /** The world whose one supercontinent point no craton reaches, an island of it: guard C's control. */
        const val ORPHAN_CONTROL_SEED = 99L

        /**
         * The world the seams are run on: the one whose forearc wear behind island arcs the ledger
         * records for the first closed sutures, and its figures (docs/DESIGN_LEDGER.md, CA1b): the net
         * area to the four places that record gives, the area worn away, and its samples' number, a
         * sample standing for 6,400 km2.
         */
        const val SEAMS_SEED = 7L
        const val FIRST_CLOSED_SEED_7_NET = -0.1861
        const val NET_RECORDED_TOLERANCE = 0.00005
        const val FIRST_CLOSED_SEED_7_WORN_KM2 = 51_200.0

        /** A sample stands for 6,400.013 km2, so eight stand for 51,200.1: the record is of whole square kilometers. */
        const val AREA_RECORDED_TOLERANCE_KM2 = 1.0
        const val FIRST_CLOSED_SEED_7_WORN_SAMPLES = 8

        private val mayRead = HashMap<Long, DoubleArray>()

        /**
         * Each point's distance, km, to the nearest arc the build's own law lets it read, searched
         * over every arc with no bound from any reading, so that A2 decides who is eligible apart from
         * the reading it judges.
         */
        @Synchronized
        fun mayReadKmOf(seed: Long): DoubleArray = mayRead.getOrPut(seed) {
            val view = assemblyOf(seed)
            SutureGeometry.exhaustiveNearest(view, startFrom = null, accepts = view.sutures.acceptanceOf(view.reading, view.label, view.marking)).nearestKm
        }

        /**
         * The census's own arc bar, degrees: a third of a turn, where a fitted circle's center is
         * pinned by the arc itself (`Arcs.MINIMUM_COVERAGE_DEGREES` in `:cartography`'s geometry
         * guard). A level set about a vertex over more than that is a circle the census would draw.
         */
        const val ARC_BAR_DEGREES = 120.0

        /** The hairpins' finding, and its signature: every coastal vertex past the arc bar, by seed and place. */
        const val HAIRPIN_FINDING = "CA1b: the sutures' hairpins at a lone coastal point"
        const val HAIRPIN_SIGNATURE = "seed 99 (-18.42, -106.22) 175.9; seed 99 (11.36, 166.93) 146.2; seed 718106 (-40.08, 7.87) 172.4"

        /** The cratons' family's bit in a crossing's family mask ([com.cartogenesis.worldgen.pipeline.SutureCrossings]), the first. */
        const val CRATON_FAMILY_BIT = 1

        /** How many places a printout lists. */
        const val WHERE_LISTED = 8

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
