package com.cartogenesis.cartography

import com.cartogenesis.cartography.geometry.Detector
import com.cartogenesis.cartography.geometry.GeometryGuard
import com.cartogenesis.cartography.geometry.GridFrame
import com.cartogenesis.cartography.geometry.Judge
import com.cartogenesis.cartography.geometry.Outcome
import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.math.GroundFrame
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
         *   about twice as bright (docs/DESIGN_LEDGER.md, LT1c: 0.24 and 0.25 against 0.14 and 0.13).
         *   Their cover is a few tenths of the ground, and the bare ground between, the dry country's
         *   palette of soils, is brighter and more varied than Earth's under its grass. Laying the
         *   river woodland and a dry floodplain's wetness on the woodland's share of the floodplain
         *   took the dark ribbons out of both, and brought the steppe's finest band inside.
         * - **Tundra**: the dark share is short of Earth's, whose tundra is dark with ponds a cell
         *   cannot hold, the lake-field share LT2 draws; and its longer bands are long, the class
         *   holding cold, arid ground away from the tree line as well. Its finest band came inside
         *   Earth's spread on the worlds of the filled plains' grading, before the corridors' area
         *   law (0.0814 against 0.0782-0.1161) and after it (0.0816), and is off the record
         *   (docs/DESIGN_LEDGER.md, LT1e-1).
         * - **Boreal**: the finest band (0.065 against 0.069 to 0.133) and the dark share (0.100
         *   against 0.172 to 0.293), as at LT1b. The open boreal ground ([SatelliteGround.BOREAL_OPEN_GROUND])
         *   is off by default, because with it the bands moved further from Earth's (0.046, 0.057
         *   and 0.054 at the three finest, the dark share 0.077); the two longer bands, 0.076 and
         *   0.066, are inside again. On the Canadian Shield the cells' colors unmix to fens and
         *   lakes darker than the forest (wetland 0.009, water 0.004, closed forest 0.013), which
         *   the worlds' wet ground, a little lighter than the canopy, does not draw; that and the
         *   term's return are in docs/TODO.md.
         */
        val RECORDED_OUTSIDE: Map<LowlandTexture.LowlandClass, Set<String>> = mapOf(
            LowlandTexture.LowlandClass.SAVANNA to setOf("62.5-125 km", "125-250 km", DARK_SHARE, MEAN_LUMINANCE),
            LowlandTexture.LowlandClass.STEPPE to setOf("125-250 km", "250-500 km", DARK_SHARE, MEAN_LUMINANCE),
            LowlandTexture.LowlandClass.TUNDRA to setOf("125-250 km", "250-500 km", DARK_SHARE),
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

        /** The steppe guard's control: a scarp woodland this many times Earth's slope. */
        const val STEEPER_CONTROL = 4f

        /** The longest band the small windows resolve, 250 to 500 km, and the large windows' longest, 500 to 1,000 km, as [LowlandTexture.BANDS_KM] indexes them. */
        const val LONG_SMALL_BAND = 1
        const val LONGEST_BAND = 0

        /**
         * Earth's steppe contrast against its relief: luminance over the 200 km median less one, on
         * the natural Great Plains' steppe cells, falls 0.045 for each 100 m of ground above its
         * regional mean (docs/DESIGN_LEDGER.md, LT1c); the worlds' must fall too, by a quarter of
         * that at the least, or the term reads as noise rather than as relief.
         */
        const val EARTH_CONTRAST_PER_RELIEF_METRE = -0.045 / 100.0
        const val LEAST_SHARE_OF_EARTH_CONTRAST = 0.25

        /** The most the scarp woodland may change a world's total drawn cover, area-weighted: a hundredth. */
        const val MOST_COVER_CHANGE = 0.01

        /** The conservation guard's control: the term without its local mean, its relief lifted by as much as gains two hundredths of cover. */
        const val CONSERVATION_CONTROL_LIFT = 0.02f

        /** The most the scarp woodland alone may move another class's mean light, area-weighted, in linear luminance. */
        const val MOST_OTHER_CLASS_MOVE = 0.002

        /** A steppe cell's cover moved by more than this counts as moved, for the report. */
        const val REPORTED_COVER_MOVE = 0.05f

        /** Earth's west-to-east gradient across the Great Plains' open cover: luminance 0.162 at 110-108 W to 0.056 at 98-96 W. */
        const val EARTH_GRADIENT_FACTOR = 2.9

        /**
         * The scarp census's control: the relief stepped by this many meters either way in bands
         * of rows this far apart, an irrational-looking pitch so the steps fall on no lattice of
         * their own.
         */
        const val STEPPED_RELIEF_METRES = 120f
        const val STEPPED_PITCH_ROWS = 7.3

        /** Floodplain cells whose drought byte is this or more are the riparian law's arid end: nine tenths of the drought. */
        const val ARID_DROUGHT_BYTE = 230

        /**
         * The band the arid end's drawn share is held in. The floor 0.10 is the power (the head
         * and the swapped law draw 0.032); 0.10-0.35 is a tolerance, not a measurement; a
         * halving of 0.20 is not caught. Earth's natural arid reaches span 0.09 to 0.42, cell
         * weighted 0.185 to 0.213 (`SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN`).
         */
        const val EARTH_ARID_SHARE_LOW = 0.10
        const val EARTH_ARID_SHARE_HIGH = 0.35

        /** The fewest pooled arid floodplain cells the band is held on: a sample, not a bar. */
        const val FEWEST_ARID_FLOODPLAIN_CELLS = 100

        /** The desert rivers the report reads: a channel's discharge from this to ten times it, in cubic km a year, as Earth's natural reaches (4.6 to 37). */
        const val DESERT_RIVER_LEAST_CUBIC_KM = 10.0

        /** A channel cell's flanks, as Earth's were read: its own row's cells this many out either side, off the floodplain. */
        const val NEAREST_FLANK_CELLS = 2
        const val FARTHEST_FLANK_CELLS = 4

        /** How far across a channel the report sums the floodplain and the drawn woodland, in cells either side. */
        const val ACROSS_THE_CHANNEL_CELLS = 12

        /** De Martonne's arid line and the cold desert's bins, in degrees C, for the report on the drought's attenuation. */
        const val DE_MARTONNE_ARID = 10f
        const val COLD_BIN_C = 5f
        const val COLDEST_BIN_C = -20f

        /** The corridors drawn as they were before the area law, the square root's strength, and laid on their channels' own cells with the floor dropped. */
        val SQUARE_ROOT_CORRIDORS = SatelliteGround.Terms(corridorStrength = SatelliteGround.CorridorStrength.SQUARE_ROOT)
        val FLOOR_DROPPED = SatelliteGround.Terms(corridorFloorCells = 0f)

        /** How far a channel cell's raw share may stand from its law's: a float's rounding over a few steps. */
        const val CORRIDOR_LAW_TOLERANCE = 1e-5

        /** The fewest lone channel cells under their floor the corridor law is believed on, a world: a sample, not a bar. */
        const val FEWEST_LONE_CHANNEL_CELLS = 500

        /** Koppen's taiga, the coldest month at or below -3 C, for the report's boreal trunks. */
        const val TAIGA_WINTER_C = -3f

        /** The wadi catchments the report reads, in square km: half to twice the wadi floor's reference. */
        val WADI_REPORTED_CATCHMENT_SQUARE_KM = 5_000f..20_000f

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
        // The same pooled figures drawn with the corridors as they were before the area law, printed and never judged.
        val pooledBandsBefore = HashMap<LowlandTexture.LowlandClass, MutableList<DoubleArray>>()
        val pooledDarkBefore = HashMap<LowlandTexture.LowlandClass, MutableList<Double>>()
        val failures = ArrayList<String>()
        var floodplainCells = 0
        var rainforestCells = 0
        val floor = LowlandTexture.GRASSLAND_FLOOR_LUMINANCE
        // The steppe as it was drawn before the scarp woodland, the woodland's share and the open
        // boreal ground, and as a scarp woodland four times Earth's slope would draw it: the base
        // the steppe guard holds the drawing to, and the guard's control.
        val baseSteppe = PooledSteppe()
        val controlSteppe = PooledSteppe()
        val drawnSteppe = PooledSteppe()
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val surface = SatelliteGround.of(world)
            val steppeOnly = listOf(LowlandTexture.LowlandClass.STEPPE)
            LowlandTexture.read(world, SatelliteGround.of(world, SatelliteGround.Terms.WITHOUT_SCARP_SHARE_OR_OPEN_BOREAL)).forEach { reading ->
                if (reading.lowlandClass == LowlandTexture.LowlandClass.STEPPE) baseSteppe.add(reading)
                println("LOWLAND base $name ${reading.lowlandClass.label}: mean Y %.4f; ".format(reading.meanLuminance) +
                    HELD_BANDS.joinToString("; ") { "${LowlandTexture.bandLabel(it)} ${reading.smallBands[it]}" } + "; dark share ${reading.smallDarkShare}")
            }
            val steeper = SatelliteGround.of(world, SatelliteGround.Terms(woodlandPerReliefMetre = STEEPER_CONTROL * SatelliteGround.WOODLAND_PER_RELIEF_METRE))
            LowlandTexture.read(world, steeper, steppeOnly).forEach { controlSteppe.add(it) }
            for (reading in LowlandTexture.read(world, surface)) {
                if (reading.lowlandClass == LowlandTexture.LowlandClass.STEPPE) drawnSteppe.add(reading)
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
            for (reading in LowlandTexture.read(world, SatelliteGround.of(world, SQUARE_ROOT_CORRIDORS))) {
                pooledBandsBefore.getOrPut(reading.lowlandClass) { ArrayList() }.addAll(reading.smallWindowBands)
                pooledDarkBefore.getOrPut(reading.lowlandClass) { ArrayList() }.addAll(reading.smallWindowDarkShares)
                println("LOWLAND before the area law $name ${reading.lowlandClass.label}: mean Y %.4f; ".format(reading.meanLuminance) +
                    HELD_BANDS.joinToString("; ") { "${LowlandTexture.bandLabel(it)} ${reading.smallBands[it]}" } + "; dark share ${reading.smallDarkShare}")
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
            val windows = pooledBandsBefore[lowlandClass].orEmpty()
            if (windows.size < FEWEST_WINDOWS) continue
            println("LOWLAND pooled before the area law ${lowlandClass.label}: " +
                HELD_BANDS.joinToString("; ") { band -> "${LowlandTexture.bandLabel(band)} ${LowlandTexture.spreadOf(windows.map { it[band] })}" } +
                "; dark share ${LowlandTexture.spreadOf(pooledDarkBefore[lowlandClass].orEmpty())}")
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
        val steppeAsDrawn = steppeAgainstBase(drawnSteppe, baseSteppe, "as drawn")
        val steppeControl = steppeAgainstBase(controlSteppe, baseSteppe, "control, $STEEPER_CONTROL times Earth's slope")
        failures.addAll(steppeAsDrawn)
        if (steppeControl.isEmpty()) failures.add("the steppe guard passed a scarp woodland $STEEPER_CONTROL times Earth's slope")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /** One drawing's steppe windows, pooled over the worlds: the small windows' bands and dark shares, and the large windows' bands. */
    private class PooledSteppe {
        val smallBands = ArrayList<DoubleArray>()
        val darkShares = ArrayList<Double>()
        val largeBands = ArrayList<DoubleArray>()
        fun add(reading: LowlandTexture.Reading) {
            smallBands.addAll(reading.smallWindowBands)
            darkShares.addAll(reading.smallWindowDarkShares)
            largeBands.addAll(reading.largeWindowBands)
        }
    }

    /**
     * The steppe guard, after the scarp woodland: each of Earth's four small-window figures that
     * the base leaves inside Earth's 16th to 84th percentiles stays inside, and none the base
     * leaves outside moves farther from them; and the two longest bands, 250 to 500 km in the small
     * windows and 500 to 1,000 km in the large, are no higher than the base's, since the term moves
     * the cover within its region and must not add contrast at the region's scale. Returns the
     * failures, printing every figure.
     */
    private fun steppeAgainstBase(drawn: PooledSteppe, base: PooledSteppe, label: String): List<String> {
        val failures = ArrayList<String>()
        val steppe = LowlandTexture.LowlandClass.STEPPE
        fun distance(value: Double, earth: EarthLowlandTexture.Band): Double = maxOf(earth.low - value, value - earth.high, 0.0)
        fun judge(statistic: String, drawnValues: List<Double>, baseValues: List<Double>, earth: EarthLowlandTexture.Band?) {
            if (earth == null || drawnValues.isEmpty() || baseValues.isEmpty()) return
            val after = LowlandTexture.spreadOf(drawnValues).median
            val before = LowlandTexture.spreadOf(baseValues).median
            val wasInside = before in earth
            println("LOWLAND steppe $label $statistic: %.4f against the base's %.4f, Earth ${earth}%s".format(after, before, if (wasInside) " (inside on the base)" else ""))
            when {
                wasInside && after !in earth -> failures.add("steppe $statistic left Earth's spread: %.4f, the base %.4f".format(after, before))
                !wasInside && distance(after, earth) > distance(before, earth) -> failures.add("steppe $statistic moved away from Earth's spread: %.4f, the base %.4f".format(after, before))
            }
        }
        for (band in HELD_BANDS) {
            val bandLabel = LowlandTexture.bandLabel(band)
            judge(bandLabel, drawn.smallBands.map { it[band] }, base.smallBands.map { it[band] }, EarthLowlandTexture.contrast(steppe, bandLabel, "W32"))
        }
        judge(DARK_SHARE, drawn.darkShares, base.darkShares, EarthLowlandTexture.darkShare(steppe))
        for ((windows, band, drawnBands, baseBands) in listOf(
            LongBand("W32", LONG_SMALL_BAND, drawn.smallBands, base.smallBands),
            LongBand("W64", LONGEST_BAND, drawn.largeBands, base.largeBands)
        )) {
            if (drawnBands.isEmpty() || baseBands.isEmpty()) continue
            val after = LowlandTexture.spreadOf(drawnBands.map { it[band] }).median
            val before = LowlandTexture.spreadOf(baseBands.map { it[band] }).median
            println("LOWLAND steppe $label ${LowlandTexture.bandLabel(band)} $windows: %.4f against the base's %.4f".format(after, before))
            if (after > before) failures.add("steppe ${LowlandTexture.bandLabel(band)} $windows rose over the base's: %.4f against %.4f".format(after, before))
        }
        failures.forEach { println("LOWLAND steppe $label: $it") }
        return failures
    }

    private data class LongBand(val windows: String, val band: Int, val drawn: List<DoubleArray>, val base: List<DoubleArray>)

    /**
     * The scarp woodland on each world: it moves the steppe's cover onto the relief, and nothing
     * else.
     *
     * - **The sign.** In each world's steppe cells, the contrast against the 200 km neighborhood
     *   regressed on the term's relief falls, as Earth's does, by at least
     *   [LEAST_SHARE_OF_EARTH_CONTRAST] of [EARTH_CONTRAST_PER_RELIEF_METRE]. Shown failing on the
     *   term with its sign flipped.
     * - **Conservation.** Each world's total drawn cover, area-weighted over its land and over its
     *   steppe, within [MOST_COVER_CHANGE] of the climate's. The land's total cannot fail: the band
     *   is too small a share of a world's cover for any leak the controls make to reach a
     *   hundredth of it. Over the steppe the clause is shown failing on the term without its local
     *   mean taken off and lifted by two hundredths of the band.
     * - **The other classes.** The term alone (no woodland share, no open boreal ground on either
     *   side) moves the rainforest's, the savanna's, the boreal's and the tundra's mean light by
     *   under [MOST_OTHER_CLASS_MOVE] each. Shown failing on the term laid on its density band in
     *   every climate.
     *
     * Reported beside them: the cover gained per 100 m of relief in the steppe, against Earth's
     * tree share; the share of steppe cells moved by more than [REPORTED_COVER_MOVE]; the cover the
     * term moves in boreal cells; each class's cover and light before and after each of the three
     * terms; the steppe's light from its driest fifth to its wettest, against Earth's
     * [EARTH_GRADIENT_FACTOR]; and the surface's draw time with the terms and without.
     */
    @Test
    fun `the scarp woodland moves the steppe's cover onto its relief and nothing else`() {
        val failures = ArrayList<String>()
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        val leastFall = LEAST_SHARE_OF_EARTH_CONTRAST * EARTH_CONTRAST_PER_RELIEF_METRE
        val scarpAlone = SatelliteGround.Terms(woodlandShareOfFloodplain = 1f, borealOpenGround = false)
        val noScarp = SatelliteGround.Terms(woodlandPerReliefMetre = 0f, woodlandShareOfFloodplain = 1f, borealOpenGround = false)
        val flipped = SatelliteGround.Terms(woodlandPerReliefMetre = -SatelliteGround.WOODLAND_PER_RELIEF_METRE)
        val ungated = SatelliteGround.Terms(woodlandShareOfFloodplain = 1f, borealOpenGround = false, scarpClimateGates = false)
        val liftedMetres = CONSERVATION_CONTROL_LIFT / SatelliteGround.WOODLAND_PER_RELIEF_METRE
        val lifted = SatelliteGround.Terms(rebalanceScarpWoodland = false, reliefOf = { _, relief -> relief + liftedMetres })
        val unbalanced = SatelliteGround.Terms(rebalanceScarpWoodland = false)
        var flippedCaught = false
        var conservationCaught = false
        var gatesCaught = false
        // The breaks' tone on humid soil, the open cover going toward the canopy: a cell of cover
        // 0.35 against one of 0.50, nothing else on it.
        fun toneAt(cover: Float) = LowlandTexture.luminanceOfColor(SatelliteGround.groundColor(
            0, SatelliteGround.STREAK_ZERO_BYTE, 0, cover, 0, 0, SatelliteGround.ZONE_ZERO_BYTE,
            SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN, SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN
        ))
        println("LOWLAND scarp tone: humid soil at cover 0.35 Y %.4f, at 0.50 Y %.4f, %+.1f%%".format(toneAt(0.35f), toneAt(0.5f), 100 * (toneAt(0.5f) / toneAt(0.35f) - 1)))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val frame = GroundFrame.of(world.config)
            val land = world.sea.isLand
            val area = DoubleArray(land.size) { frame.eastWestStepKm[it / world.width] * frame.cellHeightKm }
            val relief = SatelliteGround.scarpReliefMetresOf(world)
            val density = SatelliteGround.drawnCoverOf(world, SatelliteGround.Terms(woodlandPerReliefMetre = 0f))
            val drawn = SatelliteGround.drawnCoverOf(world)
            val slope = LowlandTexture.groundSlopeDegrees(world)

            // The sign.
            val surface = SatelliteGround.of(world)
            val luminance = LowlandTexture.luminanceOf(world, surface)
            val steppe = LowlandTexture.classMask(world, LowlandTexture.LowlandClass.STEPPE, slope, luminance)
            fun contrastPerMetre(of: SatelliteSurface): Double {
                val light = LowlandTexture.luminanceOf(world, of)
                return slopeOf(LowlandTexture.contrastOf(world, steppe, light), relief, steppe)
            }
            val asDrawn = contrastPerMetre(surface)
            val signFlipped = contrastPerMetre(SatelliteGround.of(world, flipped))
            val base = contrastPerMetre(SatelliteGround.of(world, SatelliteGround.Terms.WITHOUT_SCARP_SHARE_OR_OPEN_BOREAL))
            println("LOWLAND scarp $name: steppe contrast %+.4f per 100 m of relief (base %+.4f, sign flipped %+.4f) against Earth's %+.4f, at most %+.4f"
                .format(100 * asDrawn, 100 * base, 100 * signFlipped, 100 * EARTH_CONTRAST_PER_RELIEF_METRE, 100 * leastFall))
            if (!(asDrawn <= leastFall)) failures.add("$name: the steppe's contrast falls %+.4f per 100 m of relief, short of %+.4f".format(100 * asDrawn, 100 * leastFall))
            if (!(signFlipped <= leastFall)) flippedCaught = true

            // Conservation: over each world's land, the brief's figure, and over its steppe, where
            // the term acts and a leak can show (the land's total dilutes it past any bar).
            fun coverChange(cover: FloatArray, over: BooleanArray): Double {
                var drawnTotal = 0.0
                var climateTotal = 0.0
                for (cell in over.indices) if (over[cell]) { drawnTotal += area[cell] * cover[cell]; climateTotal += area[cell] * density[cell] }
                return drawnTotal / climateTotal - 1.0
            }
            val unbalancedCover = SatelliteGround.drawnCoverOf(world, unbalanced)
            val liftedCover = SatelliteGround.drawnCoverOf(world, lifted)
            for ((over, cells) in listOf("land" to land, "steppe" to steppe)) {
                val change = coverChange(drawn, cells)
                val changeUnbalanced = coverChange(unbalancedCover, cells)
                val changeLifted = coverChange(liftedCover, cells)
                println("LOWLAND scarp $name: cover over the $over changed %+.5f (without its local mean taken off %+.5f; lifted %.2f of the band as well %+.5f), at most %.2f"
                    .format(change, changeUnbalanced, CONSERVATION_CONTROL_LIFT, changeLifted, MOST_COVER_CHANGE))
                if (kotlin.math.abs(change) > MOST_COVER_CHANGE) failures.add("$name: the cover over the $over changed %+.5f".format(change))
                if (over == "steppe" && kotlin.math.abs(changeLifted) > MOST_COVER_CHANGE) conservationCaught = true
            }

            // The other classes, on the term alone.
            val withTerm = LowlandTexture.luminanceOf(world, SatelliteGround.of(world, scarpAlone))
            val withoutTerm = LowlandTexture.luminanceOf(world, SatelliteGround.of(world, noScarp))
            val withUngated = LowlandTexture.luminanceOf(world, SatelliteGround.of(world, ungated))
            for (lowlandClass in LowlandTexture.LowlandClass.entries) {
                if (lowlandClass == LowlandTexture.LowlandClass.STEPPE) continue
                val mask = LowlandTexture.classMask(world, lowlandClass, slope, withoutTerm)
                if (mask.none { it }) continue
                val move = meanAbsoluteMove(withTerm, withoutTerm, mask, area)
                val ungatedMove = meanAbsoluteMove(withUngated, withoutTerm, mask, area)
                val coverMoved = meanAbsoluteCoverMove(drawn, density, mask, area)
                println("LOWLAND scarp $name ${lowlandClass.label}: mean |dY| %.5f (the ungated control %.5f), mean |d cover| %.5f; at most %.3f"
                    .format(move, ungatedMove, coverMoved, MOST_OTHER_CLASS_MOVE))
                if (move >= MOST_OTHER_CLASS_MOVE) failures.add("$name: the scarp woodland moved the ${lowlandClass.label}'s light by %.5f".format(move))
                if (ungatedMove >= MOST_OTHER_CLASS_MOVE) gatesCaught = true
            }

            // Reported.
            val coverGain = slopeOf(DoubleArray(land.size) { (drawn[it] - density[it]).toDouble() }, relief, steppe)
            val steppeCells = steppe.count { it }
            val movedCells = land.indices.count { steppe[it] && kotlin.math.abs(drawn[it] - density[it]) > REPORTED_COVER_MOVE }
            println("LOWLAND scarp $name steppe: cover %+.4f per 100 m of relief against Earth's tree share +0.070 (matched filter); %d of %d steppe cells (%.3f) moved over %.2f"
                .format(100 * coverGain, movedCells, steppeCells, movedCells.toDouble() / steppeCells.coerceAtLeast(1), REPORTED_COVER_MOVE))
            reportTerms(world, name, slope, area)
            reportGradient(world, name, steppe, luminance, area)
            reportDrawTime(world, name)
        }
        println("LOWLAND scarp controls: sign flipped caught $flippedCaught, conservation caught $conservationCaught, gates caught $gatesCaught")
        if (!flippedCaught) failures.add("the sign guard passed the term with its sign flipped on every world")
        if (!conservationCaught) failures.add("the conservation guard passed a term without its local mean and lifted on every world")
        if (!gatesCaught) failures.add("the other classes' guard passed the term laid in every climate")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /**
     * Rule 13 on the scarp woodland, at the grid it is drawn for: its color layers on each of the
     * six worlds ([SatelliteLayers.scarpColorLayers]) carry no violation of the detectors the
     * satellite's layers are held to, the TH1 worlds' plains included; and the same law on a relief
     * stepped along the rows is caught on at least one world, or the term's passing says nothing.
     */
    @Test
    fun `the scarp woodland carries none of the grid's geometry`() {
        val judge = Judge.forCensus(SEEDS.size + 1)
        val held = listOf(Detector.ISOTROPY, Detector.ALIGNED_SIDE, Detector.RECTANGLE, Detector.COMBS, Detector.RIGHT_ANGLES, Detector.ORIENTATION)
        val failures = ArrayList<String>()
        var controlCaught = false
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val frame = GridFrame.of(world.config)
            val drawn = SatelliteLayers.scarpColorLayers(world, SatelliteGround.of(world), "scarp woodland's color, $name,")
            val stepped = SatelliteLayers.scarpColorLayers(
                world, SatelliteLayers.steppedRelief(world, STEPPED_RELIEF_METRES, STEPPED_PITCH_ROWS), "control, scarp woodland on a stepped relief, $name,"
            )
            for (layer in drawn) {
                val reading = GeometryGuard.read(layer, frame, judge)
                println("LOWLAND census ${reading.layer}: " + held.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
                held.filter { reading.outcome(it) == Outcome.VIOLATION }.forEach { failures.add("${reading.layer} ${it.label}: ${reading.describe(it)}") }
            }
            for (layer in stepped) {
                val reading = GeometryGuard.read(layer, frame, judge)
                println("LOWLAND census ${reading.layer}: " + held.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
                if (held.any { reading.outcome(it) == Outcome.VIOLATION }) controlCaught = true
            }
        }
        if (!controlCaught) failures.add("the census passed the scarp woodland on a relief stepped along the rows on every world")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /**
     * The riparian law's arid end against Earth's, at the grid the worlds are drawn on: pooled
     * over the six worlds, on floodplain cells whose drought byte is [ARID_DROUGHT_BYTE] or more,
     * the woodland's share read from the color's own contributions ([SatelliteGround.sharesOf]),
     * the river woodland's share over the floodplain's times the open ground's where that is above
     * zero, averages, area-weighted, inside [EARTH_ARID_SHARE_LOW] to [EARTH_ARID_SHARE_HIGH] on at
     * least [FEWEST_ARID_FLOODPLAIN_CELLS] cells. The floor 0.10 is the power (the head and the
     * swapped law draw 0.032); 0.10-0.35 is a tolerance, not a measurement; a halving of 0.20 is
     * not caught. Shown failing on the floodplain drawn without the law and on the law with its
     * two ends swapped.
     *
     * Reported beside it, per world: what the law moves through the wet ground's downstream
     * readers, each isolated by a counterfactual surface; the floodplain cells of the cold deserts
     * whose drought the cold attenuates; and the desert rivers' channel cells over their flanks,
     * their floodplain and drawn woodland across, before the law and after.
     */
    @Test
    fun `the arid floodplains draw Earth's riparian share`() {
        val failures = ArrayList<String>()
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        val swapped = SatelliteGround.Terms(
            woodlandShareOfFloodplain = SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN,
            aridWoodlandShareOfFloodplain = SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN
        )
        val drawings = listOf("as drawn" to SatelliteGround.Terms(), "without the law" to SatelliteGround.Terms.WITHOUT_RIPARIAN_LAW, "the law swapped" to swapped)
        val pooled = drawings.associate { it.first to DoubleArray(3) }
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val frame = GroundFrame.of(world.config)
            val land = world.sea.isLand
            val area = DoubleArray(land.size) { frame.eastWestStepKm[it / world.width] * frame.cellHeightKm }
            val surfaces = drawings.associate { (label, terms) -> label to SatelliteGround.of(world, terms) }
            for ((label, surface) in surfaces) {
                val sums = pooled.getValue(label)
                var cells = 0
                var weighted = 0.0
                var total = 0.0
                for (cell in land.indices) {
                    if (!land[cell] || ((surface.climate[cell] ushr 24) and 0xFF) < ARID_DROUGHT_BYTE) continue
                    val shares = SatelliteGround.sharesOf(surface, cell)
                    val underTheWoodland = (surface.canopy[cell] and 0xFF) * SatelliteGround.UNIT_PER_BYTE * (1f - shares[SatelliteGround.SHOWN])
                    if (underTheWoodland <= 0f) continue
                    cells++
                    weighted += area[cell] * shares[SatelliteGround.RIVER_WOODLAND_SHARE] / underTheWoodland
                    total += area[cell]
                }
                sums[0] += weighted; sums[1] += total; sums[2] += cells.toDouble()
                println("LOWLAND riparian $name $label: $cells arid floodplain cells, drawn share %.4f".format(if (total > 0.0) weighted / total else Double.NaN))
            }
            val law = surfaces.getValue("as drawn")
            val head = surfaces.getValue("without the law")
            reportDownstream(world, name, law, head, area)
            reportColdDeserts(world, name)
            reportDesertRivers(world, name, law, head, frame)
            reportDesertRiverParts(world, name, law, SatelliteGround.of(world, SQUARE_ROOT_CORRIDORS), frame)
        }
        fun shareOf(label: String): Pair<Double, Int> = pooled.getValue(label).let { it[0] / it[1].coerceAtLeast(1e-9) to it[2].toInt() }
        for ((label, _) in drawings) {
            val (share, cells) = shareOf(label)
            println("LOWLAND riparian pooled $label: %.4f over $cells cells against Earth's band %.2f-%.2f (the floor is the power; the band a tolerance)"
                .format(share, EARTH_ARID_SHARE_LOW, EARTH_ARID_SHARE_HIGH))
        }
        val (asDrawn, cells) = shareOf("as drawn")
        fun inside(share: Double) = share in EARTH_ARID_SHARE_LOW..EARTH_ARID_SHARE_HIGH
        if (cells < FEWEST_ARID_FLOODPLAIN_CELLS) failures.add("only $cells arid floodplain cells pooled")
        if (!inside(asDrawn)) failures.add("the arid floodplains draw a share of %.4f, outside %.2f-%.2f".format(asDrawn, EARTH_ARID_SHARE_LOW, EARTH_ARID_SHARE_HIGH))
        if (inside(shareOf("without the law").first)) failures.add("the band passed the floodplain drawn without the law")
        if (inside(shareOf("the law swapped").first)) failures.add("the band passed the law with its ends swapped")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /**
     * Rule 13 on the riparian law, at the grid it is drawn for: its color layers on each of the six
     * worlds ([SatelliteLayers.riparianLawLayers]) carry no violation of the detectors the
     * satellite's layers are held to; and the same law on a drought stepped along the rows
     * ([SatelliteLayers.riparianLawOnASteppedDrought]), its corridors drawn with the square root's
     * strength, is caught on at least one world.
     *
     * The control cannot be shown on the corridors as drawn. At the area law the riparian term is
     * below the census's reach: the same stepped drought on the shipped corridors reads clean or too
     * small on all six worlds, so a row-ruled defect in the shipped riparian color would pass this
     * test. The asserted control, drawn on the square-root corridors where it is caught on all six,
     * tests the instrument, not the shipped field; the shipped reading is printed beside it and never
     * judged (docs/DESIGN_LEDGER.md and docs/TODO.md, LT1e-1).
     */
    @Test
    fun `the riparian law carries none of the grid's geometry`() {
        val judge = Judge.forCensus(SEEDS.size + 1)
        val held = listOf(Detector.ISOTROPY, Detector.ALIGNED_SIDE, Detector.RECTANGLE, Detector.COMBS, Detector.RIGHT_ANGLES, Detector.ORIENTATION)
        val failures = ArrayList<String>()
        var controlCaught = false
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val frame = GridFrame.of(world.config)
            for (layer in SatelliteLayers.riparianLawLayers(world, SatelliteGround.of(world), "riparian law's color, $name,")) {
                val reading = GeometryGuard.read(layer, frame, judge)
                println("LOWLAND census ${reading.layer}: " + held.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
                held.filter { reading.outcome(it) == Outcome.VIOLATION }.forEach { failures.add("${reading.layer} ${it.label}: ${reading.describe(it)}") }
            }
            for (layer in SatelliteLayers.riparianLawOnASteppedDrought(
                world, STEPPED_PITCH_ROWS, "control, riparian law on a stepped drought, square-root corridors, $name,",
                SatelliteGround.CorridorStrength.SQUARE_ROOT
            )) {
                val reading = GeometryGuard.read(layer, frame, judge)
                println("LOWLAND census ${reading.layer}: " + held.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
                if (held.any { reading.outcome(it) == Outcome.VIOLATION }) controlCaught = true
            }
            for (layer in SatelliteLayers.riparianLawOnASteppedDrought(world, STEPPED_PITCH_ROWS, "reported, riparian law on a stepped drought, $name,")) {
                val reading = GeometryGuard.read(layer, frame, judge)
                println("LOWLAND census ${reading.layer}: " + held.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
            }
        }
        if (!controlCaught) failures.add("the census passed the riparian law on a drought stepped along the rows on every world")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /**
     * What the law moves through the wet ground's readers on [world]'s floodplains, for the
     * report: the cells moved and their area-weighted mean |dY| (linear luminance), the law's
     * surface against the head's, and each path alone as a surface that takes one of the law's
     * bytes or figures and keeps the head's others: the woodland's color by the law's two shares,
     * the wet byte of the open ground, and the mire, which opens the shown canopy, widens the
     * straw's open share and weighs the floodplain forest; the mire's straw and forest parts by the
     * same with the straw byte, or the tropics' share, taken off both sides.
     */
    private fun reportDownstream(world: WorldMap, name: String, law: SatelliteSurface, head: SatelliteSurface, area: DoubleArray) {
        val land = world.sea.isLand
        val raw = SatelliteGround.lowlandOf(world).floodplain
        fun withByte(of: SatelliteSurface, from: SatelliteSurface, index: Int): SatelliteSurface {
            val mask = 0xFF shl (index * 8)
            return of.withLowland(IntArray(land.size) { (of.lowland[it] and mask.inv()) or (from.lowland[it] and mask) })
        }
        fun withoutStraw(of: SatelliteSurface) = of.withLowland(IntArray(land.size) { of.lowland[it] and (0xFF shl 8).inv() })
        fun withoutForest(of: SatelliteSurface) = of.withZone(IntArray(land.size) { kotlin.math.min(of.zone[it], SatelliteGround.ZONE_ZERO_BYTE) })
        fun moved(first: SatelliteSurface, second: SatelliteSurface): String {
            var cells = 0
            var weighted = 0.0
            var total = 0.0
            for (cell in land.indices) {
                if (!land[cell] || raw[cell] <= 0f) continue
                val change = kotlin.math.abs(
                    LowlandTexture.luminanceOfColor(SatelliteGround.groundColor(first, cell)) -
                        LowlandTexture.luminanceOfColor(SatelliteGround.groundColor(second, cell))
                )
                if (change > 0.0) cells++
                weighted += area[cell] * change
                total += area[cell]
            }
            return "$cells cells, mean |dY| %.5f".format(if (total > 0.0) weighted / total else 0.0)
        }
        val mire = withByte(head, law, 3)
        println("LOWLAND riparian downstream $name, over the floodplains: all ${moved(law, head)}; " +
            "the woodland's color ${moved(head.withWoodlandShares(law.woodlandShareOfFloodplain, law.aridWoodlandShareOfFloodplain), head)}; " +
            "the open ground's wet byte ${moved(withByte(head, law, 0), head)}; " +
            "the mire (shown canopy, straw's open share, forest weight) ${moved(mire, head)}; " +
            "the mire with the straw off ${moved(withoutStraw(mire), withoutStraw(head))}; " +
            "the mire with the forest off ${moved(withoutForest(mire), withoutForest(head))}")
    }

    /**
     * The floodplain cells of [world]'s cold deserts, for the report: De Martonne's index under
     * [DE_MARTONNE_ARID] and a mean annual temperature under 0 C, in bins of [COLD_BIN_C], with
     * their mean drought, which the cold attenuates from 0 C to -10 C and zeroes below.
     */
    private fun reportColdDeserts(world: WorldMap, name: String) {
        val land = world.sea.isLand
        val raw = SatelliteGround.lowlandOf(world).floodplain
        val counts = IntArray(((-COLDEST_BIN_C) / COLD_BIN_C).toInt() + 1)
        val droughts = DoubleArray(counts.size)
        for (cell in land.indices) {
            if (!land[cell] || raw[cell] <= 0f) continue
            val meanC = world.climate.temperature.data[cell]
            if (meanC >= 0f) continue
            if (ClimateTint.aridityIndex(meanC, world.climate.precipitationMm.data[cell]) >= DE_MARTONNE_ARID) continue
            val bin = kotlin.math.min((-meanC / COLD_BIN_C).toInt(), counts.size - 1)
            counts[bin]++
            droughts[bin] += ClimateTint.droughtAt(world, cell).toDouble()
        }
        println("LOWLAND riparian cold deserts $name, floodplain cells under De Martonne $DE_MARTONNE_ARID: " + counts.indices.joinToString("; ") { bin ->
            val label = if (bin == counts.size - 1) "under %.0f C".format(-bin * COLD_BIN_C) else "%.0f to %.0f C".format(-bin * COLD_BIN_C, -(bin + 1) * COLD_BIN_C)
            "$label ${counts[bin]} (mean drought %.3f)".format(if (counts[bin] > 0) droughts[bin] / counts[bin] else 0.0)
        })
    }

    /**
     * [world]'s desert rivers, for the report: arid channel cells (drought byte [ARID_DROUGHT_BYTE]
     * or more, on a floodplain) carrying [DESERT_RIVER_LEAST_CUBIC_KM] to ten times it, their
     * light over their flanks' (their own row's cells [NEAREST_FLANK_CELLS] to
     * [FARTHEST_FLANK_CELLS] out, off the floodplains), and the floodplain and the drawn woodland
     * summed across the channel, before the law and after, as medians.
     */
    private fun reportDesertRivers(world: WorldMap, name: String, law: SatelliteSurface, head: SatelliteSurface, frame: GroundFrame) {
        val land = world.sea.isLand
        val across = world.width
        val raw = SatelliteGround.lowlandOf(world).floodplain
        val discharge = SatelliteGround.drainageOf(world, frame).dischargeCubicKmPerYear
        val target = world.rivers.flowTarget
        val lawLight = LowlandTexture.luminanceOf(world, law)
        val headLight = LowlandTexture.luminanceOf(world, head)
        val ratioLaw = ArrayList<Double>()
        val ratioHead = ArrayList<Double>()
        val floodplainAcross = ArrayList<Double>()
        val woodlandLaw = ArrayList<Double>()
        val woodlandHead = ArrayList<Double>()
        for (cell in land.indices) {
            if (!land[cell] || raw[cell] <= 0f || ((law.climate[cell] ushr 24) and 0xFF) < ARID_DROUGHT_BYTE) continue
            val q = discharge[cell].toDouble()
            if (q < DESERT_RIVER_LEAST_CUBIC_KM || q >= 10 * DESERT_RIVER_LEAST_CUBIC_KM) continue
            val row = cell / across
            val column = cell % across
            var flankLaw = 0.0
            var flankHead = 0.0
            var flanks = 0
            for (offset in NEAREST_FLANK_CELLS..FARTHEST_FLANK_CELLS) for (side in listOf(-1, 1)) {
                val other = row * across + ((column + side * offset) % across + across) % across
                if (!land[other] || raw[other] > 0f || lawLight[other].isNaN() || headLight[other].isNaN()) continue
                flankLaw += lawLight[other]; flankHead += headLight[other]; flanks++
            }
            if (flanks >= 2 && !lawLight[cell].isNaN() && !headLight[cell].isNaN()) {
                ratioLaw += lawLight[cell] / (flankLaw / flanks)
                ratioHead += headLight[cell] / (flankHead / flanks)
            }
            val next = target[cell]
            if (next < 0) continue
            var columnStep = (next % across) - column
            if (columnStep > across / 2) columnStep -= across
            if (columnStep < -across / 2) columnStep += across
            val alongTheRows = kotlin.math.abs(columnStep) >= kotlin.math.abs(next / across - row)
            var plain = 0.0
            var woodLaw = 0.0
            var woodHead = 0.0
            for (offset in -ACROSS_THE_CHANNEL_CELLS..ACROSS_THE_CHANNEL_CELLS) {
                val otherRow = if (alongTheRows) row + offset else row
                val otherColumn = if (alongTheRows) column else ((column + offset) % across + across) % across
                if (otherRow < 0 || otherRow >= world.height) continue
                val other = otherRow * across + otherColumn
                if (!land[other]) continue
                val stepKm = if (alongTheRows) frame.cellHeightKm else frame.eastWestStepKm[row]
                plain += raw[other] * stepKm
                woodLaw += SatelliteGround.sharesOf(law, other)[SatelliteGround.RIVER_WOODLAND_SHARE] * stepKm
                woodHead += SatelliteGround.sharesOf(head, other)[SatelliteGround.RIVER_WOODLAND_SHARE] * stepKm
            }
            floodplainAcross += plain; woodlandLaw += woodLaw; woodlandHead += woodHead
        }
        fun median(values: List<Double>) = if (values.isEmpty()) Double.NaN else values.sorted()[values.size / 2]
        println(("LOWLAND riparian desert rivers $name, %.0f-%.0f km3/yr: %d channel cells; light over the flanks %.3f before the law, %.3f after " +
            "(Earth's natural 0.92-1.03); floodplain across %.1f km; drawn woodland across %.2f km before, %.2f km after (Earth's natural belt 0.8-1.7 km)")
            .format(DESERT_RIVER_LEAST_CUBIC_KM, 10 * DESERT_RIVER_LEAST_CUBIC_KM, ratioLaw.size, median(ratioHead), median(ratioLaw),
                median(floodplainAcross), median(woodlandHead), median(woodlandLaw)))
    }

    /**
     * The corridors' area law at the grid the worlds are drawn on: on each of the six worlds, every
     * lone channel cell under its floor ([CorridorLaw.lawOnLoneChannels]) draws its law's share of
     * the cell in the raw floodplain and the riverbank's raw share, within
     * [CORRIDOR_LAW_TOLERANCE], on at least [FEWEST_LONE_CHANNEL_CELLS] floodplain cells a world.
     * Shown failing on the square root's strength, the corridor as drawn before the law.
     *
     * Reported beside it, per world: the floodplain summed across the boreal and tropical trunks
     * and the wadi floors' wash on their channel cells, before the law and after.
     */
    @Test
    fun `the corridors draw their law's area on every world`() {
        val failures = ArrayList<String>()
        var controlCaught = false
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val lowland = SatelliteGround.lowlandOf(world)
            val before = SatelliteGround.lowlandOf(world, terms = SQUARE_ROOT_CORRIDORS)
            val law = CorridorLaw.lawOnLoneChannels(world, CorridorLaw.floodplainHalfWidthsKm(world, lowland), lowland.channelWetness)
            val floodplain = CorridorLaw.against(law, lowland.floodplain, CORRIDOR_LAW_TOLERANCE)
            val control = CorridorLaw.against(law, before.floodplain, CORRIDOR_LAW_TOLERANCE)
            val riverbankLaw = CorridorLaw.lawOnLoneChannels(world, CorridorLaw.riverbankHalfWidthsKm(world), null)
            val riverbank = CorridorLaw.against(riverbankLaw, SatelliteGround.riverbankOf(world), CORRIDOR_LAW_TOLERANCE)
            println("LOWLAND corridor law $name: floodplain $floodplain (the square root's strength: $control); riverbank $riverbank")
            if (floodplain.cells < FEWEST_LONE_CHANNEL_CELLS) failures.add("$name: only ${floodplain.cells} lone floodplain channel cells")
            if (floodplain.misses > 0) failures.add("$name: floodplain $floodplain")
            if (riverbank.misses > 0) failures.add("$name: riverbank $riverbank")
            if (control.misses > 0) controlCaught = true
            reportCorridorWidths(world, name, lowland, before)
        }
        if (!controlCaught) failures.add("the clause passed the square root's strength on every world")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /**
     * Rule 13 on the floodplain's corridor at the grid it is drawn for: the raw floodplain's layers
     * on each of the six worlds ([CorridorLaw.floodplainLayers]) carry no violation of the
     * detectors the satellite's layers are held to; and the same layers ruled along the rows
     * ([CorridorLaw.floodplainLayersRuledAlongTheRows]) are caught on at least one world, or their
     * passing says nothing.
     *
     * Read beside them and never judged: the corridors with the floor dropped, laid on their
     * channels' own cells. The census reads them clean on all six worlds, so it cannot tell whether
     * the floor keeps the corridors off rows of single cells, and the floor stays on its own reason
     * ([SatelliteGround]'s `NARROWEST_DRAWN_CORRIDOR_CELLS`) for the owner to decide
     * (docs/TODO.md, LT1e-1).
     */
    @Test
    fun `the floodplain's corridor carries none of the grid's geometry`() {
        val judge = Judge.forCensus(SEEDS.size + 1)
        val held = listOf(Detector.ISOTROPY, Detector.ALIGNED_SIDE, Detector.RECTANGLE, Detector.COMBS, Detector.RIGHT_ANGLES, Detector.ORIENTATION)
        val failures = ArrayList<String>()
        var controlCaught = false
        val worlds = SEEDS.map { "seed $it" to configOf(it, site = false) } + ("the site's world" to configOf(SITE_SEED, site = true))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val frame = GridFrame.of(world.config)
            for (layer in CorridorLaw.floodplainLayers(world, SatelliteGround.Terms(), "floodplain corridor, $name,")) {
                val reading = GeometryGuard.read(layer, frame, judge)
                println("LOWLAND census ${reading.layer}: " + held.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
                held.filter { reading.outcome(it) == Outcome.VIOLATION }.forEach { failures.add("${reading.layer} ${it.label}: ${reading.describe(it)}") }
            }
            for (layer in CorridorLaw.floodplainLayersRuledAlongTheRows(world, STEPPED_PITCH_ROWS, "control, floodplain corridor ruled along the rows, $name,")) {
                val reading = GeometryGuard.read(layer, frame, judge)
                println("LOWLAND census ${reading.layer}: " + held.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
                if (held.any { reading.outcome(it) == Outcome.VIOLATION }) controlCaught = true
            }
            for (layer in CorridorLaw.floodplainLayers(world, FLOOR_DROPPED, "reported, floodplain corridor with the floor dropped, $name,")) {
                val reading = GeometryGuard.read(layer, frame, judge)
                println("LOWLAND census ${reading.layer}: " + held.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
            }
        }
        if (!controlCaught) failures.add("the census passed the floodplain corridors ruled along the rows on every world")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /**
     * [world]'s corridors before the area law and after, for the report: the floodplain summed
     * across the channel (as [reportDesertRivers] sums it) on the boreal trunks, the temperate ones
     * and the tropical ones of 10 to 1,000 cubic km a year, and the wadi floors' raw share on the
     * channel cells of catchments of 5,000 to 20,000 square km, as medians.
     */
    private fun reportCorridorWidths(world: WorldMap, name: String, lowland: SatelliteGround.Lowland, before: SatelliteGround.Lowland) {
        val frame = GroundFrame.of(world.config)
        val land = world.sea.isLand
        val across = world.width
        val drainage = SatelliteGround.drainageOf(world, frame)
        val target = world.rivers.flowTarget
        val groups = linkedMapOf("boreal" to ArrayList<Pair<Double, Double>>(), "temperate" to ArrayList(), "tropical" to ArrayList())
        for (cell in land.indices) {
            if (!land[cell] || lowland.channelWetness[cell] <= 0f) continue
            val q = drainage.dischargeCubicKmPerYear[cell].toDouble()
            if (q < DESERT_RIVER_LEAST_CUBIC_KM || q >= 100 * DESERT_RIVER_LEAST_CUBIC_KM) continue
            val winterC = world.climate.winterTemperature.data[cell]
            val group = when {
                lowland.tropical[cell] >= 1f -> "tropical"
                winterC <= TAIGA_WINTER_C && lowland.tundra[cell] <= 0f -> "boreal"
                lowland.tropical[cell] <= 0f && winterC > TAIGA_WINTER_C -> "temperate"
                else -> continue
            }
            val next = target[cell]
            if (next < 0) continue
            val row = cell / across
            val column = cell % across
            var columnStep = (next % across) - column
            if (columnStep > across / 2) columnStep -= across
            if (columnStep < -across / 2) columnStep += across
            val alongTheRows = kotlin.math.abs(columnStep) >= kotlin.math.abs(next / across - row)
            var after = 0.0
            var earlier = 0.0
            for (offset in -ACROSS_THE_CHANNEL_CELLS..ACROSS_THE_CHANNEL_CELLS) {
                val otherRow = if (alongTheRows) row + offset else row
                val otherColumn = if (alongTheRows) column else ((column + offset) % across + across) % across
                if (otherRow < 0 || otherRow >= world.height) continue
                val other = otherRow * across + otherColumn
                if (!land[other]) continue
                val stepKm = if (alongTheRows) frame.cellHeightKm else frame.eastWestStepKm[row]
                after += lowland.floodplain[other] * stepKm
                earlier += before.floodplain[other] * stepKm
            }
            groups.getValue(group).add(earlier to after)
        }
        fun median(values: List<Double>) = if (values.isEmpty()) Double.NaN else values.sorted()[values.size / 2]
        val wadiHalf = CorridorLaw.wadiHalfWidthsKm(world)
        val wadiAfter = SatelliteGround.wadiOf(world)
        val wadiBefore = SatelliteGround.wadiOf(world, SQUARE_ROOT_CORRIDORS)
        val wadis = land.indices.filter { land[it] && drainage.catchmentSquareKm[it] in WADI_REPORTED_CATCHMENT_SQUARE_KM && wadiHalf[it] > 0f }
        println("LOWLAND corridor widths $name, floodplain across rivers of %.0f-%.0f km3/yr (median km, before the area law then after): "
            .format(DESERT_RIVER_LEAST_CUBIC_KM, 100 * DESERT_RIVER_LEAST_CUBIC_KM) +
            groups.entries.joinToString("; ") { (group, values) ->
                "$group ${values.size} cells %.1f then %.1f".format(median(values.map { it.first }), median(values.map { it.second }))
            } + "; wadi floors of 5,000-20,000 km2, ${wadis.size} channel cells, raw share %.3f then %.3f".format(
                median(wadis.map { wadiBefore[it].toDouble() }), median(wadis.map { wadiAfter[it].toDouble() })))
    }

    /**
     * [world]'s desert rivers before the area law and after, for the report: on the arid channel
     * cells [reportDesertRivers] reads, their light over their flanks' with every corridor, with
     * the riverbank alone (the floodplain, wet and mire bytes taken off) and with the wet ground
     * and the woodland alone (the riverbank byte taken off), and the floodplain and the drawn
     * woodland summed across the channel, as medians.
     */
    private fun reportDesertRiverParts(world: WorldMap, name: String, after: SatelliteSurface, before: SatelliteSurface, frame: GroundFrame) {
        val land = world.sea.isLand
        val across = world.width
        val rawAfter = SatelliteGround.lowlandOf(world).floodplain
        val rawBefore = SatelliteGround.lowlandOf(world, terms = SQUARE_ROOT_CORRIDORS).floodplain
        val discharge = SatelliteGround.drainageOf(world, frame).dischargeCubicKmPerYear
        val target = world.rivers.flowTarget
        fun riverbankAlone(of: SatelliteSurface) = of.withCanopy(IntArray(land.size) { of.canopy[it] and 0xFF.inv() })
            .withLowland(IntArray(land.size) { of.lowland[it] and 0x00FFFF00 })
        fun wetAndWoodlandAlone(of: SatelliteSurface) = of.withClimate(IntArray(land.size) { of.climate[it] and (0xFF shl 8).inv() })
        val drawings = listOf(
            "after" to after, "after, riverbank alone" to riverbankAlone(after), "after, wet and woodland alone" to wetAndWoodlandAlone(after),
            "before" to before, "before, riverbank alone" to riverbankAlone(before), "before, wet and woodland alone" to wetAndWoodlandAlone(before)
        )
        val lights = drawings.map { (_, surface) -> LowlandTexture.luminanceOf(world, surface) }
        val ratios = drawings.map { ArrayList<Double>() }
        val plainAfter = ArrayList<Double>()
        val plainBefore = ArrayList<Double>()
        val woodAfter = ArrayList<Double>()
        val woodBefore = ArrayList<Double>()
        for (cell in land.indices) {
            if (!land[cell] || rawAfter[cell] <= 0f || ((after.climate[cell] ushr 24) and 0xFF) < ARID_DROUGHT_BYTE) continue
            val q = discharge[cell].toDouble()
            if (q < DESERT_RIVER_LEAST_CUBIC_KM || q >= 10 * DESERT_RIVER_LEAST_CUBIC_KM) continue
            val row = cell / across
            val column = cell % across
            for ((index, light) in lights.withIndex()) {
                var flank = 0.0
                var flanks = 0
                for (offset in NEAREST_FLANK_CELLS..FARTHEST_FLANK_CELLS) for (side in listOf(-1, 1)) {
                    val other = row * across + ((column + side * offset) % across + across) % across
                    if (!land[other] || rawAfter[other] > 0f || light[other].isNaN()) continue
                    flank += light[other]; flanks++
                }
                if (flanks >= 2 && !light[cell].isNaN()) ratios[index] += light[cell] / (flank / flanks)
            }
            val next = target[cell]
            if (next < 0) continue
            var columnStep = (next % across) - column
            if (columnStep > across / 2) columnStep -= across
            if (columnStep < -across / 2) columnStep += across
            val alongTheRows = kotlin.math.abs(columnStep) >= kotlin.math.abs(next / across - row)
            var plain = 0.0
            var plainEarlier = 0.0
            var wood = 0.0
            var woodEarlier = 0.0
            for (offset in -ACROSS_THE_CHANNEL_CELLS..ACROSS_THE_CHANNEL_CELLS) {
                val otherRow = if (alongTheRows) row + offset else row
                val otherColumn = if (alongTheRows) column else ((column + offset) % across + across) % across
                if (otherRow < 0 || otherRow >= world.height) continue
                val other = otherRow * across + otherColumn
                if (!land[other]) continue
                val stepKm = if (alongTheRows) frame.cellHeightKm else frame.eastWestStepKm[row]
                plain += rawAfter[other] * stepKm
                plainEarlier += rawBefore[other] * stepKm
                wood += SatelliteGround.sharesOf(after, other)[SatelliteGround.RIVER_WOODLAND_SHARE] * stepKm
                woodEarlier += SatelliteGround.sharesOf(before, other)[SatelliteGround.RIVER_WOODLAND_SHARE] * stepKm
            }
            plainAfter += plain; plainBefore += plainEarlier; woodAfter += wood; woodBefore += woodEarlier
        }
        fun median(values: List<Double>) = if (values.isEmpty()) Double.NaN else values.sorted()[values.size / 2]
        println(("LOWLAND area law desert rivers $name, %.0f-%.0f km3/yr: %d channel cells; light over the flanks " +
            drawings.indices.joinToString("; ") { "${drawings[it].first} %.3f".format(median(ratios[it])) } +
            " (Earth's natural 0.92-1.03); floodplain across %.1f km before, %.1f km after; drawn woodland across %.2f km before, %.2f km after (Earth's natural belt 0.8-1.7 km)")
            .format(DESERT_RIVER_LEAST_CUBIC_KM, 10 * DESERT_RIVER_LEAST_CUBIC_KM, ratios[0].size,
                median(plainBefore), median(plainAfter), median(woodBefore), median(woodAfter)))
    }

    /** The least-squares slope of [values] on [regressor] over [mask]'s cells where both are finite. */
    private fun slopeOf(values: DoubleArray, regressor: FloatArray, mask: BooleanArray): Double {
        var count = 0
        var sumX = 0.0
        var sumY = 0.0
        var sumXX = 0.0
        var sumXY = 0.0
        for (cell in mask.indices) {
            if (!mask[cell] || values[cell].isNaN()) continue
            val x = regressor[cell].toDouble()
            val y = values[cell]
            count++; sumX += x; sumY += y; sumXX += x * x; sumXY += x * y
        }
        if (count < 2) return Double.NaN
        val varianceX = sumXX - sumX * sumX / count
        return if (varianceX <= 0.0) Double.NaN else (sumXY - sumX * sumY / count) / varianceX
    }

    private fun meanAbsoluteMove(with: DoubleArray, without: DoubleArray, mask: BooleanArray, area: DoubleArray): Double {
        var weighted = 0.0
        var total = 0.0
        for (cell in mask.indices) {
            if (!mask[cell] || with[cell].isNaN() || without[cell].isNaN()) continue
            weighted += area[cell] * kotlin.math.abs(with[cell] - without[cell])
            total += area[cell]
        }
        return if (total > 0.0) weighted / total else 0.0
    }

    private fun meanAbsoluteCoverMove(drawn: FloatArray, density: FloatArray, mask: BooleanArray, area: DoubleArray): Double {
        var weighted = 0.0
        var total = 0.0
        for (cell in mask.indices) {
            if (!mask[cell]) continue
            weighted += area[cell] * kotlin.math.abs(drawn[cell] - density[cell])
            total += area[cell]
        }
        return if (total > 0.0) weighted / total else 0.0
    }

    /** Each class's area-weighted cover and light, before and after each of the three terms, for the report. */
    private fun reportTerms(world: WorldMap, name: String, slope: DoubleArray, area: DoubleArray) {
        val terms = listOf(
            "none of the three" to SatelliteGround.Terms.WITHOUT_SCARP_SHARE_OR_OPEN_BOREAL,
            "the scarp woodland alone" to SatelliteGround.Terms(woodlandShareOfFloodplain = 1f, borealOpenGround = false, floodplainForestTropicalGate = false),
            "the woodland share alone" to SatelliteGround.Terms(woodlandPerReliefMetre = 0f, borealOpenGround = false),
            "the open boreal ground alone" to SatelliteGround.Terms(woodlandPerReliefMetre = 0f, woodlandShareOfFloodplain = 1f, borealOpenGround = true, floodplainForestTropicalGate = false),
            "all three" to SatelliteGround.Terms(borealOpenGround = true)
        )
        val baseLight = LowlandTexture.luminanceOf(world, SatelliteGround.of(world, terms.first().second))
        for ((label, term) in terms) {
            val surface = SatelliteGround.of(world, term)
            val light = LowlandTexture.luminanceOf(world, surface)
            val line = LowlandTexture.LowlandClass.entries.mapNotNull { lowlandClass ->
                val mask = LowlandTexture.classMask(world, lowlandClass, slope, baseLight)
                var cover = 0.0
                var luminance = 0.0
                var total = 0.0
                for (cell in mask.indices) {
                    if (!mask[cell] || light[cell].isNaN()) continue
                    cover += area[cell] * surface.cover[cell]
                    luminance += area[cell] * light[cell]
                    total += area[cell]
                }
                if (total <= 0.0) null else "${lowlandClass.label} cover %.4f Y %.4f".format(cover / total, luminance / total)
            }
            println("LOWLAND terms $name, $label: " + line.joinToString("; "))
        }
    }

    /**
     * The steppe's open-cover gradient, as Earth's west-to-east one is read: its area-weighted light
     * in its driest fifth by the year's rain over its wettest fifth, and the slope of the light's
     * logarithm on the year's rain, for the report.
     */
    private fun reportGradient(world: WorldMap, name: String, steppe: BooleanArray, luminance: DoubleArray, area: DoubleArray) {
        val rain = world.climate.precipitationMm.data
        val cells = steppe.indices.filter { steppe[it] && !luminance[it].isNaN() }.sortedBy { rain[it] }
        if (cells.size < 10) return
        val fifth = cells.size / 5
        fun mean(group: List<Int>): Double = group.sumOf { area[it] * luminance[it] } / group.sumOf { area[it] }
        val driest = cells.take(fifth)
        val wettest = cells.takeLast(fifth)
        val logLight = DoubleArray(steppe.size) { if (steppe[it] && !luminance[it].isNaN()) kotlin.math.ln(luminance[it]) else Double.NaN }
        val perMm = slopeOf(logLight, rain, steppe)
        println("LOWLAND gradient $name steppe: driest fifth (%.0f-%.0f mm) Y %.4f, wettest fifth (%.0f-%.0f mm) Y %.4f, factor %.2f against Earth's %.1f; ln Y %+.5f per mm"
            .format(rain[driest.first()], rain[driest.last()], mean(driest), rain[wettest.first()], rain[wettest.last()], mean(wettest),
                mean(driest) / mean(wettest), EARTH_GRADIENT_FACTOR, perMm))
    }

    /** The surface's draw time with every term and without the three, the fastest of three attempts each. */
    private fun reportDrawTime(world: WorldMap, name: String) {
        fun fastest(terms: SatelliteGround.Terms): Double = (1..3).minOf {
            val started = System.nanoTime()
            SatelliteGround.of(world, terms)
            (System.nanoTime() - started) / 1e9
        }
        println("LOWLAND draw time $name: surface %.2f s with the terms, %.2f s without".format(
            fastest(SatelliteGround.Terms()), fastest(SatelliteGround.Terms.WITHOUT_SCARP_SHARE_OR_OPEN_BOREAL)))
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
