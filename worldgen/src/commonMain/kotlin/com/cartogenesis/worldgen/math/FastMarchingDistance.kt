package com.cartogenesis.worldgen.math

import kotlin.math.sqrt

/**
 * The distance from source cells to every cell reachable from them through permitted cells, on
 * the ground: the eikonal equation `|∇d| = 1` solved by fast marching (Sethian 1996, *PNAS* 93,
 * 1591-1595), on the sphere the map is drawn from.
 *
 * Fast marching and not a walk over the grid's neighbors, which would measure an octagonal metric
 * and draw its facets into whatever reads the distance (see [DistanceTransform]). Each cell's
 * distance is the upwind solution of `((d - a)/Δx)² + ((d - b)/Δy)² = 1` from its settled
 * neighbors across and along, so a front from a straight source line at any bearing is carried
 * exactly, the errors being first order and confined to where a front turns a corner or spreads
 * from a point. A path steps only between cells sharing a side, so two permitted cells touching at
 * a corner alone are not joined: a strip of forbidden cells a single cell wide, even on a diagonal,
 * keeps its two sides apart.
 *
 * The grid is the sphere's ([GroundFrame]): `Δx` is the row's own step east, the equator's cell
 * width times the cosine of its latitude, and `Δy` the row's height, the same on every row; the
 * equation in longitude and latitude on a sphere is this one with those spacings, since the two
 * directions are orthogonal everywhere. Columns wrap, and the neighbor along the meridian past a
 * pole is the cell half a turn round on the same row ([GroundFrame.northOf]), so a march crosses a
 * pole as the ground does. On the sheet a step east was the equator's at every row, a polar front
 * ran `1 / cos(latitude)` too slowly east to west, and a passage across a pole was no passage.
 *
 * It stays on the processor. A heap march settles one cell at a time in the order of its distance,
 * which is sequential by construction; what is per-cell about it is the update, three square roots
 * a cell, which a card would wait on the heap for (docs/DESIGN_LEDGER.md, TH1-3e1, for its cost).
 */
object FastMarchingDistance {

    /** The distance of a cell no path reaches. */
    const val UNREACHED = Float.POSITIVE_INFINITY

    /**
     * Fills [distance] with each permitted cell's distance on the ground from the nearest source,
     * in kilometers times [unitsPerKm] (1, kilometers, by default), [UNREACHED] where no path
     * through permitted cells reaches it. [distance] comes in holding zero at the sources, a
     * cell's own head start where a source stands off by one, and [UNREACHED] elsewhere;
     * [permitted] says which cells a path may cross, and a source's own entry is not read.
     */
    fun run(frame: GroundFrame, distance: FloatArray, permitted: BooleanArray, unitsPerKm: Double = 1.0) =
        march(frame, distance, permitted, unitsPerKm, slowness = null, label = null)

    /**
     * [run] with a cost per unit of ground that varies from cell to cell: the eikonal equation
     * `|∇d| = slowness` (Sethian 1996), so [distance] comes out as the least integral of [slowness]
     * along any path, in [slowness]'s unit times kilometers times [unitsPerKm]. A front whose height
     * falls by a gradient that depends on the ground it crosses is this with the gradient as the
     * slowness and [unitsPerKm] a thousand, the gradient's run being in meters.
     *
     * [label] comes in holding each source's own label and anything at all elsewhere, and goes out
     * holding, at every cell reached, the label of the source its value came from: that of the
     * settled neighbor, across or along, its upwind solution leaned on more.
     */
    fun runWeighted(
        frame: GroundFrame,
        distance: FloatArray,
        permitted: BooleanArray,
        slowness: FloatArray,
        label: IntArray,
        unitsPerKm: Double = 1.0
    ) = march(frame, distance, permitted, unitsPerKm, slowness, label)

    /**
     * The arrival at [cell] that one eikonal update gives from its [settled] neighbors across and
     * along, a step costing [costPerKm] per kilometer of the ground there ([runWeighted]'s slowness
     * times its unit), across at the row's own spacing: for a caller that runs a march of its own and
     * settles its cells by rules of its own, so its fronts keep this march's freedom from the grid's
     * bearings. [leanedOn] is scratch, one entry, as [upwind] uses it.
     */
    fun arrivalFrom(
        cell: Int,
        frame: GroundFrame,
        arrival: FloatArray,
        settled: BooleanArray,
        costPerKm: Double,
        leanedOn: IntArray
    ): Float {
        val row = frame.rowOf(cell)
        return upwind(cell, frame, arrival, settled, frame.eastWestStepKm[row] * costPerKm, frame.cellHeightKm * costPerKm, leanedOn)
    }

    /**
     * [arrivalFrom] with each neighbor's arrival read through [arrivalOf], which gives a neighbor's
     * arrival where the caller's front stands on it and [Double.POSITIVE_INFINITY] where it does not:
     * for a march whose fronts each lean only on cells of their own, on a clock of their own. The
     * neighbors read are the four across and along, the one along past a pole included, as
     * [arrivalFrom] reads them. Returns [Double.POSITIVE_INFINITY] where no neighbor is the front's.
     */
    inline fun arrivalFromNeighbours(
        cell: Int,
        frame: GroundFrame,
        costPerKm: Double,
        arrivalOf: (Int) -> Double
    ): Double {
        val cellsAcross = frame.cellsAcross
        val row = cell / cellsAcross
        val column = cell - row * cellsAcross
        val east = row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1
        val west = row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1
        val across = minOf(arrivalOf(east), arrivalOf(west))
        val along = minOf(arrivalOf(frame.northOf(cell)), arrivalOf(frame.southOf(cell)))
        return upwindSolution(across, along, frame.eastWestStepKm[row] * costPerKm, frame.cellHeightKm * costPerKm)
    }

    /**
     * The eikonal update from the nearer settled neighbor across, at [across], and the nearer
     * along, at [along], either infinite where none is settled: the two-sided solution of
     * `((d - a)/Δx)² + ((d - b)/Δy)² = 1` where both are settled and it comes out no nearer than
     * either, the one-sided one otherwise. [cellWidth] and [cellHeight] are the steps across and
     * along at the cell, in the unit the arrivals are in.
     */
    fun upwindSolution(across: Double, along: Double, cellWidth: Double, cellHeight: Double): Double {
        val oneSided = minOf(across + cellWidth, along + cellHeight)
        if (across == Double.POSITIVE_INFINITY || along == Double.POSITIVE_INFINITY) return oneSided
        val widthSquared = cellWidth * cellWidth
        val heightSquared = cellHeight * cellHeight
        val discriminant = widthSquared + heightSquared - (across - along) * (across - along)
        if (discriminant < 0.0) return oneSided
        val twoSided = (across * heightSquared + along * widthSquared + cellWidth * cellHeight * sqrt(discriminant)) /
            (widthSquared + heightSquared)
        return if (twoSided >= maxOf(across, along)) twoSided else oneSided
    }

    private fun march(
        frame: GroundFrame,
        distance: FloatArray,
        permitted: BooleanArray,
        unitsPerKm: Double,
        slowness: FloatArray?,
        label: IntArray?
    ) {
        val cellsAcross = frame.cellsAcross
        val cells = frame.cellCount
        require(distance.size == cells && permitted.size == cells) { "the arrays must be the frame's" }
        val settled = BooleanArray(cells) { distance[it] == 0f }
        val heap = LongMinHeap()
        val leanedOn = IntArray(1)
        val stepAlong = frame.cellHeightKm * unitsPerKm
        // A non-negative float's bits order as the float does, so the distance leads the key.
        fun key(value: Float, cell: Int) = (value.toRawBits().toLong() shl 32) or cell.toLong()
        fun offer(cell: Int) {
            val scale = slowness?.get(cell)?.toDouble() ?: 1.0
            val stepAcross = frame.eastWestStepKm[cell / cellsAcross] * unitsPerKm
            val tentative = upwind(cell, frame, distance, settled, stepAcross * scale, stepAlong * scale, leanedOn)
            if (tentative < distance[cell]) {
                distance[cell] = tentative
                if (label != null && leanedOn[0] >= 0) label[cell] = label[leanedOn[0]]
                heap.push(key(tentative, cell))
            }
        }
        fun open(to: Int) = permitted[to] && !settled[to]
        fun offerNeighbors(cell: Int) {
            val row = cell / cellsAcross
            val column = cell - row * cellsAcross
            val east = row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1
            val west = row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1
            val north = frame.northOf(cell)
            val south = frame.southOf(cell)
            if (open(east)) offer(east)
            if (open(west)) offer(west)
            if (open(north)) offer(north)
            if (open(south)) offer(south)
        }
        for (cell in 0 until cells) {
            if (settled[cell]) offerNeighbors(cell)
            // A source standing off by a distance of its own waits its turn as any reached cell does.
            else if (distance[cell] < UNREACHED) heap.push(key(distance[cell], cell))
        }
        while (!heap.isEmpty()) {
            val entry = heap.pop()
            val cell = (entry and CELL_MASK).toInt()
            if (settled[cell]) continue
            settled[cell] = true
            offerNeighbors(cell)
        }
    }

    /**
     * The upwind solution at [cell] from its settled neighbors: `a` the nearer across, `b` the
     * nearer along the meridian, past a pole included; the two-sided solution where both are
     * settled and it comes out no nearer than either, the one-sided one otherwise. [leanedOn] gets
     * whichever of the two the solution leans on more, the nearer.
     */
    private fun upwind(
        cell: Int,
        frame: GroundFrame,
        distance: FloatArray,
        settled: BooleanArray,
        cellWidth: Double,
        cellHeight: Double,
        leanedOn: IntArray
    ): Float {
        val cellsAcross = frame.cellsAcross
        val row = cell / cellsAcross
        val column = cell - row * cellsAcross
        val east = row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1
        val west = row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1
        val north = frame.northOf(cell)
        val south = frame.southOf(cell)
        var across = Double.POSITIVE_INFINITY
        var acrossCell = -1
        if (settled[east]) {
            across = distance[east].toDouble()
            acrossCell = east
        }
        if (settled[west] && distance[west] < across) {
            across = distance[west].toDouble()
            acrossCell = west
        }
        var along = Double.POSITIVE_INFINITY
        var alongCell = -1
        if (settled[north]) {
            along = distance[north].toDouble()
            alongCell = north
        }
        if (settled[south] && distance[south] < along) {
            along = distance[south].toDouble()
            alongCell = south
        }
        leanedOn[0] = if (across + cellWidth <= along + cellHeight) acrossCell else alongCell
        return upwindSolution(across, along, cellWidth, cellHeight).toFloat()
    }

    /** The low half of a heap entry, where the cell's index is kept. */
    private const val CELL_MASK = 0xFFFF_FFFFL
}
