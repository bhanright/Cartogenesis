package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.GroundFrame

/**
 * Somewhere other than the processor to run the jump flood on the ground
 * ([com.cartogenesis.worldgen.math.JumpFloodDistance.run] with a [GroundFrame]).
 *
 * Rule 8's case: every pass is the same per-cell arithmetic over the whole grid, each cell reading
 * the winners nine cells hold and writing its own, so one pass is one dispatch and the passes run
 * back to back on the card with nothing read back between them. At 1,024 rows a flood is some
 * fourteen passes over two million cells, and the ice's weighted flood, which takes an arc sine at
 * every candidate it weighs, eighteen.
 *
 * What a device answers is each cell's winner, the source's cell index, and not the distance: the
 * caller turns winners into kilometers and labels by the processor's own last step
 * ([com.cartogenesis.worldgen.math.JumpFloodDistance.fromNearestSources]), so where the two devices
 * pick the same winner they give the same bits, and where they do not, the gap is the gap between
 * two candidates the card's float could not tell apart. [DistanceParity] measures both on a fixture
 * with sources by both poles; `GpuDistanceTest` holds a device to it.
 *
 * As the other seams' implementations are, a device is free to round its last digits its own way,
 * so a world flooded on it is a different world: the stages ask only when the reader chose the card.
 */
interface DistanceAccelerator {

    /** Shown to the user, so it should name the actual device where that is knowable. */
    val name: String

    /**
     * Each cell's nearest source on the ground, the cell index of the winner, -1 where there is no
     * source at all; or null if this device cannot do the job after all, in which case the caller
     * floods on the processor. [isSource] is row-major over [frame]'s cells and not modified.
     */
    suspend fun nearestSources(frame: GroundFrame, isSource: BooleanArray): IntArray?

    /**
     * The ice sheet's weighted flood ([IceSheet.marginDistanceKm]): each cell's winner among the
     * margin cells of [isSource], the one whose surface over it stands lowest, a margin's surface
     * being its [datumMetres] plus its body's Vialov profile ([IceSheet.profileMetres]) over the
     * great-circle distance, with [domeMetres], [divideKm] and [cellSpanKm] as that function takes
     * them; -1 where there is no source; or null if this device cannot do the job. Every array is
     * row-major over [frame]'s cells and not modified.
     */
    suspend fun lowestSurfaceSources(
        frame: GroundFrame,
        isSource: BooleanArray,
        datumMetres: FloatArray,
        domeMetres: FloatArray,
        divideKm: FloatArray,
        cellSpanKm: Float
    ): IntArray?
}
