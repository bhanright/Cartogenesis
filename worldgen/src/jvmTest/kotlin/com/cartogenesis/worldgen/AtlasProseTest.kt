package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.Atlas
import com.cartogenesis.worldgen.pipeline.Biome
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The atlas's prose is in American English, as the rest of the interface is: every posture and
 * scale it can write, for a realm landlocked or not and with any number of neighbors, is read here.
 */
class AtlasProseTest {

    @Test
    fun `the lore spells as the interface does`() {
        val british = listOf("neighbour", "colour", "harbour", "centre", "metre")
        val found = HashSet<String>()
        for (landlocked in listOf(true, false)) for (neighbors in 0..5) for (draw in 0 until 20) {
            val lore = Atlas.lore(
                Random(draw), "Verrin", "Kingdom", Biome.GRASSLAND, landlocked, neighbors, 3_000_000L * draw, "Kel"
            )
            british.filter { lore.contains(it, ignoreCase = true) }.forEach { found += "$it in \"$lore\"" }
        }
        assertTrue(found.isEmpty(), found.joinToString("\n"))
    }
}
