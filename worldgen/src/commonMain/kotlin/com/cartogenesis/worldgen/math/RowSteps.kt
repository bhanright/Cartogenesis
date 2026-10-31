package com.cartogenesis.worldgen.math

import kotlin.math.sqrt

/**
 * How far a step to each of a cell's eight neighbors goes on the ground, row by row, in the
 * equator's cell widths: the steps water is routed by.
 *
 * A row is a parallel, so a step east or west on row `r` is `cos(phi_r)` of the equator's cell
 * width ([GroundFrame.cosLatitudeOfRow], the frame's own figure); a step north or south is a row's
 * height on every row; and a diagonal joins two rows, so it is one length for the pair:
 * `sqrt(northSouth^2 + cos(phi_r) cos(phi_r+1))`, the frame's haversine at one cell's angle
 * ([GroundFrame.haversineBetween]). That is the great circle to within `theta^2 / 24` of it, under a
 * millionth at 1,024 rows, and the same from either end, so the two facets that share a diagonal
 * read it alike. Routed on the equator's step east on every row, a plane falling at 45 degrees on
 * the ground at 75 degrees of latitude ran at 75.5, and the polar rivers ran down the meridians
 * (docs/DESIGN_LEDGER.md, R1 row steps).
 *
 * The erosion's magnitudes along the bearing this chooses read the same steps: how far a channel
 * runs to its receiver, its capacity's slope, its incision's step, the thermal limits and the
 * catchment's ground ([com.cartogenesis.worldgen.pipeline.FlowRouting.accumulate]), so a polar
 * east-west reach is cut and carried at the pace of a meridional one (docs/DESIGN_LEDGER.md, R2
 * ground magnitudes). [between] reads one length for one edge from either end.
 */
class RowSteps private constructor(
    /** The rows from pole to pole. */
    val cellsDown: Int,
    /** A step north or south, in the equator's cell widths, in double: a cell's height over its width at the equator. */
    val cellHeightInCellWidths: Double,
    /** A step east or west on each row, in the equator's cell widths, in double: the row's cosine. */
    private val eastWestByRowDouble: DoubleArray,
    /** The same in float, which the routers compare slopes over. */
    private val eastWestByRow: FloatArray,
    /** The diagonal from each row to the row south of it, in the equator's cell widths, one fewer than the rows. */
    private val diagonalSouthByRow: FloatArray
) {
    /** A step north or south, in the equator's cell widths, in float as the routers compare it. */
    val northSouth: Float = cellHeightInCellWidths.toFloat()

    /** A step east or west on [row]. */
    fun eastWestAt(row: Int): Float = eastWestByRow[row]

    /** A step east or west on [row], in double, for an operator solved in double. */
    fun eastWestInCellWidthsAt(row: Int): Double = eastWestByRowDouble[row]

    /** A diagonal step from [row] to the row [rowStep] (-1 or 1) from it. */
    fun diagonalToward(row: Int, rowStep: Int): Float =
        diagonalSouthByRow[if (rowStep > 0) row else row - 1]

    /** The step from [row] of [columnStep] columns and [rowStep] rows, each -1, 0 or 1. */
    fun of(row: Int, columnStep: Int, rowStep: Int): Float = when {
        columnStep != 0 && rowStep != 0 -> diagonalToward(row, rowStep)
        rowStep != 0 -> northSouth
        else -> eastWestAt(row)
    }

    /**
     * The step between two neighboring cells of a grid [width] cells across, whichever way round
     * the east-west seam it runs, in the equator's cell widths: the twin of [GroundSteps.between]
     * on each row's own steps. A diagonal is read off the pair of rows it joins, the lower-numbered
     * one's entry, so the step from [from] to [to] is the step from [to] to [from] to the bit: a
     * slope, a length summed along a path or a transfer between two cells reads one figure for one
     * edge, whichever end reads it.
     */
    fun between(from: Int, to: Int, width: Int): Float {
        val fromRow = from / width
        val toRow = to / width
        return when {
            fromRow == toRow -> eastWestByRow[fromRow]
            from % width == to % width -> northSouth
            else -> diagonalSouthByRow[if (fromRow < toRow) fromRow else toRow]
        }
    }

    companion object {
        /**
         * Each row's own steps on a grid of [cellsDown] rows whose cells are [cellHeightInCellWidths]
         * as tall as the equator's are wide: what a world routes by
         * ([com.cartogenesis.worldgen.model.WorldGenConfig.routingSteps]).
         */
        fun onGrid(cellHeightInCellWidths: Double, cellsDown: Int): RowSteps {
            val cosine = DoubleArray(cellsDown) { GroundFrame.cosLatitudeOfRow(it, cellsDown) }
            return RowSteps(
                cellsDown,
                cellHeightInCellWidths,
                cosine,
                FloatArray(cellsDown) { cosine[it].toFloat() },
                FloatArray((cellsDown - 1).coerceAtLeast(0)) { row ->
                    sqrt(cellHeightInCellWidths * cellHeightInCellWidths + cosine[row] * cosine[row + 1]).toFloat()
                }
            )
        }

        /**
         * The equator's steps on every one of [cellsDown] rows: a flat sheet, for the fixtures that
         * lay a plane in cells and for the controls that show what the sheet's steps did. Read with
         * them the routers take the steps they took before each row had its own, to the bit.
         */
        fun sheet(cellHeightInCellWidths: Double, cellsDown: Int): RowSteps =
            RowSteps(
                cellsDown,
                cellHeightInCellWidths,
                DoubleArray(cellsDown) { 1.0 },
                FloatArray(cellsDown) { 1f },
                FloatArray((cellsDown - 1).coerceAtLeast(0)) {
                    sqrt(1.0 * 1.0 + cellHeightInCellWidths * cellHeightInCellWidths).toFloat()
                }
            )
    }
}
