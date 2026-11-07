package com.cartogenesis.cartography

import com.cartogenesis.cartography.geometry.Contours
import com.cartogenesis.cartography.geometry.Detector
import com.cartogenesis.cartography.geometry.GeometryGuard
import com.cartogenesis.cartography.geometry.GridFrame
import com.cartogenesis.cartography.geometry.Judge
import com.cartogenesis.cartography.geometry.KnownFailures
import com.cartogenesis.cartography.geometry.Layer
import com.cartogenesis.cartography.geometry.LayerReading
import com.cartogenesis.cartography.geometry.MapLayers
import com.cartogenesis.cartography.geometry.Outcome
import com.cartogenesis.cartography.geometry.RecordedViolation
import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.math.GaussianBlur
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Biome
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The satellite style's guards: its color answers to the fields it claims to be drawn from, the
 * same world draws the same picture, and none of the layers it adds to the map carries the grid's
 * geometry (conventions rule 13).
 *
 * The graphics card's copy of the color is held to the processor's by `GpuRasterTest` in
 * `:desktop`, which draws every style in every view and so takes this one with the rest.
 *
 * Measured on seed 969495 at 512 rows ([WORLD]), and the color's two responses are asked as
 * counterfactuals of it: the same world with older crust, and with more cover, so nothing but the
 * one field differs between the two pictures compared.
 */
class SatelliteStyleTest {

    private companion object {
        /**
         * Seed 969495 at 512 rows of square cells on the default planet: a world with deserts
         * large enough that their streaks fill the census's blocks, where the gallery's world has
         * too little dry ground to measure.
         */
        val WORLD: WorldGenConfig = WorldGenConfig.forRows(seed = 969495L, rows = 512)

        /** A cell is desert for these clauses where its drought is over this and its cover under. */
        const val DESERT_DROUGHT = 0.5f
        const val DESERT_COVER = 0.2f

        /** The fewest desert cells a clause is believed on. */
        const val FEWEST_DESERT_CELLS = 500

        /** The per-merge census's judge: four worlds, the levels `GeometryGuardTest` reads at. */
        val JUDGE = Judge.forCensus(4)

        /**
         * The detectors the satellite's layers are held to: every one that asks about the grid's
         * bearings, its lattice or its corners. Arcs and facets are asked of drawn outlines and
         * partitions; a smooth field's level set is held to them by the census already.
         */
        val HELD = listOf(
            Detector.ISOTROPY, Detector.ALIGNED_SIDE, Detector.RECTANGLE, Detector.COMBS,
            Detector.RIGHT_ANGLES, Detector.ORIENTATION
        )

        /** A green less red can move by a level of each channel's truncation, two in all. */
        const val TRUNCATION_LEVELS = 2

        /** The grid's bearings on the ground, as axes: east-west, the two diagonals, north-south. */
        val GRID_BEARINGS = listOf(0.0, 45.0, 90.0, 135.0)

        /**
         * How far off every grid bearing the wind must lie for the along-the-grid clause to ask
         * about a cell, in degrees: nearer than this, along the wind and along the grid are nearly
         * one direction and the clause measures nothing.
         */
        const val GRID_CLEAR_DEGREES = 10.0

        /** The control wind's bearing, east of the east-west axis and clear of the grid's. */
        const val OFF_GRID_WIND_DEGREES = 20.0

        /**
         * A red over half its most (the iron red's 0.6); ground with under a tenth of sand, and
         * ground at least a third sand.
         */
        const val STRONG_RED = 0.3f
        const val BARE_OF_SAND = 0.1f
        const val THIRD_SAND = 1f / 3f

        /** The counterfactual river: ten times every river's discharge. */
        const val TENFOLD = 10f

        /** A share of the riverbank green, or of the rock's breaking through, that counts. */
        const val CORRIDOR_SHARE = 0.1f

        /** The counterfactual summer: every warmest month eight degrees colder. */
        const val ALPINE_COOLING_C = 8f

        /** Where a streak's level lines are traced: a streak this far from none, either way. */
        const val STREAK_LEVEL = 0.5f

        /**
         * A craton's crust age and a young crust's, in Myr: the history's youngest craton is 1,500 Myr
         * old, and 180 is the 0.2 of the epochs' scale this test read before, restated
         * (docs/DESIGN_LEDGER.md, TH1-1).
         */
        const val CRATON_AGE_MYR = 1_500f
        const val YOUNG_CRUST_AGE_MYR = 180f

        /**
         * Seed 42 at 512 rows, the gallery's world: humid lowlands, boreal and tropical, wide enough
         * to fill the census's blocks with the wet ground's level lines, which [WORLD]'s deserts
         * have too little of.
         */
        val LOWLAND_WORLD: WorldGenConfig = WorldGenConfig.forRows(seed = 42L, rows = 512)

        /** Where the wet ground's level lines are traced: a quarter wet, half and three quarters. */
        val WET_LEVELS = floatArrayOf(0.25f, 0.5f, 0.75f)

        /** A color change that counts in the census's color layers: a tenth of the light, the dark share's step. */
        const val COLOR_CHANGE_SHARE = 0.1f

        /**
         * The ruled controls' spacing, in cells: an irrational-looking pitch so the lines do not
         * fall on a lattice of their own, and close enough that a world's land holds many of them.
         */
        const val RULED_PITCH_CELLS = 7.3

        /** Open ground, by the living cover, for the wet ground's optics. */
        const val OPEN_COVER = 0.3f

        /**
         * Where the tropical gate the mire and the seasonal canopy share is shut: the coldest
         * month's 18 C less the 2 C blend, `SatelliteGround`'s tropical climates.
         */
        const val TROPICAL_GATE_CLOSED_C = 16f

        /** Koppen's split of desert from steppe, half the aridity line, as the classifier puts it (`ClimateStage`). */
        const val DESERT_SHARE_OF_ARIDITY = 0.5f

        /** How near the aridity line a cell may lie and not be asked: a thousandth of it. */
        const val LINE_TOLERANCE = 1e-3f

        /** How near July's temperature and January's may lie for the summer half to be unreadable from them, in degrees. */
        const val SEASONLESS_C = 1f

        /**
         * The CRC-32 of the riverbank byte over the land of [WORLD] and of [LOWLAND_WORLD], in
         * cell order: as drawn on the commit before the area law, which the corridors' square-root
         * strength draws to the bit, and as the area law draws it, recorded on its own commit
         * (docs/DESIGN_LEDGER.md, LT1e-1) and re-taken on CP2's worlds over the TH1 line's history
         * (docs/DESIGN_LEDGER.md, CP2). The figures LT1d recorded before the riparian law, 194321692
         * and 3480055080, went stale with the filled plains' grading, which moved the rivers.
         */
        const val RIVERBANK_CRC_BEFORE_THE_AREA_LAW_DESERT_WORLD = 677_117_807L
        const val RIVERBANK_CRC_BEFORE_THE_AREA_LAW_LOWLAND_WORLD = 1_515_887_758L
        const val RIVERBANK_CRC_DESERT_WORLD = 1_107_555_474L
        const val RIVERBANK_CRC_LOWLAND_WORLD = 2_392_532_380L

        /**
         * The CRC-32 of the raw floodplain's zero mask over the land of [WORLD] and of
         * [LOWLAND_WORLD] (a byte a land cell, 1 where the share is zero, in cell order) and how
         * many land cells are zero, as drawn on the commit before the area law (docs/DESIGN_LEDGER.md,
         * LT1e-1), re-taken on CP2's worlds over the TH1 line's history (docs/DESIGN_LEDGER.md, CP2).
         */
        val FLOODPLAIN_ZERO_MASK_DESERT_WORLD: Pair<Long, Long> = 2_350_542_524L to 99_380L
        val FLOODPLAIN_ZERO_MASK_LOWLAND_WORLD: Pair<Long, Long> = 19_328_053L to 78_779L

        /**
         * How far a straight reach's drawn area may stand from the law's: a hundredth. The reach
         * factor is reckoned for a reach on one row, and a reach along a column or a diagonal crosses
         * rows whose cells differ in size by the change of a row's latitude, under a part in a
         * hundred to 70 degrees on the application's grid.
         */
        const val REACH_AREA_TOLERANCE = 0.01

        /** The half-widths, in cells, and latitudes the clip at a whole cell's strength is reported at. */
        val CLIPPED_HALVES_OF_CELL = listOf(0.5, 0.75, 0.9, 1.0)
        val CLIPPED_LATITUDES = listOf(0, 60)

        /** How far a channel cell's raw share may stand from its law's: a float's rounding over a few steps. */
        const val CORRIDOR_LAW_TOLERANCE = 1e-5

        /** The fewest lone channel cells under their floor the corridor law is believed on, a world: a sample, not a bar. */
        const val FEWEST_LONE_CHANNEL_CELLS = 500

        /** How far the packed wet byte may stand from its copy across the exposure's half step: its own rounding. */
        const val WET_BYTE_STEPS = 1.0

        /** Half a byte step of a share, the rounding of a share read back from its byte. */
        const val HALF_A_BYTE = 0.5f / 255f

        /** The cover a fully green river gives its banks, restated from the drawing: the irrigated Nile's. */
        const val RIVERBANK_COVER = 0.8f
    }

    /**
     * The fewest floodplain cells the riparian law's clauses are believed on, pooled over the two
     * worlds: a sample, not a bar.
     */
    private val fewestLawCells = 100

    /** How far a share read back from the color's contributions may stand from the law's: the division's rounding. */
    private val shareTolerance = 1e-6f

    /** How far the floodplain's wet ground may stand from the law's prediction: a float's rounding over a few steps. */
    private val wetTolerance = 1e-5f

    /** Ground whose drought is this or more is arid for the wet ground's clause. */
    private val aridDrought = 0.9f

    /** The riparian law with its two ends swapped, the regression guards' control: the arid share where the year is humid. */
    private val swappedLaw = SatelliteGround.Terms(
        woodlandShareOfFloodplain = SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN,
        aridWoodlandShareOfFloodplain = SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN
    )

    private val world: WorldMap by lazy { SharedWorlds.world(WORLD) }
    private val lowlandWorld: WorldMap by lazy { SharedWorlds.world(LOWLAND_WORLD) }

    private fun redness(colour: Int): Int = ((colour shr 16) and 0xFF) - (colour and 0xFF)
    private fun greenness(colour: Int): Int = ((colour shr 8) and 0xFF) - ((colour shr 16) and 0xFF)
    private fun byteOf(packed: Int, index: Int): Float = ((packed ushr (index * 8)) and 0xFF) / 255f

    /**
     * [world] with its crust everywhere [ageMyr] old: a craton's, nothing of its record reworked, or
     * where [reworked] a belt's, all of it reworked at that age (`PlateResult.reworkedShare`).
     */
    private fun withCrust(ageMyr: Float, reworked: Boolean): WorldMap {
        fun filled(value: Float) = FloatField(world.width, world.height).also { it.data.fill(value) }
        return world.copy(
            plates = world.plates.copy(
                crustAgeMyr = filled(ageMyr),
                reworkedShare = filled(if (reworked) 1f else 0f),
                reworkedMomentMyr = filled(if (reworked) ageMyr else 0f)
            )
        )
    }

    private fun desertCells(surface: SatelliteSurface): List<Int> = world.sea.isLand.indices.filter { cell ->
        world.sea.isLand[cell] && byteOf(surface.climate[cell], 3) > DESERT_DROUGHT &&
            surface.cover[cell] < DESERT_COVER
    }

    @Test
    fun `a desert on old crust is redder than the same desert on young crust`() {
        // A craton, nothing of its record reworked, and a young belt, all of it.
        val old = SatelliteGround.of(withCrust(CRATON_AGE_MYR, reworked = false))
        val young = SatelliteGround.of(withCrust(YOUNG_CRUST_AGE_MYR, reworked = true))
        val deserts = desertCells(old)
        assertTrue(deserts.size >= FEWEST_DESERT_CELLS, "only ${deserts.size} desert cells to measure")
        val oldRed = deserts.map { redness(SatelliteGround.groundColor(old, it)) }.average()
        val youngRed = deserts.map { redness(SatelliteGround.groundColor(young, it)) }.average()
        val redderEverywhere = deserts.count {
            redness(SatelliteGround.groundColor(old, it)) >= redness(SatelliteGround.groundColor(young, it))
        }
        println("SATELLITE red less blue over ${deserts.size} desert cells: craton %.1f, young crust %.1f".format(oldRed, youngRed))
        assertTrue(oldRed > youngRed + 10, "old crust %.1f against young %.1f".format(oldRed, youngRed))
        assertTrue(redderEverywhere == deserts.size, "${deserts.size - redderEverywhere} cells less red on old crust")
    }

    /**
     * Red is a patch and not the default: on a world whose crust is all craton, the iron red is
     * strong (over half its most) nowhere the ground is bare of sand, and over no more of the
     * desert than is at least a third sand, because the red is the old sand's iron coat and the
     * reg between it goes dark with varnish instead.
     */
    @Test
    fun `on a craton the red is the sand's and not every desert's`() {
        val craton = SatelliteGround.of(withCrust(CRATON_AGE_MYR, reworked = false))
        val deserts = desertCells(craton)
        assertTrue(deserts.size >= FEWEST_DESERT_CELLS, "only ${deserts.size} desert cells to measure")
        val strongRed = deserts.filter { byteOf(craton.composition[it], 0) > STRONG_RED }
        val offTheSand = strongRed.count { byteOf(craton.composition[it], 2) < BARE_OF_SAND }
        val share = strongRed.size.toDouble() / deserts.size
        val sandShare = deserts.count { byteOf(craton.composition[it], 2) >= THIRD_SAND }.toDouble() / deserts.size
        println("SATELLITE on a craton: strong red on %.3f of %d desert cells, a third sand on %.3f, strong red off the sand %d"
            .format(share, deserts.size, sandShare, offTheSand))
        assertTrue(offTheSand == 0, "$offTheSand desert cells strongly red off the sand")
        assertTrue(share <= sandShare, "red on %.3f of the desert, more than its sand's %.3f".format(share, sandShare))
    }

    /**
     * A river's green corridor follows its discharge: the same world with ten times the water in
     * every river lays more green, over more cells, and nowhere less.
     */
    @Test
    fun `a river's green corridor widens and strengthens with its discharge`() {
        val wetter = world.rivers.flowAccumulation.copy()
        for (cell in wetter.data.indices) wetter.data[cell] *= TENFOLD
        val before = SatelliteGround.of(world)
        val after = SatelliteGround.of(world.copy(rivers = world.rivers.copy(flowAccumulation = wetter)))
        val land = world.sea.isLand
        fun green(surface: SatelliteSurface) = land.indices.filter { land[it] }.sumOf { byteOf(surface.climate[it], 1).toDouble() }
        fun corridorCells(surface: SatelliteSurface) =
            land.indices.count { land[it] && byteOf(surface.climate[it], 1) > CORRIDOR_SHARE }
        val lessGreen = land.indices.count {
            land[it] && byteOf(after.climate[it], 1) < byteOf(before.climate[it], 1)
        }
        println("SATELLITE riverbank green summed %.0f, tenfold discharge %.0f; corridor cells %d, then %d"
            .format(green(before), green(after), corridorCells(before), corridorCells(after)))
        assertTrue(green(after) > green(before) * 1.5, "tenfold discharge laid too little more green")
        assertTrue(corridorCells(after) > corridorCells(before), "the corridors did not widen")
        assertTrue(lessGreen == 0, "$lessGreen cells less green under more water")
    }

    /**
     * The river corridor is the area law's and moves for nothing else: the riverbank byte (the
     * climate word's second) over every land cell of both worlds hashes to what it hashed to on the
     * law's commit ([RIVERBANK_CRC_DESERT_WORLD], [RIVERBANK_CRC_LOWLAND_WORLD]), and drawn with the
     * square root's strength to what it hashed to before the area law
     * ([RIVERBANK_CRC_BEFORE_THE_AREA_LAW_DESERT_WORLD]), so the strength alone moved it. Shown
     * failing on the same desert world with ten times every river's discharge, which moves the
     * corridor.
     */
    @Test
    fun `the river corridor is the area law's`() {
        fun riverbankCrc(of: WorldMap, terms: SatelliteGround.Terms = SatelliteGround.Terms()): Long {
            val surface = SatelliteGround.of(of, terms)
            val land = of.sea.isLand
            val crc = java.util.zip.CRC32()
            for (cell in land.indices) if (land[cell]) crc.update((surface.climate[cell] ushr 8) and 0xFF)
            return crc.value
        }
        val wetter = world.rivers.flowAccumulation.copy()
        for (cell in wetter.data.indices) wetter.data[cell] *= TENFOLD
        val desert = riverbankCrc(world)
        val lowland = riverbankCrc(lowlandWorld)
        val desertBefore = riverbankCrc(world, squareRootCorridors)
        val lowlandBefore = riverbankCrc(lowlandWorld, squareRootCorridors)
        val control = riverbankCrc(world.copy(rivers = world.rivers.copy(flowAccumulation = wetter)))
        println("SATELLITE riverbank byte CRC: seed ${WORLD.seed} $desert (recorded $RIVERBANK_CRC_DESERT_WORLD), " +
            "seed ${LOWLAND_WORLD.seed} $lowland (recorded $RIVERBANK_CRC_LOWLAND_WORLD); with the square root's strength $desertBefore and $lowlandBefore " +
            "(recorded before the law $RIVERBANK_CRC_BEFORE_THE_AREA_LAW_DESERT_WORLD and $RIVERBANK_CRC_BEFORE_THE_AREA_LAW_LOWLAND_WORLD); tenfold discharge $control")
        assertEquals(RIVERBANK_CRC_DESERT_WORLD, desert, "the riverbank byte moved on seed ${WORLD.seed}")
        assertEquals(RIVERBANK_CRC_LOWLAND_WORLD, lowland, "the riverbank byte moved on seed ${LOWLAND_WORLD.seed}")
        assertEquals(RIVERBANK_CRC_BEFORE_THE_AREA_LAW_DESERT_WORLD, desertBefore, "the square root's strength no longer draws the corridor before the law on seed ${WORLD.seed}")
        assertEquals(RIVERBANK_CRC_BEFORE_THE_AREA_LAW_LOWLAND_WORLD, lowlandBefore, "the square root's strength no longer draws the corridor before the law on seed ${LOWLAND_WORLD.seed}")
        assertTrue(control != RIVERBANK_CRC_DESERT_WORLD, "the hash passed a corridor moved by tenfold discharge")
    }

    /**
     * Rock breaks through the cover above the tree line: the same world with every warmest month
     * colder lays more rock, and where the rock breaks through, the ground is less green.
     */
    @Test
    fun `colder summers bare more alpine rock`() {
        val colder = world.climate.summerTemperature.copy()
        for (cell in colder.data.indices) colder.data[cell] -= ALPINE_COOLING_C
        val before = SatelliteGround.of(world)
        val after = SatelliteGround.of(world.copy(climate = world.climate.copy(summerTemperature = colder)))
        val land = world.sea.isLand
        val opened = land.indices.filter {
            land[it] && byteOf(after.terrain[it], 3) > byteOf(before.terrain[it], 3) + CORRIDOR_SHARE &&
                byteOf(after.climate[it], 2) < 0.05f && byteOf(before.climate[it], 2) < 0.05f
        }
        val rockBefore = land.indices.filter { land[it] }.sumOf { byteOf(before.composition[it], 1).toDouble() }
        val rockAfter = land.indices.filter { land[it] }.sumOf { byteOf(after.composition[it], 1).toDouble() }
        val greenBefore = opened.map { greenness(SatelliteGround.groundColor(before, it)) }.average()
        val greenAfter = opened.map { greenness(SatelliteGround.groundColor(after, it)) }.average()
        println("SATELLITE rock summed %.0f, summers %.0f C colder %.0f; %d cells opened, green less red %.1f then %.1f"
            .format(rockBefore, ALPINE_COOLING_C, rockAfter, opened.size, greenBefore, greenAfter))
        assertTrue(rockAfter > rockBefore, "colder summers laid no more rock")
        // Recorded at TH1-2, whose seed 969495 carried too little ground near the tree line for the
        // clause: its belts stood lower than TH1-1b's stamped ones; armed again at TH1-2c, whose hot
        // back-arcs lift the ground there (docs/DESIGN_LEDGER.md, TH1-2 and TH1-2c).
        assertTrue(opened.size >= FEWEST_DESERT_CELLS, "only ${opened.size} cells where the rock broke through")
        assertTrue(greenAfter < greenBefore - 10, "the opened ground is not less green")
    }

    @Test
    fun `more living cover is greener ground`() {
        val more = FloatField(world.width, world.height)
        val density = world.climate.vegetationDensity.data
        for (cell in density.indices) more.data[cell] = (density[cell] + 0.3f).coerceAtMost(1f)
        val greener = world.copy(climate = world.climate.copy(vegetationDensity = more))
        val before = SatelliteGround.of(world)
        val after = SatelliteGround.of(greener)
        // Snow lies over the cover and an ice sheet is white whatever grows, so the clause is asked
        // where the ground shows.
        val ground = world.sea.isLand.indices.filter {
            world.sea.isLand[it] && byteOf(before.climate[it], 2) < 0.05f && density[it] < 0.7f
        }
        assertTrue(ground.size >= FEWEST_DESERT_CELLS, "only ${ground.size} cells to measure")
        val beforeGreen = ground.map { greenness(SatelliteGround.groundColor(before, it)) }.average()
        val afterGreen = ground.map { greenness(SatelliteGround.groundColor(after, it)) }.average()
        // Less green by more than the two channels' truncations, a level each, can account for.
        val notGreener = ground.count {
            greenness(SatelliteGround.groundColor(after, it)) <
                greenness(SatelliteGround.groundColor(before, it)) - TRUNCATION_LEVELS
        }
        println("SATELLITE green less red over ${ground.size} cells: %.1f, with more cover %.1f".format(beforeGreen, afterGreen))
        assertTrue(afterGreen > beforeGreen + 10, "more cover %.1f against %.1f".format(afterGreen, beforeGreen))
        // Recorded at W2b, whose drier land leaves cells of seed 969495 that more cover draws less
        // green than the truncations allow: not traced (docs/TODO.md).
        // Armed at TH1-1 on the history's first worlds, which passed it; recorded again on its final
        // worlds, on which 16 cells draw less green (docs/DESIGN_LEDGER.md, TH1-1). Armed at TH1-2c,
        // on whose world none does (docs/DESIGN_LEDGER.md, TH1-2c).
        assertEquals(0, notGreener, "$notGreener cells less green under more cover")
    }

    @Test
    fun `the same world draws the same picture`() {
        val first = MapRasterizer.rasterize(world, RenderOptions(style = MapStyle.SATELLITE))
        val second = MapRasterizer.rasterize(world, RenderOptions(style = MapStyle.SATELLITE))
        assertContentEquals(first, second)
        val surface = SatelliteGround.of(world)
        val again = SatelliteGround.of(world)
        assertContentEquals(surface.composition, again.composition)
        assertContentEquals(surface.climate, again.climate)
        assertContentEquals(surface.terrain, again.terrain)
        assertContentEquals(surface.cover, again.cover)
        assertContentEquals(surface.lowland, again.lowland)
        assertContentEquals(surface.canopy, again.canopy)
    }

    /**
     * The wet ground's optics: wet ground darkens open ground and shows little under a closed
     * canopy, which hides the water beneath it. Asked as a counterfactual of the gallery's world:
     * the same surface with every cell wholly wet against none.
     */
    @Test
    fun `wet ground darkens open ground and hides under a closed canopy`() {
        val surface = SatelliteGround.of(lowlandWorld)
        val land = lowlandWorld.sea.isLand
        val wet = surface.withLowland(IntArray(land.size) { (surface.lowland[it] and 0xFFFFFF00.toInt()) or 0xFF })
        val dry = surface.withLowland(IntArray(land.size) { surface.lowland[it] and 0xFFFFFF00.toInt() })
        fun light(of: SatelliteSurface, cell: Int) = LowlandTexture.luminanceOfColor(SatelliteGround.groundColor(of, cell))
        val snowless = land.indices.filter { land[it] && byteOf(surface.climate[it], 2) < 0.05f }
        val open = snowless.filter { surface.cover[it] <= OPEN_COVER && byteOf(surface.terrain[it], 3) < 0.05f }
        // Closed by the composites' own count, and on ground the drainage leaves under its canopy.
        val closed = snowless.filter {
            surface.cover[it] >= SatelliteGround.CLOSED_FOREST_COVER && byteOf(surface.terrain[it], 3) < 0.05f &&
                (surface.lowland[it] ushr 24) == 0
        }
        assertTrue(open.size >= FEWEST_DESERT_CELLS && closed.size >= FEWEST_DESERT_CELLS, "only ${open.size} open and ${closed.size} closed cells")
        val openRatio = open.map { light(wet, it) / light(dry, it) }.average()
        val closedRatio = closed.map { light(wet, it) / light(dry, it) }.average()
        println("SATELLITE wet ground: light wet over dry %.3f on %d open cells, %.3f on %d under a closed canopy"
            .format(openRatio, open.size, closedRatio, closed.size))
        assertTrue(openRatio < 1.0 - COLOR_CHANGE_SHARE, "wet open ground is not darker: %.3f".format(openRatio))
        assertTrue(kotlin.math.abs(closedRatio - 1.0) < COLOR_CHANGE_SHARE / 2, "the wet ground shows under a closed canopy: %.3f".format(closedRatio))
    }

    /**
     * The seasonal canopy's byte is zero outside the tropics, by the same gate the mire takes (the
     * coldest month's 18 C, blended 2 C either side, so zero wherever it is under 16 C); the
     * floodplain's byte is laid in every climate. Shown failing on a forced seasonal byte.
     */
    @Test
    fun `the seasonal canopy stays in the tropics and the floodplains ride every climate`() {
        val world = lowlandWorld
        val surface = SatelliteGround.of(world)
        val land = world.sea.isLand
        val winter = world.climate.winterTemperature.data
        fun outsideTheTropics(of: SatelliteSurface) = land.indices.count {
            land[it] && winter[it] < TROPICAL_GATE_CLOSED_C && byteOf(of.canopy[it], 1) > 0f
        }
        val forced = surface.withCanopy(IntArray(land.size) { surface.canopy[it] or (0xFF shl 8) })
        val seasonalCells = land.indices.count { land[it] && byteOf(surface.canopy[it], 1) > 0f }
        val coldFloodplains = land.indices.count { land[it] && winter[it] < TROPICAL_GATE_CLOSED_C && byteOf(surface.canopy[it], 0) > 0f }
        println("SATELLITE canopy bytes: seasonal on $seasonalCells cells, ${outsideTheTropics(surface)} of them outside the tropics; " +
            "the forced control ${outsideTheTropics(forced)}; floodplain bytes on $coldFloodplains cells outside the tropics")
        assertEquals(0, outsideTheTropics(surface), "the seasonal canopy reached outside the tropics")
        assertTrue(outsideTheTropics(forced) > 0, "the clause passed a seasonal byte forced on everywhere")
        assertTrue(seasonalCells > 0, "no cell carries the seasonal canopy")
        assertTrue(coldFloodplains > 0, "the floodplains were not laid outside the tropics")
    }

    /**
     * The owner's switch: with the seasonal canopy off, every land cell's ground is the color an
     * independent copy of the arithmetic draws without the seasonal term at all
     * ([referenceGroundColor], the sequence as it stood before the term, with the floodplains), and
     * the same as the surface drawn with the term on and its byte forced to zero. The card is held
     * to the processor with the switch off by `GpuRasterTest`, so both match the reference.
     */
    @Test
    fun `with the seasonal canopy off the ground is the one-shade canopy to the bit`() {
        val world = lowlandWorld
        val on = SatelliteGround.of(world)
        val off = SatelliteGround.of(world, seasonalCanopy = false)
        val land = world.sea.isLand
        val zeroed = on.withCanopy(IntArray(land.size) { on.canopy[it] and 0xFF })
        var unlikeReference = 0
        var unlikeZeroed = 0
        var moved = 0
        var landCells = 0
        for (cell in land.indices) {
            if (!land[cell]) continue
            landCells++
            assertEquals(0, off.canopy[cell] ushr 8, "the switch left a seasonal byte at cell $cell")
            val drawn = SatelliteGround.groundColor(off, cell)
            if (drawn != referenceGroundColor(off, cell)) unlikeReference++
            if (drawn != SatelliteGround.groundColor(zeroed, cell)) unlikeZeroed++
            if (drawn != SatelliteGround.groundColor(on, cell)) moved++
        }
        val renderedOff = MapRasterizer.rasterize(world, RenderOptions(style = MapStyle.SATELLITE, seasonalCanopy = false))
        val renderedOn = MapRasterizer.rasterize(world, RenderOptions(style = MapStyle.SATELLITE))
        val pixelsMoved = renderedOff.indices.count { renderedOff[it] != renderedOn[it] }
        println("SATELLITE seasonal switch off: $unlikeReference of $landCells land cells unlike the reference, $unlikeZeroed unlike the zeroed byte; " +
            "the term moves $moved cells and $pixelsMoved pixels of the render")
        assertEquals(0, unlikeReference, "with the switch off, $unlikeReference cells differ from the arithmetic without the term")
        assertEquals(0, unlikeZeroed, "with the switch off, $unlikeZeroed cells differ from the zeroed byte")
        assertTrue(moved > 0 && pixelsMoved > 0, "the seasonal canopy changes nothing with the switch on")
    }

    /**
     * The control on the reference itself: a reference that left out the floodplains, or that
     * drew the seasonal term, must disagree with the drawn ground somewhere, or its agreement says
     * nothing about the order of the lerps.
     */
    @Test
    fun `the seasonal switch's reference catches a changed sequence`() {
        val world = lowlandWorld
        val on = SatelliteGround.of(world)
        val off = SatelliteGround.of(world, seasonalCanopy = false)
        val land = world.sea.isLand
        val withoutFloodplains = land.indices.count {
            land[it] && SatelliteGround.groundColor(off, it) != referenceGroundColor(off, it, floodplains = false)
        }
        val againstTheTerm = land.indices.count {
            land[it] && SatelliteGround.groundColor(on, it) != referenceGroundColor(on, it)
        }
        println("SATELLITE seasonal reference controls: without the floodplains $withoutFloodplains cells differ; the term drawn against it $againstTheTerm")
        assertTrue(withoutFloodplains > 0 && againstTheTerm > 0, "the reference cannot tell a changed sequence")
    }

    /**
     * River woodland and floodplain forest are drawn only on a floodplain: wherever the
     * floodplains' share is zero the canopy word's floodplain byte is zero and the ground is the
     * ground without it. True by construction; shown failing on a floodplain byte forced on
     * everywhere.
     */
    @Test
    fun `river woodland is zero where the floodplain share is zero`() {
        val world = lowlandWorld
        val surface = SatelliteGround.of(world)
        val share = SatelliteGround.lowlandOf(world).floodplain
        val land = world.sea.isLand
        val bare = surface.withCanopy(IntArray(land.size) { surface.canopy[it] and 0xFF00 })
        val forced = surface.withCanopy(IntArray(land.size) { surface.canopy[it] or 0xFF })
        fun woodedOffTheFloodplain(of: SatelliteSurface) = land.indices.count {
            land[it] && share[it] == 0f &&
                ((of.canopy[it] and 0xFF) != 0 || SatelliteGround.groundColor(of, it) != SatelliteGround.groundColor(bare, it))
        }
        // The control's color is asked on its own, so a forced byte the color ignored would not pass for one that showed.
        fun coloredOffTheFloodplain(of: SatelliteSurface) = land.indices.count {
            land[it] && share[it] == 0f && SatelliteGround.groundColor(of, it) != SatelliteGround.groundColor(bare, it)
        }
        val floodplainCells = land.indices.count { land[it] && share[it] > 0f }
        println("SATELLITE river woodland: $floodplainCells floodplain cells; off them ${woodedOffTheFloodplain(surface)} drawn wooded, " +
            "the forced control ${woodedOffTheFloodplain(forced)}, of which ${coloredOffTheFloodplain(forced)} in color")
        assertEquals(0, woodedOffTheFloodplain(surface), "woodland drawn off the floodplains")
        assertTrue(coloredOffTheFloodplain(forced) > 0, "the clause passed a floodplain byte forced on everywhere")
    }

    /**
     * The woodland's share of the floodplain moves the floodplains alone: wherever the floodplains'
     * own share is zero (read raw, before it is rounded to a byte), the ground drawn with the share
     * is the ground drawn with the whole floodplain wooded and wet, to the bit, both surfaces made
     * from the world so the wet and the mire are worked out again. Shown failing on a floodplain
     * byte forced on everywhere, by its color.
     */
    @Test
    fun `the woodland's share of the floodplain moves only the floodplains`() {
        val world = lowlandWorld
        val land = world.sea.isLand
        val raw = SatelliteGround.lowlandOf(world).floodplain
        val shared = SatelliteGround.of(world)
        val whole = SatelliteGround.of(world, SatelliteGround.Terms(woodlandShareOfFloodplain = 1f))
        fun forced(of: SatelliteSurface) = of.withCanopy(IntArray(land.size) { of.canopy[it] or 0xFF })
        fun movedOffTheFloodplain(first: SatelliteSurface, second: SatelliteSurface) = land.indices.count {
            land[it] && raw[it] == 0f && SatelliteGround.groundColor(first, it) != SatelliteGround.groundColor(second, it)
        }
        val onTheFloodplain = land.indices.count {
            land[it] && raw[it] > 0f && SatelliteGround.groundColor(shared, it) != SatelliteGround.groundColor(whole, it)
        }
        val asDrawn = movedOffTheFloodplain(shared, whole)
        val control = movedOffTheFloodplain(forced(shared), forced(whole))
        println("SATELLITE woodland share ${SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN}: $onTheFloodplain floodplain cells moved, " +
            "$asDrawn off the floodplains; the forced control $control")
        assertEquals(0, asDrawn, "the woodland's share moved ground off the floodplains")
        assertTrue(control > 0, "the clause passed a floodplain byte forced on everywhere")
        assertTrue(onTheFloodplain > 0, "the woodland's share moved nothing")
    }

    /** The corridors drawn as they were before the area law, to the bit: the square root's strength. */
    private val squareRootCorridors = SatelliteGround.Terms(corridorStrength = SatelliteGround.CorridorStrength.SQUARE_ROOT)

    /** The corridors laid on their channels' own cells, the floor dropped: the footprint's and the census's control. */
    private val floorDropped = SatelliteGround.Terms(corridorFloorCells = 0f)

    /**
     * A corridor is drawn at the law's area: on straight reaches along a row, along a column and
     * down and up a diagonal, at the equator and at 30, 45, 60 and 70 degrees on the application's
     * grid, the area the corridor lays over its middle steps is the law's, its width times the
     * reach's length there, within [REACH_AREA_TOLERANCE]. Shown failing on the law's share of each
     * cell without the reach's length ([SatelliteGround.CorridorStrength.AREA_PER_CELL]), short on
     * the diagonals, and on the square root's strength, wide on every reach.
     */
    @Test
    fun `a corridor lays the law's area on straight reaches of every bearing`() {
        fun offTheLaw(reaches: List<CorridorLaw.Reach>) = reaches.filter { abs(it.drawnOverLaw - 1.0) > REACH_AREA_TOLERANCE }
        val law = CorridorLaw.straightReaches(WORLD, SatelliteGround.CorridorStrength.AREA)
        val perCell = CorridorLaw.straightReaches(WORLD, SatelliteGround.CorridorStrength.AREA_PER_CELL)
        val squareRoot = CorridorLaw.straightReaches(WORLD, SatelliteGround.CorridorStrength.SQUARE_ROOT)
        for (index in law.indices) {
            println("SATELLITE corridor area, %d N %s: drawn over the law %.4f (per cell %.4f, square root %.4f)".format(
                law[index].latitudeDegrees, law[index].bearing, law[index].drawnOverLaw, perCell[index].drawnOverLaw, squareRoot[index].drawnOverLaw))
        }
        val pole = CorridorLaw.throughThePole(WORLD, SatelliteGround.CorridorStrength.AREA)
        val polePerCell = CorridorLaw.throughThePole(WORLD, SatelliteGround.CorridorStrength.AREA_PER_CELL)
        println("SATELLITE corridor area, along a meridian over the pole: drawn over the law %.4f (per cell %.4f)".format(pole, polePerCell))
        // Reported: the clip at a whole cell's strength, by bearing and half-width, where a corridor nears its floor.
        for (half in CLIPPED_HALVES_OF_CELL) for (reach in CorridorLaw.straightReaches(WORLD, SatelliteGround.CorridorStrength.AREA, CLIPPED_LATITUDES, half)) {
            println("SATELLITE corridor area, half-width %.2f cell, %d N %s: drawn over the law %.4f".format(half, reach.latitudeDegrees, reach.bearing, reach.drawnOverLaw))
        }
        assertTrue(offTheLaw(law).isEmpty(), "reaches off the law's area: " + offTheLaw(law).joinToString { "${it.latitudeDegrees} N ${it.bearing} %.4f".format(it.drawnOverLaw) })
        assertTrue(abs(pole - 1.0) <= REACH_AREA_TOLERANCE, "the reach over the pole draws %.4f of the law".format(pole))
        assertTrue(offTheLaw(perCell).isNotEmpty(), "the clause passed the law's share without the reach's length")
        assertTrue(offTheLaw(squareRoot).size == squareRoot.size, "the clause passed the square root's strength on some reach")
    }

    /**
     * A channel cell under its floor draws its law's share of the cell: on every land cell of both
     * worlds whose own floodplain is narrower than the cell and which no channel within the
     * kernel's reach could outdraw ([CorridorLaw.lawOnLoneChannels]), the raw floodplain is the
     * Nile law's half-width over the cell's size, times the reach's length factor and the channel's
     * wetness, within [CORRIDOR_LAW_TOLERANCE], on at least [FEWEST_LONE_CHANNEL_CELLS] cells a
     * world. Shown failing on the square root's strength, the corridor as drawn before the law.
     */
    @Test
    fun `a channel cell under its floor draws its law's share of the cell`() {
        for (checked in listOf(world, lowlandWorld)) {
            val lowland = SatelliteGround.lowlandOf(checked)
            val law = CorridorLaw.lawOnLoneChannels(checked, CorridorLaw.floodplainHalfWidthsKm(checked, lowland), lowland.channelWetness)
            val asDrawn = CorridorLaw.against(law, lowland.floodplain, CORRIDOR_LAW_TOLERANCE)
            val control = CorridorLaw.against(law, SatelliteGround.lowlandOf(checked, terms = squareRootCorridors).floodplain, CORRIDOR_LAW_TOLERANCE)
            println("SATELLITE floodplain law, seed ${checked.config.seed}: $asDrawn; the square root's strength: $control")
            assertTrue(asDrawn.cells >= FEWEST_LONE_CHANNEL_CELLS, "seed ${checked.config.seed}: only ${asDrawn.cells} lone channel cells")
            assertEquals(0, asDrawn.misses, "seed ${checked.config.seed}: $asDrawn")
            assertTrue(control.misses > 0, "seed ${checked.config.seed}: the clause passed the square root's strength")
        }
    }

    /**
     * The riverbank's corridor and the wadi floors follow the same law as the floodplain: their raw
     * shares ([SatelliteGround.riverbankOf], [SatelliteGround.wadiOf]), before their cover, the fans
     * and the drought weigh them, are their own laws' on every lone channel cell under its floor,
     * within [CORRIDOR_LAW_TOLERANCE]. Shown failing on the square root's strength, which is what a
     * fix laid on the floodplain's caller alone would leave the two drawing.
     */
    @Test
    fun `the riverbank and the wadi floors draw their law's share as the floodplain does`() {
        for (checked in listOf(world, lowlandWorld)) {
            val riverbankLaw = CorridorLaw.lawOnLoneChannels(checked, CorridorLaw.riverbankHalfWidthsKm(checked), null)
            val wadiLaw = CorridorLaw.lawOnLoneChannels(checked, CorridorLaw.wadiHalfWidthsKm(checked), null)
            val riverbank = CorridorLaw.against(riverbankLaw, SatelliteGround.riverbankOf(checked), CORRIDOR_LAW_TOLERANCE)
            val wadi = CorridorLaw.against(wadiLaw, SatelliteGround.wadiOf(checked), CORRIDOR_LAW_TOLERANCE)
            val riverbankControl = CorridorLaw.against(riverbankLaw, SatelliteGround.riverbankOf(checked, squareRootCorridors), CORRIDOR_LAW_TOLERANCE)
            val wadiControl = CorridorLaw.against(wadiLaw, SatelliteGround.wadiOf(checked, squareRootCorridors), CORRIDOR_LAW_TOLERANCE)
            println("SATELLITE corridor law, seed ${checked.config.seed}: riverbank $riverbank (square root $riverbankControl); " +
                "wadi floors $wadi (square root $wadiControl)")
            assertTrue(riverbank.cells >= FEWEST_LONE_CHANNEL_CELLS, "seed ${checked.config.seed}: only ${riverbank.cells} lone riverbank cells")
            assertEquals(0, riverbank.misses, "seed ${checked.config.seed}: riverbank $riverbank")
            assertEquals(0, wadi.misses, "seed ${checked.config.seed}: wadi floors $wadi")
            assertTrue(riverbankControl.misses > 0, "seed ${checked.config.seed}: the riverbank clause passed the square root's strength")
            if (wadi.cells > 0) assertTrue(wadiControl.misses > 0, "seed ${checked.config.seed}: the wadi clause passed the square root's strength")
        }
    }

    /**
     * The area law moves no corridor's footprint: the land cells whose raw floodplain is zero are
     * the ones they were before it, by count and by the CRC-32 of the zero mask recorded on that
     * commit ([FLOODPLAIN_ZERO_MASK_DESERT_WORLD], [FLOODPLAIN_ZERO_MASK_LOWLAND_WORLD]) and against
     * the square root's strength drawn now; and on every channel cell whose river is at least as
     * wide as its cell and whose wetness is the largest within the kernel's reach, the raw
     * floodplain is the square root's to the bit. Shown failing on the floor dropped, which takes
     * every corridor off the cells beside a narrow channel.
     */
    @Test
    fun `the area law keeps every corridor's footprint`() {
        val recorded = mapOf(WORLD.seed to FLOODPLAIN_ZERO_MASK_DESERT_WORLD, LOWLAND_WORLD.seed to FLOODPLAIN_ZERO_MASK_LOWLAND_WORLD)
        for (checked in listOf(world, lowlandWorld)) {
            val seed = checked.config.seed
            val frame = com.cartogenesis.worldgen.math.GroundFrame.of(checked.config)
            val law = SatelliteGround.lowlandOf(checked)
            val squareRoot = SatelliteGround.lowlandOf(checked, terms = squareRootCorridors).floodplain
            val dropped = SatelliteGround.lowlandOf(checked, terms = floorDropped).floodplain
            val asDrawn = CorridorLaw.zeroMask(checked, law.floodplain)
            val before = CorridorLaw.zeroMask(checked, squareRoot)
            val control = CorridorLaw.zeroMask(checked, dropped)
            // The wide rivers' channel cells whose wetness no channel within the kernel's reach passes.
            val half = CorridorLaw.floodplainHalfWidthsKm(checked, law)
            val across = checked.width
            val reachRows = kotlin.math.ceil((half.max() + CorridorLaw.cellKm(frame, checked.height / 2)) / frame.cellHeightKm).toInt()
            var wide = 0
            var unlike = 0
            for (cell in half.indices) {
                val row = cell / across
                if (half[cell] <= 0f || half[cell] < CorridorLaw.cellKm(frame, row)) continue
                val reachColumns = kotlin.math.min(kotlin.math.ceil((half.max() + CorridorLaw.cellKm(frame, checked.height / 2)) / frame.eastWestStepKm[row]).toInt(), frame.halfTurnColumns)
                var wettest = true
                loop@ for (rowOffset in -reachRows..reachRows) {
                    val other = row + rowOffset
                    if (other < 0 || other >= checked.height) continue
                    for (columnOffset in -reachColumns..reachColumns) {
                        val channel = other * across + ((cell % across + columnOffset) % across + across) % across
                        if (half[channel] > 0f && law.channelWetness[channel] > law.channelWetness[cell]) { wettest = false; break@loop }
                    }
                }
                if (!wettest) continue
                wide++
                if (law.floodplain[cell].toRawBits() != squareRoot[cell].toRawBits()) unlike++
            }
            println("SATELLITE corridor footprint, seed $seed: ${asDrawn.second} zero land cells, mask CRC ${asDrawn.first} " +
                "(recorded ${recorded[seed]}; the square root's ${before.second}, ${before.first}); the floor dropped ${control.second}, ${control.first}; " +
                "$wide wide wettest channel cells, $unlike unlike the square root's")
            assertEquals(recorded[seed], asDrawn.first to asDrawn.second.toLong(), "seed $seed: the floodplain's footprint moved")
            assertEquals(before, asDrawn, "seed $seed: the floodplain's footprint differs from the square root's")
            assertEquals(0, unlike, "seed $seed: $unlike wide channel cells moved")
            assertTrue(wide > 0, "seed $seed: no wide channel cell to compare")
            assertTrue(control.first != asDrawn.first, "seed $seed: the mask passed the floor dropped")
        }
    }

    /**
     * The wet ground follows the floodplain: on every land cell of both worlds the raw wet share is
     * an independent copy of the drawing's arithmetic on the raw floodplain, the drainage's own
     * saturation and the drought, within [shareTolerance]; and the packed wet byte is a copy of its
     * share of the open ground, from the raw wet, mire, drawn cover and riverbank and the exposure
     * read back from its byte: within a byte step of the copy taken anywhere across the exposure's
     * own half step, since under a near-closed canopy the share divides by a small open share and
     * the exposure's rounding moves it by more than a step. Shown
     * failing on the surface drawn with the square root's strength, whose wet byte is the corridor's
     * before the law.
     */
    @Test
    fun `the wet ground follows the floodplain`() {
        val humidShare = SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN
        val aridShare = SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN
        fun closure(cover: Float): Float {
            val trees = ((cover - SatelliteGround.OPEN_FOREST_COVER) * SatelliteGround.TREES_PER_COVER).coerceIn(0f, 1f)
            val wooded = trees * trees * (3f - 2f * trees)
            return kotlin.math.min(cover * (1f + (SatelliteGround.CLOSURE_PER_COVER - 1f) * wooded), 1f)
        }
        for (checked in listOf(world, lowlandWorld)) {
            val land = checked.sea.isLand
            val lowland = SatelliteGround.lowlandOf(checked)
            val surface = SatelliteGround.of(checked)
            val before = SatelliteGround.of(checked, squareRootCorridors)
            val cover = SatelliteGround.drawnCoverOf(checked)
            val riverbank = SatelliteGround.riverbankOf(checked)
            var rawMisses = 0
            var byteMisses = 0
            var controlMisses = 0
            var cells = 0
            var floodplainWins = 0
            for (cell in land.indices) {
                if (!land[cell]) continue
                cells++
                val drought = ClimateTint.droughtAt(checked, cell)
                val humid = 1f - drought
                val share = humidShare + (aridShare - humidShare) * drought
                val floodplainWet = lowland.floodplain[cell] * (share + (1f - share) * humid)
                if (floodplainWet > lowland.saturation[cell]) floodplainWins++
                val wet = kotlin.math.max(lowland.saturation[cell], floodplainWet)
                if (abs(wet - lowland.wet[cell]) > shareTolerance) rawMisses++
                val bank = riverbank[cell] * RIVERBANK_COVER
                fun openWetBytes(exposure: Float): Double {
                    val canopy = closure(cover[cell]) * (1f - exposure)
                    val shownBefore = kotlin.math.max(canopy, bank)
                    val shown = kotlin.math.max(canopy * (1f - lowland.mire[cell]), bank)
                    val open = 1f - shown
                    val openWet = if (open <= 0f) 0f else ((shownBefore - shown) + (1f - shownBefore) * wet) / open
                    return (openWet.coerceIn(0f, 1f) * 255f).toDouble()
                }
                val exposureByte = byteOf(surface.terrain[cell], 3)
                val copies = listOf(-HALF_A_BYTE, 0f, HALF_A_BYTE).map { openWetBytes((exposureByte + it).coerceIn(0f, 1f)) }
                fun offTheCopy(byte: Int) = byte < copies.min() - WET_BYTE_STEPS || byte > copies.max() + WET_BYTE_STEPS
                if (offTheCopy(surface.lowland[cell] and 0xFF)) byteMisses++
                if (offTheCopy(before.lowland[cell] and 0xFF)) controlMisses++
            }
            println("SATELLITE wet ground, seed ${checked.config.seed}: $cells land cells, the floodplain's wet the larger on $floodplainWins; " +
                "$rawMisses raw shares and $byteMisses bytes off the copy; the square root's strength $controlMisses bytes off")
            assertEquals(0, rawMisses, "seed ${checked.config.seed}: $rawMisses raw wet shares off the copy")
            assertEquals(0, byteMisses, "seed ${checked.config.seed}: $byteMisses wet bytes off the copy")
            assertTrue(controlMisses > 0, "seed ${checked.config.seed}: the clause passed the wet byte drawn before the law")
        }
    }

    /**
     * Rule 13 on the floodplain's corridor at 512 rows: the raw floodplain's layers on both worlds
     * ([CorridorLaw.floodplainLayers]) carry no violation of the detectors the satellite's layers
     * are held to. Their control, the same layers ruled along the rows, is read beside them and
     * printed, as is the floor dropped: both are held at 1,024 rows in the deep tier
     * (`LowlandTextureTest`), where the layer is resolved.
     */
    @Test
    fun `the floodplain's corridor carries none of the grid's geometry`() {
        val failures = ArrayList<String>()
        for (checked in listOf(world, lowlandWorld)) {
            val frame = GridFrame.of(checked.config)
            val seed = checked.config.seed
            for (layer in CorridorLaw.floodplainLayers(checked, SatelliteGround.Terms(), "satellite floodplain corridor, seed $seed,")) {
                val reading = GeometryGuard.read(layer, frame, JUDGE)
                println("SATELLITE census ${reading.layer}: " + HELD.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
                HELD.filter { reading.outcome(it) == Outcome.VIOLATION }.forEach { failures.add("${reading.layer} ${it.label}: ${reading.describe(it)}") }
            }
            val controls = CorridorLaw.floodplainLayersRuledAlongTheRows(checked, RULED_PITCH_CELLS, "control, floodplain corridor ruled along the rows, seed $seed,") +
                CorridorLaw.floodplainLayers(checked, floorDropped, "reported, floodplain corridor with the floor dropped, seed $seed,")
            for (layer in controls) {
                val reading = GeometryGuard.read(layer, frame, JUDGE)
                println("SATELLITE census ${reading.layer}: " + HELD.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    private fun aridByte(surface: SatelliteSurface, cell: Int): Int = (surface.climate[cell] ushr 24) and 0xFF

    /** The largest difference between two colors' channels, in byte steps. */
    private fun channelSteps(first: Int, second: Int): Int = (0..16 step 8).maxOf { shift ->
        abs(((first shr shift) and 0xFF) - ((second shr shift) and 0xFF))
    }

    /**
     * The woodland's share of each floodplain cell of [checked] as [surface] draws it, read from the
     * color's own contributions ([SatelliteGround.sharesOf]): the river woodland's share over the
     * floodplain byte's share times the open ground's, where that product is above zero, with the
     * cell's drought byte.
     */
    private fun drawnWoodlandShares(checked: WorldMap, surface: SatelliteSurface): List<Pair<Int, Float>> {
        val land = checked.sea.isLand
        return land.indices.mapNotNull { cell ->
            if (!land[cell]) return@mapNotNull null
            val shares = SatelliteGround.sharesOf(surface, cell)
            val floodplain = (surface.canopy[cell] and 0xFF) * SatelliteGround.UNIT_PER_BYTE
            val underTheWoodland = floodplain * (1f - shares[SatelliteGround.SHOWN])
            if (underTheWoodland <= 0f) null else aridByte(surface, cell) to shares[SatelliteGround.RIVER_WOODLAND_SHARE] / underTheWoodland
        }
    }

    /**
     * The Plains' figure where the Plains' aridity holds: on every floodplain cell (raw) whose
     * drought is exactly zero, read raw before it is rounded to a byte, the ground drawn with the
     * riparian law is the ground drawn without it ([SatelliteGround.Terms.WITHOUT_RIPARIAN_LAW]) to
     * the bit, and the woodland's share read back from the color's contributions at drought byte
     * zero is [SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN]; where the raw drought is above zero
     * and its byte rounds to zero, within a byte step a channel, since the wet ground there may
     * round either way. Shown failing on the law with its two ends swapped, which moves every
     * humid floodplain.
     */
    @Test
    fun `the riparian law leaves the humid floodplains as they were drawn`() {
        var exactCells = 0
        var controlUnlike = 0
        for (checked in listOf(world, lowlandWorld)) {
            val land = checked.sea.isLand
            val raw = SatelliteGround.lowlandOf(checked).floodplain
            val drought = FloatArray(land.size) { if (land[it]) ClimateTint.droughtAt(checked, it) else 0f }
            val head = SatelliteGround.of(checked, SatelliteGround.Terms.WITHOUT_RIPARIAN_LAW)
            val law = SatelliteGround.of(checked)
            val swapped = SatelliteGround.of(checked, swappedLaw)
            val exact = land.indices.filter { land[it] && raw[it] > 0f && drought[it] == 0f }
            val rounded = land.indices.filter { land[it] && raw[it] > 0f && drought[it] > 0f && aridByte(law, it) == 0 }
            fun unlike(of: SatelliteSurface) =
                exact.count { SatelliteGround.groundColor(of, it) != SatelliteGround.groundColor(head, it) } +
                    rounded.count { channelSteps(SatelliteGround.groundColor(of, it), SatelliteGround.groundColor(head, it)) > 1 }
            val humidShares = drawnWoodlandShares(checked, law).filter { (byte, _) -> byte == 0 }
            val shareOff = humidShares.count { (_, share) -> abs(share - SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN) > shareTolerance }
            val asDrawn = unlike(law)
            val control = unlike(swapped)
            println("SATELLITE riparian law, seed ${checked.config.seed}, humid floodplains: ${exact.size} cells at drought 0, ${rounded.size} at byte 0; " +
                "$asDrawn unlike the floodplain drawn before the law, the swapped law $control; " +
                "${humidShares.size} cells at byte 0 read back, $shareOff off ${SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN}")
            assertEquals(0, asDrawn, "seed ${checked.config.seed}: the law moved $asDrawn humid floodplain cells")
            assertEquals(0, shareOff, "seed ${checked.config.seed}: $shareOff humid floodplain cells drew a share other than the Plains'")
            exactCells += exact.size
            controlUnlike += control
        }
        assertTrue(exactCells >= fewestLawCells, "only $exactCells humid floodplain cells")
        assertTrue(controlUnlike > 0, "the clause passed the law with its ends swapped")
    }

    /**
     * The drawn share never falls as the drought rises and never leaves the law's two ends: over
     * every floodplain cell of both worlds, read from the color's contributions and grouped by the
     * drought byte, each byte's least share is at or above the greatest of the bytes below it, and
     * every share lies between [SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN] and
     * [SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN]. Shown failing on the swapped law.
     */
    @Test
    fun `the drawn woodland share rises with the drought inside the law's ends`() {
        val low = SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN
        val high = SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN
        fun breaches(terms: SatelliteGround.Terms): Triple<Int, Int, Int> {
            val shares = listOf(world, lowlandWorld).flatMap { drawnWoodlandShares(it, SatelliteGround.of(it, terms)) }
            val outside = shares.count { (_, share) -> share < low - shareTolerance || share > high + shareTolerance }
            val byByte = shares.groupBy({ it.first }, { it.second }).toSortedMap()
            var falls = 0
            var greatestBelow = Float.NEGATIVE_INFINITY
            for ((_, group) in byByte) {
                if (group.min() < greatestBelow - shareTolerance) falls++
                greatestBelow = maxOf(greatestBelow, group.max())
            }
            return Triple(shares.size, outside, falls)
        }
        val (cells, outside, falls) = breaches(SatelliteGround.Terms())
        val (_, controlOutside, controlFalls) = breaches(swappedLaw)
        println("SATELLITE riparian law, monotone: $cells floodplain cells, $outside outside %.3f-%.3f, $falls bytes falling; the swapped law $controlOutside outside, $controlFalls falling"
            .format(low, high))
        assertTrue(cells >= fewestLawCells, "only $cells floodplain cells under the woodland")
        assertEquals(0, outside, "$outside floodplain cells drew a share outside the law's ends")
        assertEquals(0, falls, "the drawn share fell with the drought at $falls bytes")
        assertTrue(controlFalls > 0, "the clause passed the law with its ends swapped")
    }

    /**
     * The riparian law moves the floodplains alone: wherever the floodplains' share is zero (read
     * raw, from [SatelliteGround.lowlandOf], before it is rounded to a byte), the ground drawn with
     * the law is the ground drawn without it to the bit, both surfaces made from the world so the
     * wet, the mire, the shown canopy, the straw's open share and the floodplain forest's weight
     * are all worked out again. Shown failing, by its color, on a floodplain byte forced on
     * everywhere.
     */
    @Test
    fun `the riparian law moves only the floodplains`() {
        var moved = 0
        var control = 0
        for (checked in listOf(world, lowlandWorld)) {
            val land = checked.sea.isLand
            val raw = SatelliteGround.lowlandOf(checked).floodplain
            val law = SatelliteGround.of(checked)
            val head = SatelliteGround.of(checked, SatelliteGround.Terms.WITHOUT_RIPARIAN_LAW)
            fun forced(of: SatelliteSurface) = of.withCanopy(IntArray(land.size) { of.canopy[it] or 0xFF })
            fun offTheFloodplain(first: SatelliteSurface, second: SatelliteSurface) = land.indices.count {
                land[it] && raw[it] == 0f && SatelliteGround.groundColor(first, it) != SatelliteGround.groundColor(second, it)
            }
            val onTheFloodplain = land.indices.count {
                land[it] && raw[it] > 0f && SatelliteGround.groundColor(law, it) != SatelliteGround.groundColor(head, it)
            }
            val asDrawn = offTheFloodplain(law, head)
            val forcedControl = offTheFloodplain(forced(law), forced(head))
            println("SATELLITE riparian law, seed ${checked.config.seed}: $onTheFloodplain floodplain cells moved, $asDrawn off the floodplains; the forced control $forcedControl")
            assertEquals(0, asDrawn, "seed ${checked.config.seed}: the law moved $asDrawn cells off the floodplains")
            moved += onTheFloodplain
            control += forcedControl
        }
        assertTrue(moved > 0, "the riparian law moved nothing")
        assertTrue(control > 0, "the clause passed a floodplain byte forced on everywhere")
    }

    /**
     * The floodplain's wet ground follows the law's share: where the raw drought is
     * [aridDrought] or more, the floodplain's share is above zero and the drainage's own wet share
     * is under the floodplain's as drawn without the law (so the wet is the floodplain's on both),
     * the wet with the law less the wet without it is the floodplain times the law's rise times
     * the drought squared, `floodplain (aridShare - share) (1 - humid)^2`, within [wetTolerance].
     * Shown failing on the floodplain drawn without the law, whose difference is zero.
     */
    @Test
    fun `the floodplain's wet ground follows the law's share`() {
        val share = SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN
        val rise = SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN - share
        var cells = 0
        var misses = 0
        var controlMisses = 0
        for (checked in listOf(world, lowlandWorld)) {
            val land = checked.sea.isLand
            val law = SatelliteGround.lowlandOf(checked)
            val head = SatelliteGround.lowlandOf(checked, share, share)
            for (cell in land.indices) {
                if (!land[cell]) continue
                val drought = ClimateTint.droughtAt(checked, cell)
                val floodplain = law.floodplain[cell]
                val humid = 1f - drought
                if (drought < aridDrought || floodplain <= 0f) continue
                if (head.saturation[cell] >= floodplain * (share + (1f - share) * humid)) continue
                cells++
                val predicted = floodplain * rise * (1f - humid) * (1f - humid)
                if (abs(law.wet[cell] - head.wet[cell] - predicted) > wetTolerance) misses++
                if (abs(head.wet[cell] - head.wet[cell] - predicted) > wetTolerance) controlMisses++
            }
        }
        println("SATELLITE riparian law, wet ground: $cells arid floodplain cells, $misses off the law's wet; the floodplain without the law $controlMisses off")
        assertTrue(cells >= fewestLawCells, "only $cells arid floodplain cells")
        assertEquals(0, misses, "$misses arid floodplain cells' wet ground is not the law's")
        assertTrue(controlMisses > 0, "the clause passed the floodplain drawn without the law")
    }

    /**
     * The open boreal ground moves the boreal openings alone: wherever its share is zero (raw),
     * the ground with it is the ground without it to the bit. Shown failing on a zone byte forced
     * to the whole boreal share everywhere, by its color.
     */
    @Test
    fun `the open boreal ground moves only the boreal openings`() {
        val world = lowlandWorld
        val land = world.sea.isLand
        val raw = SatelliteGround.lowlandOf(world).borealOpenShare
        val with = SatelliteGround.of(world, SatelliteGround.Terms(borealOpenGround = true))
        val without = SatelliteGround.of(world, SatelliteGround.Terms(borealOpenGround = false))
        val forced = with.withZone(IntArray(land.size) { SatelliteGround.ZONE_ZERO_BYTE - 127 })
        fun movedOffTheOpenings(first: SatelliteSurface) = land.indices.count {
            land[it] && raw[it] == 0f && SatelliteGround.groundColor(first, it) != SatelliteGround.groundColor(without, it)
        }
        val inTheOpenings = land.indices.count {
            land[it] && raw[it] > 0f && SatelliteGround.groundColor(with, it) != SatelliteGround.groundColor(without, it)
        }
        val boreal = land.indices.count { land[it] && raw[it] > 0f }
        println("SATELLITE open boreal ground: share over $boreal cells, $inTheOpenings moved; ${movedOffTheOpenings(with)} moved off it; " +
            "the forced control ${movedOffTheOpenings(forced)}")
        assertEquals(0, movedOffTheOpenings(with), "the open boreal ground moved ground where its share is zero")
        assertTrue(movedOffTheOpenings(forced) > 0, "the clause passed a zone byte forced to the boreal share everywhere")
        assertTrue(inTheOpenings > 0, "the open boreal ground moved nothing")
    }

    /**
     * The floodplain forest stays in the tropics: outside them (the coldest month under 16 C) the
     * ground is the ground with the zone byte's tropical share taken off, to the bit. Shown failing
     * on the same surface drawn without the forest's own gate, where a dry country's floodplain,
     * its mire narrowed to the woodland's share, would otherwise turn to the varzea's tone.
     */
    @Test
    fun `the floodplain forest stays in the tropics`() {
        val world = lowlandWorld
        val land = world.sea.isLand
        val winter = world.climate.winterTemperature.data
        fun forestOutsideTheTropics(of: SatelliteSurface): Int {
            val untropical = of.withZone(IntArray(land.size) { kotlin.math.min(of.zone[it], SatelliteGround.ZONE_ZERO_BYTE) })
            return land.indices.count {
                land[it] && winter[it] < TROPICAL_GATE_CLOSED_C &&
                    SatelliteGround.groundColor(of, it) != SatelliteGround.groundColor(untropical, it)
            }
        }
        val asDrawn = forestOutsideTheTropics(SatelliteGround.of(world))
        val ungated = forestOutsideTheTropics(SatelliteGround.of(world, SatelliteGround.Terms(floodplainForestTropicalGate = false)))
        println("SATELLITE floodplain forest outside the tropics: $asDrawn cells as drawn, $ungated without its gate")
        assertEquals(0, asDrawn, "the floodplain forest was drawn outside the tropics")
        assertTrue(ungated > 0, "the clause passed the floodplain forest drawn without its tropical gate")
    }

    /**
     * The drawing's copy of Koppen's aridity line ([SatelliteGround.aridityRatioOf]) agrees with the
     * classifier's own verdicts: every desert is under half the line, as the classifier puts it,
     * and every biome the classifier decides above the line is at or over it. Cells within a
     * thousandth of the line are not asked, the halves being read back from rounded fields, nor
     * cells whose July and January lie within [SEASONLESS_C] of each other, where the copy cannot
     * tell which half is the summer from the months kept and the classifier reads its half-years. Shown
     * failing on a copy that leaves out the even year's term.
     */
    @Test
    fun `the drawing's aridity line is the classifier's`() {
        val humidBiomes = setOf(
            Biome.TUNDRA, Biome.TAIGA, Biome.MONSOON_FOREST, Biome.TROPICAL_SEASONAL_FOREST, Biome.TROPICAL_RAINFOREST,
            Biome.MEDITERRANEAN, Biome.SHRUBLAND, Biome.TEMPERATE_FOREST, Biome.TEMPERATE_RAINFOREST
        )
        for (checked in listOf(world, lowlandWorld)) {
            val land = checked.sea.isLand
            // Where July and January are within a degree, which half is the summer cannot be read
            // back from the months the climate keeps: the classifier reads its half-years there.
            val july = checked.climate.julyTemperature.data
            val january = checked.climate.januaryTemperature.data
            fun asked(cell: Int) = land[cell] && kotlin.math.abs(july[cell] - january[cell]) >= SEASONLESS_C
            fun disagreements(evenMm: Float): Int = land.indices.count { cell ->
                if (!asked(cell)) return@count false
                val ratio = SatelliteGround.aridityRatioOf(checked, cell, evenMm)
                when (checked.climate.biome[cell]) {
                    Biome.DESERT -> ratio >= DESERT_SHARE_OF_ARIDITY + LINE_TOLERANCE
                    in humidBiomes -> ratio < 1f - LINE_TOLERANCE
                    else -> false
                }
            }
            val asDrawn = disagreements(SatelliteGround.KOPPEN_EVEN_MM)
            val control = disagreements(0f)
            val deserts = land.indices.count { land[it] && checked.climate.biome[it] == Biome.DESERT }
            val seasonless = land.indices.count { land[it] && !asked(it) }
            land.indices.filter { cell ->
                asked(cell) && SatelliteGround.aridityRatioOf(checked, cell).let { ratio ->
                    when (checked.climate.biome[cell]) {
                        Biome.DESERT -> ratio >= DESERT_SHARE_OF_ARIDITY + LINE_TOLERANCE
                        in humidBiomes -> ratio < 1f - LINE_TOLERANCE
                        else -> false
                    }
                }
            }.take(5).forEach { cell ->
                val climate = checked.climate
                println("SATELLITE aridity line, seed ${checked.config.seed}, cell $cell: ${climate.biome[cell]} ratio %.4f; annual %.1f mm, %.2f C; halves %.4f / %.4f; July %.1f C, January %.1f C"
                    .format(SatelliteGround.aridityRatioOf(checked, cell), climate.precipitationMm.data[cell], climate.temperature.data[cell],
                        climate.julyHalfPrecipitation.data[cell], climate.januaryHalfPrecipitation.data[cell],
                        climate.julyTemperature.data[cell], climate.januaryTemperature.data[cell]))
            }
            println("SATELLITE aridity line, seed ${checked.config.seed}: $asDrawn cells unlike the classifier ($deserts deserts; $seasonless cells within $SEASONLESS_C C between July and January not asked); the control without the even term $control")
            assertEquals(0, asDrawn, "the drawing's aridity line disagrees with the classifier on $asDrawn cells")
            assertTrue(control > 0, "the clause passed a line without its even term")
        }
    }

    /**
     * The owner's floor of readability, shown able to fail: the same surface with every grassland
     * cell's cover forced up to a closed forest's ([SatelliteSurface.withCover]) reads darker than
     * the floor, while the world as drawn reads at or above it. Held on every world of the deep tier
     * by `LowlandTextureTest`.
     */
    @Test
    fun `the grassland floor catches grassland drawn as forest`() {
        val world = lowlandWorld
        val surface = SatelliteGround.of(world)
        val floor = LowlandTexture.GRASSLAND_FLOOR_LUMINANCE
        val drawn = LowlandTexture.grassland(world, surface)
        val luminance = LowlandTexture.luminanceOf(world, surface)
        val grass = LowlandTexture.grasslandMask(world, LowlandTexture.groundSlopeDegrees(world), luminance)
        val forested = surface.withCover(FloatArray(grass.size) { if (grass[it]) SatelliteGround.CLOSED_FOREST_COVER else surface.cover[it] })
        val control = LowlandTexture.grassland(world, forested)
        println("SATELLITE grassland floor: ${drawn.cells} cells read Y %.4f as drawn, %.4f as forest, against %.4f"
            .format(drawn.meanLuminance, control.meanLuminance, floor))
        assertTrue(drawn.cells >= FEWEST_DESERT_CELLS, "only ${drawn.cells} grassland cells")
        assertTrue(drawn.meanLuminance >= floor, "the grassland reads Y %.4f, under the floor %.4f".format(drawn.meanLuminance, floor))
        assertTrue(control.meanLuminance < floor, "the floor passed grassland drawn as closed forest: Y %.4f".format(control.meanLuminance))
    }

    /**
     * [SatelliteGround.groundColor] written out again, independently, as it stood before the
     * seasonal canopy's term: the bare ground, the wet ground and the river woodland on its share
     * of the floodplain (the riparian law's, between its humid and arid ends by the drought byte), the living cover from its open tone (the grass's, or the open boreal
     * ground's) with the tropical floodplain's forest and the straw, and the snow, in the same
     * order and on the same tables. With [floodplains] false it leaves the floodplains out too,
     * its own control.
     */
    private fun referenceGroundColor(surface: SatelliteSurface, cell: Int, floodplains: Boolean = true): Int {
        val composition = surface.composition[cell]
        val climate = surface.climate[cell]
        val terrain = surface.terrain[cell]
        val cover = surface.cover[cell]
        val lowland = surface.lowland[cell]
        val canopy = surface.canopy[cell]
        val zone = surface.zone[cell] and 0xFF
        val tropical = kotlin.math.max(zone - SatelliteGround.ZONE_ZERO_BYTE, 0) * SatelliteGround.UNIT_PER_ZONE_BYTE
        val borealOpen = kotlin.math.max(SatelliteGround.ZONE_ZERO_BYTE - zone, 0) * SatelliteGround.UNIT_PER_ZONE_BYTE
        fun share(word: Int, index: Int) = ((word ushr (index * 8)) and 0xFF) * SatelliteGround.UNIT_PER_BYTE
        val red = share(composition, 0)
        val rock = share(composition, 1)
        val sand = share(composition, 2)
        val salt = share(composition, 3)
        val streak = (((climate and 0xFF) - SatelliteGround.STREAK_ZERO_BYTE) * SatelliteGround.UNIT_PER_STREAK_BYTE)
        val riverbank = share(climate, 1)
        val snow = share(climate, 2)
        val arid = share(climate, 3)
        val stone = share(terrain, 0)
        val wash = share(terrain, 1)
        val blush = share(terrain, 2)
        val exposure = share(terrain, 3)
        val streakedSand = (sand * (1f + SatelliteGround.SAND_STREAK * streak)).coerceIn(0f, 1f)
        val streakLight = 1f + SatelliteGround.STREAK_CONTRAST * streak * arid
        val trees = ((cover - SatelliteGround.OPEN_FOREST_COVER) * SatelliteGround.TREES_PER_COVER).coerceIn(0f, 1f)
        val wooded = trees * trees * (3f - 2f * trees)
        val closure = kotlin.math.min(cover * (1f + (SatelliteGround.CLOSURE_PER_COVER - 1f) * wooded), 1f)
        val mire = share(lowland, 3)
        val shown = kotlin.math.max(closure * (1f - exposure) * (1f - mire), riverbank)
        val barren = arid * (1f - cover)
        val open = 1f - shown
        val tundra = share(lowland, 2)
        val straw = share(lowland, 1) * open
        val wet = share(lowland, 0)
        val floodplain = if (floodplains) share(canopy, 0) else 0f
        val woodlandShare = surface.woodlandShareOfFloodplain +
            (surface.aridWoodlandShareOfFloodplain - surface.woodlandShareOfFloodplain) * arid
        val riverWoodland = floodplain * open * woodlandShare
        val table = SatelliteGround.LINEAR_OF_BYTE
        val steps = SatelliteGround.SRGB_STEP_OF_LINEAR
        fun channel(shift: Int): Int {
            fun of(color: Int) = ((color shr shift) and 0xFF).toFloat()
            fun linear(color: Int) = table[(color shr shift) and 0xFF]
            var soil = of(SatelliteGround.HUMID_SOIL) + (of(SatelliteGround.ARID_SOIL) - of(SatelliteGround.HUMID_SOIL)) * arid
            soil += (of(SatelliteGround.REG) - soil) * barren
            soil += (of(SatelliteGround.TUNDRA_GROUND) - soil) * tundra
            var bare = soil + (of(SatelliteGround.HAMADA) - soil) * stone
            bare += (of(SatelliteGround.SAND) - bare) * streakedSand
            bare += (of(SatelliteGround.BLUSH) - bare) * blush
            bare += (of(SatelliteGround.IRON_RED) - bare) * red
            bare += (of(SatelliteGround.WASH) - bare) * wash
            bare += (of(SatelliteGround.ROCK) - bare) * rock
            bare += (of(SatelliteGround.SALT) - bare) * salt
            bare *= streakLight
            val clampedBare = bare.coerceIn(0f, 255f)
            val below = kotlin.math.min(kotlin.math.floor(clampedBare).toInt(), 254)
            var ground = table[below] + (table[below + 1] - table[below]) * (clampedBare - below)
            ground += (linear(SatelliteGround.WET_GROUND) - ground) * wet
            ground += (linear(SatelliteGround.RIVER_WOODLAND) - ground) * riverWoodland
            val openTone = linear(SatelliteGround.GREEN_COVER) +
                (linear(SatelliteGround.BOREAL_OPEN_GROUND) - linear(SatelliteGround.GREEN_COVER)) * borealOpen
            var living = openTone + (linear(SatelliteGround.CLOSED_CANOPY) - openTone) * shown
            living += (linear(SatelliteGround.FLOODPLAIN_FOREST) - living) * ((floodplain - kotlin.math.min(floodplain, mire)) * tropical)
            living += (linear(SatelliteGround.STRAW) - living) * straw
            ground += (living - ground) * shown
            val clamped = ground.coerceIn(table[0], table[255])
            var low = 0
            while (low < 254 && table[low + 1] <= clamped) low++
            var drawn = low.toFloat() + (clamped - table[low]) * steps[low]
            drawn += (of(SatelliteGround.SNOW) - drawn) * snow
            return kotlin.math.floor(drawn).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    /**
     * The lowlands' census controls. A field ruled along the rows and one ruled along a diagonal,
     * laid where the wet ground is and read as the wet ground's layer is, must each be caught, or
     * the wet ground's passing says nothing. The drainage proxy before it is spread on the ground
     * is reported beside them: thresholded raw it follows the routing's bearings.
     */
    @Test
    fun `the lowland census catches ruled fields`() {
        val world = lowlandWorld
        val frame = GridFrame.of(world.config)
        val land = world.sea.isLand
        val across = world.width
        fun ruled(position: (Int, Int) -> Double) = FloatArray(land.size) {
            if (!land[it]) 0f else (0.5 + 0.5 * kotlin.math.sin(2.0 * Math.PI * position(it % across, it / across) / RULED_PITCH_CELLS)).toFloat()
        }
        val controls = listOf(
            "ruled along the rows" to ruled { _, row -> row.toDouble() },
            "ruled along a diagonal" to ruled { column, row -> (column + row) / kotlin.math.sqrt(2.0) }
        )
        for ((name, field) in controls) {
            val reading = GeometryGuard.read(Layer("control $name", Contours.ofField(field, 0.5f, frame, land), smoothField = true), frame, JUDGE)
            println("SATELLITE control, $name: " + HELD.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
            assertTrue(HELD.any { reading.outcome(it) == Outcome.VIOLATION }, "the census passed a field $name: " +
                HELD.joinToString("; ") { "${it.name} ${reading.describe(it)}" })
        }
        val lowland = SatelliteGround.lowlandOf(world)
        val middle = (SatelliteGround.SATURATION_START_LOG + SatelliteGround.SATURATION_FULL_LOG) / 2f
        val raw = GeometryGuard.read(Layer("the drainage proxy unspread", Contours.ofField(lowland.drainageIndex, middle, frame, land), smoothField = true), frame, JUDGE)
        println("SATELLITE control, the drainage proxy unspread: " + HELD.joinToString("; ") { "${it.name} ${raw.outcome(it)} (${raw.describe(it)})" })
        // The floodplains' control: the channels' wetness before it is laid across the valley floors.
        val channels = GeometryGuard.read(Layer("the channels' wetness unspread", Contours.ofField(lowland.channelWetness, 0.5f, frame, land), smoothField = true), frame, JUDGE)
        println("SATELLITE control, the channels' wetness unspread: " + HELD.joinToString("; ") { "${it.name} ${channels.outcome(it)} (${channels.describe(it)})" })
    }

    /**
     * Rule 13 on every layer the style adds, at 512 rows. The riparian law's color layers are read
     * here on both worlds; their control, the law on a drought stepped along the rows, reads too
     * small to judge at 512 and is shown caught at 1,024 rows in the deep tier (`LowlandTextureTest`).
     */
    @Test
    fun `the satellite's layers carry none of the grid's geometry`() {
        val desertFrame = GridFrame.of(world.config)
        val readings = layersOf(world, SatelliteGround.of(world)) + lowlandLayersOf(lowlandWorld, SatelliteGround.of(lowlandWorld)) +
            (SatelliteLayers.scarpColorLayers(world, SatelliteGround.of(world), "satellite scarp woodland's color, seed ${WORLD.seed},") +
                SatelliteLayers.riparianLawLayers(world, SatelliteGround.of(world), "satellite riparian law's color, seed ${WORLD.seed},"))
                .map { GeometryGuard.read(it, desertFrame, JUDGE) }
        val failures = ArrayList<String>()
        readings.forEach { reading ->
            println("SATELLITE census ${reading.layer}: " + HELD.joinToString("; ") { "${it.name} ${reading.outcome(it)}" })
            HELD.filter { reading.outcome(it) == Outcome.VIOLATION }.forEach {
                failures.add("${reading.layer} ${it.label}: ${reading.describe(it)}")
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
        val streaks = readings.first { it.layer == "satellite streaks" }
        assertTrue(
            streaks.outcome(Detector.ALIGNED_SIDE) != Outcome.INSUFFICIENT,
            "the streaks are too few to measure: ${streaks.describe(Detector.ALIGNED_SIDE)}"
        )
    }

    /**
     * The streaks' bearing, which the census's own isotropy test cannot read on one world's
     * deserts (it asks for 456 blocks of chords and a desert's streaks fill fewer than a hundred).
     *
     * Read as how fast the streak field changes along a bearing. A streak is long along the wind
     * and narrow across it, so the field changes more slowly along the wind than across it; and
     * for each of the grid's four bearings, wherever the wind lies off that bearing, it changes
     * more slowly along the wind than along the grid. A style that laid its streaks along a row or
     * a diagonal would change slowest along that bearing instead, wherever the wind is not there.
     */
    @Test
    fun `the streaks follow the wind and not the grid`() {
        val reading = streakGrain(world, SatelliteGround.of(world))
        println("SATELLITE streak grain: $reading")
        assertTrue(reading.cells >= FEWEST_DESERT_CELLS, "only ${reading.cells} dry cells to measure")
        assertTrue(reading.alongOverAcross < 1.0, "the streaks have no grain along the wind: $reading")
        assertTrue(reading.worstGridRatio < 1.0, "the streaks lie along a grid bearing rather than the wind: $reading")
    }

    /**
     * The controls: the same style with its streaks laid along the rows — the world's wind left as
     * it is and the streaks traced along an east-west one — which the clause above must catch, or
     * its passing says nothing; and streaks traced along a uniform wind at a bearing off the
     * grid's, which it must pass.
     */
    @Test
    fun `the streak census catches streaks laid along the rows`() {
        val eastWest = FloatField(world.width, world.height)
        eastWest.data.fill(1f)
        val alongTheRows = world.copy(
            climate = world.climate.copy(windEastwardMps = eastWest, windSouthwardMps = FloatField(world.width, world.height))
        )
        val rows = streakGrain(world, SatelliteGround.of(alongTheRows))
        println("SATELLITE control, streaks along the rows: $rows")
        assertTrue(rows.worstGridRatio >= 1.0, "row-aligned streaks passed: $rows")

        val east = FloatField(world.width, world.height)
        val south = FloatField(world.width, world.height)
        east.data.fill(kotlin.math.cos(Math.toRadians(OFF_GRID_WIND_DEGREES)).toFloat())
        south.data.fill(kotlin.math.sin(Math.toRadians(OFF_GRID_WIND_DEGREES)).toFloat())
        val turned = world.copy(climate = world.climate.copy(windEastwardMps = east, windSouthwardMps = south))
        val offGrid = streakGrain(turned, SatelliteGround.of(turned))
        println("SATELLITE control, a wind at $OFF_GRID_WIND_DEGREES deg: $offGrid")
        assertTrue(offGrid.alongOverAcross < 1.0 && offGrid.worstGridRatio < 1.0, "streaks along an off-grid wind failed: $offGrid")
    }

    private class StreakGrain(
        val cells: Int,
        val alongOverAcross: Double,
        /** Change along the wind over change along each grid bearing, east-west first. */
        val gridRatios: DoubleArray
    ) {
        val worstGridRatio: Double get() = gridRatios.max()
        override fun toString(): String =
            "%d dry cells, change along the wind over across it %.3f, over along the grid's bearings %s"
                .format(cells, alongOverAcross, GRID_BEARINGS.indices.joinToString(" ") {
                    "%.0f deg %.3f".format(GRID_BEARINGS[it], gridRatios[it])
                })
    }

    /**
     * The mean square of the streak field's change, a cell's width either way, along the wind of
     * [world], across it, and along each grid bearing, over the dry land; each grid bearing is
     * asked only where the wind lies at least [GRID_CLEAR_DEGREES] off it, where the two are
     * different directions.
     */
    private fun streakGrain(world: WorldMap, surface: SatelliteSurface): StreakGrain {
        val across = world.width
        val rowScale = world.config.cellHeightInCellWidths
        val streak = FloatField(across, world.height)
        for (cell in streak.data.indices) {
            streak.data[cell] = ((surface.climate[cell] and 0xFF) - SatelliteGround.STREAK_ZERO_BYTE).toFloat()
        }
        fun change(column: Int, row: Int, bearingDegrees: Double): Double {
            val east = kotlin.math.cos(Math.toRadians(bearingDegrees))
            val south = kotlin.math.sin(Math.toRadians(bearingDegrees)) / rowScale
            val ahead = bilinear(streak, column + east, row + south)
            val behind = bilinear(streak, column - east, row - south)
            return (ahead - behind) / 2.0
        }
        var along = 0.0
        var acrossTheWind = 0.0
        val alongWhereClear = DoubleArray(GRID_BEARINGS.size)
        val alongGrid = DoubleArray(GRID_BEARINGS.size)
        var cells = 0
        val land = world.sea.isLand
        for (cell in land.indices) {
            val row = cell / across
            if (!land[cell] || row < 2 || row > world.height - 3) continue
            if (byteOf(surface.climate[cell], 3) <= DESERT_DROUGHT) continue
            val column = cell % across
            val wind = Math.toDegrees(atan2(
                world.climate.windSouthwardMps.data[cell].toDouble(), world.climate.windEastwardMps.data[cell].toDouble()
            ))
            val alongHere = change(column, row, wind)
            along += alongHere * alongHere
            val acrossHere = change(column, row, wind + 90.0)
            acrossTheWind += acrossHere * acrossHere
            cells++
            GRID_BEARINGS.forEachIndexed { index, bearing ->
                if (axialDifference(wind, bearing) >= GRID_CLEAR_DEGREES) {
                    val gridHere = change(column, row, bearing)
                    alongWhereClear[index] += alongHere * alongHere
                    alongGrid[index] += gridHere * gridHere
                }
            }
        }
        return StreakGrain(
            cells,
            along / acrossTheWind.coerceAtLeast(1e-9),
            DoubleArray(GRID_BEARINGS.size) { alongWhereClear[it] / alongGrid[it].coerceAtLeast(1e-9) }
        )
    }

    private fun bilinear(field: FloatField, x: Double, y: Double): Double {
        val left = kotlin.math.floor(x).toInt()
        val top = kotlin.math.floor(y).toInt()
        val across = x - left
        val down = y - top
        val upper = field.sample(left, top) + (field.sample(left + 1, top) - field.sample(left, top)) * across
        val lower = field.sample(left, top + 1) + (field.sample(left + 1, top + 1) - field.sample(left, top + 1)) * across
        return upper + (lower - upper) * down
    }

    /** The smaller angle between two bearings taken as axes, 0 to 90 degrees. */
    private fun axialDifference(first: Double, second: Double): Double {
        val difference = ((abs(first - second) % 180.0) + 180.0) % 180.0
        return minOf(difference, 180.0 - difference)
    }


    /**
     * The layers the satellite style adds, as the census reads them: the level sets of its four
     * bare surfaces and of the rivers' green, each a smooth field's, and the streaks' level lines
     * over all the dry ground, which is wider than the sand they are drawn on and so the stricter.
     */
    private fun layersOf(world: WorldMap, surface: SatelliteSurface): List<LayerReading> {
        val frame = GridFrame.of(world.config)
        val land = world.sea.isLand
        fun share(packed: IntArray, index: Int) = FloatArray(land.size) { if (land[it]) byteOf(packed[it], index) else 0f }
        fun level(name: String, field: FloatArray, at: Float) =
            Layer(name, Contours.ofField(field, at, frame, land), smoothField = true)
        val sand = share(surface.composition, 2)
        val dry = BooleanArray(land.size) { land[it] && byteOf(surface.climate[it], 3) > DESERT_DROUGHT }
        val streak = FloatArray(land.size) {
            (((surface.climate[it] and 0xFF) - SatelliteGround.STREAK_ZERO_BYTE) * SatelliteGround.UNIT_PER_STREAK_BYTE)
        }
        val layers = listOf(
            level("satellite iron red", share(surface.composition, 0), 0.25f),
            level("satellite rock", share(surface.composition, 1), 0.5f),
            level("satellite sand", sand, 0.5f),
            level("satellite salt", share(surface.composition, 3), 0.5f),
            level("satellite riverbank green", share(surface.climate, 1), 0.2f),
            level("satellite stone", share(surface.terrain, 0), 0.35f),
            level("satellite wash", share(surface.terrain, 1), 0.2f),
            level("satellite blush", share(surface.terrain, 2), 0.35f),
            level("satellite rock through the cover", share(surface.terrain, 3), 0.5f),
            Layer("satellite streaks", MapLayers.levelLines(streak, floatArrayOf(-STREAK_LEVEL, STREAK_LEVEL), frame, dry))
        )
        return layers.map { GeometryGuard.read(it, frame, JUDGE) }
    }

    /**
     * The layers the lowlands add: the wet ground's level sets at three levels, the straw's and
     * the tundra's, the floodplains' and the seasonal canopy's, and the color each one makes, as
     * the ground's light with it over the light without it, traced at a tenth. The straw's, the
     * tundra's and the seasonal canopy's follow the latitude for a real reason, the dry season's
     * belts, the warmest month's isotherm and the tropics' coldest month, and are held to the
     * zonal control's ratios; the wet ground's and the floodplains' are not.
     */
    private fun lowlandLayersOf(world: WorldMap, surface: SatelliteSurface): List<LayerReading> {
        val frame = GridFrame.of(world.config)
        val land = world.sea.isLand
        fun share(index: Int) = FloatArray(land.size) { if (land[it]) byteOf(surface.lowland[it], index) else 0f }
        fun canopyShare(index: Int) = FloatArray(land.size) { if (land[it]) byteOf(surface.canopy[it], index) else 0f }
        fun without(index: Int): SatelliteSurface {
            val mask = (0xFF shl (index * 8)).inv()
            return surface.withLowland(IntArray(land.size) { surface.lowland[it] and mask })
        }
        fun withoutCanopy(index: Int): SatelliteSurface {
            val mask = (0xFF shl (index * 8)).inv()
            return surface.withCanopy(IntArray(land.size) { surface.canopy[it] and mask })
        }
        fun change(index: Int, bare: SatelliteSurface = without(index)): FloatArray {
            return FloatArray(land.size) {
                if (!land[it]) 0f else {
                    val with = LowlandTexture.luminanceOfColor(SatelliteGround.groundColor(surface, it))
                    val withoutIt = LowlandTexture.luminanceOfColor(SatelliteGround.groundColor(bare, it))
                    (kotlin.math.abs(with / withoutIt.coerceAtLeast(1e-6) - 1.0)).toFloat()
                }
            }
        }
        // The wet ground's own share of each cell, before the canopy decides how much of it shows.
        val lowland = SatelliteGround.lowlandOf(world)
        val wet = lowland.wet
        val layers = WET_LEVELS.map { level ->
            Layer("satellite wet ground at $level", Contours.ofField(wet, level, frame, land), smoothField = true)
        } + listOf(
            Layer("satellite straw", Contours.ofField(share(1), 0.5f, frame, land), smoothField = true, followsLatitude = true),
            Layer("satellite tundra ground", Contours.ofField(share(2), 0.5f, frame, land), smoothField = true, followsLatitude = true),
            Layer("satellite wet ground's color", Contours.ofField(change(0), COLOR_CHANGE_SHARE, frame, land), smoothField = true),
            Layer("satellite straw's color", Contours.ofField(change(1), COLOR_CHANGE_SHARE, frame, land), smoothField = true, followsLatitude = true),
            Layer("satellite tundra ground's color", Contours.ofField(change(2), COLOR_CHANGE_SHARE, frame, land), smoothField = true, followsLatitude = true),
            Layer("satellite mire's color", Contours.ofField(change(3), COLOR_CHANGE_SHARE, frame, land), smoothField = true),
            Layer("satellite floodplains", Contours.ofField(canopyShare(0), 0.5f, frame, land), smoothField = true),
            Layer("satellite seasonal canopy", Contours.ofField(canopyShare(1), 0.5f, frame, land), smoothField = true, followsLatitude = true),
            Layer("satellite river woodland's and floodplain forest's color", Contours.ofField(change(0, withoutCanopy(0)), COLOR_CHANGE_SHARE, frame, land), smoothField = true),
            Layer("satellite seasonal canopy's color", Contours.ofField(change(1, withoutCanopy(1)), COLOR_CHANGE_SHARE, frame, land), smoothField = true, followsLatitude = true),
            Layer("satellite open boreal ground", Contours.ofField(lowland.borealOpenShare, 0.5f, frame, land), smoothField = true, followsLatitude = true),
            Layer("satellite open boreal ground's color", Contours.ofField(SatelliteLayers.colorChange(world, SatelliteGround.of(world, SatelliteGround.Terms(borealOpenGround = true)), SatelliteGround.Terms(borealOpenGround = false), signed = false), COLOR_CHANGE_SHARE, frame, land),
                smoothField = true, followsLatitude = true),
            Layer("satellite woodland share's color", Contours.ofField(SatelliteLayers.colorChange(world, surface, SatelliteGround.Terms(woodlandShareOfFloodplain = 1f), signed = false), COLOR_CHANGE_SHARE, frame, land),
                smoothField = true)
        ) + SatelliteLayers.scarpColorLayers(world, surface, "satellite scarp woodland's color") +
            SatelliteLayers.riparianLawLayers(world, surface, "satellite riparian law's color, seed ${world.config.seed},")
        return layers.map { GeometryGuard.read(it, frame, JUDGE) }
    }
}
