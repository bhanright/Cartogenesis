package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.NationResult
import com.cartogenesis.worldgen.pipeline.NationStage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Two questions of the realm stage on worlds drawn by hand: whether a realm left with next to no
 * land by "leave wilderness" is still made a country, and whether a realm is governed from its own
 * home ground rather than from a colony across the water.
 *
 * The grid is the default world's at 256 rows, 512 cells by 256, so a cell holds the ground it
 * holds in the standard coarse worlds, about 6,100 km².
 */
class RealmGroundTest {

    private val config = WorldGenConfig(seed = 1L, width = 512, height = 256)

    /** Land on the block of rows [MAINLAND_ROWS] and columns [MAINLAND_COLUMNS], and on [ISLAND]. */
    private fun isLand(column: Int, row: Int) =
        (row in MAINLAND_ROWS && column in MAINLAND_COLUMNS) ||
            (row in ISLAND_ROWS && column in ISLAND_COLUMNS)

    private val sea = HandMadeWorlds.sea(config, ::isLand) { column, row -> if (isLand(column, row)) 0.05f else -0.5f }

    private fun cell(column: Int, row: Int) = row * config.width + column

    private fun habitability(value: (Int, Int) -> Float) = FloatField(config.width, config.height).also { field ->
        for (cell in field.data.indices) {
            val column = cell % config.width
            val row = cell / config.width
            if (isLand(column, row)) field.data[cell] = value(column, row)
        }
    }

    @Test
    fun `a realm left with less than a capital's hinterland is released whole`() {
        // Three realms across the mainland. The middle one's ground is all too poor to settle, so
        // the wilderness pass would leave it its capital's one cell, 6,100 km², of the 110,000 km²
        // (a disc of the 187.5 km hinterland a capital is judged by) a realm needs.
        fun realmAt(column: Int) = when {
            column < 150 -> 0
            column < 190 -> 1
            else -> 2
        }
        val nationId = IntArray(config.width * config.height) { cell ->
            if (sea.isLand[cell]) realmAt(cell % config.width) else NationResult.UNCLAIMED
        }
        val origins = listOf(cell(120, 120), cell(170, 120), cell(195, 120))
        val habitability = habitability { column, _ -> if (realmAt(column) == 1) 0.05f else 0.9f }

        val kept = NationStage.leaveWilderness(config, sea, habitability, nationId, origins)

        val cellsOf = IntArray(kept.size)
        for (cell in nationId.indices) {
            val realm = nationId[cell]
            if (realm == NationResult.UNCLAIMED) continue
            assertTrue(realm in kept.indices, "cell $cell holds realm $realm of ${kept.size}")
            cellsOf[realm]++
        }
        assertEquals(listOf(0, 2), kept, "the poor realm survived, or the ids were not closed up")
        assertEquals(NationResult.UNCLAIMED, nationId[origins[1]], "the poor realm's capital is still a country")
        assertEquals(1, nationId[origins[2]], "the realm after the released one was not numbered down")
        cellsOf.forEachIndexed { realm, cells ->
            assertTrue(
                cells * config.squareKilometresPerCell >= SMALLEST_REALM_KM2,
                "realm $realm holds ${cells * config.squareKilometresPerCell} km²"
            )
        }
    }

    @Test
    fun `a realm's capital is on the land that holds its origin`() {
        // One realm: a large poor mainland holding its origin, and a small rich island. Scored over
        // the whole realm, the capital went to the island.
        val nationId = IntArray(config.width * config.height) { cell ->
            if (sea.isLand[cell]) 0 else NationResult.UNCLAIMED
        }
        val origin = cell(150, 120)
        val habitability = habitability { column, row ->
            if (row in ISLAND_ROWS && column in ISLAND_COLUMNS) 1f else 0.1f
        }
        val climate = HandMadeWorlds.climate(config, rainMm = { _, _ -> 800f })
        val rivers = HandMadeWorlds.rivers(config, sea, receiver = { _, _ -> -1 })

        val nation = NationStage.describe(config, sea, climate, rivers, habitability, nationId, listOf(origin)).single()

        val capitalColumn = nation.capitalCell % config.width
        val capitalRow = nation.capitalCell / config.width
        assertTrue(
            capitalRow in MAINLAND_ROWS && capitalColumn in MAINLAND_COLUMNS,
            "the capital is at column $capitalColumn, row $capitalRow, off the land its origin is on"
        )
    }

    private companion object {
        val MAINLAND_ROWS = 100..140
        val MAINLAND_COLUMNS = 100..200
        val ISLAND_ROWS = 110..114
        val ISLAND_COLUMNS = 230..234

        /** A disc of the 187.5 km a capital's hinterland is judged over, in square kilometers. */
        const val SMALLEST_REALM_KM2 = kotlin.math.PI * 187.5 * 187.5
    }
}
