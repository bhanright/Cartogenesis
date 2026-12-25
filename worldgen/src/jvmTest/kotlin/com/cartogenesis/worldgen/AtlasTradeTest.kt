package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.Atlas
import com.cartogenesis.worldgen.pipeline.Biome
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The atlas's trade lines may not contradict the map: a realm does not buy a staple its own country
 * grows, and it does not buy a staple it sells under another name.
 *
 * Each biome is tried as the whole of a realm, on a coast and in the mountains so that salt and iron
 * are answered and only the biomes' own staples are in question, with many draws of the export
 * shuffle. What counts as which staple, and which country grows it, is written out here rather than
 * read from [Atlas], so the test is a second statement of the geography and not a copy of the table.
 */
class AtlasTradeTest {

    /** Each good the export lists can name that is one of the staples imports ask for. */
    private val stapleOfGood = mapOf(
        "timber" to "timber", "hardwood" to "timber",
        "grain" to "grain", "rice" to "grain",
        "iron" to "iron",
        "salt" to "salt", "sea salt" to "salt",
        "spices" to "spices",
        "wine" to "wine"
    )

    /** Country that grows a staple: a realm made wholly of it never imports that staple. */
    private val grownBy = mapOf(
        "timber" to setOf(
            Biome.TEMPERATE_FOREST, Biome.TEMPERATE_RAINFOREST, Biome.TAIGA, Biome.TROPICAL_RAINFOREST,
            Biome.TROPICAL_SEASONAL_FOREST, Biome.MONSOON_FOREST
        ),
        "grain" to setOf(Biome.GRASSLAND, Biome.MONSOON_FOREST, Biome.MEDITERRANEAN),
        "wine" to setOf(Biome.MEDITERRANEAN, Biome.SHRUBLAND),
        "spices" to setOf(Biome.TROPICAL_RAINFOREST, Biome.MONSOON_FOREST)
    )

    private val draws = 200

    @Test
    fun `no realm buys a staple it sells`() {
        val contradictions = ArrayList<String>()
        for (biome in Biome.entries) {
            val wholly = listOf(biome to 1f)
            repeat(draws) { draw ->
                val exports = Atlas.exports(Random(draw), wholly, 0.5f, 0f, 0.5f, emptyList())
                val imports = Atlas.imports(wholly, 0.5f, 0.5f, exports)
                val sold = exports.mapNotNull { stapleOfGood[it] }.toSet()
                imports.filter { it in sold }.forEach { contradictions += "$biome sells $exports and buys $it" }
            }
        }
        assertTrue(contradictions.isEmpty(), contradictions.distinct().joinToString("\n"))
    }

    @Test
    fun `no realm buys a staple its own country grows`() {
        val contradictions = ArrayList<String>()
        for ((staple, biomes) in grownBy) {
            for (biome in biomes) {
                val wholly = listOf(biome to 1f)
                repeat(draws) { draw ->
                    val exports = Atlas.exports(Random(draw), wholly, 0.5f, 0f, 0.5f, emptyList())
                    if (staple in Atlas.imports(wholly, 0.5f, 0.5f, exports)) {
                        contradictions += "a realm wholly of $biome imports $staple"
                    }
                }
            }
        }
        assertTrue(contradictions.isEmpty(), contradictions.distinct().joinToString("\n"))
    }
}
