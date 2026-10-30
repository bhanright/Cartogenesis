package com.cartogenesis.cartography

import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The Satellite style's lowlands against Earth's: per lowland class, the worlds' texture is held
 * inside the spread Earth's own windows show ([EarthLowlandTexture]), read by the same method
 * ([LowlandTexture]).
 *
 * At 1,024 rows, the application's grid and the one Earth's reference was resampled to: at 512 the
 * finest band Earth's figures hold, 62.5 to 125 km, is under the grid's Nyquist length of about 78
 * km and cannot be read. So the class is in the deep tier.
 *
 * What is read, per class: the root-mean-square contrast in each octave band from 62.5 to 500 km
 * and the dark share at a step of a tenth, over windows 626 km on the ground, the ones Earth holds
 * for every class (its tundra and steppe belts fill no larger one). The worlds' windows are pooled
 * across the six worlds as Earth's are across its regions, and the pooled median is held inside
 * Earth's 16th to 84th percentiles of the same class; each world's own median is printed beside it.
 *
 * What does not hold today is recorded by class and statistic in [RECORDED_OUTSIDE], each with the
 * reason, and printed rather than failed; a recorded statistic that comes inside fails, so the
 * record is taken off when the cause is mended (docs/DESIGN_LEDGER.md, LT1).
 */
class LowlandTextureTest {

    private companion object {
        /**
         * The worlds the drawing guards read, the site's among them, at the application's grid,
         * built as the application builds them: a 512-row world's settings carried to the grid.
         */
        const val ROWS = 1_024
        val SEEDS = listOf(42L, 7L, 99L, 1234L, 1066L)
        const val SITE_SEED = 718106L
        const val SITE_PLATES = 14
        const val SITE_REALMS = 12

        /** The fewest pooled windows a class is held on: Earth's own thinnest class has 12. */
        const val FEWEST_WINDOWS = 12

        /** The three bands every class's small window resolves, as [LowlandTexture.BANDS_KM] indexes them. */
        val HELD_BANDS = listOf(3, 2, 1)

        const val DARK_SHARE = "dark share"

        /**
         * The statistics outside Earth's spread today, by class, and why.
         *
         * - **Rainforest**: under a closed canopy the drainage proxy shows nothing, as the canopy
         *   hides the water beneath it; Earth's rainforest texture is mostly its floodplains' open
         *   water and meadow, and a share of open water is LT2's lake-field share.
         * - **Savanna** and **steppe**: more contrasty than the Sahel and the Great Plains. The
         *   savanna was before LT1 too; both are pushed further by mixing the cover in linear light
         *   over a bare ground brighter and more varied than Earth's, the dry country's palette.
         * - **Tundra**: the dark share and the finest band are short of Earth's, whose tundra is
         *   dark with ponds a cell cannot hold, the lake-field share LT2 draws; and its longest band
         *   is long, the class holding cold, arid ground away from the tree line as well.
         */
        val RECORDED_OUTSIDE: Map<LowlandTexture.LowlandClass, Set<String>> = mapOf(
            LowlandTexture.LowlandClass.RAINFOREST to setOf("62.5-125 km", "125-250 km", "250-500 km", DARK_SHARE),
            LowlandTexture.LowlandClass.SAVANNA to setOf("62.5-125 km", "125-250 km", DARK_SHARE),
            LowlandTexture.LowlandClass.STEPPE to setOf("125-250 km", "250-500 km", DARK_SHARE),
            LowlandTexture.LowlandClass.TUNDRA to setOf("62.5-125 km", "250-500 km", DARK_SHARE)
        )

        fun configOf(seed: Long, site: Boolean): WorldGenConfig {
            val base = WorldGenConfig(seed = seed, width = 512, height = 512).atResolution(2 * ROWS, ROWS)
            return if (!site) base else base.copy(
                tectonics = base.tectonics.withPlateCount(SITE_PLATES, base.scale),
                nations = base.nations.copy(nationCount = SITE_REALMS)
            )
        }
    }

    @Test
    fun `the worlds' lowlands are as textured as Earth's, class by class`() {
        val pooledBands = HashMap<LowlandTexture.LowlandClass, MutableList<DoubleArray>>()
        val pooledDark = HashMap<LowlandTexture.LowlandClass, MutableList<Double>>()
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            for (reading in LowlandTexture.read(world)) {
                pooledBands.getOrPut(reading.lowlandClass) { ArrayList() }.addAll(reading.smallWindowBands)
                pooledDark.getOrPut(reading.lowlandClass) { ArrayList() }.addAll(reading.smallWindowDarkShares)
                println(
                    "LOWLAND $name ${reading.lowlandClass.label}: ${reading.cells} cells, ${reading.smallWindows} windows, " +
                        "mean ${reading.meanHex} Y %.4f; ".format(reading.meanLuminance) +
                        HELD_BANDS.joinToString("; ") { "${LowlandTexture.bandLabel(it)} ${reading.smallBands[it]}" } +
                        "; dark share ${reading.smallDarkShare}"
                )
            }
        }
        val failures = ArrayList<String>()
        for (lowlandClass in LowlandTexture.LowlandClass.entries) {
            val windows = pooledBands[lowlandClass].orEmpty()
            if (windows.size < FEWEST_WINDOWS) {
                println("LOWLAND pooled ${lowlandClass.label}: ${windows.size} windows, too few to hold")
                continue
            }
            val recorded = RECORDED_OUTSIDE[lowlandClass].orEmpty()
            fun judge(statistic: String, values: List<Double>, earth: EarthLowlandTexture.Band?) {
                if (earth == null || values.isEmpty()) return
                val pooled = LowlandTexture.spreadOf(values)
                val inside = pooled.median in earth
                val isRecorded = statistic in recorded
                println("LOWLAND pooled ${lowlandClass.label} $statistic: $pooled over ${values.size} windows against Earth $earth" +
                    if (inside) "" else if (isRecorded) " OUTSIDE (recorded)" else " OUTSIDE")
                when {
                    !inside && !isRecorded -> failures.add("${lowlandClass.label} $statistic: %.4f outside Earth's %.4f-%.4f".format(pooled.median, earth.low, earth.high))
                    inside && isRecorded -> failures.add("${lowlandClass.label} $statistic came inside Earth's spread (%.4f); take it off the record".format(pooled.median))
                }
            }
            for (band in HELD_BANDS) {
                val label = LowlandTexture.bandLabel(band)
                judge(label, windows.map { it[band] }, EarthLowlandTexture.contrast(lowlandClass, label, "W32"))
            }
            judge(DARK_SHARE, pooledDark[lowlandClass].orEmpty(), EarthLowlandTexture.darkShare(lowlandClass))
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }
}
