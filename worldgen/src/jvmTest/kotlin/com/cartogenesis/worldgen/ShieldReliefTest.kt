package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.CratonReliefSeam
import com.cartogenesis.worldgen.pipeline.CrustMap
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.TectonicHistory
import com.cartogenesis.worldgen.pipeline.TerrainStage
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.test.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue

/**
 * The continents' shields stand as flat as Earth's (docs/DESIGN_LEDGER.md, TH1-3), and their relief
 * lies in the wavebands Earth's does (CP2).
 *
 * **The interiors.** A craton interior is wholly continental crust (a share of [WHOLLY_CONTINENTAL]
 * or more) farther than [INTERIOR_KM] from the crust's edge, admitted by its state and not by the
 * crust's labels: the old belts', thermal and present belts' terms it floats by together under
 * [INTERIOR_TERMS_METRES] ([CratonInteriorTerms]). A rift gone cold and an orogen worn down are a
 * shield's ground, as Earth's boxes hold the Trans-Hudson and the Amazon's Paleozoic rift basin.
 * **Earth's boxes are admitted otherwise, and the asymmetry stays**: by elevation, distance from the
 * 2,000 m isobath and box alone (`ShieldBands.earthGround`), since ETOPO5 cannot be parted into
 * thermal, root and belt terms. So Earth's superswell (Kalahari-Congo's windows carry Earth's
 * loudest long band), its old roots and whatever heat its shields keep stay in, where the model's
 * are taken out: the comparison leans toward reading Earth rougher than the model at the long
 * wavelengths. A second difference leans the same way: the worlds are read at their plate stage,
 * Earth at its finished surface.
 *
 * **The whole spectrum**, TH1-1c's instrument: each continent's spread over its whole interior about
 * its own mean, submerged ground included; the standard four's continents' median against a bar
 * read off Earth's six continents through the same statistic (see [wholeSpectrumBarMetres]).
 *
 * **By band**, [ShieldBands]' instrument: windows of Earth's nine boxes' ground extents and of a
 * square of the craton's flexural wavelength (`PlateStage.cratonFlexuralWavelengthKm`, 1,046 km),
 * placed by one rule on Earth's boxes and in the worlds' interiors, at least
 * [ShieldBands.HOLE_FLOOR] of each window admitted, each size placed alone; each window parted by
 * disc means masked to its own admitted cells into the held band, between the texture's corner and
 * the wavelength, and the long band beyond it, each about its own mean. The held band is held
 * continent by continent, as it was: each continent's windows pooled by size and mixed under Earth's
 * admitted areas, the median inside Earth's continents' range. The long band is read size for size
 * against Earth's windows of the same extent, the truncation the same on both sides, and **printed,
 * not asserted**: see the long band's case for why.
 *
 * The base relief carried its regional floor's continent-wide tilt inside every craton until CP2;
 * the controls below are that craton and that floor, each alone, read and printed.
 *
 * On 455d43f1 the cratons carried 550 m of relief and every world's continents read 490 m or more.
 */
class ShieldReliefTest {

    /**
     * The standard four's continents' median spread inside the central [CENTRAL_SHARE] of the
     * median Earth's six continents give, drawn as many at a time as the standard four hold. The
     * readings at 25 and 100 m of the interiors' terms are printed beside it.
     */
    @Test
    fun `the shields are as flat as Earth's continents' shields`() {
        val reading = standardReading(INTERIOR_TERMS_METRES)
        val median = ShieldBands.median(reading.wholeSpectrum)
        val (least, most) = wholeSpectrumBarMetres(reading.wholeSpectrum.size)
        val distribution = ShieldBands.medianOfDraws(EARTH_CONTINENT_SPREADS_METRES, reading.wholeSpectrum.size)
        println(
            "SHIELDS the standard four's %d continents: median spread %.0f m (Earth's median of %d continents, its central %.0f%%: %.0f to %.0f m); the tail at or beyond it %.4f; continents %s"
                .format(Locale.ROOT, reading.wholeSpectrum.size, median, reading.wholeSpectrum.size, 100 * CENTRAL_SHARE, least, most,
                    ShieldBands.tailProbability(distribution, median), reading.wholeSpectrum.sorted().joinToString(", ") { "%.0f".format(Locale.ROOT, it) })
        )
        for (bar in OTHER_TERMS_METRES) {
            val other = standardReading(bar).wholeSpectrum
            println("SHIELDS with the interiors' terms under %.0f m: %d continents, median spread %.0f m".format(Locale.ROOT, bar, other.size, ShieldBands.median(other)))
        }
        assertTrue("the continents' shields spread $median m at the median", median in least..most)
    }

    /**
     * The held band, the relief between the texture's corner and the craton's flexural wavelength,
     * as loud as Earth's shields' in it: the standard four's continents, each its windows pooled under
     * Earth's mixture of sizes, at the median inside Earth's continents' range. The square of the
     * wavelength has no Earth box's weight and stays out of the mixture; every size's held figure is
     * printed beside it.
     */
    @Test
    fun `the craton's held band is as loud as Earth's shields'`() {
        val reading = standardReading(INTERIOR_TERMS_METRES)
        val held = reading.heldByContinent
        assertTrue("no continent of the standard four holds a window of Earth's boxes' sizes", held.isNotEmpty())
        val median = ShieldBands.median(held)
        println(
            "SHIELDS BY BAND the standard four's %d continents with windows: the held band's median %.0f m (Earth's continents %.0f to %.0f m); %d continents outside"
                .format(Locale.ROOT, held.size, median, EARTH_HELD_LEAST_METRES, EARTH_HELD_MOST_METRES, held.count { it !in EARTH_HELD_LEAST_METRES..EARTH_HELD_MOST_METRES })
        )
        printBySize("the standard four, held", reading.stage, 1.0, held = true)
        assertTrue("the craton interiors' held band spreads $median m at the median", median in EARTH_HELD_LEAST_METRES..EARTH_HELD_MOST_METRES)
    }

    /**
     * The long band, the relief broader than the craton's flexural wavelength, read size for size:
     * at each size both sides hold three windows or more of, the standard four's windows pooled
     * against Earth's pooled figure plus or minus Earth's spread between its windows of that size.
     * Where a window cannot hold one whole disc of the wavelength its long figure is the trend at the
     * wavelength, printed so, and compared only with Earth's windows of the same extent.
     *
     * **Printed, not asserted.** The bar is descriptive: the pooled figure is a root-mean-square
     * amplitude and the spread between windows describes where Earth's windows lie, a population of
     * three to eleven spatially dependent windows dominated by two shields (Kalahari-Congo's and the
     * Canadian Shield's); neither calibrates the pooled figure's uncertainty. And it would be armed
     * only if it failed on the world before CP2, which it does not: before CP2 every size compared
     * lies inside Earth's, while CP2's worlds read about half Earth's long band and fall under it at
     * Yilgarn-Pilbara's size and, on CA1's worlds, the West African craton's. Both differences of the comparison (the
     * admission and the two surfaces, see the class) lean toward Earth reading rougher, so whether
     * CP2's long band is too quiet is not decided here (docs/DESIGN_LEDGER.md and docs/TODO.md, CP2).
     * Earth's two largest sizes have no window on Earth: each box misses a window of its own extent
     * by a row or a column under strict containment (the Canadian Shield's spans 45 rows of cells
     * and its window 46, Kalahari-Congo's 42 columns and its window 43), so those two sizes are
     * printed for the worlds alone. The readings at 25 and 100 m, at floors of 0.7 and 0.9, at the
     * other scales and at the finished ground are printed beside.
     *
     * What it asserts is that the instrument reads something: some size holds three windows or more
     * on each side.
     */
    @Test
    fun `the craton's long band is read size for size against Earth's shields'`() {
        val reading = standardReading(INTERIOR_TERMS_METRES)
        val judged = printBySize("the standard four", reading.stage, 1.0, held = false)
        for (scale in OTHER_SCALES) printBySize("the standard four", reading.stage, scale, held = false)
        printBySize("the standard four's finished ground", reading.finished, 1.0, held = false)
        for (bar in OTHER_TERMS_METRES) printBySize("the standard four, terms under %.0f m".format(Locale.ROOT, bar), standardReading(bar).stage, 1.0, held = false)
        for (holeFloor in OTHER_HOLE_FLOORS) {
            printBySize("the standard four, hole floor %.2f".format(Locale.ROOT, holeFloor), standardReading(INTERIOR_TERMS_METRES, holeFloor).stage, 1.0, held = false)
        }
        assertTrue("no size holds three windows on each side", judged > 0)
    }

    /**
     * The control: the craton as it was drawn before CP2 ([CratonReliefSeam]), its shape at one
     * deviation over every wavelength, with the floor off as it is now. Read and printed by every
     * clause; nothing in hand fails on it.
     */
    @Test
    fun `the craton's one figure alone, read`() {
        controlReading("the one figure alone") { config -> PlateStage.generate(config, TerrainStage.generate(config), CratonReliefSeam()) to config }
    }

    /**
     * The other control: the base relief's regional floor (`TerrainConfig.regionalReliefShare` at
     * [CratonReliefSeam.HEAD_REGIONAL_RELIEF_SHARE]) with the craton parted as it is now, read and
     * printed by every clause.
     */
    @Test
    fun `the regional floor alone, read`() {
        controlReading("the floor alone") { config ->
            val floored = config.copy(terrain = config.terrain.copy(regionalReliefShare = CratonReliefSeam.HEAD_REGIONAL_RELIEF_SHARE))
            PlateStage.generate(floored, TerrainStage.generate(floored)) to floored
        }
    }

    /**
     * The whole spectrum's control: the craton and the regional floor as they were drawn before CP2
     * ([CratonReliefSeam]'s one figure, `TerrainConfig.regionalReliefShare` at
     * [CratonReliefSeam.HEAD_REGIONAL_RELIEF_SHARE]), the plate stage of the same history before CP2.
     * Its continents' median spread lies outside the bar the clause holds the standard four to.
     */
    @Test
    fun `the whole spectrum's clause fails on the craton and floor before CP2`() {
        val reading = controlReading("the craton and floor before CP2") { config ->
            val floored = config.copy(terrain = config.terrain.copy(regionalReliefShare = CratonReliefSeam.HEAD_REGIONAL_RELIEF_SHARE))
            PlateStage.generate(floored, TerrainStage.generate(floored), CratonReliefSeam()) to floored
        }
        val median = ShieldBands.median(reading.wholeSpectrum)
        val (least, most) = wholeSpectrumBarMetres(reading.wholeSpectrum.size)
        assertTrue("the craton and floor before CP2 spread $median m at the median, inside $least to $most m", median !in least..most)
    }

    /**
     * Earth's windows re-read and held to the figures recorded below, on demand: with
     * [ETOPO5_ENVIRONMENT] naming ETOPO5 averaged onto 512 rows (1,024 by 512 little-endian floats,
     * meters, row-major from the north, the first column half a cell east of 0 degrees), the hole
     * floor and every size's window count and figures at each scale. JUnit's assumption skips it
     * otherwise, since the file is not in the repository.
     */
    @Test
    fun `Earth's windows read as the figures recorded`() {
        val path = System.getenv(ETOPO5_ENVIRONMENT)
        assumeTrue("Earth's windows are re-read with $ETOPO5_ENVIRONMENT naming the ETOPO5 grid", path != null)
        val config = WorldGenConfig.forRows(1, SharedWorlds.DETAIL_ROWS)
        val raw = ByteBuffer.wrap(File(path!!).readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        assertEquals("the ETOPO5 grid's size", config.width * config.height, raw.remaining())
        val elevation = DoubleArray(raw.remaining()) { raw.get(it).toDouble() }
        val ground = ShieldBands.earthGround(config, elevation)
        val wavelengthKm = PlateStage.cratonFlexuralWavelengthKm(config)
        val sizes = ShieldBands.windowSizes(GroundFrame.of(config).radiusKm, wavelengthKm)
        val holdingDisc = ShieldBands.EARTH_BOXES.indices.filter { box -> sizes.first { it.box === ShieldBands.EARTH_BOXES[box] }.shorterSideKm >= wavelengthKm }
        val leastShare = holdingDisc.minOf { box ->
            ground.boxOf.indices.count { ground.boxOf[it] == box && ground.admitted[it] }.toDouble() / ground.boxOf.count { it == box }
        }
        assertEquals("the hole floor", ShieldBands.HOLE_FLOOR, floor(leastShare * 100.0) / 100.0, 0.0)
        val placements = ShieldBands.placeWindows(config, ground.admitted, ground.boxOf, ShieldBands.EARTH_BOXES.indices.toSet(), sizes)
        val readings = ShieldBands.readWindows(config, elevation, placements, wavelengthKm, SCALES)
        for (scale in SCALES) {
            val figures = ShieldBands.figuresBySize(readings, scale)
            for (size in sizes) {
                val recorded = EARTH_BY_SIZE.getValue(scale)[size.name]
                val read = figures[size.name]
                println("SHIELDS EARTH at %.1f the wavelength, %s: %s".format(Locale.ROOT, scale, size.name, read?.let { describe(it, held = false) } ?: "no window"))
                if (recorded == null) {
                    assertTrue("Earth holds a window of ${size.name}'s size, none recorded", read == null)
                    continue
                }
                assertTrue("Earth holds no window of ${size.name}'s size", read != null)
                assertEquals("${size.name}'s windows", recorded.windows, read!!.windows)
                assertEquals("${size.name}'s windows holding the disc at $scale", recorded.holdingDisc, read.holdingDisc)
                for ((label, pair) in listOf("held" to (recorded.held to read.pooled.held), "held between" to (recorded.heldBetween to read.heldBetween),
                    "long" to (recorded.long to read.pooled.long), "long between" to (recorded.longBetween to read.longBetween))) {
                    assertEquals("${size.name}'s $label at $scale", pair.first, pair.second, RECORDED_ROUNDING_METRES)
                }
            }
        }
    }

    /** The standard four drawn by [plates] (a stage and the settings it was drawn with), read at the clauses' settings and printed. */
    private fun controlReading(label: String, plates: (WorldGenConfig) -> Pair<PlateResult, WorldGenConfig>): Reading {
        val worlds = SharedWorlds.STANDARD_SEEDS.map { seed ->
            val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)
            val (stage, drawnWith) = plates(config)
            worldOf(drawnWith, stage, null, "$label seed $seed")
        }
        val reading = readingOf(worlds, INTERIOR_TERMS_METRES, ShieldBands.HOLE_FLOOR)
        assertTrue("$label's interiors hold no continent", reading.wholeSpectrum.isNotEmpty())
        val median = ShieldBands.median(reading.wholeSpectrum)
        val held = reading.heldByContinent.takeIf { it.isNotEmpty() }?.let { ShieldBands.median(it) } ?: Double.NaN
        assertTrue("$label reads a whole spectrum of $median m and a held band of $held m", median.isFinite() && held.isFinite())
        val (least, most) = wholeSpectrumBarMetres(reading.wholeSpectrum.size)
        println("SHIELDS %s: the whole spectrum's median %.0f m (Earth's %.0f to %.0f m), the held band's median %.0f m over %d continents (Earth's %.0f to %.0f m)"
            .format(Locale.ROOT, label, median, least, most, held, reading.heldByContinent.size, EARTH_HELD_LEAST_METRES, EARTH_HELD_MOST_METRES))
        printBySize(label, reading.stage, 1.0, held = false)
        return reading
    }

    /** One world's ground and the state its interiors are admitted by. */
    internal class World(
        val config: WorldGenConfig,
        val label: String,
        val stageMetres: DoubleArray,
        val finishedMetres: DoubleArray?,
        val terms: CratonInteriorTerms,
        val edgeKm: DoubleArray,
        val continentOf: IntArray
    ) {
        /** The interior's cells with the three terms together under [termsMetres]. */
        fun interior(termsMetres: Double): BooleanArray =
            BooleanArray(terms.share.size) { terms.share[it] >= WHOLLY_CONTINENTAL && edgeKm[it] > INTERIOR_KM && terms.jointMetres(it) < termsMetres }
    }

    /**
     * Worlds read at one admission and one hole floor: every eligible continent's whole spread, each
     * continent's held band under Earth's mixture, and every window read at each scale, at the plate
     * stage and, where a world has one, at its finished ground.
     */
    internal class Reading(
        val wholeSpectrum: List<Double>,
        val heldByContinent: List<Double>,
        val stage: List<ShieldBands.WindowReading>,
        val finished: List<ShieldBands.WindowReading>
    )

    internal companion object {
        private const val CONTINENT_SHARE = 0.5f

        /** TH1-1c's craton interior's share and distance, kept as they read so the chunks' figures compare. */
        const val WHOLLY_CONTINENTAL = 0.99f
        const val INTERIOR_KM = 400.0

        /**
         * The most the old belts', thermal and present belts' terms may float an interior's ground by
         * together, meters, and so each alone, since none is negative ([CratonInteriorTerms]). An
         * instrument setting, carried from TH1-1c's 50 m of back-arc heat left and tied to the bands:
         * half the long band's 97 m (`TectonicsConfig.cratonLongBandMetres`), so no admitted term can
         * supply half the band it is read against. The terms are near nothing or hundreds of meters,
         * little between, so the readings move little between 25 and 100 m, which are printed beside.
         */
        const val INTERIOR_TERMS_METRES = 50.0
        private val OTHER_TERMS_METRES = listOf(25.0, 100.0)

        /** The other hole floors the long band is printed at, beside [ShieldBands.HOLE_FLOOR]. */
        private val OTHER_HOLE_FLOORS = listOf(0.7, 0.9)

        /** A continent's shields are read where its craton interiors cover at least this much, km²: Earth's smallest pool, Australia's, 1.51 million. */
        private const val LEAST_SHIELD_KM2 = 1.5e6

        /**
         * Earth's six continents' whole spreads by TH1-1c's instrument, meters: ETOPO5 averaged onto
         * 512 rows over TH1-1c's nine boxes pooled by continent, 134 in Europe (Fennoscandia and the
         * Russian Platform), 135 in Australia (Yilgarn-Pilbara), 161 in North America (the Canadian
         * Shield), 189 in Asia (West Siberia and Dharwar), 193 in South America (Guiana-Amazonia) and
         * 439 in Africa (the West African craton and Kalahari-Congo, whose plateaus stand 700 m apart
         * on the mean).
         */
        val EARTH_CONTINENT_SPREADS_METRES = listOf(134.0, 135.0, 161.0, 189.0, 193.0, 439.0)

        /** The share of the median's sampling distribution the whole spectrum's bar spans: a named convention and nothing else. */
        const val CENTRAL_SHARE = 0.95

        /**
         * The whole spectrum's bar, meters, for a median of [continents] continents: the central
         * [CENTRAL_SHARE] of the median of that many continents drawn with replacement from Earth's
         * six ([ShieldBands.medianOfDraws], enumerated exactly). For eight, 135 to 314 m: the
         * distribution is lumpy, since Earth's six have nothing between 193 and 439 m, and its upper
         * 3.1 percent is the draws with four or more Africas. For eleven, the count the standard four
         * hold on the TH1 line's history since CA1b, 135 to 193 m: an odd count's median is one
         * continent's spread, and six Africas in eleven draws are rarely drawn.
         *
         * It replaced Earth's extremes, 134 to 439 m, the bar of a clause that every continent lie in
         * Earth's range and not of a median, which admitted a world whose every craton reads like
         * Africa's superswell. **Derived after the base's 313 m was known** (CA1's head, cb7c9713,
         * under the label admission); that bar's failure to guard was the motive, and the form was
         * fixed before the readings under the state admission were taken. Those readings, on CA1's
         * worlds and eight continents: CA1's head 302 m, in the distribution's 2.7 percent upper tail;
         * CP2 158; the craton's one figure alone 181 and the floor alone 177; nothing failed it, and
         * at the central 90 percent (135 to 193 m) the head would have, which was not taken. On the
         * history since CA1b the standard four hold eleven continents and the same convention gives
         * 135 to 193 m: the craton and floor before CP2 read 306 m, outside, and are this clause's
         * control ([`the whole spectrum's clause fails on the craton and floor before CP2`]); CP2 reads
         * 152, the one figure alone 183 and the floor alone 186 (docs/DESIGN_LEDGER.md, CP2).
         */
        fun wholeSpectrumBarMetres(continents: Int): Pair<Double, Double> {
            val distribution = ShieldBands.medianOfDraws(EARTH_CONTINENT_SPREADS_METRES, continents)
            return ShieldBands.quantile(distribution, (1.0 - CENTRAL_SHARE) / 2.0) to ShieldBands.quantile(distribution, 1.0 - (1.0 - CENTRAL_SHARE) / 2.0)
        }

        /**
         * Earth's six continents' held band by the fix round's windows, a box's whole admitted ground
         * each (docs/DESIGN_LEDGER.md, CP2), read before any world was: Asia 43 (West Siberia and
         * Dharwar), Europe 76, Australia 82, South America 106, North America 107 and Africa 128 m;
         * the median 94. At 0.7 and 1.4 times the wavelength the six read 38 to 94 m and 48 to 159.
         */
        const val EARTH_HELD_LEAST_METRES = 43.0
        const val EARTH_HELD_MOST_METRES = 128.0

        /** The scales the bands are read at, as shares of the flexural wavelength: the split is a chosen scale, and the others say how much it matters. */
        val SCALES = listOf(1.0, 0.7, 1.4)
        private val OTHER_SCALES = SCALES.drop(1)

        /** Earth's windows of one size at one scale: how many, how many hold the disc, and the pooled held and long figures with their spreads between windows, meters. */
        class EarthFigure(val windows: Int, val holdingDisc: Int, val held: Double, val heldBetween: Double, val long: Double, val longBetween: Double)

        /**
         * Earth's windows by size, read before any world was (the case above re-reads them on
         * demand): ETOPO5 averaged onto 512 rows, the nine boxes' admitted ground with each cell in
         * one box, every size placed alone at the hole floor, each window parted by disc means
         * masked to its admitted cells; by scale, then size. Earth holds no window of Kalahari-Congo's
         * or the Canadian Shield's size. The windows' long figures are carried by Kalahari-Congo's
         * box (219 to 251 m in its central window at the four sizes from West Africa's to
         * Fennoscandia's) and the Canadian Shield's (120 to 151 m), every other box's reading 3 to
         * 60 m and Guiana-Amazonia's 100. At a hole floor of 0.7 the square has ten windows, its long
         * band 74 +- 52 m; at 0.9 the West African craton's size two (192 +- 78 m) and Fennoscandia's
         * six (107 +- 75 m); the rest as at the floor.
         */
        val EARTH_BY_SIZE: Map<Double, Map<String, EarthFigure>> = mapOf(
            1.0 to mapOf(
                "Guiana-Amazonia" to EarthFigure(1, 1, 106.18, 0.00, 100.24, 0.00),
                "West African craton" to EarthFigure(3, 3, 118.70, 37.11, 159.67, 96.95),
                "Russian Platform" to EarthFigure(1, 1, 78.07, 0.00, 151.35, 0.00),
                "Yilgarn-Pilbara" to EarthFigure(5, 2, 90.50, 31.89, 143.80, 84.00),
                "West Siberia" to EarthFigure(8, 8, 81.30, 35.56, 107.36, 79.70),
                "Fennoscandia" to EarthFigure(7, 6, 82.43, 28.56, 101.39, 70.81),
                ShieldBands.WAVELENGTH_SQUARE to EarthFigure(9, 6, 83.58, 37.76, 76.60, 53.85),
                "Dharwar" to EarthFigure(11, 0, 82.98, 37.75, 47.39, 32.97)
            ),
            0.7 to mapOf(
                "Guiana-Amazonia" to EarthFigure(1, 1, 81.61, 0.00, 130.67, 0.00),
                "West African craton" to EarthFigure(3, 3, 88.90, 25.05, 184.16, 99.89),
                "Russian Platform" to EarthFigure(1, 1, 52.89, 0.00, 171.75, 0.00),
                "Yilgarn-Pilbara" to EarthFigure(5, 5, 64.50, 23.78, 168.05, 88.31),
                "West Siberia" to EarthFigure(8, 8, 57.80, 24.48, 129.26, 88.66),
                "Fennoscandia" to EarthFigure(7, 7, 59.75, 22.24, 125.35, 79.13),
                ShieldBands.WAVELENGTH_SQUARE to EarthFigure(9, 9, 60.89, 26.33, 103.35, 69.33),
                "Dharwar" to EarthFigure(11, 11, 57.65, 23.48, 75.26, 49.35)
            ),
            1.4 to mapOf(
                "Guiana-Amazonia" to EarthFigure(1, 1, 136.67, 0.00, 62.14, 0.00),
                "West African craton" to EarthFigure(3, 3, 149.76, 47.88, 128.63, 88.87),
                "Russian Platform" to EarthFigure(1, 1, 105.23, 0.00, 123.13, 0.00),
                "Yilgarn-Pilbara" to EarthFigure(5, 0, 122.31, 39.36, 108.54, 70.72),
                "West Siberia" to EarthFigure(8, 0, 107.65, 48.83, 77.25, 61.64),
                "Fennoscandia" to EarthFigure(7, 0, 108.90, 39.35, 69.48, 52.43),
                ShieldBands.WAVELENGTH_SQUARE to EarthFigure(9, 0, 112.14, 57.60, 42.70, 30.02),
                "Dharwar" to EarthFigure(11, 0, 107.84, 55.38, 17.83, 12.19)
            )
        )

        /** The fewest windows a size needs on each side to be compared: fewer describe no population. */
        private const val LEAST_WINDOWS_A_SIDE = 3

        /** How far a re-read figure may lie from its record, meters: the record's rounding to the hundredth. */
        private const val RECORDED_ROUNDING_METRES = 0.006

        /** The environment variable naming ETOPO5 averaged onto 512 rows, for the on-demand re-reading of Earth's windows. */
        const val ETOPO5_ENVIRONMENT = "CARTOGENESIS_ETOPO5"

        private val standard = HashMap<Pair<Double, Double>, Reading>()
        private var standardWorlds: List<World>? = null

        /** The standard four read once a run at each admission and floor asked for, and printed as they are. */
        @Synchronized
        fun standardReading(termsMetres: Double, holeFloor: Double = ShieldBands.HOLE_FLOOR): Reading = standard.getOrPut(termsMetres to holeFloor) {
            val worlds = standardWorlds ?: SharedWorlds.STANDARD_SEEDS.map { seed ->
                val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)
                val world = SharedWorlds.world(config)
                worldOf(config, world.plates, finishedGround(world), "seed $seed")
            }.also { standardWorlds = it }
            readingOf(worlds, termsMetres, holeFloor)
        }

        /** [world]'s finished ground, meters, one entry per cell: its land over the shoreline and its water under it. */
        private fun finishedGround(world: WorldMap): DoubleArray {
            val scale = world.config.scale
            val relative = world.sea.relativeElevation.data
            return DoubleArray(relative.size) { cell ->
                (if (world.sea.isLand[cell]) scale.metresAboveShoreline(relative[cell]) else scale.metresBelowShoreline(relative[cell])).toDouble()
            }
        }

        /** [plates]' world read for its interiors: its history run again for the crust the stage read, and the terms off it. */
        fun worldOf(config: WorldGenConfig, plates: PlateResult, finishedMetres: DoubleArray?, label: String): World {
            val history = TectonicHistory.run(config)
            val terms = CratonInteriorTerms.of(config, history, CrustMap.read(config, history), plates)
            val share = plates.continentalShare.data
            val crust = BooleanArray(share.size) { share[it] >= CONTINENT_SHARE }
            val edgeKm = InlandWater.distanceKm(config, BooleanArray(share.size) { !crust[it] })
            val stageMetres = DoubleArray(share.size) { config.scale.altitudeAtField(plates.height.data[it]).toDouble() }
            return World(config, label, stageMetres, finishedMetres, terms, edgeKm, InlandWater.labels(config.width, config.height, crust))
        }

        /** [worlds] read with their interiors' terms under [termsMetres] and windows at [holeFloor], each world's continents printed. */
        fun readingOf(worlds: List<World>, termsMetres: Double, holeFloor: Double): Reading {
            val wholeSpectrum = ArrayList<Double>()
            val heldByContinent = ArrayList<Double>()
            val stage = ArrayList<ShieldBands.WindowReading>()
            val finished = ArrayList<ShieldBands.WindowReading>()
            for (world in worlds) {
                val config = world.config
                val interior = world.interior(termsMetres)
                val areas = HashMap<Int, Double>()
                for (cell in interior.indices) if (interior[cell]) areas.merge(world.continentOf[cell], cellAreaKm2(config, cell), Double::plus)
                val eligible = areas.filterValues { it >= LEAST_SHIELD_KM2 }.keys
                val group = IntArray(interior.size) { if (interior[it] && world.continentOf[it] in eligible) world.continentOf[it] else -1 }
                val zero = DoubleArray(interior.size)
                val whole = ShieldBands.spreadsByGroup(config, world.stageMetres, ShieldBands.Bands(zero, zero, zero), group)
                val wavelengthKm = PlateStage.cratonFlexuralWavelengthKm(config)
                val sizes = ShieldBands.windowSizes(GroundFrame.of(config).radiusKm, wavelengthKm)
                val placements = ShieldBands.placeWindows(config, interior, world.continentOf, eligible, sizes, holeFloor)
                val readings = ShieldBands.readWindows(config, world.stageMetres, placements, wavelengthKm, SCALES)
                stage += readings
                world.finishedMetres?.let { finished += ShieldBands.readWindows(config, it, placements, wavelengthKm, listOf(1.0)) }
                for (continent in eligible.sortedByDescending { areas.getValue(it) }) {
                    wholeSpectrum += whole.getValue(continent).total
                    val windows = readings.filter { it.placement.group == continent }
                    val held = ShieldBands.frozenMixture(windows.filter { it.placement.size.box != null }.groupBy { it.placement.size.box!! }
                        .mapValues { (_, ofSize) -> ShieldBands.pooledAboutEachMean(ofSize.map { it.spreads.getValue(1.0) }).held })
                    if (!held.isNaN()) heldByContinent += held
                    println(
                        "SHIELDS %s, terms under %.0f m, hole floor %.2f: a continent's interiors over %.1f million km2 spread %.0f m; the held band %.0f m under Earth's mixture; %d windows: %s"
                            .format(Locale.ROOT, world.label, termsMetres, holeFloor, areas.getValue(continent) / 1e6, whole.getValue(continent).total, held, windows.size,
                                windows.groupBy { it.placement.size.name }.entries.joinToString(", ") { "${it.key} ${it.value.size}" })
                    )
                }
            }
            return Reading(wholeSpectrum, heldByContinent, stage, finished)
        }

        private fun cellAreaKm2(config: WorldGenConfig, cell: Int) =
            config.cellWidthKm * config.cellHeightKm * cos(PI / 2 - (cell / config.width + 0.5) / config.height * PI)

        private fun describe(figure: ShieldBands.SizeFigure, held: Boolean): String =
            if (held) "%d windows, held %.0f m, between windows %.0f".format(Locale.ROOT, figure.windows, figure.pooled.held, figure.heldBetween)
            else "%d windows (%d holding the disc), long %.0f m, between windows %.0f".format(Locale.ROOT, figure.windows, figure.holdingDisc, figure.pooled.long, figure.longBetween)

        /**
         * [readings] printed size by size at [scale] against Earth's windows of the same size, the long
         * band, or the held band where [held]; the count of sizes compared, both sides holding
         * [LEAST_WINDOWS_A_SIDE] windows or more.
         */
        fun printBySize(label: String, readings: List<ShieldBands.WindowReading>, scale: Double, held: Boolean): Int {
            if (readings.isEmpty()) return 0
            val config = WorldGenConfig.forRows(1, SharedWorlds.DETAIL_ROWS)
            val wavelengthKm = PlateStage.cratonFlexuralWavelengthKm(config)
            val figures = ShieldBands.figuresBySize(readings, scale)
            var judged = 0
            for (size in ShieldBands.windowSizes(GroundFrame.of(config).radiusKm, wavelengthKm)) {
                val figure = figures[size.name]
                val earth = EARTH_BY_SIZE.getValue(scale)[size.name]
                val band = when {
                    held -> "the held band"
                    size.shorterSideKm >= scale * wavelengthKm -> "the long band"
                    else -> "the trend at the wavelength"
                }
                val verdict = when {
                    figure == null || earth == null || figure.windows < LEAST_WINDOWS_A_SIDE || earth.windows < LEAST_WINDOWS_A_SIDE -> "not compared"
                    else -> {
                        judged++
                        val (earthFigure, between, model) = if (held) Triple(earth.held, earth.heldBetween, figure.pooled.held) else Triple(earth.long, earth.longBetween, figure.pooled.long)
                        if (abs(model - earthFigure) <= between) "inside Earth's" else if (model < earthFigure) "under Earth's" else "over Earth's"
                    }
                }
                println(
                    "SHIELDS BY SIZE %s at %.1f the wavelength, %s (%s): %s; Earth %s; %s"
                        .format(Locale.ROOT, label, scale, size.name, band, figure?.let { describe(it, held) } ?: "no window",
                            earth?.let {
                                if (held) "%d windows, %.0f +- %.0f m".format(Locale.ROOT, it.windows, it.held, it.heldBetween)
                                else "%d windows, %.0f +- %.0f m".format(Locale.ROOT, it.windows, it.long, it.longBetween)
                            } ?: "no window", verdict)
                )
            }
            return judged
        }
    }
}
