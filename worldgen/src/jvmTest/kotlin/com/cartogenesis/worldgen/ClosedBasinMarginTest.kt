package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.RiverStage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A river that reaches a closed basin stays in it, wherever it reaches it.
 *
 * A basin is found as the ground the fill raised by at least the minimum depth a lake has to clear,
 * 24 m, and a closed basin's routing is redone on the true ground over those cells alone. The
 * flood's shallow margin, raised by less, kept the fill's routing, which runs across the flood
 * toward its spill; so a river entering the margin near the spill ran along it and out over the
 * rim, to the sea, past a lake the balance had closed without counting that river.
 *
 * Here a closed basin in desert: a deep hollow to the west, a shallow arm 18 m below the rim
 * running east from it to the rim, a channel from the rim to the eastern sea, and a river from the
 * north entering the arm three cells short of the rim.
 */
class ClosedBasinMarginTest {

    @Test
    fun `a river entering a closed basin's shallow margin ends in the basin`() {
        val config = HandMadeWorlds.config()
        val sea = HandMadeWorlds.sea(config, ::land, ::ground)
        val climate = HandMadeWorlds.climate(
            config,
            rainMm = { _, _ -> DESERT_RAIN_MM },
            summerC = { _, _ -> DESERT_SUMMER_C },
            winterC = { _, _ -> DESERT_WINTER_C }
        )
        val solved = RiverStage.solvedBasins(config, sea, climate)
        val basin = solved.basins.single { HandMadeWorlds.cellAt(config, CORE_X.first, CORE_Y.first) in it.cells }
        assertTrue(basin.endorheic, "the basin overflows, so the case does not pose the question")

        val head = HandMadeWorlds.cellAt(config, RIVER_X, RIVER_TOP_Y)
        var cell = head
        var steps = 0
        while (sea.isLand[cell] && solved.routingAfterClosing[cell] >= 0 && steps++ < sea.isLand.size) {
            cell = solved.routingAfterClosing[cell]
        }
        val endsAtSea = !sea.isLand[cell]
        println(
            "CLOSED BASIN MARGIN the basin holds %d cells and is closed; the river from (%d, %d) ends at (%d, %d), %s"
                .format(basin.cells.size, RIVER_X, RIVER_TOP_Y, cell % config.width, cell / config.width, if (endsAtSea) "at sea" else "on land")
        )
        assertTrue(!endsAtSea, "the river entering the closed basin's shallow margin runs on over its rim to the sea")
    }

    private fun land(x: Int, y: Int): Boolean = y in LAND_ROWS && x in LAND_COLUMNS

    private fun ground(x: Int, y: Int): Float = when {
        !land(x, y) -> SEA_FLOOR
        x in CORE_X && y in CORE_Y -> CORE_FLOOR
        x in ARM_X && y in ARM_Y -> ARM_FLOOR
        x == RIM_X && y == RIM_Y -> RIM
        // From the rim east to the sea, falling all the way.
        y == RIM_Y && x > RIM_X -> RIM - CHANNEL_FALL * (x - RIM_X)
        // The river from the north, falling south into the arm.
        x == RIVER_X && y in RIVER_TOP_Y until ARM_Y.first -> RIVER_MOUTH + CHANNEL_FALL * (ARM_Y.first - 1 - y)
        // The plateau round all of it, falling south to the sea; higher than anything above.
        else -> PLATEAU + PLATEAU_RISE * (LAND_ROWS.last - y)
    }

    private companion object {
        val LAND_ROWS = 4..59
        val LAND_COLUMNS = 2..61
        const val SEA_FLOOR = -0.1f

        /** The deep hollow, the shallow arm east of it, and the rim at the arm's east end. */
        val CORE_X = 16..22
        val CORE_Y = 28..34
        val ARM_X = 23..40
        val ARM_Y = 29..33
        const val RIM_X = 41
        const val RIM_Y = 31

        /** Where the river runs south from, and the column it runs down. */
        const val RIVER_X = 38
        const val RIVER_TOP_Y = 6

        /**
         * Heights in the relative field, where 24 m is 0.004: the hollow's floor far below the rim,
         * the arm 0.003 (18 m) below it, the river's last cell 0.001 above it.
         */
        const val CORE_FLOOR = 0.03f
        const val RIM = 0.103f
        const val ARM_FLOOR = 0.1f
        const val RIVER_MOUTH = 0.104f
        const val CHANNEL_FALL = 0.001f
        const val PLATEAU = 0.15f
        const val PLATEAU_RISE = 0.0005f

        /** A hot desert's year: too little rain to fill a hollow of any size. */
        const val DESERT_RAIN_MM = 6f
        const val DESERT_SUMMER_C = 40f
        const val DESERT_WINTER_C = 25f
    }
}
