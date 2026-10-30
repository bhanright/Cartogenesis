package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.GroundFrame

/**
 * Somewhere other than the CPU to draw an ice sheet's profile and the flow down its surface, and
 * to fill with ice what the stage then cuts out of the bed under it.
 *
 * Rule 8's case exactly: every pass is per-cell arithmetic over grid-sized float buffers with no
 * iteration and no neighbourhood wider than one cell. The profile is a table read at a distance field;
 * the flow is the steepest of eight differences over the ground each step walks. At 2048 that is thirty-two million table reads
 * and thirty-two million differences, which a card does in the time the upload takes and a CPU
 * does in tens of milliseconds — so the seam is cut from the start, as rule 8 asks, rather than
 * after somebody finds it slow.
 *
 * The region work stays on the CPU and is not offered here. Basins, troughs and the blob ranking
 * are flood fills and priority queues over irregular regions, which are not per-cell and would be
 * a worse shader than they are a loop.
 *
 * As with [OceanAccelerator], an implementation is expected to produce *approximately* the CPU's
 * answer: a card is free to round a square root differently. `GpuIceSheetTest` measures how far
 * apart the two are on [IceSheetParity]'s fixture and holds them to a bar rather than to the bit;
 * a browser's device can be reached only from a page, so `?selftest` reports the same measure.
 */
interface IceSheetAccelerator {

    /** Shown to the user, so it should name the actual device where that is knowable. */
    val name: String

    /** The thickness in metres and the flow receiver per cell, as [IceSheet] computes them. */
    class Sheet(val thicknessMetres: FloatArray, val flowReceiver: IntArray)

    /**
     * Both fields in one dispatch pair, or null if this accelerator cannot do the job after all —
     * no device, no driver, a grid it cannot fit — in which case the caller falls back to
     * [IceSheet.profile] and [IceSheet.flowReceivers]. Returning null is a normal outcome.
     *
     * [marginDistanceKm], [nearestMarginCell], [bedRelative] and [onTheSheet] are row-major over
     * [cellsAcross] by [cellsDown] cells and none of them is modified. The grid is the world's
     * sphere, [frame]'s: columns wrap east to west, and the flow's step past a pole lands half a
     * turn round, its length read off [GroundFrame.floatTables] as [IceSheet.steepestDescent] reads
     * it, the device handed those same floats.
     *
     * [onTheSheet] is the ice that is a *sheet*, which is not all the frozen ground: a body under
     * [IceSheet.SMALLEST_SHEET_SQUARE_KM] is an ice cap and the caller has already taken it out.
     * [domeMetresOfMargin] and [divideKmOfMargin] are each margin cell's body's Vialov dome and
     * divide distance, read at the cell [nearestMarginCell] names, and the profile's shape is
     * [IceSheet.VIALOV_SHAPE], read as [IceSheet.shapeAt] reads it. [cellSpanKm] is the side of the
     * square with a cell's own area, the span the profile is averaged over; see
     * [IceSheet.profileMetres].
     *
     * Suspending for the reason the other two seams are: WebGPU hands back promises for its
     * device and for every buffer read, and Kotlin/Wasm cannot block on one.
     */
    suspend fun sheet(
        cellsAcross: Int,
        cellsDown: Int,
        marginDistanceKm: FloatArray,
        nearestMarginCell: IntArray,
        bedRelative: FloatArray,
        onTheSheet: BooleanArray,
        domeMetresOfMargin: FloatArray,
        divideKmOfMargin: FloatArray,
        metresPerFieldUnit: Float,
        frame: GroundFrame,
        cellSpanKm: Float
    ): Sheet?

    /**
     * The same device's jump flood on the ground, for the margin's two distances the profile is
     * drawn from ([IceSheet.nearestMarginKm], [IceSheet.marginDistanceKm]), or null where this
     * device has none and they are measured on the processor. The ice's weighted flood shares the
     * Vialov table this seam's profile already reads.
     */
    val distances: DistanceAccelerator? get() = null

    /**
     * The thickness over the bed the ice has cut, in meters per cell, as
     * [IceSheet.thicknessOverCutBed] computes it, or null if this accelerator cannot do the job,
     * in which case the caller falls back to that function.
     *
     * [firstThicknessMetres] is what [sheet] answered, [bedBeforeCutsRelative] the bed it was
     * drawn over and [bedAfterCutsRelative] the bed after the stage's cuts, all row-major over
     * [cellsAcross] by [cellsDown] cells and none of them modified.
     */
    suspend fun thicknessOverCutBed(
        cellsAcross: Int,
        cellsDown: Int,
        firstThicknessMetres: FloatArray,
        bedBeforeCutsRelative: FloatArray,
        bedAfterCutsRelative: FloatArray,
        metresPerFieldUnit: Float
    ): FloatArray?
}
