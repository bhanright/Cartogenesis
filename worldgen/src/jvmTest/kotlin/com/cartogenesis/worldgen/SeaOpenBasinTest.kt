package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.RiverStage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A hollow beside the sea holds the sea's level, not a level its own balance would keep.
 *
 * The routing stands the sea at the shoreline, so land below the shoreline beside it is filled to
 * the sea's level and found as a basin like any other. In a dry country the balance then held its
 * water below the brim, and the map drew a closed lake 46 m and 61 m under a sea it touched (seed
 * 987811 at 1,024 rows). Nothing holds water below the sea in a hollow the sea can reach: the sea
 * flows in.
 *
 * Here a desert coast with a hollow 300 m below the shoreline whose eastern cells meet the sea.
 */
class SeaOpenBasinTest {

    @Test
    fun `a hollow that meets the sea is not a closed basin`() {
        val config = HandMadeWorlds.config()
        val sea = HandMadeWorlds.sea(config, ::land, ::ground)
        val climate = HandMadeWorlds.climate(
            config,
            rainMm = { _, _ -> DESERT_RAIN_MM },
            summerC = { _, _ -> DESERT_SUMMER_C },
            winterC = { _, _ -> DESERT_WINTER_C }
        )
        val hollow = HandMadeWorlds.cellAt(config, HOLLOW_X.first, HOLLOW_Y.first)
        val solved = RiverStage.solvedBasins(config, sea, climate)
        val basin = solved.basins.single { hollow in it.cells }
        val rivers = RiverStage.generate(config, sea, climate)
        val lakes = rivers.lakes
        val lake = if (lakes.isLake(hollow)) lakes.lakes[lakes.lakeId[hollow]] else null
        println(
            "SEA-OPEN BASIN the hollow's basin is %s; the hollow is %s"
                .format(
                    if (basin.endorheic) "closed" else "open",
                    lake?.let { "a lake at %.4f, %s".format(it.surfaceElevation, if (it.endorheic) "endorheic" else "full") }
                        ?: if (lakes.isPlaya(hollow)) "a playa" else "dry"
                )
        )
        assertTrue(!basin.endorheic, "the balance closed a hollow that meets the sea")
        assertTrue(lake != null && !lake.endorheic, "the hollow that meets the sea is not a full lake at the sea's level")
    }

    private fun land(x: Int, y: Int): Boolean = y in LAND_ROWS && x in LAND_COLUMNS

    private fun ground(x: Int, y: Int): Float = when {
        !land(x, y) -> SEA_FLOOR
        x in HOLLOW_X && y in HOLLOW_Y -> HOLLOW_FLOOR
        else -> PLATEAU + PLATEAU_RISE * (LAND_COLUMNS.last - x)
    }

    private companion object {
        val LAND_ROWS = 4..59
        val LAND_COLUMNS = 2..59
        const val SEA_FLOOR = -0.1f

        /** The hollow, its eastern column against the sea east of the land. */
        val HOLLOW_X = 50..59
        val HOLLOW_Y = 28..34

        /** Heights in the relative field: the hollow 0.05 (300 m) below the shoreline, the land above it. */
        const val HOLLOW_FLOOR = -0.05f
        const val PLATEAU = 0.1f
        const val PLATEAU_RISE = 0.0005f

        /** A hot desert's year: too little rain to fill a hollow of any size. */
        const val DESERT_RAIN_MM = 6f
        const val DESERT_SUMMER_C = 40f
        const val DESERT_WINTER_C = 25f
    }
}
