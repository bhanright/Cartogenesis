package com.cartogenesis.worldgen.math

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The mean of a field over a disc on the ground round every cell: every cell whose center lies
 * within [radiusKm] of the center cell's on the sphere, by [GroundFrame]'s own haversine, each
 * weighed by the ground it stands for.
 *
 * Why a disc, and why on the sphere. A box of whole columns, as `BoxBlur.apply` takes, is a
 * rectangle in cells: near a pole a row's cells are slivers, `cos(latitude)` of the equator's
 * width, so the box spans `1 / cos(latitude)` too much ground east and west and draws a wedge on the
 * ground. A box measured on the ground, each row's half-width its own cells, is round in neither
 * frame: it is a rectangle on the ground, its corners `sqrt 2` of its half-width from its center,
 * so a feature it smooths carries the grid's two axes and its reach is 1.41 times as far along the
 * diagonals as along a row. A disc is the one window with no preferred direction (docs/CONVENTIONS.md,
 * rule 13), and measured by the great circle it is the same disc at every latitude (rule 14).
 *
 * **Membership.** A disc's rows are those within [rowReach] of its center row; on each, the
 * members are the cells whose column gap from the center's is at most that row's half-gap, the
 * largest gap the haversine admits. Past a pole the sphere continues on the meridian half a turn
 * round ([GroundFrame.cellAt]), and the cells there are the same rows' cells at gaps near half a
 * turn: since the haversine grows with the column gap on every row, a row the disc reaches across
 * the pole is a row it covers whole, and it is taken whole, once. So each physical cell is a member
 * at most once, and never twice through its reflection.
 *
 * **The mean is area-weighted.** A member weighs the cosine of its row's latitude, the ground it
 * stands for, in the numerator and the denominator alike, so a disc reaching a pole does not count
 * the polar slivers as the equator's cells. The masked form sums both over the mask's members only
 * and is zero where a disc holds none; it is what an instrument reads a region by without letting
 * the ground beyond the region into it.
 *
 * **Cost.** One pass: prefix sums along each row in double, then each output's disc as at most
 * [rowsSpanned] row intervals, `O(W H K)` with `K = 2 ceil(R / cellHeightKm) + 1`; at 523 km on
 * 1,024 rows `K` is 55. Each output is written once and rounded once. What it still carries of the
 * grid is the raster's own stair step along its rim, a cell wide, which no window on a raster avoids.
 */
class GroundDiscMean(private val frame: GroundFrame, val radiusKm: Double) {

    init {
        require(radiusKm > 0.0) { "a disc needs a radius (got $radiusKm km)" }
    }

    /** The haversine of the radius: a cell is a member where its haversine from the center is at most this. */
    private val radiusHaversine: Double = sin(radiusKm / (2.0 * frame.radiusKm)).let { it * it }

    /** How many rows either side of its center a disc can reach: the radius over a row's height, rounded up. */
    val rowReach: Int = ceil(radiusKm / frame.cellHeightKm).toInt()

    /** The most rows one disc spans, `K`: what one output costs. */
    val rowsSpanned: Int = 2 * rowReach + 1

    /**
     * For each center row and each row offset from it, `-rowReach..rowReach`, the members' half-gap
     * in columns: [NO_MEMBER] where the row holds none and [WHOLE_ROW] where it holds all of it.
     */
    private val halfGaps: IntArray = IntArray(frame.cellsDown * rowsSpanned).also { gaps ->
        for (centerRow in 0 until frame.cellsDown) {
            for (offset in -rowReach..rowReach) {
                val row = centerRow + offset
                gaps[centerRow * rowsSpanned + offset + rowReach] =
                    if (row < 0 || row >= frame.cellsDown) NO_MEMBER else halfGapOf(centerRow, row)
            }
        }
    }

    /**
     * The largest column gap on [row] within the radius of a cell on [centerRow], by the sum
     * [GroundFrame.haversineBetween] makes, in its order, so membership here and there is one test.
     */
    private fun halfGapOf(centerRow: Int, row: Int): Int {
        val rowTerm = frame.sinSquaredHalfRowGap[abs(row - centerRow)]
        if (rowTerm > radiusHaversine) return NO_MEMBER
        val across = frame.cosLatitude[centerRow] * frame.cosLatitude[row]
        fun isMember(gap: Int) = rowTerm + across * frame.sinSquaredHalfColumnGap[gap] <= radiusHaversine
        if (isMember(frame.halfTurnColumns)) return WHOLE_ROW
        var member = 0
        var outside = frame.halfTurnColumns
        while (outside - member > 1) {
            val middle = (member + outside) ushr 1
            if (isMember(middle)) member = middle else outside = middle
        }
        return member
    }

    /** Whether [cell] is a member of the disc round [centerCell]: the same test the means run. */
    fun isMember(centerCell: Int, cell: Int): Boolean {
        val centerRow = frame.rowOf(centerCell)
        val offset = frame.rowOf(cell) - centerRow
        if (offset < -rowReach || offset > rowReach) return false
        val gap = halfGaps[centerRow * rowsSpanned + offset + rowReach]
        return gap == WHOLE_ROW || (gap != NO_MEMBER && frame.columnGap(frame.columnOf(centerCell), frame.columnOf(cell)) <= gap)
    }

    /**
     * The area-weighted mean of [field] over each cell's disc, one entry per cell, row-major as the
     * field is; summed in double and rounded to a float once.
     */
    fun mean(field: FloatArray): FloatArray {
        val values = DoubleArray(field.size) { field[it].toDouble() }
        val means = meansOver(values, null, null)
        return FloatArray(field.size) { means[it].toFloat() }
    }

    /**
     * The area-weighted mean of [field] over the members of each cell's disc that [mask] holds, one
     * entry per cell, and zero where the disc holds none of them.
     */
    fun maskedMean(field: DoubleArray, mask: BooleanArray): DoubleArray = meansOver(field, mask, null)

    /** [maskedMean] at [cells] alone, in their order: what a reading confined to a few cells needs. */
    fun maskedMeanAt(field: DoubleArray, mask: BooleanArray, cells: IntArray): DoubleArray = meansOver(field, mask, cells)

    private fun meansOver(field: DoubleArray, mask: BooleanArray?, cells: IntArray?): DoubleArray {
        require(field.size == frame.cellCount) { "a field of ${field.size} cells on a frame of ${frame.cellCount}" }
        val across = frame.cellsAcross
        val stride = across + 1
        // Each row's running sums from its first column, of the members' values and of their count.
        val valueSums = DoubleArray(frame.cellsDown * stride)
        val memberCounts = DoubleArray(frame.cellsDown * stride)
        for (row in 0 until frame.cellsDown) {
            var sum = 0.0
            var count = 0.0
            val start = row * stride
            for (column in 0 until across) {
                val cell = row * across + column
                if (mask == null || mask[cell]) {
                    sum += field[cell]
                    count += 1.0
                }
                valueSums[start + column + 1] = sum
                memberCounts[start + column + 1] = count
            }
        }
        fun meanAt(cell: Int): Double {
            val centerRow = frame.rowOf(cell)
            val column = frame.columnOf(cell)
            var numerator = 0.0
            var denominator = 0.0
            for (row in max(0, centerRow - rowReach)..min(frame.cellsDown - 1, centerRow + rowReach)) {
                val gap = halfGaps[centerRow * rowsSpanned + row - centerRow + rowReach]
                if (gap == NO_MEMBER) continue
                val start = row * stride
                val first = column - gap
                val last = column + gap
                val sum: Double
                val count: Double
                when {
                    gap == WHOLE_ROW -> {
                        sum = valueSums[start + across]
                        count = memberCounts[start + across]
                    }
                    first < 0 -> {
                        sum = valueSums[start + across] - valueSums[start + first + across] + valueSums[start + last + 1]
                        count = memberCounts[start + across] - memberCounts[start + first + across] + memberCounts[start + last + 1]
                    }
                    last >= across -> {
                        sum = valueSums[start + across] - valueSums[start + first] + valueSums[start + last - across + 1]
                        count = memberCounts[start + across] - memberCounts[start + first] + memberCounts[start + last - across + 1]
                    }
                    else -> {
                        sum = valueSums[start + last + 1] - valueSums[start + first]
                        count = memberCounts[start + last + 1] - memberCounts[start + first]
                    }
                }
                val ground = frame.cosLatitude[row]
                numerator += ground * sum
                denominator += ground * count
            }
            return if (denominator > 0.0) numerator / denominator else 0.0
        }
        return if (cells == null) DoubleArray(frame.cellCount) { meanAt(it) } else DoubleArray(cells.size) { meanAt(cells[it]) }
    }

    companion object {
        /** A row the disc does not reach. */
        const val NO_MEMBER = -1

        /** A row the disc covers whole, across a pole or not. */
        const val WHOLE_ROW = Int.MAX_VALUE
    }
}

/**
 * The disc mean's inputs flattened for a device, as the plate stage's other passes are offered to
 * the crust's card (`CrustMapAccelerator.groundDiscMean`): the grid, the planet's cell sizes, the
 * radius and the field, one entry per cell, row-major. The processor's [readOnProcessor] is the
 * reference a device would be held to.
 */
class GroundDiscMeanInputs(
    val cellsAcross: Int,
    val cellsDown: Int,
    val cellWidthKm: Double,
    val cellHeightKm: Double,
    val radiusKm: Double,
    val field: FloatArray
) {
    /** The disc mean on the processor. */
    fun readOnProcessor(): FloatArray =
        GroundDiscMean(GroundFrame(cellsAcross, cellsDown, cellWidthKm, cellHeightKm), radiusKm).mean(field)
}
