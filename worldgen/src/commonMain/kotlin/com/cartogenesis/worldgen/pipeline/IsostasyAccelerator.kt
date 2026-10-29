package com.cartogenesis.worldgen.pipeline

/**
 * Somewhere other than the processor to do the plate's per-cell work on the sphere: the load gathered
 * onto the two polar caps' grids, and the pieces' bends assembled onto the map.
 *
 * Rule 8's case: both are passes over grid-sized float buffers in which each answer is read off a
 * neighborhood of fixed shape, a tent's support for a cap's node and a row's band values and four
 * cap nodes for a map cell, with no iteration. The transforms between them are not offered and stay
 * on the processor ([Isostasy.Flexure]): a transform is no per-cell pass, and the plate's never was.
 *
 * As with [IceSheetAccelerator], an implementation is expected to produce approximately the
 * processor's answer, rounding a float where the processor holds a double. `GpuIsostasyTest` measures
 * how far apart the two are on [IsostasyParity]'s fixture and holds them to a bar rather than to the
 * bit. Either call may return null, a normal outcome, and the caller then does that pass itself.
 */
interface IsostasyAccelerator {

    /** Shown to the user, so it should name the actual device where that is knowable. */
    val name: String

    /**
     * Both caps' loads, the north's [CapGatherInputs.capSide] squared values and then the south's,
     * as [PlateOnTheSphere.gatherCap] gathers them, or null if this accelerator cannot do the job.
     */
    suspend fun gatherCaps(inputs: CapGatherInputs): FloatArray?

    /**
     * The map's bend, one value per cell, as [PlateOnTheSphere.assemble] puts it together from the
     * bands' values and the caps' bends, or null if this accelerator cannot do the job.
     */
    suspend fun assemble(inputs: FlexureAssemblyInputs): FloatArray?
}

/**
 * What gathering the load onto the caps reads. [load] is the map's, its mean on the ground taken out,
 * pascals, row-major over [cellsAcross] by [cellsDown]; [areaWeightOfRow] each row's ground per cell,
 * relative; [longitudeOfColumn] each column's center longitude's cosine and sine, two to a column. A
 * cap is [capSide] nodes a side at the map's row height, its pole at node `capSide / 2` both ways, and
 * reads load out to [capInputSpacings] nodes from it. None of the arrays is modified.
 */
class CapGatherInputs(
    val cellsAcross: Int,
    val cellsDown: Int,
    val capSide: Int,
    val capInputSpacings: Float,
    val load: FloatArray,
    val areaWeightOfRow: FloatArray,
    val longitudeOfColumn: FloatArray
)

/**
 * What assembling the bend reads. [bandValues] are the bands' bends on the rows each is read on,
 * packed band after band; each map row has [slotsPerRow] slots, [slotOffsets] where in [bandValues]
 * that row's values for one band start (-1 past the row's last band) and [slotWeights] the band's
 * weight there. [caps] are the two caps' bends as [IsostasyAccelerator.gatherCaps] lays them out;
 * [rowTables] holds two values a row, the cap's weight and how many cap spacings the row's centers
 * stand from their own pole; [longitudeOfColumn] each column's center longitude's cosine and sine.
 * None of the arrays is modified.
 */
class FlexureAssemblyInputs(
    val cellsAcross: Int,
    val cellsDown: Int,
    val capSide: Int,
    val slotsPerRow: Int,
    val bandValues: FloatArray,
    val slotOffsets: IntArray,
    val slotWeights: FloatArray,
    val caps: FloatArray,
    val rowTables: FloatArray,
    val longitudeOfColumn: FloatArray
)
