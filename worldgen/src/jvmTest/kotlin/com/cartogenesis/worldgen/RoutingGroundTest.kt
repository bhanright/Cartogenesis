package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.RowSteps
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.FlatRouting
import com.cartogenesis.worldgen.pipeline.FlowRouting
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Water runs down the ground's own slope, on this map's rectangular cells.
 *
 * A step north or south is half as long on the ground as a step east or west, so a router that
 * weighs every orthogonal step alike reads a north-south slope at half its gradient and sends
 * water toward the rows: on a plane falling at 45 degrees on the ground it routed at 14 (Audit III's
 * B-D2 and the X1d row in `docs/TODO.md`). Two operators carry that ruler, and each
 * is read here on ground built so the right answer is known: the facet rule on planes at a dozen
 * bearings, and the potential across a raised flat on a flat round on the ground.
 *
 * Those are read on a flat sheet, each row the equator's ([RowSteps.sheet]), which is where their
 * shares and their planes are the geometry's. On the sphere a row's step east is the cosine of its
 * latitude, so the same two are read again on a world's own grid with each row's steps
 * ([WorldGenConfig.routingSteps], docs/CONVENTIONS.md, rule 14): water on the sphere runs toward
 * its low point at every latitude, and a flat round on the ground at 80 degrees lays a potential
 * round on the ground. Each is shown failing on the sheet's steps, which is how every row was routed
 * before (docs/DESIGN_LEDGER.md, R1 row steps).
 */
class RoutingGroundTest {

    private val config = WorldGenConfig(seed = 7L, width = SIDE, height = SIDE)

    /**
     * On a plane, the mean step the router takes points down the plane, on the ground, at every
     * bearing: along an axis, on the ground's diagonals, on the grid's own diagonal and between.
     * On cells half as tall as they are wide and on square ones, [PLANE_ASPECTS].
     */
    @Test
    fun `water on a plane runs down it at every bearing`() {
        val worstByAspect = PLANE_ASPECTS.map { rowScale -> rowScale to worstPlaneError(rowScale) }
        worstByAspect.forEach { (rowScale, worst) ->
            assertTrue(
                abs(worst.value) <= BEARING_TOLERANCE_DEGREES,
                "on cells $rowScale as tall as wide, a plane falling at ${worst.key} degrees on the ground is " +
                    "routed ${"%.1f".format(worst.value)} degrees off it"
            )
        }
    }

    /** The worst of the planes' routed bearings against their own, on cells [rowScale] as tall as wide. */
    private fun worstPlaneError(rowScale: Double): Map.Entry<Double, Double> {
        val errors = PLANE_BEARINGS_DEGREES.associateWith { degrees ->
            val fall = degrees * PI / 180.0
            val plane = FloatField.of(SIDE, SIDE) { column, row ->
                // Falling toward `fall`, measured from east toward south, per cell width of ground.
                (0.5 - PLANE_FALL_PER_CELL_WIDTH * (column * cos(fall) + row * rowScale * sin(fall))).toFloat()
            }
            val receiver = FlowRouting.flowDirections(
                SIDE, SIDE, BooleanArray(SIDE * SIDE) { true }, plane, plane, config.seed, RowSteps.sheet(rowScale, SIDE), RAIN_PERIOD_CELLS,
                byFacet = true, overPotential = false
            )
            var eastCellWidths = 0.0
            var southCellWidths = 0.0
            for (row in MARGIN until SIDE - MARGIN) {
                for (column in MARGIN until SIDE - MARGIN) {
                    val target = receiver[row * SIDE + column]
                    if (target < 0) continue
                    eastCellWidths += (target % SIDE) - column
                    southCellWidths += ((target / SIDE) - row) * rowScale
                }
            }
            val routed = atan2(southCellWidths, eastCellWidths) * 180.0 / PI
            var error = routed - degrees
            while (error > 180.0) error -= 360.0
            while (error < -180.0) error += 360.0
            println(
                "ROUTING cells %.1f as tall as wide, plane falling at %6.1f degrees on the ground: routed at %6.1f"
                    .format(rowScale, degrees, routed)
            )
            error
        }
        return errors.maxBy { abs(it.value) }
    }

    /**
     * On planes at every bearing the facet rule takes a column, a row or a diagonal as often as its
     * own geometry says, and the mean of what it takes points down the plane.
     *
     * The rule's expectation, worked here from the facet's geometry and not from the router: a plane
     * descending at bearing `theta` lies in the facet between the cardinal and the diagonal that
     * flank `theta`, and the descent crosses that facet's far edge, which runs square to the leg out
     * to the cardinal, a share `tan(alpha) * leg / edge` of the way from the cardinal to the
     * diagonal, `alpha` being its angle off the leg. The draw takes the diagonal with that share.
     * Averaged over [SHARE_BEARINGS] bearings on this map's cells, half as tall as wide, that is
     * 44.87% down a column, 15.31% along a row and 39.82% on a diagonal. The nearest of the eight
     * bearings would give 35.2, 14.8 and 50.0: the rule is not that, and the column's share over
     * it is the rule's, not a defect. On square cells the same geometry gives 27.94% each way along
     * the two axes and `(2/pi) ln 2`, 44.13%, on a diagonal, and the case is read on both shapes.
     *
     * Read on production's [FlowRouting.flowDirections] over [SHARE_SEEDS], interior cells only.
     * Each share is held to four of its standard errors, from the draws, which are the only thing
     * random here. A cell's draw is the same at every bearing of one seed, so the independent
     * samples are the cells and not the cells times the bearings: the error is taken from the
     * spread, across cells, of the share of the bearings each cell took each way. The mean step's
     * bearing is held on each plane to [WORST_PLANE_SIGMAS] of its own standard errors, the
     * bound for the worst of the 1,080 planes.
     */
    @Test
    fun `the facet rule takes each bearing as often as its geometry says`() {
        val complaints = PLANE_ASPECTS.flatMap { shareComplaints(it) }
        assertTrue(complaints.isEmpty(), "the router's step shares are not its geometry's: $complaints")
    }

    /** What the share case finds wrong on cells [rowScale] as tall as they are wide, one line a miss. */
    private fun shareComplaints(rowScale: Double): List<String> {
        var cellsRead = 0L
        val taken = DoubleArray(3)
        val expected = DoubleArray(3)
        // Per seed and cell, how many of the bearings went each way, and what the geometry expected.
        val perCell = Array(SHARE_SEEDS.size) { Array(3) { DoubleArray(SHARE_SIDE * SHARE_SIDE) } }
        var worstBearingSigmas = 0.0
        var worstBearingDegrees = 0.0
        var worstAt = 0.0
        for ((seedIndex, seed) in SHARE_SEEDS.withIndex()) {
            for (index in 0 until SHARE_BEARINGS) {
                val degrees = (index + 0.5) * 360.0 / SHARE_BEARINGS
                val fall = degrees * PI / 180.0
                val plane = FloatField.of(SHARE_SIDE, SHARE_SIDE) { column, row ->
                    (0.5 - PLANE_FALL_PER_CELL_WIDTH * (column * cos(fall) + row * rowScale * sin(fall))).toFloat()
                }
                val receiver = FlowRouting.flowDirections(
                    SHARE_SIDE, SHARE_SIDE, BooleanArray(SHARE_SIDE * SHARE_SIDE) { true }, plane, plane, seed, RowSteps.sheet(rowScale, SHARE_SIDE),
                    RAIN_PERIOD_CELLS
                )
                val (share, diagonalIsColumnwise) = facetShare(fall, rowScale)
                var east = 0.0
                var south = 0.0
                var eastSquares = 0.0
                var southSquares = 0.0
                var crossSquares = 0.0
                var n = 0
                for (row in MARGIN until SHARE_SIDE - MARGIN) {
                    for (column in MARGIN until SHARE_SIDE - MARGIN) {
                        val target = receiver[row * SHARE_SIDE + column]
                        if (target < 0) continue
                        val dc = (target % SHARE_SIDE) - column
                        val dr = (target / SHARE_SIDE) - row
                        val way = if (dc == 0) 0 else if (dr == 0) 1 else 2
                        taken[way] += 1.0
                        val cell = row * SHARE_SIDE + column
                        perCell[seedIndex][way][cell] += 1.0
                        perCell[seedIndex][2][cell] -= share
                        perCell[seedIndex][if (diagonalIsColumnwise) 0 else 1][cell] -= 1 - share
                        val x = dc.toDouble()
                        val y = dr * rowScale
                        east += x; south += y
                        eastSquares += x * x; southSquares += y * y; crossSquares += x * y
                        n++
                    }
                }
                cellsRead += n
                // Each cell takes the diagonal with probability `share`, else the cardinal.
                expected[2] += n * share
                if (diagonalIsColumnwise) expected[0] += n * (1 - share) else expected[1] += n * (1 - share)
                // The mean step's bearing, and its standard error across the plane's draws.
                val meanX = east / n
                val meanY = south / n
                var error = atan2(meanY, meanX) * 180.0 / PI - degrees
                while (error > 180.0) error -= 360.0
                while (error < -180.0) error += 360.0
                val across = -sin(fall) to cos(fall)
                val acrossVariance = (across.first * across.first * (eastSquares / n - meanX * meanX) +
                    across.second * across.second * (southSquares / n - meanY * meanY) +
                    2 * across.first * across.second * (crossSquares / n - meanX * meanY))
                val sigmaDegrees = sqrt(acrossVariance.coerceAtLeast(0.0) / n) / sqrt(meanX * meanX + meanY * meanY) * 180.0 / PI
                val sigmas = if (sigmaDegrees > 0.0) abs(error) / sigmaDegrees else if (abs(error) < 1e-9) 0.0 else Double.POSITIVE_INFINITY
                if (sigmas > worstBearingSigmas) { worstBearingSigmas = sigmas; worstBearingDegrees = error; worstAt = degrees }
            }
        }
        val names = listOf("down a column", "along a row", "on a diagonal")
        val complaints = ArrayList<String>()
        for (k in 0 until 3) {
            // The per-cell departures from the geometry, summed over bearings: their spread across
            // the cells is the error of the total.
            var sumSquares = 0.0
            for (seedCells in perCell) for (row in MARGIN until SHARE_SIDE - MARGIN) for (column in MARGIN until SHARE_SIDE - MARGIN) {
                val departure = seedCells[k][row * SHARE_SIDE + column]
                sumSquares += departure * departure
            }
            val sigma = sqrt(sumSquares)
            println(
                "ROUTING cells %.1f as tall as wide, shares %s: %.3f%% taken, %.3f%% the rule's geometry, %.2f standard errors apart"
                    .format(rowScale, names[k], 100.0 * taken[k] / cellsRead, 100.0 * expected[k] / cellsRead, abs(taken[k] - expected[k]) / sigma)
            )
            if (abs(taken[k] - expected[k]) > SHARE_SIGMAS * sigma) {
                complaints += "cells %.1f as tall as wide: %s %.3f%% against %.3f%%".format(rowScale, names[k], 100.0 * taken[k] / cellsRead, 100.0 * expected[k] / cellsRead)
            }
        }
        println(
            "ROUTING cells %.1f as tall as wide, the worst plane's mean step: %.3f degrees off at %.1f, %.2f standard errors"
                .format(rowScale, worstBearingDegrees, worstAt, worstBearingSigmas)
        )
        if (worstBearingSigmas > WORST_PLANE_SIGMAS) {
            complaints += "cells $rowScale as tall as wide: the mean step on the plane at $worstAt degrees points " +
                "$worstBearingDegrees degrees off it, $worstBearingSigmas standard errors"
        }
        return complaints
    }

    /**
     * The share of a plane's steps the facet rule sends to the diagonal, for a plane descending at
     * [fall] (from east toward south, on the ground), and whether that facet's cardinal is a column
     * step. The facet is the one the descent lies in; see the case above.
     */
    private fun facetShare(fall: Double, rowScale: Double): Pair<Double, Boolean> {
        val x = cos(fall)
        val y = sin(fall)
        // The bearing of the diagonal's step on the ground, off the east-west axis.
        val diagonalOffRow = atan2(rowScale, 1.0)
        val offRow = atan2(abs(y), abs(x))
        return if (offRow <= diagonalOffRow) {
            // Between the row step (a cell width) and the diagonal: the far edge is a row's height.
            (1.0 * kotlin.math.tan(offRow) / rowScale) to false
        } else {
            // Between the column step (a row's height) and the diagonal: the far edge a cell width.
            (rowScale * kotlin.math.tan(PI / 2 - offRow) / 1.0) to true
        }
    }

    /**
     * Across a raised flat, the potential the water follows rises as fast north-south as east-west
     * from the flat's one outlet: its level lines are round on the ground, on cells of every shape.
     *
     * A flat round on the ground, raised one flat-gradient step over a basin floor, with its outlet
     * a single lower cell at its centre and a rim far above it all round. At the same distance on
     * the ground from the outlet, the mean potential in the north-south quarters and in the
     * east-west ones must agree. Read on the cells this map has, half as tall as they are wide, and
     * on the others a grid may have: every width and height is a power of two, so a cell is
     * `2^k` as tall as it is wide for some whole `k` (512 by 128 gives 2, 512 by 1024 a quarter).
     */
    @Test
    fun `the potential across a flat is round on the ground`() {
        val failures = ArrayList<String>()
        for (aspect in FLAT_ASPECTS) {
            val columns = FLAT_FIELD_CELL_WIDTHS
            val rows = kotlin.math.ceil(FLAT_FIELD_CELL_WIDTHS / aspect).toInt()
            val centreColumn = columns / 2
            val centreRow = rows / 2
            val isLand = BooleanArray(columns * rows) { true }
            val ground = FloatArray(columns * rows)
            val filled = FloatArray(columns * rows)
            for (row in 0 until rows) {
                for (column in 0 until columns) {
                    val cell = row * columns + column
                    val across = (column - centreColumn).toDouble()
                    val down = (row - centreRow) * aspect
                    val fromCentre = sqrt(across * across + down * down)
                    when {
                        column == centreColumn && row == centreRow -> { ground[cell] = OUTLET; filled[cell] = OUTLET }
                        fromCentre <= FLAT_RADIUS_CELL_WIDTHS -> { ground[cell] = 0f; filled[cell] = FLAT_SURFACE }
                        else -> { ground[cell] = RIM; filled[cell] = RIM }
                    }
                }
            }
            val surface = FlatRouting.surfaceOf(
                columns, rows, isLand, FloatField(columns, rows, ground), FloatField(columns, rows, filled),
                config.seed, RowSteps.sheet(aspect, rows), RAIN_PERIOD_CELLS
            )
            if (surface.flats != 1 || surface.flatsKept != 0) {
                println("ROUTING flat potential on cells $aspect as tall as wide: not laid, ${surface.flats} flats, ${surface.flatsKept} kept")
                failures.add("cells $aspect as tall as wide: the flat was not laid")
                continue
            }
            val floor = surface.heights[centreRow * columns + centreColumn + 1]
            val ratios = RING_RADII_CELL_WIDTHS.map { radius ->
                var eastWestSum = 0.0
                var eastWestCells = 0
                var northSouthSum = 0.0
                var northSouthCells = 0
                for (row in 0 until rows) {
                    for (column in 0 until columns) {
                        val across = (column - centreColumn).toDouble()
                        val down = (row - centreRow) * aspect
                        if (abs(sqrt(across * across + down * down) - radius) > RING_HALF_WIDTH * maxOf(1.0, aspect)) continue
                        val potential = surface.heights[row * columns + column] - floor
                        if (abs(across) > abs(down)) { eastWestSum += potential; eastWestCells++ }
                        else { northSouthSum += potential; northSouthCells++ }
                    }
                }
                val ratio = (northSouthSum / northSouthCells) / (eastWestSum / eastWestCells)
                println(
                    "ROUTING flat potential on cells %.3f as tall as wide, %4.0f cell widths from its outlet: north-south quarters %.3f of the east-west ones"
                        .format(aspect, radius, ratio)
                )
                ratio
            }
            if (!ratios.all { abs(it - 1.0) <= POTENTIAL_TOLERANCE }) {
                failures.add("cells $aspect as tall as wide: north-south ${ratios.map { "%.2f".format(it) }} of east-west")
            }
        }
        assertTrue(failures.isEmpty(), "at the same distance on the ground the flat's potential is not round: $failures")
    }

    /**
     * The flat's Laplacian weighs every neighbour positively and weighs the ground alike both ways,
     * on cells of every shape a grid can have.
     *
     * Positive, because the discrete maximum principle — every member strictly above the mean of
     * its neighbours, and so strictly above the entry — is what guarantees the potential a lower
     * neighbour at every cell, and a negative weight voids it. Isotropic, because that is what the
     * weights are for: the operator's second derivatives east-west and north-south on the ground
     * carry one coefficient, `e + 2d = r^2 (n + 2d)` for weights `e`, `n` and `d` on cells `r` as
     * tall as they are wide. Over `r = 2^k` for `k` from -8 to 8.
     */
    @Test
    fun `the flat's weights are positive and isotropic on cells of every shape`() {
        val failures = ArrayList<String>()
        for (k in -8..8) {
            val aspect = Math.pow(2.0, k.toDouble())
            val weights = FlatRouting.stencil(aspect)
            val eastWestCoefficient = weights.eastWest + 2.0 * weights.diagonal
            val northSouthCoefficient = aspect * aspect * (weights.northSouth + 2.0 * weights.diagonal)
            println(
                "ROUTING flat stencil on cells %.4f as tall as wide: east-west %.4f, north-south %.4f, diagonal %.4f; coefficients %.6f and %.6f"
                    .format(aspect, weights.eastWest, weights.northSouth, weights.diagonal, eastWestCoefficient, northSouthCoefficient)
            )
            if (!(weights.eastWest > 0.0 && weights.northSouth > 0.0 && weights.diagonal > 0.0)) {
                failures.add("r=$aspect: a weight is not positive (${weights.eastWest}, ${weights.northSouth}, ${weights.diagonal})")
            }
            if (abs(eastWestCoefficient - northSouthCoefficient) > 1e-9 * eastWestCoefficient) {
                failures.add("r=$aspect: east-west ${eastWestCoefficient} against north-south $northSouthCoefficient")
            }
        }
        assertTrue(failures.isEmpty(), "the flat's Laplacian: $failures")
    }


    /**
     * On the sphere, the mean step the router takes points down the ground's own slope at every
     * latitude, on each row's own steps; on the sheet's steps it does not.
     *
     * The surface is `-u . u_P` for a low point `P`, the cosine of each cell's angle from it negated,
     * whose steepest descent at every cell is the great circle toward `P`
     * ([GroundFrame.initialBearingDegrees]). Read on [SPHERE_ROWS]' grids for a low point on the
     * equator and one at 45 N ([SPHERE_LOW_LATITUDES_DEGREES]), every cell but those within
     * [SPHERE_EXCLUDED_CELLS] cells' angle of `P` or of its antipode, where the surface is a bowl on
     * the cell scale. Each routed step is put on the ground in the cell's own frame, as the great
     * circle to its receiver sets out, and split along and across the expected bearing; a bin's
     * mean bearing error is the angle of its summed across-component over its summed along one,
     * which is zero for a router whose expected step lies on the descent, as the facet rule's does
     * (see the share case). The bins are latitude bands, 0 to 30, 30 to 60, 60 to 75 and 75 to the
     * last two rows, and within each band the expected bearing's eight octants; a bin of at least
     * [SPHERE_LEAST_CELLS] cells is held to [SPHERE_SIGMAS] of its standard error, from the spread
     * of the across-components over its cells, whose draws are independent, plus
     * [SPHERE_ALLOWANCE_DEGREES], Fix 2's plane residual. The last two rows are printed and not
     * held: no course crosses a pole row, and a descent pointing across the pole has no cell to take.
     *
     * The control is the same surface on the sheet's steps, every row read as the equator's, which
     * routes a fall at 45 degrees on the ground at 75.5 at 75 degrees of latitude: it must fail.
     */
    @Test
    fun `water on the sphere runs toward its low point at every latitude, and on the sheet's steps it does not`() {
        val misses = ArrayList<String>()
        val controlMisses = ArrayList<String>()
        for (rows in SPHERE_ROWS) {
            val config = WorldGenConfig.forRows(SPHERE_SEED, rows)
            for (latitude in SPHERE_LOW_LATITUDES_DEGREES) {
                misses += sphereMisses(config, config.routingSteps, latitude, "each row's steps")
                controlMisses += sphereMisses(config, RowSteps.sheet(config.cellHeightInCellWidths, config.height), latitude, "the sheet's steps")
            }
        }
        assertTrue(misses.isEmpty(), "on each row's steps the router misses the sphere's descent: $misses")
        assertTrue(controlMisses.isNotEmpty(), "on the sheet's steps the router followed the sphere's descent, so the fixture cannot tell the two apart")
    }

    /** One bin of the sphere case: its cells, and its steps' summed components along and across the descent. */
    private class SphereBin {
        var cells = 0
        var along = 0.0
        var across = 0.0
        var acrossSquares = 0.0
    }

    /** The bins [config]'s grid misses on [steps] for a low point at [lowLatitudeDegrees], one line each. */
    private fun sphereMisses(config: WorldGenConfig, steps: RowSteps, lowLatitudeDegrees: Double, label: String): List<String> {
        val frame = GroundFrame.of(config)
        val width = config.width
        val height = config.height
        val lowRow = (0 until height).minBy { abs(Math.toDegrees(kotlin.math.asin(frame.sinLatitude[it])) - lowLatitudeDegrees) }
        val lowCell = lowRow * width + width / 4
        fun unit(cell: Int): Triple<Double, Double, Double> {
            val row = frame.rowOf(cell)
            val longitude = 2.0 * PI * (frame.columnOf(cell) + 0.5) / width
            return Triple(frame.cosLatitude[row] * cos(longitude), frame.cosLatitude[row] * sin(longitude), frame.sinLatitude[row])
        }
        val low = unit(lowCell)
        fun dotWithLow(cell: Int): Double = unit(cell).let { it.first * low.first + it.second * low.second + it.third * low.third }
        val surface = FloatField(width, height, FloatArray(width * height) { (-dotWithLow(it)).toFloat() })
        val receiver = FlowRouting.flowDirections(
            width, height, BooleanArray(width * height) { true }, surface, surface, config.seed, steps,
            FlowRouting.smoothFieldLatticeColumns(config), byFacet = true, overPotential = false
        )
        val excludedAngle = SPHERE_EXCLUDED_CELLS * PI / height
        val bins = LinkedHashMap<String, SphereBin>()
        for (cell in 0 until width * height) {
            val target = receiver[cell]
            if (target < 0) continue
            val angle = kotlin.math.acos(dotWithLow(cell).coerceIn(-1.0, 1.0))
            if (angle < excludedAngle || angle > PI - excludedAngle) continue
            val expected = frame.initialBearingDegrees(cell, lowCell)
            val taken = frame.initialBearingDegrees(cell, target)
            val stepCellWidths = frame.distanceKm(cell, target) / frame.cellWidthKm
            val off = Math.toRadians(taken - expected)
            val row = frame.rowOf(cell)
            val latitude = abs(Math.toDegrees(kotlin.math.asin(frame.sinLatitude[row])))
            val band = when {
                row < POLE_ROWS || row >= height - POLE_ROWS -> LAST_ROWS_BAND
                latitude < 30.0 -> "0-30"
                latitude < 60.0 -> "30-60"
                latitude < 75.0 -> "60-75"
                else -> "75-lastRows"
            }
            val octant = OCTANTS[(((expected + 360.0 + 22.5) % 360.0) / 45.0).toInt() % 8]
            for (key in listOf(band, "$band $octant")) {
                val bin = bins.getOrPut(key) { SphereBin() }
                bin.cells++
                bin.along += stepCellWidths * cos(off)
                val across = stepCellWidths * sin(off)
                bin.across += across
                bin.acrossSquares += across * across
            }
        }
        val missed = ArrayList<String>()
        for ((key, bin) in bins) {
            val meanAlong = bin.along / bin.cells
            val meanAcross = bin.across / bin.cells
            val errorDegrees = Math.toDegrees(atan2(meanAcross, meanAlong))
            val spread = sqrt((bin.acrossSquares / bin.cells - meanAcross * meanAcross).coerceAtLeast(0.0))
            val standardErrorDegrees = Math.toDegrees(spread / sqrt(bin.cells.toDouble()) / meanAlong)
            val bound = SPHERE_SIGMAS * standardErrorDegrees + SPHERE_ALLOWANCE_DEGREES
            val held = bin.cells >= SPHERE_LEAST_CELLS && !key.startsWith(LAST_ROWS_BAND)
            val miss = held && abs(errorDegrees) > bound
            if (!key.contains(' ') || miss) {
                println(
                    "ROUTING sphere %dx%d, low point at %.0f degrees, %s, %s: %d cells, mean step %.3f degrees off the descent, bound %.3f%s"
                        .format(width, height, lowLatitudeDegrees, label, key, bin.cells, errorDegrees, bound,
                            if (!held) " (not held)" else if (miss) " MISSED" else "")
                )
            }
            if (miss) missed.add("%dx%d low %.0f %s: %.2f degrees off past %.2f".format(width, height, lowLatitudeDegrees, key, errorDegrees, bound))
        }
        return missed
    }

    /**
     * Across a raised flat at 80 degrees of latitude, round on the ground, the potential rises as
     * fast toward the pole and the equator as east and west from the flat's one outlet, on each
     * row's own steps; on the sheet's steps it does not.
     *
     * The flat is a disc on the sphere, every cell within [POLAR_FLAT_RADIUS_DEGREES] of great
     * circle of its outlet at 80 N on a world's own grid of [POLAR_FLAT_ROWS] rows, raised one
     * flat-gradient step over its floor, with a rim far above it all round: five times wider in
     * cells than it is tall, as the rows there are. At the same distance on the ground from the
     * outlet, the mean potential in the quarters toward the poles and in the quarters east and west,
     * by the bearing from the outlet, must agree to [POTENTIAL_TOLERANCE], the flat case's own. Each
     * ring is the [RING_HALF_WIDTH] of a cell's longer side on the ground either way of its radius.
     *
     * The control is the same flat on the sheet's steps and the sheet's stencil, which make the
     * level lines round in cells and so five times longer east-west than they are on the ground.
     */
    @Test
    fun `the potential across a flat near a pole is round on the ground, and on the sheet's steps it is not`() {
        val config = WorldGenConfig.forRows(config.seed, POLAR_FLAT_ROWS)
        val ground = polarFlatRatios(config, config.routingSteps, "each row's steps")
        val sheet = polarFlatRatios(config, RowSteps.sheet(config.cellHeightInCellWidths, config.height), "the sheet's steps")
        assertTrue(ground.isNotEmpty() && ground.all { abs(it - 1.0) <= POTENTIAL_TOLERANCE },
            "on each row's steps the flat's potential at 80 degrees is not round on the ground: north-south ${ground.map { "%.3f".format(it) }} of east-west")
        assertTrue(sheet.any { abs(it - 1.0) > POTENTIAL_TOLERANCE },
            "on the sheet's steps the flat's potential at 80 degrees came out round on the ground, so the case cannot tell the two apart: ${sheet.map { "%.3f".format(it) }}")
    }

    /** The north-south quarters' mean potential against the east-west ones' on each ring of the polar flat, on [steps]. */
    private fun polarFlatRatios(config: WorldGenConfig, steps: RowSteps, label: String): List<Double> {
        val frame = GroundFrame.of(config)
        val width = config.width
        val height = config.height
        val outletRow = (0 until height).minBy { abs(Math.toDegrees(kotlin.math.asin(frame.sinLatitude[it])) - POLAR_FLAT_LATITUDE_DEGREES) }
        val outlet = outletRow * width + width / 2
        val radiusKm = Math.toRadians(POLAR_FLAT_RADIUS_DEGREES) * frame.radiusKm
        val ground = FloatArray(width * height)
        val filled = FloatArray(width * height)
        for (cell in 0 until width * height) {
            when {
                cell == outlet -> { ground[cell] = OUTLET; filled[cell] = OUTLET }
                frame.distanceKm(cell, outlet) <= radiusKm -> { ground[cell] = 0f; filled[cell] = FLAT_SURFACE }
                else -> { ground[cell] = RIM; filled[cell] = RIM }
            }
        }
        var capped = -1
        var iterations = -1
        FlatRouting.flatWatch = { flat -> capped = if (flat.capped) 1 else 0; iterations = flat.iterations }
        val surface = try {
            FlatRouting.surfaceOf(
                width, height, BooleanArray(width * height) { true }, FloatField(width, height, ground), FloatField(width, height, filled),
                config.seed, steps, FlowRouting.smoothFieldLatticeColumns(config)
            )
        } finally {
            FlatRouting.flatWatch = null
        }
        println("ROUTING polar flat, %s: %d flats, %d kept, %d cells, %d steps%s".format(
            label, surface.flats, surface.flatsKept, surface.raisedCells, iterations, if (capped == 1) ", stopped at its cap" else ""))
        if (surface.flats != 1 || surface.flatsKept != 0) return emptyList()
        val floor = surface.heights[outlet]
        val halfWidthKm = RING_HALF_WIDTH * frame.cellHeightKm.coerceAtLeast(frame.eastWestStepKm[outletRow])
        return POLAR_RING_SHARES.map { share ->
            val ringKm = share * radiusKm
            var eastWestSum = 0.0
            var eastWestCells = 0
            var northSouthSum = 0.0
            var northSouthCells = 0
            var polewardSum = 0.0
            var polewardCells = 0
            for (cell in 0 until width * height) {
                if (filled[cell] != FLAT_SURFACE) continue
                if (abs(frame.distanceKm(cell, outlet) - ringKm) > halfWidthKm) continue
                val bearing = Math.toRadians(frame.initialBearingDegrees(outlet, cell))
                val potential = surface.heights[cell] - floor
                if (abs(sin(bearing)) > abs(cos(bearing))) { eastWestSum += potential; eastWestCells++ }
                else {
                    northSouthSum += potential; northSouthCells++
                    if (cos(bearing) > 0.0) { polewardSum += potential; polewardCells++ }
                }
            }
            val ratio = (northSouthSum / northSouthCells) / (eastWestSum / eastWestCells)
            val equatorward = (northSouthSum - polewardSum) / (northSouthCells - polewardCells)
            println("ROUTING polar flat, %s, %.0f km from its outlet: north-south quarters %.3f of the east-west ones (%d and %d cells); the poleward quarter %.3f of the equatorward one".format(
                label, ringKm, ratio, northSouthCells, eastWestCells, (polewardSum / polewardCells) / equatorward))
            ratio
        }
    }

    /**
     * The flat's Laplacian on each row's own steps weighs every edge positively and the ground alike
     * both ways at every row of a grid, to the cosine's change over one row.
     *
     * Each row's coefficients are read off its edges as the flat case's clause above reads one
     * shape's: east-west, the row's own weight times its step east squared and each diagonal's times
     * the step east of the row it reaches; north-south, each edge's weight to the next row times a
     * row's height squared, the two edges each way halved. Read on the application's grid and on
     * the tests' 512 by 512, every row but the last [POLE_ROWS] at each pole, where the cosine
     * changes by a third or more from one row to the next; the bound is the cosine's larger change
     * from the row to either neighbor, relative to its own.
     */
    @Test
    fun `the flat's weights are positive and isotropic on every row of a grid`() {
        val failures = ArrayList<String>()
        for (config in listOf(WorldGenConfig.forRows(7L, 1_024), WorldGenConfig(seed = 7L, width = 512, height = 512))) {
            val steps = config.routingSteps
            val stencil = FlatRouting.RowStencil.of(steps)
            val rows = config.height
            val northSouth = steps.cellHeightInCellWidths
            var worst = 0.0
            var worstRow = -1
            var worstShare = 0.0
            for (row in 0 until rows) {
                if (stencil.eastWest[row] <= 0.0 || (row < rows - 1 && (stencil.northSouthToSouth[row] <= 0.0 || stencil.diagonalToSouth[row] <= 0.0))) {
                    failures.add("${config.width}x$rows row $row: a weight is not positive")
                }
                if (row < POLE_ROWS || row >= rows - POLE_ROWS) continue
                val here = steps.eastWestInCellWidthsAt(row)
                val north = steps.eastWestInCellWidthsAt(row - 1)
                val south = steps.eastWestInCellWidthsAt(row + 1)
                val eastWestCoefficient = stencil.eastWest[row] * here * here +
                    stencil.diagonalToSouth[row - 1] * north * north + stencil.diagonalToSouth[row] * south * south
                val northSouthCoefficient = northSouth * northSouth *
                    ((stencil.northSouthToSouth[row - 1] + stencil.northSouthToSouth[row]) / 2.0 + stencil.diagonalToSouth[row - 1] + stencil.diagonalToSouth[row])
                val departure = abs(eastWestCoefficient / northSouthCoefficient - 1.0)
                // The larger one-sided change, which at the two rows either side of the equator,
                // where the cosine is symmetric, is the one the edges between them see.
                val cosineChange = maxOf(abs(south - here), abs(here - north)) / here
                if (departure > worst) { worst = departure; worstRow = row }
                if (departure / cosineChange > worstShare) worstShare = departure / cosineChange
                if (departure > cosineChange) {
                    failures.add("${config.width}x$rows row $row: east-west $eastWestCoefficient against north-south $northSouthCoefficient, ${"%.5f".format(departure)} apart past the cosine's change ${"%.5f".format(cosineChange)}")
                }
            }
            println("ROUTING flat stencil on each row of %dx%d: worst departure from isotropy %.6f, at row %d; worst against its bound %.3f".format(config.width, rows, worst, worstRow, worstShare))
        }
        assertTrue(failures.isEmpty(), "the flat's Laplacian on each row's steps: ${failures.take(12)}")
    }

    private companion object {
        const val SIDE = 256

        /**
         * The cell shapes the planes are laid on, as a row's height in cell widths: the half of the
         * 512 by 512 grid and the square cells of a grid twice as wide as it is tall.
         */
        val PLANE_ASPECTS = listOf(0.5, 1.0)

        /** The planes' bearings on the ground, measured from east toward south. */
        val PLANE_BEARINGS_DEGREES = listOf(0.0, 10.0, 26.565, 30.0, 45.0, 60.0, 75.0, 90.0, 120.0, 135.0, 200.0, 300.0)

        /** A gentle plane: a thousandth of the height field per cell width. */
        const val PLANE_FALL_PER_CELL_WIDTH = 1e-3

        /** Cells left out at every edge, so the seam's wrap and the poles' clamp decide nothing. */
        const val MARGIN = 16

        /** The share case's planes: bearings evenly spaced round the circle, seeds, and side. */
        const val SHARE_BEARINGS = 360
        val SHARE_SEEDS = listOf(7L, 42L, 1234L)
        const val SHARE_SIDE = 128

        /** Standard errors a share may stand from its expectation. */
        const val SHARE_SIGMAS = 4.0

        /**
         * And the worst of the 1,080 planes' mean bearings: the largest of that many independent
         * normal errors passes 4.5 standard errors one time in about a hundred and thirty.
         */
        const val WORST_PLANE_SIGMAS = 4.5

        /**
         * How far the mean routed bearing may stand from the plane's: two degrees. The draw that
         * decides each step is a hash of the cell, independent from one cell to the next, so over
         * the fifty thousand cells read the mean of its choices sits within a fraction of a degree
         * of the share it draws at; the square ruler's 31-degree error on the ground's diagonal is
         * fifteen times it.
         */
        const val BEARING_TOLERANCE_DEGREES = 2.0

        /** The synthetic flat: a floor, one flat-gradient step of fill over it, an outlet and a rim. */
        const val OUTLET = -1f
        const val FLAT_SURFACE = 1e-3f
        const val RIM = 10f
        const val FLAT_RADIUS_CELL_WIDTHS = 50.0

        /** The flat's field: this many cell widths of ground each way, however many rows that is. */
        const val FLAT_FIELD_CELL_WIDTHS = 128

        /**
         * The cell shapes the flat is laid on, as a row's height in cell widths: this map's half, the
         * square, and a quarter and twice on either side of them, which a 512 by 1024 and a 512 by
         * 128 grid have.
         */
        val FLAT_ASPECTS = listOf(0.25, 0.5, 1.0, 2.0)

        /** The rings the potential is read on, and how wide each is. */
        val RING_RADII_CELL_WIDTHS = listOf(10.0, 20.0, 30.0, 40.0)
        const val RING_HALF_WIDTH = 0.75

        /**
         * How far apart the two quarters' mean potentials may be: a tenth. The rain on the flat
         * varies by half either way over eight cells, so a ring's quarters differ by a few percent
         * on even ground; a Laplacian that weighs a row as a column puts four times the conductance
         * east-west and draws level lines twice as long that way as the other.
         */
        const val POTENTIAL_TOLERANCE = 0.10

        /**
         * The period the flats' rain varies over on these synthetic grids, in cells: eight, the
         * period `FlowRouting.SMOOTH_FIELD_PERIOD_KM` comes to on the 512 grid, where this case's
         * figures were taken. The grids here are cells and not a world, so the period is theirs.
         */
        const val RAIN_PERIOD_CELLS = 8

        /** The sphere case's grids, by their rows, and its seed. */
        val SPHERE_ROWS = listOf(128, 256)
        const val SPHERE_SEED = 7L

        /** Where the sphere case's low points lie, degrees of latitude: on the equator and at 45 N. */
        val SPHERE_LOW_LATITUDES_DEGREES = listOf(0.0, 45.0)

        /** How many cells' angle round the low point and its antipode the sphere case leaves out. */
        const val SPHERE_EXCLUDED_CELLS = 6.0

        /** The fewest cells a bin of the sphere case is held on. */
        const val SPHERE_LEAST_CELLS = 200

        /**
         * Standard errors a bin's mean bearing may stand off the descent: four, which the largest of
         * the hundred and some bins the case holds passes about one time in a hundred by chance.
         */
        const val SPHERE_SIGMAS = 4.0

        /**
         * And a fixed allowance, degrees: 0.2, the plane residual Fix 2 measured on the sheet, which
         * the facet's far edge leaning off square by the cosine's change over one row stays within.
         */
        const val SPHERE_ALLOWANCE_DEGREES = 0.2

        /** The rows at each pole no course crosses, read apart. */
        const val POLE_ROWS = 2
        const val LAST_ROWS_BAND = "lastTwoRows"

        /** The expected bearing's octants, clockwise from north. */
        val OCTANTS = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

        /** The polar flat: its grid's rows, its outlet's latitude, its radius on the sphere, and the rings it is read on as shares of that radius. */
        const val POLAR_FLAT_ROWS = 1_024
        const val POLAR_FLAT_LATITUDE_DEGREES = 80.0
        const val POLAR_FLAT_RADIUS_DEGREES = 3.0
        val POLAR_RING_SHARES = listOf(0.2, 0.4, 0.6, 0.8)
    }
}
