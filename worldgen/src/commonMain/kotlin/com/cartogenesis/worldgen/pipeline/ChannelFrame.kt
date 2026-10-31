package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig

/**
 * The rivers' own surface: the ground less the relief its channels run under, finer than a cell
 * ([UnresolvedRelief]). The erosion's rounds route, fill, notch, cut and walk their spoil on it,
 * and the relief is added back once they are done (docs/DESIGN_LEDGER.md, TH1-1c).
 *
 * A cell's height is its ground on the mean, and its channel lies under that by its relief. Water
 * runs from channel to channel, and a channel's level and a mean are not the same surface: a river
 * leaving a plain through a gorge in a range enters a cell whose mean stands far above the
 * plain's while its channel stands below the plain's. Graded on channels and routed over means, as
 * TH1-2b had it, a cell was cut under the mean of the cell it drained into, a hole the next round's
 * fill raised into standing water. On one field the routing and the cut cannot disagree: the
 * implicit cut leaves no channel below its receiver's channel by construction, and the ground
 * stands over each channel by that cell's own relief.
 *
 * **No channel under the sea.** The relief is the steady relief of the history's wear rate, read
 * without the cell's own height; where a land cell stands less above the shoreline than that, its
 * channel lies at the shoreline and its relief is its height over it. The water a land cell's
 * channel carries leaves it for the sea or for a basin's water, neither of which a channel runs
 * under, so a channel below the sea would be a basin the fill floods. TH1-2b graded a river mouth
 * standing that low to the shoreline plus its whole relief, over its own ground, and left it
 * uncut; this leaves it uncut with its channel at the shoreline.
 * Measured on the worlds it touches the low ground of belts at the coast; see TH1-1c's ledger row.
 *
 * [enter] takes one cut's land into the frame and [leave] takes it back. A cell nothing moved gets
 * its ground back bit for bit, so a pass that changes nothing changes no cell; a cell something
 * moved gets its new channel plus the relief it was lowered by.
 */
internal class ChannelFrame(
    /** Each cell's relief over its channel, in the height field's unit, row-major. */
    private val reliefOf: FloatArray
) {
    private var cells = IntArray(0)
    private var groundOf = FloatArray(0)
    private var channelOf = FloatArray(0)
    private var held = 0
    private var inside = false

    /** The relief a land cell standing at [ground] holds over its channel where the sea stands at [shorelineHeight]. */
    fun reliefAt(cell: Int, ground: Float, shorelineHeight: Float): Float =
        minOf(reliefOf[cell], ground - shorelineHeight).coerceAtLeast(0f)

    /**
     * Lowers each land cell of [sea] that holds relief from its ground to its channel, in [surface]
     * and in the cut's shoreline-relative field alike, the latter by the cut's own rule with
     * [landHalfOfField] as its unit, so that everything routed from the cut reads the channels.
     */
    fun enter(surface: FloatArray, sea: SeaLevelResult, landHalfOfField: Float) {
        check(!inside) { "the channel frame was entered twice" }
        inside = true
        var count = 0
        for (cell in reliefOf.indices) if (sea.isLand[cell] && reliefOf[cell] > 0f) count++
        if (cells.size < count) {
            cells = IntArray(count)
            groundOf = FloatArray(count)
            channelOf = FloatArray(count)
        }
        val relative = sea.relativeElevation.data
        held = 0
        for (cell in reliefOf.indices) {
            if (!sea.isLand[cell] || reliefOf[cell] <= 0f) continue
            val ground = surface[cell]
            val relief = reliefAt(cell, ground, sea.shorelineHeight)
            if (relief <= 0f) continue
            val channel = ground - relief
            surface[cell] = channel
            relative[cell] = (channel - sea.shorelineHeight) / landHalfOfField
            cells[held] = cell
            groundOf[held] = ground
            channelOf[held] = channel
            held++
        }
    }

    /**
     * Raises the cells [enter] lowered back to their ground: as they were where untouched, else
     * their channel plus the relief they were lowered by.
     */
    fun leave(surface: FloatArray) {
        check(inside) { "the channel frame was left without being entered" }
        for (index in 0 until held) {
            val cell = cells[index]
            surface[cell] =
                if (surface[cell] == channelOf[index]) groundOf[index]
                else surface[cell] + (groundOf[index] - channelOf[index])
        }
        held = 0
        inside = false
    }

    /**
     * A copy of [surface], a ground, with each land cell of [isLand] lowered to its channel where
     * the sea stands at [shorelineHeight]: what the next pass will route over.
     */
    fun channelsOf(surface: FloatArray, isLand: BooleanArray, shorelineHeight: Float): FloatArray =
        FloatArray(surface.size) { cell ->
            if (isLand[cell] && reliefOf[cell] > 0f) surface[cell] - reliefAt(cell, surface[cell], shorelineHeight) else surface[cell]
        }

    companion object {
        /**
         * [sea] with each land cell's shoreline-relative height lowered from its ground to its
         * channel, by the relief [plates]' history leaves finer than a cell ([UnresolvedRelief])
         * and no lower than the shoreline: the surface the finished world's rivers and lakes are
         * routed over, as the erosion's rounds routed theirs. Routed over the ground instead, a
         * plain draining through a gorge in a range is a pit under the range's mean, which the
         * river stage's fill would draw as a lake (docs/DESIGN_LEDGER.md, TH1-1c).
         *
         * Under the sediment the relief is buried ([UnresolvedRelief.buriedRelief]): what stands over
         * a filled cell's fill is what the fill's thickness, [SeaLevelResult.fillThicknessMetres],
         * leaves uncovered, and none once it covers the crests. Lowered by the whole relief, a plain
         * a few centimeters a kilometer across lay over its bedrock's relief from cell to cell, which
         * closed pits the river stage drew as lakes (docs/DESIGN_LEDGER.md, TH1-3e4d). A cell with
         * no fill is lowered as before, to the bit.
         *
         * The fill buries the relief its bedrock holds over the shore, [reliefOverTheShoreMetres], as
         * the sediment's laying buries it when it lays a plain in its channels' frame: the shoreline
         * caps what the bedrock can stand over its channel, since a channel runs no lower than the sea
         * it leaves for, and the fill is then laid over that bedrock. Buried whole and capped after,
         * a coastal plain was routed under relief its bedrock never held, below the level its plain
         * was graded to, and the fill a lowered sea leaves as land, laid under water where no channel
         * ran, under the whole relief of the ground it lies on.
         */
        fun routingSea(config: WorldGenConfig, sea: SeaLevelResult, plates: PlateResult): SeaLevelResult {
            val reliefMeters = UnresolvedRelief.meters(config, plates.orogenicExcessKm.data, plates.rockErodibility.data)
            val ground = sea.relativeElevation.data
            val fill = sea.fillThicknessMetres
            val channels = FloatArray(ground.size) { cell ->
                val thickness = if (fill.isEmpty()) 0f else fill[cell]
                val drop = when {
                    !sea.isLand[cell] -> 0f
                    thickness <= 0f -> minOf(config.scale.reliefShareOfMetres(reliefMeters[cell]), ground[cell])
                    else -> {
                        val overTheShore = reliefOverTheShoreMetres(config, reliefMeters[cell], ground[cell], thickness)
                        minOf(config.scale.reliefShareOfMetres(UnresolvedRelief.buriedRelief(overTheShore, thickness)), ground[cell])
                    }
                }
                if (drop > 0f) ground[cell] - drop else ground[cell]
            }
            return sea.copy(relativeElevation = FloatField(sea.relativeElevation.width, sea.relativeElevation.height, channels))
        }

        /**
         * The relief, meters, a filled land cell's bedrock holds over its channel where the sea stands
         * at the shoreline: its relief [reliefMeters], no more than its bedrock stands over the shore,
         * and none where its bedrock lies under it. [groundRelative] is the cell's ground with its fill,
         * on [SeaLevelResult.relativeElevation]'s ruler, and the bedrock lies under it by the rise
         * [fillMetres] of compacted fill makes as it floats on the mantle
         * ([MarineSediment.surfaceRiseMetres]), the books' own rule. The rise is less than the
         * column, since the column is denser than water, so where the relief stands lower than the
         * ground less the whole column the cap cannot bite and the relief is returned as it is.
         */
        fun reliefOverTheShoreMetres(config: WorldGenConfig, reliefMeters: Float, groundRelative: Float, fillMetres: Float): Float {
            val groundMetres = config.scale.metresAboveShoreline(groundRelative)
            if (reliefMeters <= groundMetres - fillMetres) return reliefMeters
            val riseMetres = MarineSediment.surfaceRiseMetres(fillMetres.toDouble(), MarineSediment.Domain.MARGIN, config.isostasy)
            return minOf(reliefMeters.toDouble(), groundMetres - riseMetres).coerceAtLeast(0.0).toFloat()
        }
    }
}
