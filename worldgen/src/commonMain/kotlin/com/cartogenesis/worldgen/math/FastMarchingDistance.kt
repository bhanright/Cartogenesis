package com.cartogenesis.worldgen.math

import kotlin.math.sqrt

/**
 * The distance from source cells to every cell reachable from them through permitted cells, on
 * the ground: the eikonal equation `|∇d| = 1` solved by fast marching (Sethian 1996, *PNAS* 93,
 * 1591-1595), columns wrapping and rows not.
 *
 * Fast marching and not a walk over the grid's neighbors, which would measure an octagonal metric
 * and draw its facets into whatever reads the distance (see [DistanceTransform]). Each cell's
 * distance is the upwind solution of `((d - a)/Δx)² + ((d - b)/Δy)² = 1` from its settled
 * neighbors across and along, so a front from a straight source line at any bearing is carried
 * exactly, the errors being first order and confined to where a front turns a corner or spreads
 * from a point. A path steps only between cells sharing a side, so two permitted cells touching at
 * a corner alone are not joined: a strip of forbidden cells a single cell wide, even on a diagonal,
 * keeps its two sides apart.
 */
object FastMarchingDistance {

    /** The distance of a cell no path reaches. */
    const val UNREACHED = Float.POSITIVE_INFINITY

    /**
     * Fills [distance] with each permitted cell's distance, in the unit of [cellWidth] and
     * [cellHeight], from the nearest source, [UNREACHED] where no path through permitted cells
     * reaches it. [distance] comes in holding zero at the sources and [UNREACHED] elsewhere;
     * [permitted] says which cells a path may cross, and a source's own entry is not read.
     */
    fun run(cellsAcross: Int, cellsDown: Int, distance: FloatArray, permitted: BooleanArray, cellWidth: Double, cellHeight: Double) =
        march(cellsAcross, cellsDown, distance, permitted, cellWidth, cellHeight, slowness = null, label = null, region = null)

    /**
     * [run] inside regions that do not see each other: a path steps only between cells of the same
     * [region], and a cell's distance is solved from its own region's cells alone, so two regions
     * that touch along a side are measured as if the other were not there. A cell is permitted
     * where its region is not negative.
     *
     * [distance] comes in holding, at each source, how far that source already stands from where
     * the distance is measured from, zero or more, and [UNREACHED] elsewhere: a region's sources
     * are its own cells, and one standing a step off a point outside the region (a basin's cell
     * beside its outlet) comes in holding that step.
     */
    fun runWithin(cellsAcross: Int, cellsDown: Int, distance: FloatArray, region: IntArray, cellWidth: Double, cellHeight: Double) =
        march(
            cellsAcross, cellsDown, distance, BooleanArray(region.size) { region[it] >= 0 }, cellWidth, cellHeight,
            slowness = null, label = null, region = region
        )

    /**
     * [run] with a cost per unit of ground that varies from cell to cell: the eikonal equation
     * `|∇d| = slowness` (Sethian 1996), so [distance] comes out as the least integral of [slowness]
     * along any path, in [slowness]'s unit times [cellWidth]'s. A front whose height falls by a
     * gradient that depends on the ground it crosses is this with the gradient as the slowness.
     *
     * [label] comes in holding each source's own label and anything at all elsewhere, and goes out
     * holding, at every cell reached, the label of the source its value came from: that of the
     * settled neighbour, across or along, its upwind solution leaned on more.
     */
    fun runWeighted(
        cellsAcross: Int,
        cellsDown: Int,
        distance: FloatArray,
        permitted: BooleanArray,
        cellWidth: Double,
        cellHeight: Double,
        slowness: FloatArray,
        label: IntArray
    ) = march(cellsAcross, cellsDown, distance, permitted, cellWidth, cellHeight, slowness, label, region = null)

    private fun march(
        cellsAcross: Int,
        cellsDown: Int,
        distance: FloatArray,
        permitted: BooleanArray,
        cellWidth: Double,
        cellHeight: Double,
        slowness: FloatArray?,
        label: IntArray?,
        region: IntArray?
    ) {
        val cells = cellsAcross * cellsDown
        val settled = BooleanArray(cells) { distance[it] == 0f }
        val heap = LongMinHeap()
        val leanedOn = IntArray(1)
        // A non-negative float's bits order as the float does, so the distance leads the key.
        fun key(value: Float, cell: Int) = (value.toRawBits().toLong() shl 32) or cell.toLong()
        fun offer(cell: Int) {
            val scale = slowness?.get(cell)?.toDouble() ?: 1.0
            val tentative = upwind(cell, cellsAcross, cellsDown, distance, settled, cellWidth * scale, cellHeight * scale, leanedOn, region)
            if (tentative < distance[cell]) {
                distance[cell] = tentative
                if (label != null && leanedOn[0] >= 0) label[cell] = label[leanedOn[0]]
                heap.push(key(tentative, cell))
            }
        }
        fun open(from: Int, to: Int) = permitted[to] && !settled[to] && (region == null || region[to] == region[from])
        fun offerNeighbors(cell: Int) {
            val row = cell / cellsAcross
            val column = cell - row * cellsAcross
            val east = row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1
            val west = row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1
            if (open(cell, east)) offer(east)
            if (open(cell, west)) offer(west)
            if (row > 0 && open(cell, cell - cellsAcross)) offer(cell - cellsAcross)
            if (row + 1 < cellsDown && open(cell, cell + cellsAcross)) offer(cell + cellsAcross)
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
     * nearer along the column; the two-sided solution where both are settled and it comes out no
     * nearer than either, the one-sided one otherwise. [leanedOn] gets whichever of the two the
     * solution leans on more, the nearer. Where [region] is given, only neighbors of the cell's own
     * region count.
     */
    private fun upwind(
        cell: Int,
        cellsAcross: Int,
        cellsDown: Int,
        distance: FloatArray,
        settled: BooleanArray,
        cellWidth: Double,
        cellHeight: Double,
        leanedOn: IntArray,
        region: IntArray?
    ): Float {
        val row = cell / cellsAcross
        val column = cell - row * cellsAcross
        val east = row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1
        val west = row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1
        fun usable(near: Int) = settled[near] && (region == null || region[near] == region[cell])
        var across = Double.POSITIVE_INFINITY
        var acrossCell = -1
        if (usable(east)) {
            across = distance[east].toDouble()
            acrossCell = east
        }
        if (usable(west) && distance[west] < across) {
            across = distance[west].toDouble()
            acrossCell = west
        }
        var along = Double.POSITIVE_INFINITY
        var alongCell = -1
        if (row > 0 && usable(cell - cellsAcross)) {
            along = distance[cell - cellsAcross].toDouble()
            alongCell = cell - cellsAcross
        }
        if (row + 1 < cellsDown && usable(cell + cellsAcross) && distance[cell + cellsAcross] < along) {
            along = distance[cell + cellsAcross].toDouble()
            alongCell = cell + cellsAcross
        }
        leanedOn[0] = if (across + cellWidth <= along + cellHeight) acrossCell else alongCell
        val oneSided = minOf(across + cellWidth, along + cellHeight)
        if (across == Double.POSITIVE_INFINITY || along == Double.POSITIVE_INFINITY) return oneSided.toFloat()
        val widthSquared = cellWidth * cellWidth
        val heightSquared = cellHeight * cellHeight
        val discriminant = widthSquared + heightSquared - (across - along) * (across - along)
        if (discriminant < 0.0) return oneSided.toFloat()
        val twoSided = (across * heightSquared + along * widthSquared + cellWidth * cellHeight * sqrt(discriminant)) /
            (widthSquared + heightSquared)
        return (if (twoSided >= maxOf(across, along)) twoSided else oneSided).toFloat()
    }

    /** The low half of a heap entry, where the cell's index is kept. */
    private const val CELL_MASK = 0xFFFF_FFFFL
}
