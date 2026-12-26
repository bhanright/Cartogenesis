package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.RiverStage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A shallow margin two hollows share is split where its water divides, not by steps on the grid.
 *
 * A basin is its cells at the lake's minimum depth and the shallow margin of its flood, and where
 * one flood holds two hollows their margins meet. The margin was handed out breadth first from
 * both hollows at once, so a cell went to whichever hollow was fewer cells away: with the divide
 * three cells from one hollow and twenty-two from the other, the cells just past the divide went
 * to the near hollow, whose balance then counted their rain and whose routing took their water,
 * though the ground under them falls to the far one. That was a property of the grid and not of
 * the ground (conventions, rule 13).
 *
 * Here two closed hollows in desert joined by one shallow corridor 18 m and less below the rim,
 * the divide three cells from the western hollow. Every corridor cell east of the divide drains to
 * the eastern hollow and must belong to it, every cell west of it to the western one, and no closed
 * basin's routing may climb.
 */
class SharedMarginDivideTest {

    @Test
    fun `each cell of a shared margin belongs to the hollow its water runs down to`() {
        val config = HandMadeWorlds.config()
        val sea = HandMadeWorlds.sea(config, ::land, ::ground)
        val climate = HandMadeWorlds.climate(
            config,
            rainMm = { _, _ -> DESERT_RAIN_MM },
            summerC = { _, _ -> DESERT_SUMMER_C },
            winterC = { _, _ -> DESERT_WINTER_C }
        )
        val solved = RiverStage.solvedBasins(config, sea, climate)
        val west = solved.basins.single { HandMadeWorlds.cellAt(config, WEST_CORE_X.first, CORRIDOR_ROW) in it.cells }
        val east = solved.basins.single { HandMadeWorlds.cellAt(config, EAST_CORE_X.first, CORRIDOR_ROW) in it.cells }
        assertTrue(west !== east, "the two hollows were found as one basin, so the case does not pose the question")
        assertTrue(west.endorheic && east.endorheic, "a hollow overflows, so the case does not pose the question")

        val wrong = ArrayList<String>()
        for (y in CORRIDOR_Y) for (x in CORRIDOR_X) {
            if (x == DIVIDE_X) continue
            val cell = HandMadeWorlds.cellAt(config, x, y)
            val expected = if (x < DIVIDE_X) west else east
            val other = if (x < DIVIDE_X) east else west
            if (cell !in expected.cells || cell in other.cells) wrong += "($x, $y)"
        }
        var climbs = 0
        val ground = sea.relativeElevation.data
        for (basin in listOf(west, east)) for (cell in basin.cells) {
            val target = solved.routingAfterClosing[cell]
            if (target >= 0 && ground[target] > ground[cell] + JITTER_ALLOWANCE) climbs++
        }
        // Where the water of the cell four past the divide goes now, for the record.
        val path = ArrayList<String>()
        var at = HandMadeWorlds.cellAt(config, DIVIDE_X + 4, CORRIDOR_ROW)
        repeat(8) {
            if (at < 0) return@repeat
            path += "(%d, %d) %.5f".format(at % config.width, at / config.width, ground[at])
            at = solved.routingAfterClosing[at]
        }
        println("SHARED MARGIN the water four cells east of the divide runs ${path.joinToString(" -> ")}")
        println(
            "SHARED MARGIN %d of the corridor's cells went to the hollow across the divide from them: %s; %d closed-basin cells drain uphill"
                .format(wrong.size, wrong.take(12), climbs)
        )
        assertTrue(wrong.isEmpty(), "${wrong.size} margin cells belong to the hollow across the divide from them: ${wrong.take(12)}")
        assertTrue(climbs == 0, "$climbs cells of a closed basin are routed uphill")
    }

    private fun land(x: Int, y: Int): Boolean = y in LAND_ROWS && x in LAND_COLUMNS

    private fun ground(x: Int, y: Int): Float = when {
        !land(x, y) -> SEA_FLOOR
        (x in WEST_CORE_X || x in EAST_CORE_X) && y in CORE_Y -> CORE_FLOOR
        x in CORRIDOR_X && y in CORRIDOR_Y -> when {
            x <= DIVIDE_X -> DIVIDE - WEST_FALL * (DIVIDE_X - x)
            else -> DIVIDE - (DIVIDE - CORRIDOR_LOW) * (x - DIVIDE_X) / (CORRIDOR_X.last - DIVIDE_X)
        }
        x == RIM_X && y == CORRIDOR_ROW -> RIM
        // From the rim east to the sea, falling all the way.
        y == CORRIDOR_ROW && x > RIM_X -> RIM - CHANNEL_FALL * (x - RIM_X)
        // The plateau round all of it, higher than anything inside.
        else -> PLATEAU + PLATEAU_RISE * (LAND_ROWS.last - y)
    }

    private companion object {
        val LAND_ROWS = 4..59
        val LAND_COLUMNS = 2..61
        const val SEA_FLOOR = -0.1f

        /** The two deep hollows, the corridor between them, its divide, and the rim east of all of it. */
        val WEST_CORE_X = 10..14
        val EAST_CORE_X = 41..45
        val CORE_Y = 28..34
        val CORRIDOR_X = 15..40
        val CORRIDOR_Y = 29..33
        const val CORRIDOR_ROW = 31
        const val DIVIDE_X = 18
        const val RIM_X = 46

        /**
         * Heights in the relative field, where 24 m is 0.004: the hollows far below the rim, the
         * divide 0.0005 (3 m) below it, the corridor falling 0.0005 a cell west of the divide and
         * evenly east of it to 0.0025 (15 m) below the divide at the eastern hollow.
         */
        const val CORE_FLOOR = 0.03f
        const val RIM = 0.103f
        const val DIVIDE = 0.1025f
        const val WEST_FALL = 0.0005f
        const val CORRIDOR_LOW = 0.1f
        const val CHANNEL_FALL = 0.001f
        const val PLATEAU = 0.15f
        const val PLATEAU_RISE = 0.0005f

        /**
         * The routing into a closed basin's water reads the ground with `LakeWaterBalance.jitter`
         * added, up to 1e-5 a cell; twice that is the most a step that follows the ground can rise.
         */
        const val JITTER_ALLOWANCE = 2e-5f

        /** A hot desert's year: too little rain to fill a hollow of any size. */
        const val DESERT_RAIN_MM = 6f
        const val DESERT_SUMMER_C = 40f
        const val DESERT_WINTER_C = 25f
    }
}
