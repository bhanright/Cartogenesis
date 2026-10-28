package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.BoundaryClass
import java.util.PriorityQueue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

/**
 * The margins' shelf on the ocean's crust read by where it came from and by its shape
 * (docs/DESIGN_LEDGER.md, TH1-3d), for `ShelfLobeTest`.
 *
 * Where it came from: the share of the cells the margins' fill raised to the shelf on ocean crust
 * that no path from a mouth of their own shelf reaches through that shelf's cells without crossing
 * a trench ([unreachableAcrossTheTrench]). Earth's is nothing: a river's sediment does not cross a
 * trench, and its outer rises carry no river's shelf.
 *
 * Its shape: the shallow water on ocean crust beyond a margin's reach of the continental crust,
 * the region [OpenOceanShallows] reads, in connected pieces ([islandShelves]), each with its area,
 * its isoperimetric quotient 4 pi A / P squared (1 for a disc, near 0 for a ribbon) and its length
 * along itself over its mean width, the tongues' measure: a tongue run out along a crest is many of
 * its own widths long, an island's own shelf a few. Read the same way off a world and off Earth's
 * island shelves on ETOPO5 with its continents' crust ([OpenOceanShallows.earthContinents]).
 */
internal object ShelfLobes {

    /**
     * A piece of shallow water: its cells, its area, km², its quotient, its length and mean width, km,
     * and the first of its cells in row-major order, which says where it is.
     */
    class Piece(val cells: Int, val areaKm2: Double, val isoperimetricQuotient: Double, val lengthKm: Double, val meanWidthKm: Double, val firstCell: Int) {
        /** Its length along itself over its mean width. */
        val elongation: Double get() = if (meanWidthKm > 0.0) lengthKm / meanWidthKm else 0.0
    }

    /**
     * The trench's line on [world]: the cells of a subduction boundary, Andean or an island arc's, on
     * its ocean side, as the plate stage leaves its boundaries (each cell beside another plate across
     * a side, at no distance from a boundary): those whose crust is no more continental than that of
     * the most continental subduction boundary cell across from them, since continental crust stays
     * up. Of two cells across the boundary from each other one at least is on it. One entry per cell,
     * row-major.
     */
    fun trenchLine(world: WorldMap): BooleanArray {
        val plates = world.plates
        val distance = plates.boundaryDistance.data
        val cellsAcross = world.config.width
        val cellsDown = world.config.height
        val boundaryClass = plates.nearestBoundaryClass
        val share = plates.continentalShare.data
        val andean = BoundaryClass.ANDEAN_MARGIN.ordinal
        val arc = BoundaryClass.ISLAND_ARC.ordinal
        fun subduction(cell: Int) = distance[cell] == 0f && (boundaryClass[cell] == andean || boundaryClass[cell] == arc)
        val line = BooleanArray(distance.size)
        for (cell in distance.indices) {
            if (!subduction(cell)) continue
            val row = cell / cellsAcross
            val column = cell % cellsAcross
            var acrossShare = Float.NEGATIVE_INFINITY
            for ((rowStep, columnStep) in SIDE_STEPS) {
                val nearRow = row + rowStep
                if (nearRow < 0 || nearRow >= cellsDown) continue
                val near = nearRow * cellsAcross + (column + columnStep + cellsAcross) % cellsAcross
                if (plates.plateId[near] != plates.plateId[cell] && subduction(near)) acrossShare = maxOf(acrossShare, share[near])
            }
            line[cell] = acrossShare == Float.NEGATIVE_INFINITY || share[cell] <= acrossShare
        }
        return line
    }

    /** The four steps to a cell's neighbors across its sides, as row and column steps. */
    private val SIDE_STEPS = listOf(0 to 1, 0 to -1, 1 to 0, -1 to 0)

    /**
     * Of the cells [shelfOwner] gives a shelf to that lie on [oceanCrust], how many no path reaches
     * from a mouth of their own shelf through that shelf's cells, and how many there are: the first
     * of the pair over the second is the share. A shelf's mouths are the cells [shelfSource] names
     * on its cells, each a river mouth or the mouth naming a pool; a path steps between neighbors,
     * across sides and corners, never onto [trenchLine] and never across a corner whose two side
     * cells are the line's or dry ([isLand]), at least one the line's.
     */
    fun unreachableAcrossTheTrench(
        cellsAcross: Int,
        cellsDown: Int,
        shelfSource: IntArray,
        shelfOwner: IntArray,
        oceanCrust: BooleanArray,
        trenchLine: BooleanArray,
        isLand: BooleanArray
    ): Pair<Int, Int> {
        val cellCount = cellsAcross * cellsDown
        val reached = BooleanArray(cellCount)
        val queue = IntArray(cellCount)
        var tail = 0
        // Every mouth starts its own shelf's paths, whether or not its own cell was taken.
        val startOf = IntArray(cellCount) { -1 }
        for (cell in 0 until cellCount) {
            val mouth = shelfSource[cell]
            if (mouth < 0 || startOf[mouth] >= 0) continue
            startOf[mouth] = shelfOwner[cell]
            reached[mouth] = true
            queue[tail++] = mouth
        }
        var head = 0
        while (head < tail) {
            val cell = queue[head++]
            val shelf = if (shelfOwner[cell] >= 0) shelfOwner[cell] else startOf[cell]
            val row = cell / cellsAcross
            val column = cell % cellsAcross
            for (rowStep in -1..1) for (columnStep in -1..1) {
                if (rowStep == 0 && columnStep == 0) continue
                val nearRow = row + rowStep
                if (nearRow < 0 || nearRow >= cellsDown) continue
                val nearColumn = (column + columnStep + cellsAcross) % cellsAcross
                val next = nearRow * cellsAcross + nearColumn
                if (reached[next] || shelfOwner[next] != shelf || trenchLine[next]) continue
                if (rowStep != 0 && columnStep != 0) {
                    val besideRow = row * cellsAcross + nearColumn
                    val besideColumn = nearRow * cellsAcross + column
                    val shutRow = trenchLine[besideRow] || isLand[besideRow]
                    val shutColumn = trenchLine[besideColumn] || isLand[besideColumn]
                    if (shutRow && shutColumn && (trenchLine[besideRow] || trenchLine[besideColumn])) continue
                }
                reached[next] = true
                queue[tail++] = next
            }
        }
        var unreachable = 0
        var counted = 0
        for (cell in 0 until cellCount) {
            if (shelfOwner[cell] < 0 || !oceanCrust[cell]) continue
            counted++
            if (!reached[cell]) unreachable++
        }
        return unreachable to counted
    }

    /**
     * The pieces of water shallower than [OpenOceanShallows.SHALLOW_METERS] ([elevationMeters] at sea,
     * [land] true on land) farther than [OpenOceanShallows.MARGIN_REACH_KM] on the map from every cell
     * of [continental], each a set of such cells joined across sides and corners, [minimumCells] of
     * them at least. Areas are on the ground, a cell's shrinking with the cosine of its latitude;
     * the perimeter is the cell edges between a piece and the rest, each counted at its length on the
     * ground and the sum taken by pi over four, the mean of a straight edge's step count over every
     * bearing, so a disc of many cells reads near 1; the length is the piece's longest shortest path
     * through itself (two sweeps of a shortest-path search from its first cell and from the farthest
     * found), the mean width its area over that length.
     */
    fun islandShelves(
        cellsAcross: Int,
        cellsDown: Int,
        cellWidthKm: Double,
        cellHeightKm: Double,
        elevationMeters: DoubleArray,
        land: BooleanArray,
        continental: BooleanArray,
        minimumCells: Int
    ): List<Piece> {
        val cellCount = cellsAcross * cellsDown
        val distance = FloatArray(cellCount) { if (continental[it]) 0f else JumpFloodDistance.INFINITE }
        val nearest = IntArray(cellCount) { if (continental[it]) it else -1 }
        JumpFloodDistance.run(cellsAcross, cellsDown, distance, nearest, cellHeightKm / cellWidthKm)
        val shallow = BooleanArray(cellCount) {
            !land[it] && !continental[it] && elevationMeters[it] > -OpenOceanShallows.SHALLOW_METERS &&
                !(distance[it] < JumpFloodDistance.INFINITE && distance[it] * cellWidthKm <= OpenOceanShallows.MARGIN_REACH_KM)
        }
        val widthAt = DoubleArray(cellsDown) { cellWidthKm * cos(PI / 2 - (it + 0.5) / cellsDown * PI) }
        val label = IntArray(cellCount) { -1 }
        val stack = IntArray(cellCount)
        val pieces = ArrayList<Piece>()
        val members = ArrayList<Int>()
        for (start in 0 until cellCount) {
            if (!shallow[start] || label[start] >= 0) continue
            members.clear()
            var top = 0
            label[start] = start
            stack[top++] = start
            while (top > 0) {
                val cell = stack[--top]
                members.add(cell)
                forEachNeighbour(cellsAcross, cellsDown, cell) { next, _, _ ->
                    if (shallow[next] && label[next] < 0) {
                        label[next] = start
                        stack[top++] = next
                    }
                }
            }
            if (members.size < minimumCells) continue
            var areaKm2 = 0.0
            var edgeKm = 0.0
            for (cell in members) {
                val row = cell / cellsAcross
                areaKm2 += widthAt[row] * cellHeightKm
                val column = cell % cellsAcross
                val east = row * cellsAcross + (column + 1) % cellsAcross
                val west = row * cellsAcross + (column - 1 + cellsAcross) % cellsAcross
                if (label[east] != start) edgeKm += cellHeightKm
                if (label[west] != start) edgeKm += cellHeightKm
                if (row == 0 || label[cell - cellsAcross] != start) edgeKm += widthAt[row]
                if (row == cellsDown - 1 || label[cell + cellsAcross] != start) edgeKm += widthAt[row]
            }
            val perimeterKm = edgeKm * PI / 4.0
            val lengthKm = longestPathKm(cellsAcross, cellsDown, cellHeightKm, widthAt, members, label, start)
            pieces.add(Piece(members.size, areaKm2, 4.0 * PI * areaKm2 / (perimeterKm * perimeterKm), lengthKm, if (lengthKm > 0.0) areaKm2 / lengthKm else 0.0, start))
        }
        return pieces
    }

    /** The longest of the shortest paths through the piece [members] whose cells [label] marks [piece], km on the ground. */
    private fun longestPathKm(
        cellsAcross: Int,
        cellsDown: Int,
        cellHeightKm: Double,
        widthAt: DoubleArray,
        members: List<Int>,
        label: IntArray,
        piece: Int
    ): Double {
        fun sweep(from: Int): Pair<Int, Double> {
            val distance = HashMap<Int, Double>()
            val heap = PriorityQueue<Pair<Double, Int>>(compareBy({ it.first }, { it.second }))
            distance[from] = 0.0
            heap.add(0.0 to from)
            var farthest = from
            var farthestKm = 0.0
            while (heap.isNotEmpty()) {
                val (km, cell) = heap.poll()
                if (km > distance.getValue(cell)) continue
                if (km > farthestKm) {
                    farthestKm = km
                    farthest = cell
                }
                forEachNeighbour(cellsAcross, cellsDown, cell) { next, rowStep, columnStep ->
                    if (label[next] != piece) return@forEachNeighbour
                    val row = cell / cellsAcross
                    val across = if (columnStep == 0) 0.0 else (widthAt[row] + widthAt[next / cellsAcross]) / 2.0
                    val step = km + hypot(across, if (rowStep == 0) 0.0 else cellHeightKm)
                    if (step < (distance[next] ?: Double.MAX_VALUE)) {
                        distance[next] = step
                        heap.add(step to next)
                    }
                }
            }
            return farthest to farthestKm
        }
        val (end, _) = sweep(members[0])
        return sweep(end).second
    }

    private inline fun forEachNeighbour(cellsAcross: Int, cellsDown: Int, cell: Int, visit: (next: Int, rowStep: Int, columnStep: Int) -> Unit) {
        val row = cell / cellsAcross
        val column = cell % cellsAcross
        for (rowStep in -1..1) for (columnStep in -1..1) {
            if (rowStep == 0 && columnStep == 0) continue
            val nearRow = row + rowStep
            if (nearRow < 0 || nearRow >= cellsDown) continue
            visit(nearRow * cellsAcross + (column + columnStep + cellsAcross) % cellsAcross, rowStep, columnStep)
        }
    }
}
