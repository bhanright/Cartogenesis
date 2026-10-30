package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.IceSheet
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The ice flows down its own surface on the ground (docs/DESIGN_LEDGER.md, TH1-3e3).
 *
 * [IceSheet.steepestDescent] takes the neighbor of the eight that the surface falls to fastest per
 * kilometer walked, so to first order it takes the one whose ground bearing lies nearest the
 * downhill bearing, at any latitude; past a pole its neighbors are the sphere's. On the sheet a
 * step east was the equator's width on every row, so near a pole the fall east to west read
 * `1 / cos(latitude)` too shallow and the ice turned toward the meridians.
 *
 * Three clauses, each read on surfaces whose downhill bearing is known at every cell: a disc of
 * ice drawn round at 75 degrees by the sheet's own machinery; planar ramps and round domes at the
 * equator, 60 and 75 degrees with the gradient at every fifteenth degree; and a summit beside each
 * pole.
 */
class IceFlowOnTheGroundTest {

    /**
     * A disc of ice 1,000 km in radius on the ground at 75 degrees north, its surface Vialov's
     * profile over its own margin's distance as the stage draws it on a flat bed, flows out from its
     * summit: at least [ROUND_DOME_OUTWARD_SHARE] of its cells outward, and the mean bearing off
     * radial under the worst a step can miss the downhill bearing by at 75 degrees, half the larger
     * gap between the eight neighbors' bearings, 37.7 degrees.
     *
     * Beside it, reported and not asserted: how many cells a rule that reads the downhill bearing
     * off the surface's gradient, central differences on the ground and then the lower neighbor
     * whose bearing lies nearest it, would send elsewhere.
     */
    @Test
    fun `a round dome of ice at 75 degrees flows out from its summit`() {
        val config = WorldGenConfig.forRows(0L, GRID_ROWS)
        val frame = GroundFrame.of(config)
        val centerRow = ((90.0 - DOME_LATITUDE_DEGREES) / 180.0 * frame.cellsDown).toInt()
        val center = centerRow * frame.cellsAcross + frame.cellsAcross / 3
        val frozen = BooleanArray(frame.cellCount) { frame.distanceKm(center, it) <= DOME_RADIUS_KM }
        val metresPerFieldUnit = config.scale.highestLandMetres
        val bed = FloatArray(frame.cellCount)
        val thickness = vialovOverItsMargin(config, frozen, bed)
        val receivers = IceSheet.flowReceivers(frame, bed, thickness, frozen, metresPerFieldUnit)
        val surface = FloatArray(frame.cellCount) { bed[it] + thickness[it] / metresPerFieldUnit }
        var summit = -1
        for (cell in 0 until frame.cellCount) if (frozen[cell] && (summit < 0 || surface[cell] > surface[summit])) summit = cell

        var read = 0
        var outward = 0
        var offRadialSum = 0.0
        var gradientRuleDiffers = 0
        var gradientRuleRead = 0
        var gradientRuleOffRadialSum = 0.0
        for (cell in 0 until frame.cellCount) {
            if (!frozen[cell] || cell == summit || receivers[cell] < 0) continue
            read++
            val radial = frame.initialBearingDegrees(cell, summit) + HALF_TURN_DEGREES
            val offRadial = gapDegrees(frame.initialBearingDegrees(cell, receivers[cell]), radial)
            offRadialSum += offRadial
            if (offRadial < QUARTER_TURN_DEGREES) outward++
            val byGradient = gradientRuleReceiver(frame, surface, cell) ?: continue
            gradientRuleRead++
            gradientRuleOffRadialSum += gapDegrees(frame.initialBearingDegrees(cell, byGradient), radial)
            if (byGradient != receivers[cell]) gradientRuleDiffers++
        }
        val outwardShare = outward.toDouble() / read
        val meanOffRadial = offRadialSum / read
        val bound = worstBearingMissDegrees(DOME_LATITUDE_DEGREES)
        println(
            ("ICE FLOW round dome at %.0f N, %.0f km on %d rows: %d cells, %.1f%% outward at a mean %.1f degrees off radial" +
                " against the %.1f the bearings bound; the gradient's rule sends %d of %d elsewhere, %.2f%%, at a mean %.1f degrees off radial").format(
                Locale.ROOT, DOME_LATITUDE_DEGREES, DOME_RADIUS_KM, GRID_ROWS, read, outwardShare * 100, meanOffRadial, bound,
                gradientRuleDiffers, gradientRuleRead, 100.0 * gradientRuleDiffers / gradientRuleRead.coerceAtLeast(1),
                gradientRuleOffRadialSum / gradientRuleRead.coerceAtLeast(1)
            )
        )
        assertTrue(outwardShare >= ROUND_DOME_OUTWARD_SHARE, "only %.1f%% of a round dome's ice flows outward".format(Locale.ROOT, outwardShare * 100))
        assertTrue(meanOffRadial <= bound, "a round dome's ice flows %.1f degrees off radial, over the %.1f a step can miss by".format(Locale.ROOT, meanOffRadial, bound))
    }

    /**
     * On a planar ramp and on a round dome at the equator, 60 and 75 degrees, the receiver is the
     * neighbor whose ground bearing lies nearest the downhill bearing, and the misses lean neither
     * toward the short steps east and west nor away from them.
     *
     * The ramp's slope is the same everywhere, so per unit of ground walked every neighbor's fall is
     * `g cos(theta - theta_i)` exactly, and the nearest bearing is taken on every cell but those
     * whose downhill bearing lies within a float's rounding of the line halfway between two
     * neighbors' bearings: at least [RAMP_NEAREST_SHARE] of every ramp. On a dome the next term,
     * `-s/2 u.H.u`, takes a little from the longer steps, about a percent of the slope on a Vialov
     * flank on the application's grid, so at least [DOME_NEAREST_SHARE] of the dome's cells, leaving
     * out those within one step of the summit, where the slope is nothing and the curvature
     * everything; each bearing's share is printed. Read on the application's grid, 1,024 rows,
     * because the term grows with the step: on 512 rows it is two percent, and the bearings whose
     * band holds the line between two neighbors miss on six or seven percent of their cells even at
     * the equator, where the cells are square and the sheet's rule was already the ground's.
     *
     * The lean: a step's bearing from the nearest meridian less the downhill bearing's, averaged over
     * every cell of every surface at one latitude, is positive where the rule favors east and west
     * and negative where it shuns them. Taking the nearest bearing leans by nothing on an even
     * spread of bearings, whatever the gaps, so the bar is a degree, [LEAN_DEGREES]. Read on the
     * sheet's steps the lean at 75 degrees is the cosine's: the fall east read a quarter of what it
     * is.
     *
     * Reported beside it, the finite steps' own bound: half the larger gap between the bearings the
     * eight neighbors' great circles set out on, against the linear `atan2(1, cos phi)` the class
     * states, at the latitudes read and on the rows nearest each pole.
     */
    @Test
    fun `the ice takes the neighbor nearest its downhill bearing on the ground`() {
        val config = WorldGenConfig.forRows(0L, BEARING_GRID_ROWS)
        val frame = GroundFrame.of(config)
        val failures = ArrayList<String>()
        for (latitude in FIXTURE_LATITUDES_DEGREES) {
            val centerRow = ((90.0 - latitude) / 180.0 * frame.cellsDown).toInt().coerceAtMost(frame.cellsDown / 2 - 1)
            val center = centerRow * frame.cellsAcross + frame.cellsAcross / 3
            val patch = patchAround(frame, center)
            val read = readCells(frame, patch)
            var leanSum = 0.0
            var leanCells = 0
            val rampShares = ArrayList<Double>()
            for (step in 0 until BEARINGS_READ) {
                val downhill = step * BEARING_STEP_DEGREES
                val surface = rampSurface(frame, center, downhill, read)
                var nearest = 0
                var cells = 0
                for (cell in patch) {
                    val receiver = IceSheet.steepestDescent(frame, cell, surface)
                    val truth = rampDownhillBearing(frame, center, downhill, cell)
                    cells++
                    if (receiver == nearestNeighborTo(frame, cell, truth)) nearest++
                    if (receiver >= 0) { leanSum += lean(frame.initialBearingDegrees(cell, receiver), truth); leanCells++ }
                }
                val share = nearest.toDouble() / cells
                rampShares += share
                if (share < RAMP_NEAREST_SHARE) failures += "a ramp at %.0f degrees falling to %.0f takes the nearest bearing on %.1f%% of its cells".format(Locale.ROOT, latitude, downhill, share * 100)
            }
            val dome = domeSurface(frame, center, read)
            var domeCells = 0
            var domeNearest = 0
            val bySector = IntArray(BEARINGS_READ)
            val nearestBySector = IntArray(BEARINGS_READ)
            for (cell in patch) {
                if (cell == center || frame.distanceKm(cell, center) <= SUMMIT_STEP_KM_SHARE * frame.cellHeightKm) continue
                val receiver = IceSheet.steepestDescent(frame, cell, dome)
                val truth = frame.initialBearingDegrees(cell, center) + HALF_TURN_DEGREES
                val sector = Math.floorMod((truth / BEARING_STEP_DEGREES + 0.5).toInt(), BEARINGS_READ)
                bySector[sector]++
                domeCells++
                if (receiver == nearestNeighborTo(frame, cell, truth)) { nearestBySector[sector]++; domeNearest++ }
                if (receiver >= 0) { leanSum += lean(frame.initialBearingDegrees(cell, receiver), truth); leanCells++ }
            }
            val domeShares = bySector.indices.filter { bySector[it] > 0 }.map { nearestBySector[it].toDouble() / bySector[it] }
            val domeShare = domeNearest.toDouble() / domeCells
            if (domeShare < DOME_NEAREST_SHARE) failures += "a dome at %.0f degrees takes the nearest bearing on %.1f%% of its cells".format(Locale.ROOT, latitude, domeShare * 100)
            val meanLean = leanSum / leanCells
            println(
                ("ICE FLOW at %.0f degrees, %d cells a surface: the ramps take the nearest bearing on %.2f%% to %.2f%% of their cells," +
                    " the dome on %.2f%% of its cells, %.2f%% to %.2f%% by its bearings; the steps lean %+.3f degrees toward east and west;" +
                    " the bearings' bound %.1f degrees linear, %.1f finite").format(
                    Locale.ROOT, latitude, patch.size, rampShares.min() * 100, rampShares.max() * 100, domeShare * 100, domeShares.min() * 100,
                    domeShares.max() * 100, meanLean, worstBearingMissDegrees(latitude), finiteBearingMissDegrees(frame, centerRow)
                )
            )
            if (abs(meanLean) > LEAN_DEGREES) failures += "at %.0f degrees the steps lean %+.2f degrees toward east and west".format(Locale.ROOT, latitude, meanLean)
        }
        for (row in listOf(0, 1, 2)) {
            val latitude = 90.0 - (row + 0.5) * 180.0 / frame.cellsDown
            println(
                "ICE FLOW the bearings' bound on row %d, %.2f degrees: %.1f linear, %.1f finite".format(
                    Locale.ROOT, row, latitude, worstBearingMissDegrees(latitude), finiteBearingMissDegrees(frame, row)
                )
            )
        }
        assertTrue(failures.isEmpty(), failures.joinToString("; "))
    }

    /**
     * A summit a row or two off a pole sends its ice across the pole: the cell between it and the
     * pole on its own meridian flows to the cell on the same row half a turn round, on the meridian
     * that continues its own, at both poles.
     *
     * On a coarse grid, 128 rows, because the three cells across the pole lie within a column's
     * angle of one another, and the fall per kilometer toward them differs by a sixteenth of that
     * angle's square: a part in fifty thousand here, against a float's rounding of a part in ten
     * million, so the answer is the geometry's and not the rounding's.
     */
    @Test
    fun `a summit beside the pole sends its ice across it`() {
        val config = WorldGenConfig.forRows(0L, POLAR_GRID_ROWS)
        val frame = GroundFrame.of(config)
        val column = frame.cellsAcross / 3
        for (rowsOff in 1..2) for (northern in listOf(true, false)) {
            val summitRow = if (northern) rowsOff else frame.cellsDown - 1 - rowsOff
            val summit = summitRow * frame.cellsAcross + column
            val surface = domeSurface(frame, summit, (0 until frame.cellCount).toList())
            val poleRow = if (northern) 0 else frame.cellsDown - 1
            val besideThePole = poleRow * frame.cellsAcross + column
            val acrossThePole = frame.cellAt(column, poleRow, 0, if (northern) -1 else 1)
            val receiver = IceSheet.steepestDescent(frame, besideThePole, surface)
            println(
                "ICE FLOW summit %d rows off the %s pole at column %d: (%d,%d) flows to (%d,%d), across the pole is (%d,%d)".format(
                    Locale.ROOT, rowsOff, if (northern) "north" else "south", column, column, poleRow,
                    frame.columnOf(receiver.coerceAtLeast(0)), frame.rowOf(receiver.coerceAtLeast(0)),
                    frame.columnOf(acrossThePole), frame.rowOf(acrossThePole)
                )
            )
            assertEquals(acrossThePole, receiver, "the ice beside the ${if (northern) "north" else "south"} pole does not cross it")
        }
    }

    /**
     * The thickness of a sheet drawn over [frozen] on a flat [bed] as the glaciation stage draws
     * one: the margin, its distance, one Vialov dome for the body under Antarctica's snow, and the
     * profile over the margin it rises from.
     */
    private fun vialovOverItsMargin(config: WorldGenConfig, frozen: BooleanArray, bed: FloatArray): FloatArray {
        val margin = IceSheet.marginCells(config, frozen)
        val nearest = IceSheet.nearestMarginKm(config, frozen, margin)
        val divideKm = nearest.max()
        val domeMetres = IceSheet.domeMetres(
            divideKm, IceSheet.EARTH_SHEET_ACCUMULATION_MM, DOME_SURFACE_C,
            config.climate.lapseRateCPerKm, config.isostasy.iceDensity, config.isostasy.gravity
        )
        val domes = FloatArray(frozen.size) { if (margin[it]) domeMetres else 0f }
        val divides = FloatArray(frozen.size) { if (margin[it]) divideKm else 0f }
        val cellSpanKm = kotlin.math.sqrt(config.squareKilometresPerCell).toFloat()
        val metresPerFieldUnit = config.scale.highestLandMetres
        val drawn = IceSheet.marginDistanceKm(config, frozen, margin, bed, metresPerFieldUnit, domes, divides, cellSpanKm, nearest)
        return IceSheet.profile(drawn, bed, frozen, domes, divides, metresPerFieldUnit, cellSpanKm)
    }

    /** A cell's center as a unit vector: x toward longitude 0 on the equator, z toward the north pole. */
    private fun unitVector(frame: GroundFrame, cell: Int): DoubleArray {
        val longitude = 2.0 * PI * frame.columnOf(cell) / frame.cellsAcross
        val row = frame.rowOf(cell)
        return doubleArrayOf(frame.cosLatitude[row] * cos(longitude), frame.cosLatitude[row] * sin(longitude), frame.sinLatitude[row])
    }

    /** The unit east and north at a cell's center. */
    private fun eastAndNorth(frame: GroundFrame, cell: Int): Pair<DoubleArray, DoubleArray> {
        val longitude = 2.0 * PI * frame.columnOf(cell) / frame.cellsAcross
        val row = frame.rowOf(cell)
        val east = doubleArrayOf(-sin(longitude), cos(longitude), 0.0)
        val north = doubleArrayOf(-frame.sinLatitude[row] * cos(longitude), -frame.sinLatitude[row] * sin(longitude), frame.cosLatitude[row])
        return east to north
    }

    private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

    /** The unit vector at [center] pointing down a ramp that falls toward [downhillDegrees]. */
    private fun downhillAt(frame: GroundFrame, center: Int, downhillDegrees: Double): DoubleArray {
        val (east, north) = eastAndNorth(frame, center)
        val radians = Math.toRadians(downhillDegrees)
        return DoubleArray(3) { sin(radians) * east[it] + cos(radians) * north[it] }
    }

    /** The cells within [PATCH_RADIUS_KM] of [center] on the ground, found row by row near it. */
    private fun patchAround(frame: GroundFrame, center: Int): List<Int> {
        val rowsOut = kotlin.math.ceil(PATCH_RADIUS_KM / frame.cellHeightKm).toInt() + 1
        val cells = ArrayList<Int>()
        val centerRow = frame.rowOf(center)
        for (row in (centerRow - rowsOut).coerceAtLeast(0)..(centerRow + rowsOut).coerceAtMost(frame.cellsDown - 1)) {
            for (column in 0 until frame.cellsAcross) {
                val cell = row * frame.cellsAcross + column
                if (frame.distanceKm(center, cell) <= PATCH_RADIUS_KM) cells += cell
            }
        }
        return cells
    }

    /** [patch] and every neighbor of it: the cells a step from the patch reads a surface at. */
    private fun readCells(frame: GroundFrame, patch: List<Int>): List<Int> {
        val read = LinkedHashSet<Int>()
        for (cell in patch) {
            for (rowStep in -1..1) for (columnStep in -1..1) {
                val neighbor = frame.cellAt(frame.columnOf(cell), frame.rowOf(cell), columnStep, rowStep)
                if (neighbor >= 0) read += neighbor
            }
        }
        return read.toList()
    }

    /**
     * A planar ramp on the sphere: a height falling [RAMP_SLOPE_M_PER_KM] along a fixed direction in
     * space, the linear function whose gradient at [center] is that slope toward
     * [downhillDegrees], on the cells [read]. Its second derivatives on the sphere are its height
     * over the radius squared, nothing at the scale of a step, so it is a plane wherever a step
     * reads it.
     */
    private fun rampSurface(frame: GroundFrame, center: Int, downhillDegrees: Double, read: List<Int>): FloatArray {
        val down = downhillAt(frame, center, downhillDegrees)
        val surface = FloatArray(frame.cellCount)
        for (cell in read) surface[cell] = (-RAMP_SLOPE_M_PER_KM * frame.radiusKm * dot(unitVector(frame, cell), down)).toFloat()
        return surface
    }

    /** The ramp's downhill bearing at [cell]: its fixed direction in space read in the cell's east and north. */
    private fun rampDownhillBearing(frame: GroundFrame, center: Int, downhillDegrees: Double, cell: Int): Double {
        val down = downhillAt(frame, center, downhillDegrees)
        val (east, north) = eastAndNorth(frame, cell)
        return Math.toDegrees(atan2(dot(down, east), dot(down, north)))
    }

    /** Vialov's dome over the great circle's distance from [summit], on the cells [read]: [DOME_METRES] high, [DOME_HALF_WIDTH_KM] to its margin. */
    private fun domeSurface(frame: GroundFrame, summit: Int, read: List<Int>): FloatArray {
        val surface = FloatArray(frame.cellCount)
        for (cell in read) {
            val share = (frame.distanceKm(cell, summit) / DOME_HALF_WIDTH_KM).coerceAtMost(1.0)
            surface[cell] = (DOME_METRES * (1.0 - share.pow(4.0 / 3.0)).coerceAtLeast(0.0).pow(3.0 / 8.0)).toFloat()
        }
        return surface
    }

    /** The neighbor of [cell] whose great circle sets out nearest [bearingDegrees]. */
    private fun nearestNeighborTo(frame: GroundFrame, cell: Int, bearingDegrees: Double): Int {
        var nearest = -1
        var nearestGap = Double.MAX_VALUE
        val column = frame.columnOf(cell)
        val row = frame.rowOf(cell)
        for (rowStep in -1..1) for (columnStep in -1..1) {
            if (rowStep == 0 && columnStep == 0) continue
            val neighbor = frame.cellAt(column, row, columnStep, rowStep)
            if (neighbor < 0) continue
            val gap = gapDegrees(frame.initialBearingDegrees(cell, neighbor), bearingDegrees)
            if (gap < nearestGap) { nearestGap = gap; nearest = neighbor }
        }
        return nearest
    }

    /**
     * The lower neighbor nearest the downhill bearing that central differences of [surface] on the
     * ground give, or null where the cell has no lower neighbor or no gradient.
     */
    private fun gradientRuleReceiver(frame: GroundFrame, surface: FloatArray, cell: Int): Int? {
        val column = frame.columnOf(cell)
        val row = frame.rowOf(cell)
        val east = surface[frame.cellAt(column, row, 1, 0)] - surface[frame.cellAt(column, row, -1, 0)]
        val north = surface[frame.northOf(cell)] - surface[frame.southOf(cell)]
        val eastSlope = east / (2.0 * frame.eastWestStepKm[row])
        val northSlope = north / (2.0 * frame.cellHeightKm)
        if (eastSlope == 0.0 && northSlope == 0.0) return null
        val downhill = Math.toDegrees(atan2(-eastSlope, -northSlope))
        var nearest: Int? = null
        var nearestGap = Double.MAX_VALUE
        for (rowStep in -1..1) for (columnStep in -1..1) {
            if (rowStep == 0 && columnStep == 0) continue
            val neighbor = frame.cellAt(column, row, columnStep, rowStep)
            if (neighbor < 0 || surface[neighbor] >= surface[cell]) continue
            val gap = gapDegrees(frame.initialBearingDegrees(cell, neighbor), downhill)
            if (gap < nearestGap) { nearestGap = gap; nearest = neighbor }
        }
        return nearest
    }

    /** How much nearer east or west a step's bearing lies than the downhill bearing, in degrees. */
    private fun lean(stepDegrees: Double, downhillDegrees: Double): Double =
        offTheMeridianDegrees(stepDegrees) - offTheMeridianDegrees(downhillDegrees)

    /** A bearing's angle from the nearer of north and south, 0 to 90 degrees. */
    private fun offTheMeridianDegrees(bearingDegrees: Double): Double = Math.toDegrees(acos(abs(cos(Math.toRadians(bearingDegrees)))))

    /** The angle between two bearings, the short way round: 0 to 180 degrees. */
    private fun gapDegrees(first: Double, second: Double): Double {
        var gap = abs(first - second) % (2 * HALF_TURN_DEGREES)
        if (gap > HALF_TURN_DEGREES) gap = 2 * HALF_TURN_DEGREES - gap
        return gap
    }

    /**
     * The worst a step can miss the downhill bearing by at [latitudeDegrees], on the plane tangent
     * there: half the larger gap between a diagonal's bearing, `atan2(1, cos phi)` from east, and its
     * neighbors east and north. A step east is `cos phi` of a step north on the ground, since a
     * world's grid is twice as many columns as rows.
     */
    private fun worstBearingMissDegrees(latitudeDegrees: Double): Double {
        val diagonalFromEast = Math.toDegrees(atan2(1.0, cos(Math.toRadians(latitudeDegrees))))
        return maxOf(diagonalFromEast, QUARTER_TURN_DEGREES - diagonalFromEast) / 2
    }

    /** The same bound off the finite steps: half the largest gap between the eight neighbors' great-circle bearings on [row]. */
    private fun finiteBearingMissDegrees(frame: GroundFrame, row: Int): Double {
        val cell = row * frame.cellsAcross + frame.cellsAcross / 3
        val bearings = ArrayList<Double>()
        for (rowStep in -1..1) for (columnStep in -1..1) {
            if (rowStep == 0 && columnStep == 0) continue
            val neighbor = frame.cellAt(frame.columnOf(cell), row, columnStep, rowStep)
            if (neighbor >= 0) bearings += Math.floorMod(Math.round(frame.initialBearingDegrees(cell, neighbor) * 1e6), 360_000_000L) / 1e6
        }
        val sorted = bearings.sorted()
        var widest = 0.0
        for (index in sorted.indices) {
            val next = if (index + 1 < sorted.size) sorted[index + 1] else sorted[0] + 2 * HALF_TURN_DEGREES
            widest = maxOf(widest, next - sorted[index])
        }
        return widest / 2
    }

    private companion object {
        /** The application's grid's half, as `IceDomeOnTheGroundTest` reads its dome on. */
        const val GRID_ROWS = 512

        /** The application's grid, where a step is the curvature's term's percent of a Vialov flank. */
        const val BEARING_GRID_ROWS = 1024

        /** A grid coarse enough that the pole's three cells across are told apart by more than a float rounds. */
        const val POLAR_GRID_ROWS = 128

        /** The round dome: at 75 degrees north, a sheet the size of Greenland's, under a polar plateau's surface. */
        const val DOME_LATITUDE_DEGREES = 75.0
        const val DOME_RADIUS_KM = 1_000.0
        const val DOME_SURFACE_C = -30f

        /**
         * How much of a round dome's ice must flow outward: 95%. A dome drawn round flows outward
         * everywhere but where its flat summit's surface is the raster's rounding, a few cells of
         * thousands, and where its margin's cells step, the envelope's creases; an indifferent
         * bearing sends half.
         */
        const val ROUND_DOME_OUTWARD_SHARE = 0.95

        /** The latitudes the ramps and domes are read at: the equator, where the cells are square, and two toward the pole. */
        val FIXTURE_LATITUDES_DEGREES = listOf(0.0, 60.0, 75.0)

        /** The downhill bearings read: every fifteenth degree, 24 in all. */
        const val BEARINGS_READ = 24
        const val BEARING_STEP_DEGREES = 15.0

        /** The patch each surface is read on: the cells within 600 km of its center on the ground. */
        const val PATCH_RADIUS_KM = 600.0

        /** A ramp falling two meters a kilometer, a sheet's flank's slope. */
        const val RAMP_SLOPE_M_PER_KM = 2.0

        /** The dome the bearings are read on: Vialov's, 3,000 m high and 1,500 km to its margin, wider than the patch. */
        const val DOME_METRES = 3_000.0
        const val DOME_HALF_WIDTH_KM = 1_500.0

        /** Within this many rows' height of a summit a cell is one step from it, and left out. */
        const val SUMMIT_STEP_KM_SHARE = 1.5

        /**
         * The share of a ramp's cells that take the nearest bearing: 99%. A ramp's fall per kilometer
         * toward each neighbor is exactly the cosine of the bearings' gap times its slope, so a miss
         * is a cell whose downhill bearing lies within a float's rounding, about a part in a million
         * of the slope, or the chord's dip, a part in a thousand of a step's angle, of the line
         * halfway between two neighbors' bearings: under a tenth of a percent of an even spread.
         */
        const val RAMP_NEAREST_SHARE = 0.99

        /**
         * The share of a dome's cells that take the nearest bearing: 95%. The curvature's term takes
         * about a percent of the slope from the longer steps on a Vialov flank, which moves the line
         * between two neighbors' bearings by about as many hundredths of a radian, a degree or so, so
         * a cell misses where its downhill bearing lies within that of one of the eight lines, a few
         * percent of an even spread.
         */
        const val DOME_NEAREST_SHARE = 0.95

        /** The lean toward or away from east and west the steps may show, averaged: a degree. */
        const val LEAN_DEGREES = 1.0

        /** A quarter and a half of a turn, in degrees. */
        const val QUARTER_TURN_DEGREES = 90.0
        const val HALF_TURN_DEGREES = 180.0
    }
}
