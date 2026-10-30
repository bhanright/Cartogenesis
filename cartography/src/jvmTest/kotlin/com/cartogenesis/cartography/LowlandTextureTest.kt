package com.cartogenesis.cartography

import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The Satellite style's lowlands against Earth's: per lowland class, each world's texture is held
 * inside the spread Earth's own windows show ([EarthLowlandTexture]), read by the same method
 * ([LowlandTexture]).
 *
 * At 1,024 rows, the application's grid and the one Earth's reference was resampled to: at 512 the
 * finest band Earth's figures hold, 62.5 to 125 km, is under the grid's Nyquist length of about 78
 * km and cannot be read. So the class is in the deep tier.
 *
 * What is held, for every class a world has enough of: the median across its small windows (626 km
 * on the ground) of the root-mean-square contrast in each octave band from 62.5 to 500 km, and of
 * the dark share at a step of a tenth, each inside Earth's 16th to 84th percentiles across its
 * windows of the same class. The small windows are the ones Earth holds for every class (its
 * tundra and steppe belts fill no larger one).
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

        /**
         * The fewest small windows a world's class is held on: four, enough that its median is not
         * one window's figure. A class with fewer is reported and not held.
         */
        const val FEWEST_WINDOWS = 4

        /** The three bands every class's small window resolves, as [LowlandTexture.BANDS_KM] indexes them. */
        val HELD_BANDS = listOf(3, 2, 1)

        fun configOf(seed: Long, site: Boolean): WorldGenConfig {
            val base = WorldGenConfig(seed = seed, width = 512, height = 512).atResolution(2 * ROWS, ROWS)
            return if (!site) base else base.copy(
                tectonics = base.tectonics.withPlateCount(SITE_PLATES, base.scale),
                nations = base.nations.copy(nationCount = SITE_REALMS)
            )
        }
    }

    @Test
    fun `every world's lowlands are as textured as Earth's, class by class`() {
        val failures = ArrayList<String>()
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            for (reading in LowlandTexture.read(world)) {
                val lowlandClass = reading.lowlandClass
                val held = reading.smallWindows >= FEWEST_WINDOWS
                val line = StringBuilder("LOWLAND $name ${lowlandClass.label}: ${reading.cells} cells, ${reading.smallWindows} windows, mean ${reading.meanHex} Y %.4f".format(reading.meanLuminance))
                for (band in HELD_BANDS) {
                    val label = LowlandTexture.bandLabel(band)
                    val earth = EarthLowlandTexture.contrast(lowlandClass, label, "W32") ?: continue
                    val spread = reading.smallBands[band] ?: continue
                    val inside = spread.median in earth
                    line.append("; $label $spread against Earth $earth${if (inside) "" else " OUTSIDE"}")
                    if (held && !inside) failures.add("$name ${lowlandClass.label} $label: %.4f outside Earth's %.4f-%.4f".format(spread.median, earth.low, earth.high))
                }
                val earthDark = EarthLowlandTexture.darkShare(lowlandClass)
                val dark = reading.smallDarkShare
                if (earthDark != null && dark != null) {
                    val inside = dark.median in earthDark
                    line.append("; dark share $dark against Earth $earthDark${if (inside) "" else " OUTSIDE"}")
                    if (held && !inside) failures.add("$name ${lowlandClass.label} dark share: %.4f outside Earth's %.4f-%.4f".format(dark.median, earthDark.low, earthDark.high))
                }
                if (!held) line.append(" (too few windows to hold)")
                println(line)
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }
}
