package com.cartogenesis.worldgen.math

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.concurrent.parallelism
import kotlin.math.sqrt

/**
 * Distance to the nearest source cell, with nearest-source label propagation, by jump flooding:
 * on the ground, the great circle on the sphere the map is drawn from ([run] with a
 * [GroundFrame]), or on the sheet, Euclidean in cells ([run] with a width and a height).
 *
 * **On the ground** is what the generator measures with. A candidate is scored by the haversine of
 * the great-circle angle between the two cells' centers ([GroundFrame.haversineBetween]), which
 * grows with the angle, so the flood compares keys and turns only each cell's winner into an arc in
 * kilometers, once, at the end. A step past a pole continues down the meridian half a turn round
 * ([GroundFrame.cellAt]), and the columns wrap, so the flood's neighbors are the sphere's and a
 * source by one pole is heard across it. Near a pole a row is a sliver of ground, 30 m wide at row 0
 * of 1,024, and measured on the sheet a round field there comes out `1 / cos(latitude)` too wide
 * east to west: seed 42's polar ice dome was round on the grid and 5.4 times as tall as wide on
 * the ground (docs/DESIGN_LEDGER.md, TH1-3d C and TH1-3e1).
 *
 * **On the sheet** the X axis wraps and the Y axis does not, exactly as [DistanceTransform] behaves,
 * and the answer is in cell widths. It is kept for planes, which is what the tests' canvases and
 * the instruments that read a world and Earth alike on the map are; nothing in the pipeline reads it.
 *
 * This is the drop-in replacement for the chamfer transform wherever the *distance itself* is
 * read — the marine blend's distance from water, the shelf's distance from land, the boundary
 * profiles' distance from a plate edge. A chamfer transform can only step along the eight
 * directions a square grid offers, so what it measures is an octagonal metric: it agrees with
 * Euclid along the axes and along the diagonals and overstates it by up to 8.2% at the bearings
 * in between (22.5 degrees, where a straight line of length 1 costs `(1 - t) + sqrt(2) * t`
 * to walk). Every contour of such a field is therefore an octagon rather than a circle, and every
 * feature whose width is read off that field — a plateau's rim, the shelf break — inherits the
 * facets. They are what `TODO.md` calls the octagonal streaks.
 *
 * Jump flooding propagates *the source's coordinates* rather than an accumulated path length, so
 * the distance it reports is `sqrt(dx^2 + dy^2)` to a real cell: no metric error at all, only the
 * risk that a cell never hears about the source that is actually nearest. That risk is what the
 * halving step schedule addresses — a cell looks at its eight neighbours `step` cells away, then
 * `step / 2`, and so on — and the schedule here brackets the standard one with a step-1 pass at
 * each end (the "1+JFA+1" variant), which repairs the thin diagonal wedges plain JFA is known to
 * leave. `JumpFloodDistanceTest` checks the result against a brute-force nearest-source search on
 * randomly seeded grids and finds it exact, not merely close.
 *
 * A grid's cells need not be square, and on this project's they are not: an equirectangular map is
 * twice as wide as it is tall, so at 512 by 512 a cell is 23.4 km across and 11.7 km down. Distance
 * measured in cells is therefore not distance on the ground, and a caller that wants the ground's
 * answer passes [run]'s `cellHeightInCellWidths`, which scales the y term of every comparison the
 * flood makes. At 1 the answer is in cells, as it always was.
 *
 * Deterministic: on the sheet the whole search is comparisons of squared distances, which are
 * exact in a double for any grid this program draws and for a row scale of 1 are exactly the
 * integers they used to be; on the ground it compares haversines built from the frame's tables,
 * the same bits on every pass and every run; ties go to the lower source index; and each pass reads
 * the previous buffer and writes its own cell, so splitting the rows across cores cannot change the
 * answer.
 */
object JumpFloodDistance {

    /** Same sentinel [DistanceTransform] uses, so a call site swaps one for the other unchanged. */
    const val INFINITE = 1e18f

    /** No source has claimed this cell yet, in the buffers the flood passes between each other. */
    private const val NO_SOURCE = -1

    /** Extra step-1 passes a weighted flood gets at the end of the schedule. See [run]. */
    private const val WEIGHTED_REPAIR_PASSES = 4

    /**
     * A block of the map's cells a flood runs over: [columns] by [rows] cells from map column
     * [firstColumn] and map row [firstRow], each cell measured where it stands on the sphere.
     *
     * The whole map ([whole]) wraps east to west and continues across both poles. A window narrower
     * than the map is a crop of it: its columns keep the map's longitudes, and so their spacing on
     * the ground, but do not wrap round the crop, and its edges are edges, not poles. A window as
     * wide as the map is a band of whole rows, which wraps, and continues across a pole only where
     * its first or last row is the map's.
     */
    class Window(
        val frame: GroundFrame,
        val firstColumn: Int,
        val firstRow: Int,
        val columns: Int,
        val rows: Int
    ) {
        init {
            require(columns in 1..frame.cellsAcross) { "a window is 1 to ${frame.cellsAcross} columns (got $columns)" }
            require(rows >= 1 && firstRow >= 0 && firstRow + rows <= frame.cellsDown) {
                "a window's rows lie on the map (got $rows from row $firstRow of ${frame.cellsDown})"
            }
        }

        val cellCount: Int get() = columns * rows

        /** Whether the window is whole rows of the map, whose columns wrap. */
        val wraps: Boolean = columns == frame.cellsAcross

        /** Whether a step north of the window's first row crosses the north pole. */
        val crossesTheNorthPole: Boolean = wraps && firstRow == 0

        /** Whether a step south of the window's last row crosses the south pole. */
        val crossesTheSouthPole: Boolean = wraps && firstRow + rows == frame.cellsDown

        /** The map column of each of the window's columns. */
        internal val mapColumn: IntArray = IntArray(columns) { (firstColumn + it).mod(frame.cellsAcross) }

        /** The cosine of the latitude of each of the window's rows. */
        internal val cosLatitude: DoubleArray = DoubleArray(rows) { frame.cosLatitude[firstRow + it] }

        /** The map's cell under the window's cell [windowCell]. */
        fun mapCellOf(windowCell: Int): Int =
            (firstRow + windowCell / columns) * frame.cellsAcross + mapColumn[windowCell % columns]

        /** The haversine between the centers of the window's cell at ([column], [row]) and its cell [source]. */
        internal fun haversine(column: Int, row: Int, source: Int): Double {
            val sourceRow = source / columns
            var rowGap = row - sourceRow
            if (rowGap < 0) rowGap = -rowGap
            return frame.sinSquaredHalfRowGap[rowGap] + cosLatitude[row] * cosLatitude[sourceRow] *
                frame.sinSquaredHalfColumnGap[frame.columnGap(mapColumn[column], mapColumn[source - sourceRow * columns])]
        }

        companion object {
            /** The whole map, wrapping and continuing across both poles. */
            fun whole(frame: GroundFrame): Window = Window(frame, 0, 0, frame.cellsAcross, frame.cellsDown)
        }
    }

    /**
     * The great-circle distance on the ground from every cell of the map to the nearest source.
     *
     * @param distanceKm pre-seeded with 0 at source cells and [INFINITE] elsewhere; overwritten with
     *   the great-circle distance from each cell's center to its nearest source's, in kilometers.
     *   Cells with no source anywhere keep [INFINITE].
     * @param label pre-seeded with a source id at source cells and -1 elsewhere; overwritten with
     *   the id of the nearest source, carried as the sheet's flood carries it.
     * @param cost what each cell is really looking for the nearest of, given a candidate source and
     *   the square of the great-circle distance to it in kilometers, computed at each candidate as
     *   it is weighed; null, the default, is the distance itself. An additively weighted flood, as
     *   the sheet's is, and like it not exact: the schedule can miss a source whose cost only just
     *   wins, and its repair passes spread only winners already held, a cell a pass, so they narrow
     *   what is missed without proving it gone. `JumpFloodDistanceTest` measures it against brute
     *   force.
     */
    fun run(
        frame: GroundFrame,
        distanceKm: FloatArray,
        label: IntArray,
        cost: ((Int, Double) -> Double)? = null
    ) = floodOnTheGround(Window.whole(frame), distanceKm, label, cost)

    /**
     * [run] over [window] alone, the plain flood: [distanceKm] and [label] are the window's,
     * row-major over its [Window.columns] by [Window.rows] cells, and the distances are the
     * ground's between the map cells the window's stand on. A source outside the window is not seen.
     */
    fun runOnWindow(window: Window, distanceKm: FloatArray, label: IntArray) =
        floodOnTheGround(window, distanceKm, label, cost = null)

    private fun floodOnTheGround(
        window: Window,
        distanceKm: FloatArray,
        label: IntArray,
        cost: ((Int, Double) -> Double)?
    ) {
        val cellCount = window.cellCount
        require(distanceKm.size == cellCount && label.size == cellCount) { "the arrays must be the window's" }
        val seedLabel = label.copyOf()
        var nearestSource = IntArray(cellCount) { if (distanceKm[it] == 0f) it else NO_SOURCE }
        if (nearestSource.none { it >= 0 }) return
        var nextNearestSource = IntArray(cellCount)
        // Each cell's key for the winner it holds, carried from pass to pass so a winner is weighed
        // once at a cell and not again every pass; NaN until it is weighed.
        var keyOfNearest = DoubleArray(cellCount) { Double.NaN }
        var nextKeyOfNearest = DoubleArray(cellCount)
        for (stepCells in passSchedule(window.columns, window.rows, weighted = cost != null)) {
            groundPass(window, stepCells, cost, nearestSource, keyOfNearest, nextNearestSource, nextKeyOfNearest)
            val previous = nearestSource
            nearestSource = nextNearestSource
            nextNearestSource = previous
            val previousKeys = keyOfNearest
            keyOfNearest = nextKeyOfNearest
            nextKeyOfNearest = previousKeys
        }
        finish(window, nearestSource, distanceKm, seedLabel, label)
    }

    /**
     * The distances and labels a flood's winners give, its last step: each cell's arc in
     * kilometers to its winner, [nearestSource] being the winner's cell index or -1, and the label
     * [label] was seeded with at the winner. For a device that floods on the card
     * ([com.cartogenesis.worldgen.pipeline.DistanceAccelerator]) and answers winners: the same step
     * the processor's own flood ends with, so where the two pick the same winners they give the
     * same bits. [distanceKm] and [label] come in seeded as [run] takes them.
     */
    fun fromNearestSources(frame: GroundFrame, nearestSource: IntArray, distanceKm: FloatArray, label: IntArray) =
        finish(Window.whole(frame), nearestSource, distanceKm, label.copyOf(), label)

    private fun finish(window: Window, nearestSource: IntArray, distanceKm: FloatArray, seedLabel: IntArray, label: IntArray) {
        val frame = window.frame
        for (cell in 0 until window.cellCount) {
            val source = nearestSource[cell]
            if (source < 0) continue
            distanceKm[cell] = frame.arcKm(window.haversine(cell % window.columns, cell / window.columns, source)).toFloat()
            label[cell] = seedLabel[source]
        }
    }

    /**
     * The step of each pass of a flood over [columns] by [rows] cells, in cells, as [run] takes
     * them: a step-1 pass, the halving powers of two from the first at or above half the larger
     * side, a second step-1 pass, and for a [weighted] flood its repair passes. For a device that
     * runs the passes itself, so it runs these.
     */
    fun passSchedule(columns: Int, rows: Int, weighted: Boolean): IntArray =
        schedule(columns, rows) + IntArray(if (weighted) WEIGHTED_REPAIR_PASSES else 0) { 1 }

    /**
     * One flood pass on the ground: every cell adopts the nearest of its own source and the sources
     * held by the eight cells [stepCells] away on the sphere, across the seam and the poles where
     * the window reaches them, writing the winner into [nextNearestSource].
     */
    private fun groundPass(
        window: Window,
        stepCells: Int,
        cost: ((Int, Double) -> Double)?,
        nearestSource: IntArray,
        keyOfNearest: DoubleArray,
        nextNearestSource: IntArray,
        nextKeyOfNearest: DoubleArray
    ) {
        val columns = window.columns
        val rows = window.rows
        val halfTurn = window.frame.halfTurnColumns
        // Reads `nearestSource`, writes only its own cell of `nextNearestSource`, so the rows split
        // cleanly and the result does not depend on how they were split. Each worker takes every
        // [groups]th row rather than a block of rows: a cell whose eight candidates all hold its
        // own winner costs nothing, so the work stands where winners change, about the sources,
        // and a block of rows over a polar sheet held all of a weighted flood's while the others
        // waited.
        val groups = minOf(rows, parallelism())
        parallelChunks(0, groups) { firstGroup, endGroup ->
            for (group in firstGroup until endGroup) for (row in group until rows step groups) {
                for (column in 0 until columns) {
                    val cell = row * columns + column
                    var best = nearestSource[cell]
                    val heldKey = keyOfNearest[cell]
                    var bestKey = when {
                        best < 0 -> Double.MAX_VALUE
                        heldKey.isNaN() -> groundKey(window, column, row, best, cost)
                        else -> heldKey
                    }
                    for (rowStep in -1..1) {
                        var neighbourRow = row + rowStep * stepCells
                        // Past a pole the meridian goes on half a turn round: k rows north of row
                        // r < k is row k - r - 1 there ([GroundFrame.cellAt]).
                        var turn = 0
                        if (neighbourRow < 0) {
                            if (!window.crossesTheNorthPole) continue
                            neighbourRow = -neighbourRow - 1
                            turn = halfTurn
                        } else if (neighbourRow >= rows) {
                            if (!window.crossesTheSouthPole) continue
                            neighbourRow = 2 * rows - neighbourRow - 1
                            turn = halfTurn
                        }
                        if (neighbourRow < 0 || neighbourRow >= rows) continue
                        val neighbourRowStart = neighbourRow * columns
                        for (columnStep in -1..1) {
                            if (columnStep == 0 && rowStep == 0) continue
                            var neighbourColumn = column + columnStep * stepCells + turn
                            if (window.wraps) {
                                neighbourColumn %= columns
                                if (neighbourColumn < 0) neighbourColumn += columns
                            } else if (neighbourColumn < 0 || neighbourColumn >= columns) {
                                continue
                            }
                            val candidate = nearestSource[neighbourRowStart + neighbourColumn]
                            if (candidate < 0 || candidate == best) continue
                            val candidateKey = groundKey(window, column, row, candidate, cost)
                            // Ties to the lower cell index, as on the sheet: which one wins decides the label.
                            if (candidateKey < bestKey || (candidateKey == bestKey && candidate < best)) {
                                bestKey = candidateKey
                                best = candidate
                            }
                        }
                    }
                    nextNearestSource[cell] = best
                    nextKeyOfNearest[cell] = if (best < 0) Double.NaN else bestKey
                }
            }
        }
    }

    /**
     * What one candidate is worth at a cell on the ground: the haversine to it, which orders as the
     * distance does, or what [cost] makes of the squared arc in kilometers.
     */
    private fun groundKey(
        window: Window,
        column: Int,
        row: Int,
        source: Int,
        cost: ((Int, Double) -> Double)?
    ): Double {
        val haversine = window.haversine(column, row, source)
        if (cost == null) return haversine
        val arcKm = window.frame.arcKm(haversine)
        return cost(source, arcKm * arcKm)
    }

    /**
     * The flood on the sheet: Euclidean in cells, a row counting [cellHeightInCellWidths] of a
     * column, for planes and for the instruments that read the map. The pipeline measures on the
     * ground ([run] with a [GroundFrame]).
     *
     * @param dist pre-seeded with 0 at source cells and [INFINITE] elsewhere; overwritten with the
     *   distance to the nearest source, in *cell widths*. Cells with no source anywhere keep
     *   [INFINITE]. Multiplying by `WorldGenConfig.cellWidthKm` turns the answer into kilometres,
     *   whatever the row scale.
     * @param label pre-seeded with a source id at source cells and -1 elsewhere; overwritten with
     *   the id of the nearest source. The id is whatever the caller seeded — a cell index, a plate
     *   id — and is carried, not recomputed.
     * @param cost what each cell is really looking for the nearest of, given a candidate source
     *   and the squared distance to it in cell widths; null, the default, is the distance itself
     *   and the flood is the plain Euclidean one described above. A cost that *adds* something to
     *   the source — a height the source stands at, a head start it was given — makes this an
     *   additively weighted flood, whose regions are no longer Voronoi cells and whose winner at a
     *   cell need not be the source nearest it. `dist` and `label` still come back measured to and
     *   named after the winner. Such a flood is not exact the way the plain one is: the schedule
     *   can miss a source whose cost only just wins, and what that leaves is a cell whose answer is
     *   a little too large rather than one that is wrong about which source exists. See
     *   `IceSheet.marginDistanceKm` for the case it was added for.
     * @param cellHeightInCellWidths how tall a row is as a fraction of how wide a column is —
     *   `cellHeightKm / cellWidthKm`, a half on this project's grids. At 1 the flood measures in
     *   cells and every figure is exactly what it was before the parameter existed; below 1 a step
     *   down the map counts for less than a step across it, which is what makes the distance a
     *   length on the ground rather than a count of cells.
     */
    fun run(
        width: Int,
        height: Int,
        dist: FloatArray,
        label: IntArray,
        cellHeightInCellWidths: Double = 1.0,
        cost: ((Int, Double) -> Double)? = null
    ) {
        val cellCount = width * height
        if (cellCount == 0) return

        // The labels as the caller seeded them. The flood itself moves cell indices, because it
        // needs the source's coordinates to measure to; the label is looked up at the end.
        val seedLabel = label.copyOf()

        var nearestSource = IntArray(cellCount) { if (dist[it] == 0f) it else NO_SOURCE }
        var anySource = false
        for (cell in 0 until cellCount) {
            if (nearestSource[cell] >= 0) { anySource = true; break }
        }
        if (!anySource) return

        var nextNearestSource = IntArray(cellCount)
        // A weighted flood is not exact, and what it leaves behind is a cell that never heard of
        // the source that only just beats the one it has. Each extra step-1 pass hands a cell
        // every answer its neighbours hold, so a source that won one cell reaches its neighbour,
        // then that one's neighbour: the repair spreads one cell per pass. Four of them close the
        // narrow wedges a halving schedule leaves without costing what another halving would, and
        // on `IceSheetTest`'s five worlds they take the surface steps over the profile's own
        // ceiling from 42 and 22 to what the clause now measures. The plain flood is exact
        // already, by `JumpFloodDistanceTest`'s brute-force check, so it pays for none of them.
        val repairs = if (cost == null) 0 else WEIGHTED_REPAIR_PASSES
        for (stepCells in schedule(width, height) + IntArray(repairs) { 1 }) {
            pass(
                width, height, stepCells, cellHeightInCellWidths, cost,
                nearestSource, nextNearestSource
            )
            val previous = nearestSource
            nearestSource = nextNearestSource
            nextNearestSource = previous
        }

        for (cell in 0 until cellCount) {
            val source = nearestSource[cell]
            if (source < 0) continue
            val squared =
                squaredDistance(width, cell % width, cell / width, source, cellHeightInCellWidths)
            dist[cell] = sqrt(squared).toFloat()
            label[cell] = seedLabel[source]
        }
    }

    /**
     * A step-1 pass, then the halving powers of two, then a second step-1 pass, in cells.
     *
     * The powers start at the first one at or above half the larger side, which is what makes the
     * flood reach across the whole grid; the two step-1 passes at the ends are cheap insurance
     * against the small errors the bare schedule leaves.
     */
    private fun schedule(width: Int, height: Int): IntArray {
        var largestStepCells = 1
        while (largestStepCells < maxOf(width, height) / 2) {
            largestStepCells = largestStepCells shl 1
        }

        // The two bracketing step-1 passes, plus one per halving from the largest step down to 1.
        var passCount = 2
        var stepCells = largestStepCells
        while (stepCells >= 1) { passCount++; stepCells = stepCells shr 1 }

        val steps = IntArray(passCount)
        var next = 0
        steps[next++] = 1
        stepCells = largestStepCells
        while (stepCells >= 1) { steps[next++] = stepCells; stepCells = stepCells shr 1 }
        steps[next] = 1
        return steps
    }

    /**
     * One flood pass: every cell adopts the nearest of its own source and the sources held by the
     * eight cells [stepCells] away, writing the winner into [nextNearestSource].
     */
    private fun pass(
        width: Int,
        height: Int,
        stepCells: Int,
        cellHeightInCellWidths: Double,
        cost: ((Int, Double) -> Double)?,
        nearestSource: IntArray,
        nextNearestSource: IntArray
    ) {
        // Reads `nearestSource`, writes only its own cell of `nextNearestSource`, so the rows split
        // cleanly and the result does not depend on how they were split.
        parallelChunks(0, height) { startRow, endRow ->
            for (row in startRow until endRow) {
                for (column in 0 until width) {
                    val cell = row * width + column
                    var best = nearestSource[cell]
                    var bestSquared =
                        if (best < 0) Double.MAX_VALUE
                        else keyOf(
                            width, column, row, best, cellHeightInCellWidths, cost
                        )
                    for (rowStep in -1..1) {
                        val neighbourRow = row + rowStep * stepCells
                        if (neighbourRow < 0 || neighbourRow >= height) continue
                        val neighbourRowStart = neighbourRow * width
                        for (columnStep in -1..1) {
                            if (columnStep == 0 && rowStep == 0) continue
                            var neighbourColumn = (column + columnStep * stepCells) % width
                            if (neighbourColumn < 0) neighbourColumn += width
                            val candidate = nearestSource[neighbourRowStart + neighbourColumn]
                            if (candidate < 0) continue
                            val candidateSquared = keyOf(
                                width, column, row, candidate, cellHeightInCellWidths, cost
                            )
                            // Ties to the lower cell index: two sources exactly as far away is
                            // common on a grid, and which one wins decides the label.
                            if (candidateSquared < bestSquared ||
                                (candidateSquared == bestSquared && candidate < best)
                            ) {
                                bestSquared = candidateSquared
                                best = candidate
                            }
                        }
                    }
                    nextNearestSource[cell] = best
                }
            }
        }
    }

    /**
     * What one candidate is worth at a cell: the squared distance to it, or what [cost] makes of
     * that, so the two kinds of flood differ in one expression rather than in two copies of the
     * pass.
     */
    private inline fun keyOf(
        width: Int,
        column: Int,
        row: Int,
        source: Int,
        cellHeightInCellWidths: Double,
        noinline cost: ((Int, Double) -> Double)?
    ): Double {
        val squared = squaredDistance(width, column, row, source, cellHeightInCellWidths)
        return if (cost == null) squared else cost(source, squared)
    }

    /**
     * Squared distance in cell widths from ([column], [row]) to cell [source], taking the short way
     * round in x and counting a row as [cellHeightInCellWidths] of a column.
     *
     * Squared, because the comparisons the flood makes never need the root. Both terms are whole
     * numbers of cells before the scale is applied and stay well inside a double's exact range on
     * any grid this program draws, so at a scale of 1 this is the integer arithmetic it replaced,
     * to the bit.
     */
    private fun squaredDistance(
        width: Int,
        column: Int,
        row: Int,
        source: Int,
        cellHeightInCellWidths: Double
    ): Double {
        var acrossCells = column - source % width
        if (acrossCells < 0) acrossCells = -acrossCells
        if (acrossCells > width - acrossCells) acrossCells = width - acrossCells
        val downCellWidths = (row - source / width) * cellHeightInCellWidths
        return acrossCells.toDouble() * acrossCells + downCellWidths * downCellWidths
    }
}
