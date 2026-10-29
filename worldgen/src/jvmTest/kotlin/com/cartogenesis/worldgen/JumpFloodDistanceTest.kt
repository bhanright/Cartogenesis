package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.DistanceTransform
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.GlaciationStage
import com.cartogenesis.worldgen.pipeline.IceSheet
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * G4's guard: the distance field the pipeline reads has round contours, and the chamfer transform
 * it replaced does not.
 *
 * Three measurements, in order of how much they abstract away:
 *
 *  1. **Exactness.** Jump flooding is only worth the passes if what it produces really is the
 *     distance, so it is set against a brute-force nearest-source search. On the ground, the
 *     pipeline's flood, against the great circle: scattered sources, sources by and across both
 *     poles and on the seam, land-shaped masks, the weighted flood the ice is built from, and a
 *     basin's window against the whole sphere. On the sheet, against Euclid in cells: scattered
 *     random sources, and sources shaped like land masks, where it is not exact today (a known
 *     failure, recorded where it is asserted).
 *  2. **A single seed cell.** One source in an empty grid, the iso-contour at a given radius read
 *     at sixteen bearings, and the eighth Fourier harmonic of those sixteen radii relative to their
 *     mean — the same measurement `BoundaryPairTest` uses on hotspot cones. A perfect circle reads
 *     zero; an octagon reads several percent. This is the cleanest statement of what changed,
 *     because nothing but the metric is in it.
 *  3. **Seed 42's shelf.** On a real coastline the sixteen-bearing read says nothing — the radius
 *     from any centre is dominated by the shape of the coast, not by the metric — so the question
 *     is asked of the distance itself, bearing by bearing: the distance the shelf stage used,
 *     read back off the depth it drew, against the true distance to the land nearest each cell.
 *     A round contour is flat across the bearings and an octagonal one is a cosine with eight
 *     lobes, so the eighth harmonic of that error is the facet, in the same units — a fraction of
 *     the radius — as the lone-source measurement above.
 *
 * Seed 42's shelf is read at [SharedWorlds.DETAIL_ROWS]: a facet in the distance field is a shape
 * of the grid, and the shelf's 75 km is six cells here and three on the coarse grid.
 */
class JumpFloodDistanceTest : BorrowsSharedWorlds() {

    private companion object {
        /** How far a distance may sit from brute force and still be the same distance, in cells. */
        const val FLOAT_ROUNDING_CELLS = 1e-3

        /**
         * The same on the ground, in the equator's cell widths: a float's rounding of a distance of
         * half the planet, 20,000 km, is a thousandth of a kilometer, and the coarsest grid here has
         * cells of 625 km.
         */
        const val GROUND_ROUNDING_CELLS = 1e-4

        /** The ground clause's bar: one cell, what one more step of the schedule would have carried. */
        const val ONE_CELL = 1.0

        /**
         * The weighted fixture's grid, 256 by 128 cells of 156 km, and its margins: ground from the
         * waterline to 1,500 m, domes of 1,000 to 3,500 m over divides of 500 to 2,000 km, Earth's
         * sheets' range (Greenland's 3,200 m over about 500 km, East Antarctica's 4,000 m over
         * some 1,500), so a profile spans several cells and the winner is not merely the nearest.
         */
        const val WEIGHTED_ROWS = 128
        const val WEIGHTED_HIGHEST_DATUM_METRES = 1_500f
        const val WEIGHTED_LOWEST_DOME_METRES = 1_000f
        const val WEIGHTED_HIGHEST_DOME_METRES = 3_500f
        const val WEIGHTED_SHORTEST_DIVIDE_KM = 500f
        const val WEIGHTED_LONGEST_DIVIDE_KM = 2_000f

        /** A float's rounding of a surface of a few kilometers, in meters. */
        const val WEIGHTED_ROUNDING_METRES = 1e-2

        /**
         * The fewest plateau cells the shelf case reads its harmonic over. Sixty-four bearings, and
         * a few dozen cells each before a bin's mean is a mean.
         */
        const val MIN_PLATEAU_CELLS = 2_000
    }

    /** The floor the plan asks for: an eight-fold component under 1% of the radius. */
    private val roundnessFloor = 0.01

    /** A row as tall as a column is wide, which is what a distance in plain cells assumes. */
    private val squareCells = 1.0

    /** A row half as tall as a column is wide: this project's grids on a 2:1 world. */
    private val equirectangularCells = 0.5

    /**
     * The flood the pipeline measures with, on the ground, against a brute-force great-circle
     * nearest source: on scattered sources, on sources by both poles and across them, on the
     * east-west seam, and on land-shaped masks reaching the poles, on two grids.
     *
     * Jump flooding's exactness is empirical, on the sheet as on the ground (the coastline clause
     * below is the sheet's known failure), and the polar fold is new, so this clause gates it: it
     * reports the share of cells handed a source that is not their nearest and holds every cell to
     * within one cell of the true distance, the bar being a cell because a miss is a source the
     * halving schedule did not carry to a cell, and a cell's own width is what one more step of it
     * would have carried. The label must name a source at the reported distance, as on the sheet.
     */
    @Test
    fun `jump flooding on the ground finds the great circle's nearest source, by the poles and across them`() {
        var cellsRead = 0L
        var cellsMissed = 0L
        var worstCells = 0.0
        var worstAt = ""
        for (rows in listOf(32, 64)) {
            val frame = GroundFrame.of(WorldGenConfig.forRows(0L, rows))
            for ((fixture, sources) in groundFixtures(frame)) {
                val reading = groundMisses(frame, sources, fixture)
                cellsRead += reading.cells
                cellsMissed += reading.misses.size
                val worst = reading.misses.maxByOrNull { it.errorCells }
                println(
                    "JFA ground %d rows, %s: %d sources, %d of %d cells off the great circle's nearest%s".format(
                        Locale.ROOT, rows, fixture, sources.size, reading.misses.size, reading.cells,
                        worst?.let { ", worst %.4f cell widths at (%d,%d)".format(Locale.ROOT, it.errorCells, it.column, it.row) } ?: ""
                    )
                )
                if (worst != null && worst.errorCells > worstCells) {
                    worstCells = worst.errorCells
                    worstAt = "$rows rows, ${worst.fixture} at (${worst.column},${worst.row})"
                }
            }
        }
        println(
            "JFA ground: miss rate %.2e (%d of %d cells), worst %.4f cell widths%s".format(
                Locale.ROOT, cellsMissed.toDouble() / cellsRead, cellsMissed, cellsRead, worstCells,
                if (worstAt.isEmpty()) "" else " ($worstAt)"
            )
        )
        assertTrue(worstCells <= ONE_CELL, "the ground's flood was off by $worstCells cell widths at $worstAt")
    }

    /**
     * The additively weighted flood on the ground against brute force, on the cost the ice sheet's
     * surface is built from: each margin cell's ground, plus its body's Vialov profile over the
     * distance ([IceSheet.profileMetres]), the lowest winning. Margins by both poles and across
     * them, ground from the waterline to 1,500 m, and domes and divides that vary from body to body.
     *
     * Reported, not barred. A weighted flood is not exact, and its four repair passes spread only
     * winners already held, a cell a pass, so they narrow a miss without proving it gone; and the
     * card's parity cannot stand in for this, since the card can make the same miss. What a miss
     * costs is its excess: the surface the flood's winner gives a cell over the lowest any margin
     * gives it, in meters, and how far apart the two winners' distances are, in kilometers.
     */
    @Test
    fun `the weighted flood on the ground against brute force, by the poles`() {
        val config = WorldGenConfig.forRows(0L, WEIGHTED_ROWS)
        val frame = GroundFrame.of(config)
        val cellCount = frame.cellCount
        val random = Random(20261029)
        val frozen = polarIceMask(frame, random)
        val margin = IceSheet.marginCells(config, frozen)
        val datumMetres = FloatArray(cellCount) { if (margin[it]) random.nextFloat() * WEIGHTED_HIGHEST_DATUM_METRES else 0f }
        val domeMetres = FloatArray(cellCount) {
            if (margin[it]) WEIGHTED_LOWEST_DOME_METRES + random.nextFloat() * (WEIGHTED_HIGHEST_DOME_METRES - WEIGHTED_LOWEST_DOME_METRES) else 0f
        }
        val divideKm = FloatArray(cellCount) {
            if (margin[it]) WEIGHTED_SHORTEST_DIVIDE_KM + random.nextFloat() * (WEIGHTED_LONGEST_DIVIDE_KM - WEIGHTED_SHORTEST_DIVIDE_KM) else 0f
        }
        val spanKm = sqrt(config.squareKilometresPerCell).toFloat()
        fun surfaceMetres(source: Int, km: Float): Double =
            (datumMetres[source] + IceSheet.profileMetres(km, domeMetres[source], divideKm[source], spanKm)).toDouble()
        val distance = FloatArray(cellCount) { if (margin[it]) 0f else JumpFloodDistance.INFINITE }
        val winner = IntArray(cellCount) { if (margin[it]) it else -1 }
        JumpFloodDistance.run(frame, distance, winner) { source, squaredKm -> surfaceMetres(source, sqrt(squaredKm).toFloat()) }

        val sources = (0 until cellCount).filter { margin[it] }
        var read = 0
        var missed = 0
        var worstExcessMetres = 0.0
        var worstGapKm = 0.0
        var worstAt = ""
        for (cell in 0 until cellCount) {
            if (!frozen[cell]) continue
            read++
            var bestMetres = Double.MAX_VALUE
            var bestSource = -1
            for (source in sources) {
                val metres = surfaceMetres(source, frame.distanceKm(cell, source).toFloat())
                if (metres < bestMetres) { bestMetres = metres; bestSource = source }
            }
            val floodMetres = surfaceMetres(winner[cell], frame.distanceKm(cell, winner[cell]).toFloat())
            val excess = floodMetres - bestMetres
            if (excess > WEIGHTED_ROUNDING_METRES) {
                missed++
                if (excess > worstExcessMetres) {
                    worstExcessMetres = excess
                    worstGapKm = abs(frame.distanceKm(cell, winner[cell]) - frame.distanceKm(cell, bestSource))
                    worstAt = "(${frame.columnOf(cell)},${frame.rowOf(cell)})"
                }
            }
        }
        println(
            ("JFA weighted on the ground, %d rows, %d margin cells: %d of %d ice cells off the lowest surface, miss rate %.2e;" +
                " the worst %.2f m too high%s, its winner %.1f km from the true one's distance").format(
                Locale.ROOT, WEIGHTED_ROWS, sources.size, missed, read, missed.toDouble() / read,
                worstExcessMetres, if (worstAt.isEmpty()) "" else " at $worstAt", worstGapKm
            )
        )
        assertTrue(read > 0 && sources.isNotEmpty(), "the fixture has no ice or no margin")
    }

    /**
     * The pole crossed: a source on row 0 is one row's ground from the cell half a turn round on the
     * same row, since the two stand either side of the pole half a row from it. Measured on the
     * sheet the same pair is half the map's width apart.
     */
    @Test
    fun `a source on row 0 reads one row's ground at the cell across the pole`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, 64))
        val across = frame.cellsAcross
        val column = 13
        for (sourceRow in listOf(0, frame.cellsDown - 1)) {
            val source = sourceRow * across + column
            val distance = FloatArray(frame.cellCount) { JumpFloodDistance.INFINITE }
            val label = IntArray(frame.cellCount) { -1 }
            distance[source] = 0f
            label[source] = source
            JumpFloodDistance.run(frame, distance, label)
            val acrossThePole = sourceRow * across + (column + across / 2) % across
            println("JFA pole crossed from row $sourceRow: %.4f km at the cell across the pole, one row is %.4f km".format(Locale.ROOT, distance[acrossThePole], frame.cellHeightKm))
            assertEquals(frame.cellHeightKm, distance[acrossThePole].toDouble(), frame.cellHeightKm * GROUND_ROUNDING_CELLS, "from row $sourceRow")
            assertEquals(source, label[acrossThePole])
            // And the whole field is the great circle from the one source.
            for (cell in 0 until frame.cellCount) {
                assertEquals(frame.distanceKm(source, cell), distance[cell].toDouble(), frame.cellWidthKm * GROUND_ROUNDING_CELLS, "cell $cell")
            }
        }
    }

    /**
     * A basin's flood over its window ([GlaciationStage.rimDistanceKm]) is the whole map's: the
     * same distance from every basin cell to its nearest cell outside the basin as the flood over
     * the whole sphere gives, for basins at the middle latitudes, across the east-west seam, beside
     * a pole, across a pole and wide near a pole. So the window's edges are no rim, the poles are
     * not the map's edge, and the crop keeps the map's spacing on the ground.
     */
    @Test
    fun `a basin's window measures what the whole sphere measures, across the seam and the poles`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, 256))
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val basins = listOf(
            "middle latitudes" to discOfCells(frame, column = 300, row = 90, radiusKm = 600.0),
            "across the seam" to discOfCells(frame, column = 2, row = 140, radiusKm = 500.0),
            "beside the north pole" to discOfCells(frame, column = 77, row = 8, radiusKm = 400.0),
            "across the north pole" to discOfCells(frame, column = 40, row = 1, radiusKm = 450.0),
            "beside the south pole" to discOfCells(frame, column = 410, row = down - 6, radiusKm = 300.0),
            "a ring round the south pole" to ringOfCells(frame, fromRow = down - 9, toRow = down - 4, fromColumn = 0, toColumn = across * 3 / 4),
            "a long arc at 70 north" to ringOfCells(frame, fromRow = 27, toRow = 30, fromColumn = 100, toColumn = 360)
        )
        var worstKm = 0.0
        var worstAt = ""
        for ((name, cells) in basins) {
            val stamp = IntArray(frame.cellCount) { -1 }
            cells.forEach { stamp[it] = 1 }
            val windowed = FloatArray(frame.cellCount)
            GlaciationStage.rimDistanceKm(frame, cells.toIntArray(), cells.size, stamp, 1, windowed)
            val whole = FloatArray(frame.cellCount) { if (stamp[it] == 1) JumpFloodDistance.INFINITE else 0f }
            val label = IntArray(frame.cellCount) { if (stamp[it] == 1) -1 else it }
            JumpFloodDistance.run(frame, whole, label)
            var basinWorst = 0.0
            for (cell in cells) basinWorst = maxOf(basinWorst, abs(windowed[cell] - whole[cell]).toDouble())
            println("JFA basin window, $name: ${cells.size} cells, the window's distance at most %.5f km from the sphere's".format(Locale.ROOT, basinWorst))
            if (basinWorst > worstKm) { worstKm = basinWorst; worstAt = name }
        }
        assertTrue(worstKm <= frame.cellWidthKm * GROUND_ROUNDING_CELLS, "a basin's window stood $worstKm km from the whole sphere's flood ($worstAt)")
    }

    /**
     * What the weighted flood costs at the application's grid: one ice margin's flood over 1,024
     * rows, by both poles, with the great circle's arc taken at every candidate it weighs, against
     * the plain flood over the same margin. Reported, not asserted.
     */
    @Test
    fun `reports what the weighted flood on the ground costs at 1,024 rows`() {
        val config = WorldGenConfig.forRows(0L, 1024)
        val frame = GroundFrame.of(config)
        val frozen = polarIceMask(frame, Random(7))
        val margin = IceSheet.marginCells(config, frozen)
        val dome = FloatArray(frame.cellCount) { if (margin[it]) 3_000f else 0f }
        val divide = FloatArray(frame.cellCount) { if (margin[it]) 1_200f else 0f }
        val spanKm = sqrt(config.squareKilometresPerCell).toFloat()
        val evaluations = java.util.concurrent.atomic.LongAdder()
        fun weighted(): Double {
            val distance = FloatArray(frame.cellCount) { if (margin[it]) 0f else JumpFloodDistance.INFINITE }
            val label = IntArray(frame.cellCount) { if (margin[it]) it else -1 }
            val started = System.nanoTime()
            JumpFloodDistance.run(frame, distance, label) { source, squaredKm ->
                evaluations.increment()
                IceSheet.profileMetres(sqrt(squaredKm).toFloat(), dome[source], divide[source], spanKm).toDouble()
            }
            return (System.nanoTime() - started) / 1e9
        }
        fun plain(): Double {
            val distance = FloatArray(frame.cellCount) { if (margin[it]) 0f else JumpFloodDistance.INFINITE }
            val label = IntArray(frame.cellCount) { if (margin[it]) it else -1 }
            val started = System.nanoTime()
            JumpFloodDistance.run(frame, distance, label)
            return (System.nanoTime() - started) / 1e9
        }
        val plainSeconds = plain()
        val weightedSeconds = weighted()
        println(
            "JFA cost at 1,024 rows: the weighted flood %.2f s, %,d arcs (asin) in it; the plain flood %.2f s; %d cores".format(
                Locale.ROOT, weightedSeconds, evaluations.sum(), plainSeconds, Runtime.getRuntime().availableProcessors()
            )
        )
    }

    private class GroundReading(val cells: Int, val misses: List<Miss>)

    /**
     * Every cell [JumpFloodDistance.run] on [frame] answers with a distance off the great circle's
     * nearest of [sources] by more than float rounding; the truth is brute force over the sources
     * that can be nearest, a source with all eight of its neighbors on the sphere sources never
     * being the nearest to anything outside.
     */
    private fun groundMisses(frame: GroundFrame, sources: List<Int>, fixture: String): GroundReading {
        val cellCount = frame.cellCount
        val isSource = BooleanArray(cellCount).also { mask -> sources.forEach { mask[it] = true } }
        val distance = FloatArray(cellCount) { if (isSource[it]) 0f else JumpFloodDistance.INFINITE }
        val label = IntArray(cellCount) { if (isSource[it]) it else -1 }
        JumpFloodDistance.run(frame, distance, label)
        val edge = sources.filter { cell ->
            (-1..1).any { rowStep ->
                (-1..1).any { columnStep ->
                    !isSource[frame.cellAt(frame.columnOf(cell), frame.rowOf(cell), columnStep, rowStep)]
                }
            }
        }
        val misses = ArrayList<Miss>()
        val toleranceKm = frame.cellWidthKm * GROUND_ROUNDING_CELLS
        for (cell in 0 until cellCount) {
            if (isSource[cell]) continue
            var bestKm = Double.MAX_VALUE
            for (source in edge) bestKm = minOf(bestKm, frame.distanceKm(cell, source))
            assertTrue(
                abs(frame.distanceKm(cell, label[cell]) - distance[cell]) <= toleranceKm,
                "$fixture, cell $cell: label ${label[cell]} is not at the reported ${distance[cell]} km"
            )
            val errorKm = abs(bestKm - distance[cell])
            if (errorKm > toleranceKm) misses += Miss(fixture, frame.columnOf(cell), frame.rowOf(cell), errorKm / frame.cellWidthKm)
        }
        return GroundReading(cellCount - sources.size, misses)
    }

    /** The ground clause's sources on [frame]: scattered, by the poles, across them, on the seam, and land-shaped. */
    private fun groundFixtures(frame: GroundFrame): List<Pair<String, List<Int>>> {
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val random = Random(20261029L + down)
        fun cell(column: Int, row: Int) = row * across + column.mod(across)
        val fixtures = ArrayList<Pair<String, List<Int>>>()
        fixtures += "scattered" to List(24) { random.nextInt(frame.cellCount) }.distinct()
        fixtures += "by the poles" to List(16) {
            val row = if (it % 2 == 0) random.nextInt(3) else down - 1 - random.nextInt(3)
            cell(random.nextInt(across), row)
        }.distinct()
        fixtures += "across the poles" to List(6) {
            val column = random.nextInt(across)
            val row = if (it % 2 == 0) 0 else down - 1
            listOf(cell(column, row), cell(column + across / 2 + random.nextInt(-2, 3), if (row == 0) 1 else down - 2))
        }.flatten().distinct()
        fixtures += "on the seam" to List(12) { cell(if (it % 2 == 0) random.nextInt(2) else across - 1 - random.nextInt(2), random.nextInt(down)) }.distinct()
        (1L..4L).forEach { seed ->
            val land = blobMask(across, down, seed)
            fixtures += "blobs seed $seed" to (0 until frame.cellCount).filter { land[it] }
        }
        fixtures += "a polar cap and an island" to (0 until frame.cellCount).filter { cellIndex ->
            val row = cellIndex / across
            val column = cellIndex % across
            row < 3 + (column * 7 / across) % 3 || (row in down / 2 - 2..down / 2 + 2 && column in 10..16)
        }
        return fixtures.filter { (_, sources) -> sources.isNotEmpty() && sources.size < frame.cellCount }
    }

    /**
     * Ice by both poles and a body on the middle latitudes: a cap over each pole whose edge wanders
     * by row with the column, and a few blobs, so the margins stand on row 0, across the poles and
     * along slivers of ground.
     */
    private fun polarIceMask(frame: GroundFrame, random: Random): BooleanArray {
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val northEdge = IntArray(across)
        val southEdge = IntArray(across)
        var north = down / 10
        var south = down / 12
        for (column in 0 until across) {
            north = (north + random.nextInt(-1, 2)).coerceIn(down / 20, down / 6)
            south = (south + random.nextInt(-1, 2)).coerceIn(down / 24, down / 7)
            northEdge[column] = north
            southEdge[column] = south
        }
        val blob = blobMask(across, down, random.nextLong())
        return BooleanArray(frame.cellCount) { cell ->
            val row = cell / across
            val column = cell % across
            row < northEdge[column] || row >= down - southEdge[column] ||
                (blob[cell] && row in down / 4 until down / 3)
        }
    }

    /** The cells within [radiusKm] of a cell's center on the ground: a basin that is a disc on the sphere. */
    private fun discOfCells(frame: GroundFrame, column: Int, row: Int, radiusKm: Double): List<Int> {
        val centre = row * frame.cellsAcross + column
        return (0 until frame.cellCount).filter { frame.distanceKm(centre, it) <= radiusKm }
    }

    /** Every cell of rows [fromRow] to [toRow] and columns [fromColumn] until [toColumn]. */
    private fun ringOfCells(frame: GroundFrame, fromRow: Int, toRow: Int, fromColumn: Int, toColumn: Int): List<Int> =
        (fromRow..toRow).flatMap { row -> (fromColumn until toColumn).map { row * frame.cellsAcross + it } }

    /**
     * The sheet's flood exact against brute force on scattered sources, on square cells and on
     * this project's own 2:1 ones.
     *
     * The row scale is the whole of the anisotropic case: at 1 the flood measures in cells and the
     * brute force does too, and at a half a step down the map is worth half a step across it, in
     * the comparisons the flood makes as much as in the distance it finally reports. Getting the
     * second right is not free — a nearer source in cells can be the further one on the ground, so
     * the flood has to carry the scale through every pass rather than scaling the answer at the end
     * — and brute force is what says whether it did. Four fixed draws of two dozen sources: what
     * the flood does on the sources the pipeline actually hands it is the case below.
     */
    @Test
    fun `jump flooding on the sheet is exact against a brute-force nearest source on scattered sources`() {
        // Two shapes, one square and one not, both with a wrapping X axis and a hard Y edge; and
        // two row scales, cells and the 2:1 cells of an equirectangular map.
        listOf(64 to 64, 97 to 53).forEach { (w, h) ->
            listOf(squareCells, equirectangularCells).forEach { rowScale ->
                val rnd = Random(20260912)
                val sources = ArrayList<Int>()
                repeat(24) { sources.add(rnd.nextInt(w * h)) }
                val seeds = sources.distinct().sorted()

                val dist = FloatArray(w * h) { JumpFloodDistance.INFINITE }
                val label = IntArray(w * h) { -1 }
                seeds.forEach { dist[it] = 0f; label[it] = it }
                JumpFloodDistance.run(w, h, dist, label, rowScale)

                fun distanceFrom(source: Int, x: Int, y: Int): Double {
                    var dx = abs(x - source % w)
                    dx = min(dx, w - dx)
                    val dy = (y - source / w) * rowScale
                    return sqrt(dx * dx + dy * dy)
                }

                var worst = 0.0
                var worstAt = -1
                for (i in 0 until w * h) {
                    val x = i % w
                    val y = i / w
                    var best = Double.MAX_VALUE
                    for (s in seeds) {
                        val d = distanceFrom(s, x, y)
                        if (d < best) best = d
                    }
                    val error = abs(best - dist[i])
                    if (error > worst) { worst = error; worstAt = i }
                    // The label must name a source that really is that far away, or the boundary
                    // profiles would read the wrong pair's ground.
                    assertTrue(
                        abs(distanceFrom(label[i], x, y) - dist[i]) < 1e-3,
                        "$w x $h at row scale $rowScale, cell $i: label ${label[i]} is not at the" +
                            " reported distance ${dist[i]}"
                    )
                }
                println(
                    ("JFA $w x $h, ${seeds.size} sources, a row worth %.2f of a column: worst" +
                        " error against brute force %.6f cell widths (at $worstAt)")
                        .format(rowScale, worst)
                )
                assertTrue(
                    worst < 1e-3,
                    "$w x $h at row scale $rowScale: jump flooding was off by $worst cell widths"
                )
            }
        }
    }

    /**
     * Exact against brute force on the sources the pipeline hands it: every land cell of a mask
     * shaped like a coastline, and the two three-source layouts a second reading of the flood found
     * it wrong on.
     *
     * `JumpFloodDistance` says the plain flood "finds it exact, not merely close", and the scattered
     * draws above are all that claim rested on. The shelf, the belts and the ice all flood from a
     * land mask, whose sources come in a solid body with a ragged edge, so that is what is drawn
     * here: blobs of a smooth random field on two grid shapes, at both row scales, four seeds each.
     * The two layouts are the ones the audit found by hand — on a 64-cell square grid, sources at
     * cells 1254, 298 and 1503 at a row scale of a half, where cell 224 is handed 298 at the root of
     * 100.25 though 1254 stands exactly ten widths away; and sources 3750, 2670 and 2798 at a row
     * scale of one, where cell 4032 is handed a squared distance of 724 against a true 701. Whatever
     * the halving schedule cannot reach is counted here and the clause fails on the first cell off
     * by more than float rounding.
     *
     * It fails today, and that is Audit III's finding A-I11:
     * the flood is wrong on a few cells in several thousand, by a fraction of a cell width. It is
     * kept running as a known failure rather than loosened, and the fix that makes the flood exact —
     * or the change that states it as approximate with a bound — turns it back on.
     */
    @Test
    fun `jump flooding is exact on a coastline's sources and on the known counterexamples`() {
        KnownFailures.expect(
            "A-I11: the plain jump flood is not exact on land-mask sources",
            "three sources, row scale 0.5 (32,3) 0.0125, " +
                "three sources, row scale 1 (0,63) 0.4308, " +
                "three sources, row scale 1 (1,63) 0.1272, " +
                "96 x 96 blobs seed 2, row scale 0.5 (51,28) 0.1325, " +
                "96 x 96 blobs seed 2, row scale 0.5 (51,29) 0.1136, " +
                "96 x 96 blobs seed 2, row scale 0.5 (16,42) 0.0756, " +
                "96 x 96 blobs seed 2, row scale 0.5 (16,43) 0.0279, " +
                "96 x 96 blobs seed 3, row scale 0.5 (70,4) 0.0756, " +
                "96 x 96 blobs seed 3, row scale 0.5 (70,5) 0.0279, " +
                "96 x 96 blobs seed 4, row scale 0.5 (47,2) 0.0232, " +
                "128 x 64 blobs seed 3, row scale 0.5 (56,21) 0.0279"
        ) {
            val misses = ArrayList<Miss>()
            misses += nearestSourceMisses(64, 64, listOf(1254, 298, 1503), equirectangularCells, "three sources, row scale 0.5")
            misses += nearestSourceMisses(64, 64, listOf(3750, 2670, 2798), squareCells, "three sources, row scale 1")
            listOf(96 to 96, 128 to 64).forEach { (w, h) ->
                listOf(squareCells, equirectangularCells).forEach { rowScale ->
                    (1L..4L).forEach { seed ->
                        val land = blobMask(w, h, seed)
                        val sources = (0 until w * h).filter { land[it] }
                        misses += nearestSourceMisses(w, h, sources, rowScale, "$w x $h blobs seed $seed, row scale $rowScale")
                    }
                }
            }
            val worst = misses.maxByOrNull { it.errorCells }
            println(
                "JFA coastline sources: ${misses.size} cells off the brute-force nearest source" +
                    (worst?.let { ", worst %.4f cell widths at (%d,%d) on %s".format(it.errorCells, it.column, it.row, it.fixture) } ?: "")
            )
            misses.groupBy { it.fixture }.forEach { (fixture, off) -> println("JFA   $fixture: ${off.size} cells off") }
            if (worst != null) {
                throw RecordedViolation(
                    "jump flooding handed ${misses.size} cells a source that is not their nearest, the " +
                        "worst by ${worst.errorCells} cell widths at (${worst.column},${worst.row}) on ${worst.fixture}",
                    misses.joinToString { String.format(Locale.ROOT, "%s (%d,%d) %.4f", it.fixture, it.column, it.row, it.errorCells) }
                )
            }
        }
    }

    private class Miss(val fixture: String, val column: Int, val row: Int, val errorCells: Double)

    /**
     * Every cell [JumpFloodDistance.run] answers with a distance off the true nearest of [sources]
     * by more than float rounding, the truth being brute force over the sources that can be
     * nearest: a source with every neighbour a source is never the nearest to anything outside, so
     * only the edge of a solid mask is searched.
     */
    private fun nearestSourceMisses(
        w: Int,
        h: Int,
        sources: List<Int>,
        rowScale: Double,
        fixture: String
    ): List<Miss> {
        val isSource = BooleanArray(w * h).also { mask -> sources.forEach { mask[it] = true } }
        val dist = FloatArray(w * h) { if (isSource[it]) 0f else JumpFloodDistance.INFINITE }
        val label = IntArray(w * h) { if (isSource[it]) it else -1 }
        JumpFloodDistance.run(w, h, dist, label, rowScale)

        val edge = sources.filter { cell ->
            val x = cell % w
            val y = cell / w
            (-1..1).any { dy ->
                (-1..1).any { dx ->
                    val ny = y + dy
                    ny in 0 until h && !isSource[ny * w + (x + dx + w) % w]
                }
            }
        }
        val misses = ArrayList<Miss>()
        for (cell in 0 until w * h) {
            if (isSource[cell]) continue
            val x = cell % w
            val y = cell / w
            var best = Double.MAX_VALUE
            for (source in edge) {
                var dx = abs(x - source % w)
                dx = min(dx, w - dx)
                val dy = (y - source / w) * rowScale
                val d = sqrt(dx.toDouble() * dx + dy * dy)
                if (d < best) best = d
            }
            val error = abs(best - dist[cell])
            if (error > FLOAT_ROUNDING_CELLS) misses += Miss(fixture, x, y, error)
        }
        return misses
    }

    /**
     * Land shaped like a coastline: a smooth random field on a lattice eight cells apart, blended
     * between its corners and cut at its middle, so the land comes in bodies with ragged edges.
     */
    private fun blobMask(w: Int, h: Int, seed: Long): BooleanArray {
        val lattice = 8
        val across = w / lattice + 1
        val down = h / lattice + 2
        val random = Random(seed)
        val corners = DoubleArray(across * down) { random.nextDouble() }
        fun corner(i: Int, j: Int) = corners[(j.coerceAtMost(down - 1)) * across + i % across]
        return BooleanArray(w * h) { cell ->
            val u = (cell % w).toDouble() / lattice
            val v = (cell / w).toDouble() / lattice
            val i = u.toInt()
            val j = v.toInt()
            val fu = u - i
            val fv = v - j
            val top = corner(i, j) * (1 - fu) + corner(i + 1, j) * fu
            val bottom = corner(i, j + 1) * (1 - fu) + corner(i + 1, j + 1) * fu
            top * (1 - fv) + bottom * fv > 0.5
        }
    }

    @Test
    fun `a lone source has round contours where the chamfer transform has octagonal ones`() {
        val size = 256
        val radius = 40.0

        fun field(transform: (Int, Int, FloatArray, IntArray) -> Unit): FloatArray {
            val dist = FloatArray(size * size) { JumpFloodDistance.INFINITE }
            val label = IntArray(size * size) { -1 }
            val centre = (size / 2) * size + size / 2
            dist[centre] = 0f
            label[centre] = centre
            transform(size, size, dist, label)
            return dist
        }

        // Sixteen bearings out from the source, stopping at the cell where the field first reads
        // past `radius`; nearest-cell sampling, the way every stage reads a field.
        fun radii(dist: FloatArray): DoubleArray {
            val cx = (size / 2).toFloat()
            val cy = (size / 2).toFloat()
            return DoubleArray(16) { k ->
                val theta = 2.0 * PI * k / 16.0
                val dx = cos(theta).toFloat()
                val dy = sin(theta).toFloat()
                var r = 0f
                while (r < size / 3f) {
                    val xi = (cx + dx * r).toInt().coerceIn(0, size - 1)
                    val yi = (cy + dy * r).toInt().coerceIn(0, size - 1)
                    if (dist[yi * size + xi] > radius) break
                    r += 0.05f
                }
                r.toDouble()
            }
        }

        val jfa = eightFoldRelativeAmplitude(radii(field(JumpFloodDistance::run)))
        val chamfer = eightFoldRelativeAmplitude(radii(field(DistanceTransform::run)))
        println(
            "G4 lone source, iso-contour at $radius cells read at 16 bearings: " +
                "jump flood eight-fold amplitude %.4f, chamfer %.4f".format(jfa, chamfer)
        )

        assertTrue(
            jfa < roundnessFloor,
            "the jump-flooded field's contour has an eight-fold component of $jfa, " +
                "wanted under $roundnessFloor"
        )
        assertTrue(
            chamfer > roundnessFloor,
            "the chamfer control should fail the same measurement; it read $chamfer"
        )
    }

    /**
     * What the exactness costs, at the three resolutions the app offers. Reported, not asserted:
     * a timing that failed a build would fail it on whatever else the machine was doing.
     *
     * The mask is a band of land across the middle of the grid, so every cell has a nearest source
     * at a realistic distance and the flood has real work to do at every step of its schedule.
     */
    @Test
    fun `reports what the transform costs at each resolution`() {
        listOf(512, 1024, 2048).forEach { size ->
            val land = BooleanArray(size * size) { i ->
                val y = i / size
                y > size * 4 / 10 && y < size * 6 / 10
            }

            fun time(transform: (Int, Int, FloatArray, IntArray) -> Unit): Double {
                var best = Double.MAX_VALUE
                repeat(3) {
                    val dist = FloatArray(size * size) { JumpFloodDistance.INFINITE }
                    val label = IntArray(size * size) { -1 }
                    for (i in 0 until size * size) {
                        if (land[i]) { dist[i] = 0f; label[i] = i }
                    }
                    val started = System.nanoTime()
                    transform(size, size, dist, label)
                    val took = (System.nanoTime() - started) / 1e6
                    if (took < best) best = took
                }
                return best
            }

            val jfa = time(JumpFloodDistance::run)
            val chamfer = time(DistanceTransform::run)
            println(
                "G4 timing at $size: jump flood %.0f ms, chamfer %.0f ms (%.1fx), %d cores"
                    .format(jfa, chamfer, jfa / chamfer, Runtime.getRuntime().availableProcessors())
            )
        }
    }

    /** DFT magnitude at the eighth harmonic of a 16-sample series, relative to its mean. */
    private fun eightFoldRelativeAmplitude(radii: DoubleArray): Double {
        val n = radii.size
        val mean = radii.average()
        var re = 0.0
        var im = 0.0
        for (k in 0 until n) {
            val theta = 2.0 * PI * 8 * k / n
            re += radii[k] * cos(theta)
            im += radii[k] * sin(theta)
        }
        val amp = 2.0 * sqrt(re * re + im * im) / n
        return if (mean == 0.0) 0.0 else amp / mean
    }
}
