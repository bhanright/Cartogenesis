package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.CultureStage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Whether the cell a people is said to have begun in is one that people lives in.
 *
 * A hearth is a catchment, and one at the ice margin is part ice: people settle its bare half and
 * nobody lives on the rest. `Culture.hearthCell` was the catchment's first cell in row order
 * whatever lay there, so in the north, where a catchment's first cell is its most poleward, it was
 * often on the ice.
 *
 * At [SharedWorlds.DETAIL_ROWS]: which of a catchment's cells comes first, and whether it is ice,
 * hangs on the grid's detail.
 */
class CultureHearthCellTest : BorrowsSharedWorlds() {

    @Test
    fun `a people's hearth cell is its own settled ground in the catchment it began in`() {
        val elsewhere = ArrayList<String>()
        SharedWorlds.STANDARD_SEEDS.forEach { seed ->
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            val placement = CultureStage.placeHearths(world.config, world.sea, world.climate, world.rivers)
            val (units, _, hearths) = checkNotNull(placement) { "seed $seed: no hearths were placed at all" }
            val peoples = world.cultures.cultures
            // Every hearth has bare ground of its own, so no people is dropped and the two lists match.
            assertEquals(hearths.size, peoples.size, "seed $seed: peoples and hearths")

            val iceMargin = hearths.count { hearth ->
                units.unitOf.indices.any { units.unitOf[it] == hearth && world.climate.biome[it] == Biome.ICE_SHEET }
            }
            println("HEARTH-CELL seed $seed: ${peoples.size} peoples, $iceMargin of them from a catchment that is part ice")
            peoples.forEach { people ->
                val cell = people.hearthCell
                assertEquals(hearths[people.id], units.unitOf[cell], "seed $seed: people ${people.id}'s catchment")
                if (world.cultures.cultureId[cell] != people.id) {
                    elsewhere.add("seed $seed people ${people.id}: ${world.climate.biome[cell]}, settled by ${world.cultures.cultureId[cell]}")
                }
            }
        }
        assertTrue(elsewhere.isEmpty(), "${elsewhere.size} hearth cells on ground their people did not settle: $elsewhere")
    }
}
