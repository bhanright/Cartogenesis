package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.DrownedValleys
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A raised valley floor reads on the same ruler as the ground around it.
 *
 * `DrownedValleys` lifts the floor of a drowned notch too narrow for its cell to a height between
 * the channel's floor and the walls beside it, and never above the walls. Every other land cell of
 * `SeaLevelResult.relativeElevation` is its height above the shoreline over the land's half of the
 * field as the world declares it; the raised floors were divided by the field's own highest ground
 * less the shoreline instead, which is a different number on every world. On a world whose land
 * tops out below the declared half, a floor kept under its walls in the height field read above
 * them in the relative field, which is the one routing, climate and drawing read: a dam across the
 * valley mouth the fill was meant to grade.
 *
 * One notch here, a single cell of shallow water on the east coast of a strip of land that tops
 * out at 0.22 of the field above the shoreline, where the declared land half is 0.375.
 */
class DrownedValleyFloorTest {

    @Test
    fun `a raised valley floor stands no higher than the walls beside it on the relative field`() {
        val config = WorldGenConfig(seed = 1L, width = CELLS_ACROSS, height = CELLS_DOWN)
        val scale = config.scale
        val shoreline = scale.shorelineFieldLevel
        val notch = NOTCH_ROW * CELLS_ACROSS + LAND_COLUMNS.last
        val height = FloatField(CELLS_ACROSS, CELLS_DOWN)
        for (row in 0 until CELLS_DOWN) {
            for (column in 0 until CELLS_ACROSS) {
                val cell = row * CELLS_ACROSS + column
                height.data[cell] = when {
                    cell == notch -> shoreline - NOTCH_DEPTH
                    column in LAND_COLUMNS && row in LAND_ROWS ->
                        shoreline + COAST_HEIGHT + RISE_PER_COLUMN * (LAND_COLUMNS.last - column)
                    else -> shoreline - OCEAN_DEPTH
                }
            }
        }
        val highestAboveShoreline = height.data.max() - shoreline
        assertTrue(
            highestAboveShoreline < scale.landHalfOfField,
            "the land reaches the declared half of the field, so the two divisors agree and nothing is asked"
        )

        val isLand = BooleanArray(height.data.size) { height.data[it] >= shoreline }
        val relative = FloatField(CELLS_ACROSS, CELLS_DOWN)
        for (cell in relative.data.indices) {
            val above = height.data[cell] - shoreline
            relative.data[cell] = if (isLand[cell]) above / scale.landHalfOfField else above / scale.seaHalfOfField
        }
        val cut = SeaLevelResult(shoreline, isLand, relative, isLand.count { it })

        val filled = DrownedValleys.apply(cut, height, config)
        assertTrue(filled.isLand[notch], "the notch was not filled, so the fixture asks nothing")

        var lowestWall = Float.MAX_VALUE
        for (rowStep in -1..1) for (columnStep in -1..1) {
            val neighbour = (NOTCH_ROW + rowStep) * CELLS_ACROSS + (LAND_COLUMNS.last + columnStep)
            if (neighbour != notch && isLand[neighbour]) lowestWall = minOf(lowestWall, relative.data[neighbour])
        }
        val floor = filled.relativeElevation.data[notch]
        println(
            "DROWNED VALLEY the raised floor reads %.4f of the land's half, the lowest wall beside it %.4f; the land tops out at %.3f of the field against a declared half of %.3f"
                .format(floor, lowestWall, highestAboveShoreline, scale.landHalfOfField)
        )
        assertTrue(floor >= 0f, "the raised floor reads %.4f, below the shoreline".format(floor))
        assertTrue(
            floor <= lowestWall,
            "the raised floor reads %.4f of the land's half, above the lowest wall beside it at %.4f: a dam across the valley it fills"
                .format(floor, lowestWall)
        )
    }

    private companion object {
        const val CELLS_ACROSS = 64
        const val CELLS_DOWN = 32

        /** A strip of land ten cells wide, falling east to its coast, with sea on every side. */
        val LAND_COLUMNS = 30..39
        val LAND_ROWS = 2..29

        /**
         * The notch: one cell of the east coast, a thousandth of the field (16 m) below the
         * shoreline, inside the 120 m postglacial rise the pass reaches down to.
         */
        const val NOTCH_ROW = 16
        const val NOTCH_DEPTH = 0.001f

        /** The coast stands 0.05 of the field above the shoreline and the land rises 0.019 a column inland. */
        const val COAST_HEIGHT = 0.05f
        const val RISE_PER_COLUMN = 0.019f
        const val OCEAN_DEPTH = 0.05f
    }
}
