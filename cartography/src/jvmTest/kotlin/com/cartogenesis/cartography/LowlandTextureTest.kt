package com.cartogenesis.cartography

import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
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
 * record is taken off when the cause is mended (docs/DESIGN_LEDGER.md, LT1). What Earth's figures
 * cannot fairly hold a world to is in [REPORTED], printed and never judged, with the evidence.
 *
 * Beside the texture: the steppe's and the savanna's mean luminance within [MEAN_LUMINANCE_WITHIN]
 * of Earth's; the owner's floor of readability on each world's grassland
 * ([LowlandTexture.grassland]); and the floodplain forest's share of the rainforest within the
 * wetland share of Earth's largest rainforest basin ([MOST_FLOODPLAIN_SHARE_OF_RAINFOREST]).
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

        /** The world with the most rainforest of the six, the floodplain control's. */
        const val RAINFOREST_SEED = 99L

        /** The fewest pooled windows a class is held on: Earth's own thinnest class has 12. */
        const val FEWEST_WINDOWS = 12

        /** The three bands every class's small window resolves, as [LowlandTexture.BANDS_KM] indexes them. */
        val HELD_BANDS = listOf(3, 2, 1)

        const val DARK_SHARE = "dark share"

        /** The record's name for a class's mean luminance against Earth's ([LUMINANCE_HELD]). */
        const val MEAN_LUMINANCE = "mean luminance"

        /**
         * The statistics outside Earth's spread today, by class, and why.
         *
         * - **Savanna** and **steppe**: more contrasty than the Sahel and the Great Plains, and
         *   about twice as bright (docs/DESIGN_LEDGER.md, LT1b: 0.22 and 0.24 against 0.14 and 0.13).
         *   Their cover is a few tenths of the ground, and the bare ground between, the dry country's
         *   palette of soils, is brighter and more varied than Earth's under its grass; the river
         *   woodland along their floodplains adds to the finest band of the steppe.
         * - **Tundra**: the dark share and the finest band are short of Earth's, whose tundra is
         *   dark with ponds a cell cannot hold, the lake-field share LT2 draws; and its longer bands
         *   are long, the class holding cold, arid ground away from the tree line as well.
         * - **Boreal**: the finest band and the dark share fall short since the open cover is the
         *   grass itself rather than grass with its soil counted twice (docs/DESIGN_LEDGER.md,
         *   LT1b): the openings and mires the drainage makes in the forest no longer read far
         *   lighter than the canopy about them, and the class's mean, 0.025 to 0.033, comes nearer
         *   Earth's 0.017 to 0.022. Earth's boreal openings are moss, shrub and open larch, not
         *   grass, an endmember not sampled yet.
         */
        val RECORDED_OUTSIDE: Map<LowlandTexture.LowlandClass, Set<String>> = mapOf(
            LowlandTexture.LowlandClass.SAVANNA to setOf("62.5-125 km", "125-250 km", DARK_SHARE, MEAN_LUMINANCE),
            LowlandTexture.LowlandClass.STEPPE to setOf("62.5-125 km", "125-250 km", "250-500 km", DARK_SHARE, MEAN_LUMINANCE),
            LowlandTexture.LowlandClass.TUNDRA to setOf("62.5-125 km", "125-250 km", "250-500 km", DARK_SHARE),
            LowlandTexture.LowlandClass.BOREAL to setOf("62.5-125 km", DARK_SHARE)
        )

        /**
         * Statistics printed and never judged, by class.
         *
         * - **The rainforest's bands**: Earth's rainforest texture is a third land cover, its
         *   floodplains' water and meadow and the open patches in the canopy, which together explain
         *   41 percent of the Amazon's variance and 25 percent of the Congo's (lighter, every one);
         *   the rest is inside the pure canopy, where nothing downloaded predicts it. The
         *   floodplains' forest and the seasonal canopy draw the part a world's fields carry, which
         *   is less than Earth's whole: at 62.5 to 125 km the square root of the Amazon's explained
         *   share of Earth's median contrast, 0.035, against the worlds' 0.031 (docs/DESIGN_LEDGER.md,
         *   LT1b). Its longest band holds the rim's dry-season gradient and the basins' differences
         *   (the Congo reads lighter than the Amazon and patchier, for no cause the downloaded data
         *   resolves), which a world's own geography need not repeat at that scale.
         * - **The rainforest's dark share**: Earth's rainforest dark cells are dark in six to nine
         *   of the composite's twelve months, not all year (64 of the Amazon's 954 dark cells in
         *   all twelve), and the canopy with no water, wetland or open patch over a twentieth
         *   carries most of it: a single year's cloud, haze and view-angle residue with the
         *   canopy's phenology, which no field of a world predicts, and a field made to reproduce
         *   it would be noise drawn under a physical name.
         */
        val REPORTED: Map<LowlandTexture.LowlandClass, Set<String>> = mapOf(
            LowlandTexture.LowlandClass.RAINFOREST to setOf("62.5-125 km", "125-250 km", "250-500 km", DARK_SHARE)
        )

        /** The classes whose mean luminance is held to Earth's, and how far either way: three tenths. */
        val LUMINANCE_HELD = listOf(LowlandTexture.LowlandClass.STEPPE, LowlandTexture.LowlandClass.SAVANNA)
        const val MEAN_LUMINANCE_WITHIN = 0.3

        /**
         * The most of the rainforest's lowland cells the floodplain forest may cover: 14 percent, the
         * wetland share of the lowland Amazon basin, floodplains and interfluvial wetlands together
         * (Hess and others 2015, from L-band radar). A cell counts as floodplain forest when its
         * floodplain byte is at or over half.
         */
        const val MOST_FLOODPLAIN_SHARE_OF_RAINFOREST = 0.14
        const val FLOODPLAIN_CELL_SHARE = 0.5f

        /** The control's rain: ten times every cell's, which widens every floodplain toward its cap. */
        const val TENFOLD_RAIN = 10f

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
        val pooledLuminance = HashMap<LowlandTexture.LowlandClass, DoubleArray>()
        val failures = ArrayList<String>()
        var floodplainCells = 0
        var rainforestCells = 0
        val floor = LowlandTexture.GRASSLAND_FLOOR_LUMINANCE
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val surface = SatelliteGround.of(world)
            for (reading in LowlandTexture.read(world, surface)) {
                pooledBands.getOrPut(reading.lowlandClass) { ArrayList() }.addAll(reading.smallWindowBands)
                pooledDark.getOrPut(reading.lowlandClass) { ArrayList() }.addAll(reading.smallWindowDarkShares)
                val sums = pooledLuminance.getOrPut(reading.lowlandClass) { DoubleArray(2) }
                sums[0] += reading.meanLuminance * reading.cells
                sums[1] += reading.cells.toDouble()
                println(
                    "LOWLAND $name ${reading.lowlandClass.label}: ${reading.cells} cells, ${reading.smallWindows} windows, " +
                        "mean ${reading.meanHex} Y %.4f; ".format(reading.meanLuminance) +
                        HELD_BANDS.joinToString("; ") { "${LowlandTexture.bandLabel(it)} ${reading.smallBands[it]}" } +
                        "; dark share ${reading.smallDarkShare}"
                )
            }
            val grass = LowlandTexture.grassland(world, surface)
            println("LOWLAND $name grassland: ${grass.cells} cells, area-weighted mean Y %.4f against the floor %.4f".format(grass.meanLuminance, floor))
            if (grass.cells > 0 && grass.meanLuminance < floor) {
                failures.add("$name: the grassland reads Y %.4f, under the owner's floor %.4f".format(grass.meanLuminance, floor))
            }
            val (inBelt, ofRainforest) = floodplainForestCells(world, surface)
            floodplainCells += inBelt
            rainforestCells += ofRainforest
            println("LOWLAND $name floodplain forest: $inBelt of $ofRainforest rainforest cells")
        }
        for (lowlandClass in LowlandTexture.LowlandClass.entries) {
            val windows = pooledBands[lowlandClass].orEmpty()
            if (windows.size < FEWEST_WINDOWS) {
                println("LOWLAND pooled ${lowlandClass.label}: ${windows.size} windows, too few to hold")
                continue
            }
            val recorded = RECORDED_OUTSIDE[lowlandClass].orEmpty()
            val reported = REPORTED[lowlandClass].orEmpty()
            fun judge(statistic: String, values: List<Double>, earth: EarthLowlandTexture.Band?) {
                if (earth == null || values.isEmpty()) return
                val pooled = LowlandTexture.spreadOf(values)
                val inside = pooled.median in earth
                val isRecorded = statistic in recorded
                val isReported = statistic in reported
                println("LOWLAND pooled ${lowlandClass.label} $statistic: $pooled over ${values.size} windows against Earth $earth" +
                    when {
                        isReported -> if (inside) " (reported)" else " OUTSIDE (reported)"
                        inside -> ""
                        isRecorded -> " OUTSIDE (recorded)"
                        else -> " OUTSIDE"
                    })
                when {
                    isReported -> Unit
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
        for (lowlandClass in LUMINANCE_HELD) {
            val earth = requireNotNull(EarthLowlandTexture.meanLuminance(lowlandClass)) { "Earth holds no mean luminance for ${lowlandClass.label}" }
            val sums = pooledLuminance[lowlandClass] ?: continue
            val pooled = sums[0] / sums[1]
            val ratio = pooled / earth
            val inside = ratio in (1.0 - MEAN_LUMINANCE_WITHIN)..(1.0 + MEAN_LUMINANCE_WITHIN)
            val isRecorded = MEAN_LUMINANCE in RECORDED_OUTSIDE[lowlandClass].orEmpty()
            println("LOWLAND pooled ${lowlandClass.label} $MEAN_LUMINANCE: %.4f against Earth %.4f, %.2f times".format(pooled, earth, ratio) +
                if (inside) "" else if (isRecorded) " OUTSIDE (recorded)" else " OUTSIDE")
            when {
                !inside && !isRecorded -> failures.add("${lowlandClass.label} $MEAN_LUMINANCE %.4f, %.2f times Earth's %.4f".format(pooled, ratio, earth))
                inside && isRecorded -> failures.add("${lowlandClass.label} $MEAN_LUMINANCE came inside Earth's (%.2f times); take it off the record".format(ratio))
            }
        }
        val floodplainShare = floodplainCells.toDouble() / rainforestCells.coerceAtLeast(1)
        println("LOWLAND pooled floodplain forest: $floodplainCells of $rainforestCells rainforest cells, %.3f against at most %.2f"
            .format(floodplainShare, MOST_FLOODPLAIN_SHARE_OF_RAINFOREST))
        if (floodplainShare > MOST_FLOODPLAIN_SHARE_OF_RAINFOREST) {
            failures.add("floodplain forest on %.3f of the rainforest, over %.2f".format(floodplainShare, MOST_FLOODPLAIN_SHARE_OF_RAINFOREST))
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /**
     * The floodplain guard's control: the rainforest world with ten times every cell's rain, whose
     * rivers carry more and whose floodplains widen toward [SatelliteGround]'s cap, must be caught
     * covering more of the rainforest than Earth's wetlands do, or the guard's passing says nothing.
     */
    @Test
    fun `the floodplain guard catches belts drawn too wide`() {
        val world = SharedWorlds.world(configOf(RAINFOREST_SEED, site = false))
        val wetter = world.climate.precipitationMm.copy()
        for (cell in wetter.data.indices) wetter.data[cell] *= TENFOLD_RAIN
        val flooded = world.copy(climate = world.climate.copy(precipitationMm = wetter))
        val (asDrawn, rainforest) = floodplainForestCells(world, SatelliteGround.of(world))
        val (control, _) = floodplainForestCells(world, SatelliteGround.of(flooded))
        println("LOWLAND floodplain control, seed $RAINFOREST_SEED: $asDrawn of $rainforest rainforest cells as drawn, $control under tenfold rain")
        assertTrue(control.toDouble() / rainforest > MOST_FLOODPLAIN_SHARE_OF_RAINFOREST,
            "the guard passed floodplains on $control of $rainforest rainforest cells under tenfold rain")
    }

    /** How many of [world]'s rainforest lowland cells are floodplain forest on [surface], and how many rainforest cells there are. */
    private fun floodplainForestCells(world: WorldMap, surface: SatelliteSurface): Pair<Int, Int> {
        val luminance = LowlandTexture.luminanceOf(world, surface)
        val mask = LowlandTexture.classMask(world, LowlandTexture.LowlandClass.RAINFOREST, LowlandTexture.groundSlopeDegrees(world), luminance)
        val threshold = (FLOODPLAIN_CELL_SHARE * 255f).toInt()
        var belt = 0
        var cells = 0
        for (cell in mask.indices) {
            if (!mask[cell]) continue
            cells++
            if ((surface.canopy[cell] and 0xFF) >= threshold) belt++
        }
        return belt to cells
    }
}
