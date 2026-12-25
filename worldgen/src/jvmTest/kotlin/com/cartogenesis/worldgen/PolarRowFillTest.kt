package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.FlowRouting
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The top and bottom rows are not a way off the map.
 *
 * The map is a whole world, and its first and last rows are rings of cells round the poles, each
 * cell a neighbour of the next; there is nothing beyond either for water to run off to. The
 * depression fill seeded every land cell of both rows as an outlet all the same, so a hollow on a
 * polar row was never raised, its cells kept no receiver, and the water of everything draining to
 * them ended on dry land a few cells from the pole: up to 32 such outlets on the default worlds
 * of seeds 42, 7, 1234 and 99 at 512 rows, draining up to 1,110 cells. A polar hollow fills and
 * spills like any other, and a land with no sea at all ends its water at its lowest cell, the one
 * place nothing is lower.
 */
class PolarRowFillTest {

    @Test
    fun `a hollow on a polar row is filled to its rim and drains to the sea`() {
        val cellCount = CELLS_ACROSS * CELLS_DOWN
        val isLand = BooleanArray(cellCount) { it % CELLS_ACROSS !in SEA_COLUMNS }
        val ground = FloatField(CELLS_ACROSS, CELLS_DOWN)
        for (cell in 0 until cellCount) {
            val column = cell % CELLS_ACROSS
            ground.data[cell] = if (isLand[cell]) LAND_LEVEL + RISE_PER_COLUMN * column else SEA_LEVEL
        }
        val pit = POLAR_PIT_COLUMN
        ground.data[pit] = POLAR_PIT_LEVEL
        val rim = LAND_LEVEL + RISE_PER_COLUMN * (POLAR_PIT_COLUMN - 1)

        val filled = FlowRouting.fillDepressions(CELLS_ACROSS, CELLS_DOWN, isLand, ground)
        val target = directions(isLand, ground, filled)
        val withoutTarget = isLand.indices.count { isLand[it] && target[it] < 0 }
        println(
            "POLAR ROW the hollow on the top row went %.4f to %.4f against a rim of %.4f; %d land cells have no receiver"
                .format(ground.data[pit], filled.data[pit], rim, withoutTarget)
        )
        assertTrue(
            filled.data[pit] >= rim,
            "the hollow on the top row stands at %.4f, below the %.4f rim it spills over: the polar row was taken for an outlet"
                .format(filled.data[pit], rim)
        )
        assertEquals(0, withoutTarget, "$withoutTarget land cells have no receiver on a land that meets the sea")
    }

    @Test
    fun `a land with no sea ends its water at its lowest cell and nowhere else`() {
        val cellCount = CELLS_ACROSS * CELLS_DOWN
        val isLand = BooleanArray(cellCount) { true }
        val ground = FloatField(CELLS_ACROSS, CELLS_DOWN)
        for (cell in 0 until cellCount) {
            val fromTheLowest = abs(cell / CELLS_ACROSS - LOWEST_ROW) + abs(cell % CELLS_ACROSS - LOWEST_COLUMN)
            ground.data[cell] = LAND_LEVEL + RISE_PER_COLUMN * fromTheLowest
        }
        val lowest = LOWEST_ROW * CELLS_ACROSS + LOWEST_COLUMN

        val filled = FlowRouting.fillDepressions(CELLS_ACROSS, CELLS_DOWN, isLand, ground)
        val target = directions(isLand, ground, filled)
        val sinks = isLand.indices.filter { target[it] < 0 }
        println("POLAR ROW a land with no sea has ${sinks.size} cells with no receiver: $sinks, its lowest is $lowest")
        assertEquals(listOf(lowest), sinks, "the water of a land with no sea ends somewhere other than its lowest cell alone")
    }

    private fun directions(isLand: BooleanArray, ground: FloatField, filled: FloatField): IntArray =
        FlowRouting.flowDirections(
            CELLS_ACROSS, CELLS_DOWN, isLand, ground, filled, seed = 1L,
            cellHeightInCellWidths = WorldGenConfig().cellHeightInCellWidths,
            smoothFieldLatticeColumns = CELLS_ACROSS / SMOOTH_FIELD_PERIOD_CELLS
        )

    private companion object {
        const val CELLS_ACROSS = 32
        const val CELLS_DOWN = 16

        /** The 512 grid's eight-cell smooth-field period, as lattice cells across this grid. */
        const val SMOOTH_FIELD_PERIOD_CELLS = 8

        /** A strip of sea down the western columns, every row of it, and land rising away from it. */
        val SEA_COLUMNS = 0..3
        const val SEA_LEVEL = -0.1f
        const val LAND_LEVEL = 0.1f
        const val RISE_PER_COLUMN = 0.001f

        /** A hollow in the top row, well below the ground either side of it. */
        const val POLAR_PIT_COLUMN = 20
        const val POLAR_PIT_LEVEL = 0.05f

        /** Where the land with no sea is lowest: away from both polar rows. */
        const val LOWEST_ROW = 8
        const val LOWEST_COLUMN = 10
    }
}
