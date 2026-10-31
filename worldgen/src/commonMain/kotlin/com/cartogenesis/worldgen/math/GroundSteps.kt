package com.cartogenesis.worldgen.math

import kotlin.math.sqrt

/**
 * How far a step to each of a cell's eight neighbours goes on the ground, in cell widths.
 *
 * A cell of this map is not square: on a grid as many cells tall as wide over a world twice as
 * wide as it is tall, a row is half as tall as a column is wide. So a step east or west is one cell
 * width, a step north or south is [cellHeightInCellWidths] of one, and a diagonal step is the
 * hypotenuse of the two. Every slope a stage takes to a neighbour divides by one of these, and every
 * length it adds up along a path is a sum of them; counted as one, one and the square root of two,
 * which is a square cell's, a north- or south-facing slope reads at half its gradient and a path
 * running north is counted twice as long as the ground it crosses.
 *
 * The unit stays the cell width, so a slope east-west is what it always was and a stage's
 * coefficients, calibrated in cell widths, keep their meaning; only the ratio between the axes is
 * the ground's.
 *
 * A step east or west is the equator's unless the steps are a row's ([atRow]): on a row at latitude
 * `phi` it is `cos(phi)` of a cell width, because the row is a parallel that much shorter than the
 * equator. The steps a world's configuration hands out ([com.cartogenesis.worldgen.model.WorldGenConfig.groundSteps])
 * are the equator's on every row; a stage that walks near a pole asks for its row's. Water is routed
 * on [RowSteps], each row's own; these are what the erosion's lengths and rates along the receiver
 * the router chose still read, with the walks listed in docs/TODO.md.
 */
class GroundSteps(
    /** `cellHeightKm / cellWidthKm`: a half on this project's square grids. */
    val cellHeightInCellWidths: Double,
    /**
     * How long a step east or west is, in the equator's cell widths: 1 at the equator, the
     * cosine of the row's latitude on a row's own steps ([atRow]).
     */
    val eastWestInCellWidths: Double = 1.0,
    /**
     * The rows from pole to pole, which [atRow] reads the latitude by; 0 for steps that were not
     * told the grid and so cannot be asked for a row's.
     */
    private val cellsDown: Int = 0
) {
    /** A step along a row, to the east or the west. */
    val eastWest: Float = eastWestInCellWidths.toFloat()

    /** A step along a column, to the north or the south. */
    val northSouth: Float = cellHeightInCellWidths.toFloat()

    /** A step to a diagonal neighbour. */
    val diagonal: Float =
        sqrt(eastWestInCellWidths * eastWestInCellWidths + cellHeightInCellWidths * cellHeightInCellWidths).toFloat()

    /** The length of a step of [columnStep] columns and [rowStep] rows, each -1, 0 or 1. */
    fun of(columnStep: Int, rowStep: Int): Float = when {
        columnStep != 0 && rowStep != 0 -> diagonal
        rowStep != 0 -> northSouth
        else -> eastWest
    }

    /**
     * The length of the step between two neighbouring cells of a grid [width] cells across,
     * whichever way round the east-west seam it runs.
     */
    fun between(from: Int, to: Int, width: Int): Float {
        val sameRow = from / width == to / width
        val sameColumn = from % width == to % width
        return when {
            !sameRow && !sameColumn -> diagonal
            !sameRow -> northSouth
            else -> eastWest
        }
    }

    /** The length of a step of [columnStep] columns and [rowStep] rows of any size, in cell widths. */
    fun lengthOf(columnStep: Double, rowStep: Double): Double {
        val acrossCellWidths = columnStep * eastWestInCellWidths
        val downCellWidths = rowStep * cellHeightInCellWidths
        return sqrt(acrossCellWidths * acrossCellWidths + downCellWidths * downCellWidths)
    }

    /**
     * The steps on [row]'s own parallel: east and west `cos(phi)` of a cell width at the row's
     * center latitude ([GroundFrame.cosLatitudeOfRow], the frame's own figure), north and south
     * and the diagonal's other leg as they are. For the steps a world's configuration hands out,
     * which know the grid's rows.
     */
    fun atRow(row: Int): GroundSteps {
        require(cellsDown > 0) { "these steps were not told the grid's rows, so have no row's to give" }
        return GroundSteps(cellHeightInCellWidths, GroundFrame.cosLatitudeOfRow(row, cellsDown), cellsDown)
    }

    companion object {
        /** The equator's steps on a grid of [cellsDown] rows, which can be asked for any row's ([atRow]). */
        fun onGrid(cellHeightInCellWidths: Double, cellsDown: Int): GroundSteps =
            GroundSteps(cellHeightInCellWidths, cellsDown = cellsDown)
    }
}
