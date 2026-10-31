package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.model.WorldGenConfig

/**
 * Somewhere other than the CPU to run the erosion sweeps.
 *
 * Erosion is the great majority of a generation and is a pure stencil over independent cells, so
 * it is the one stage where hardware acceleration is worth the trouble. The engine deliberately
 * knows nothing about how that is done: this interface is the entire seam, and the implementation
 * lives with the front end that has the platform APIs to do it.
 *
 * Anything implementing this is expected to produce *approximately* the CPU's answer and not
 * exactly it — different hardware rounds differently, fuses multiplies and adds differently, and
 * may reorder a sum. That is the whole reason acceleration is opt-in and recorded in the save.
 */
interface ErosionAccelerator {

    /** Shown to the user, so it should name the actual device where that is knowable. */
    val name: String

    /**
     * Runs [passes] sweeps and returns the new heights, or null if this accelerator cannot do the
     * job after all — no device, no driver, a grid it cannot fit — in which case the caller falls
     * back to the CPU. Returning null is a normal outcome, not an error path.
     *
     * [heights] must not be modified; the result is a separate array.
     *
     * [limits] are the steepest drops one cell may hold toward a neighbor along its row, down a
     * column and on a diagonal, and the excess it may hold and be called settled, row by row, in
     * the height field's own units, already converted from the critical slope and this grid's
     * cells: a step east is the row's own on the ground, so the drops differ by row and by kind.
     * Every physical constant arrives on the device converted: a kernel has no business knowing
     * how wide the world is.
     *
     * Suspending, because the obvious second implementation cannot be anything else: WebGPU hands
     * back promises for its device, its queue and every read of a buffer, and Kotlin/Wasm has no
     * way to block on one. An accelerator that happens to be synchronous simply never suspends.
     */
    suspend fun erode(
        width: Int,
        height: Int,
        heights: FloatArray,
        limits: ThermalLimits,
        passes: Int,
        rate: Float
    ): FloatArray?

    /**
     * The whole erosion stage as an earlier run of the world [config] describes produced it, or
     * null, the default, for an accelerator that holds no such record or holds one of another grid,
     * seed or settings, in which case the stage runs and offers [erode] its sweeps.
     *
     * The stage's answer and not one of its steps. The deliveries and the provisional sea come out
     * of the hydraulic rounds, so a record handed back as a thermal batch has the rounds run again
     * on the finished ground: the height comes back to the bit and everything the rounds delivered
     * does not (docs/DESIGN_LEDGER.md, SN1). A record replaces the rounds, and with them every
     * observer of them; nothing is swept.
     */
    suspend fun recordedStage(config: WorldGenConfig): ErosionResult? = null
}

/**
 * The steepest drop a cell may hold toward each kind of neighbor, row by row, in the height field's
 * own units: the critical slope times that step's length on the ground; and the excess a cell may
 * hold and still be called settled.
 *
 * A step east or west on a row is the row's own on the ground, `cos(latitude)` of the equator's cell
 * width; a step north or south is a row's height on every row; a diagonal joins two rows and is one
 * length for the pair, `sqrt(northSouth^2 + cos(phi_r) cos(phi_r+1))` in cell widths, the frame's
 * product form ([com.cartogenesis.worldgen.math.RowSteps]). Read as the equator's on every row, a
 * cliff east of a cell at 70 degrees stood at 175 m a km on the ground against the 60 the slope
 * allows (docs/DESIGN_LEDGER.md, R2 ground magnitudes).
 *
 * **Keyed by the edge, not the cell.** The cell that gives material and the cell that receives it
 * each subtract the limit from the drop between them, and a transfer is conserved only if both
 * subtract the same figure: [diagonalBetween] reads the pair of rows' entry from either end. Keyed
 * by each cell's own row, a diagonal's limit differed between its ends by `cos(phi_r) /
 * cos(phi_r+1)`, a factor of three between the two rows nearest a pole, and mass was made there.
 *
 * One array, [table], of three columns of [cellsDown] floats: the east-west drop by row from 0, the
 * diagonal to the row south from [cellsDown] (the last row's entry, which has no row south, its own
 * row's), and the settled excess by row from `2 * cellsDown`. Built once in double and rounded once
 * to float, so a graphics card that uploads it and the processor that reads it start from the same
 * bits, as [com.cartogenesis.worldgen.math.GroundFrame.floatTables] are for the distance kernels.
 */
class ThermalLimits(
    /** Toward a neighbor north or south, on every row. */
    val northSouth: Float,
    /** The three columns, one after another, as above. */
    val table: FloatArray
) {
    init {
        require(table.size % COLUMNS == 0 && table.isNotEmpty()) { "a table of ${table.size} is not three columns of rows" }
    }

    /** The rows from pole to pole. */
    val cellsDown: Int = table.size / COLUMNS

    /**
     * The same three drops on every one of [cellsDown] rows, and a settled excess of a thousandth
     * of the east-west one: a flat sheet's limits, for a fixture laid in cells and for the control
     * that shows what the sheet's limits did.
     */
    constructor(eastWest: Float, northSouth: Float, diagonal: Float, cellsDown: Int) : this(
        northSouth,
        FloatArray(COLUMNS * cellsDown) { entry ->
            when (entry / cellsDown) {
                0 -> eastWest
                1 -> diagonal
                else -> eastWest * SETTLED_SHARE_OF_LIMIT
            }
        }
    )

    /** Toward a neighbor east or west of a cell on [row]. */
    fun eastWestAt(row: Int): Float = table[row]

    /** Toward a diagonal neighbor, between [row] and [otherRow], one row apart: the same from either end. */
    fun diagonalBetween(row: Int, otherRow: Int): Float = table[cellsDown + if (row < otherRow) row else otherRow]

    /** The excess over every neighbor a cell on [row] may hold and still be called settled. */
    fun settledAt(row: Int): Float = table[2 * cellsDown + row]

    companion object {
        /** The table's columns: east-west, diagonal, settled. */
        const val COLUMNS = 3

        /**
         * The excess a cell may hold and be called settled, as a share of its row's east-west
         * drop. Each sweep moves a fraction of the excess, so it decays geometrically and never
         * reaches zero: without a floor, ground that is done moving still reports itself active for
         * ever and nothing can be skipped. A thousandth of the critical slope is about a centimeter
         * of fall a kilometer.
         */
        const val SETTLED_SHARE_OF_LIMIT = 1e-3f
    }
}
