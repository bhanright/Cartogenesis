package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.CratonReliefSeam
import com.cartogenesis.worldgen.pipeline.CrustMap
import com.cartogenesis.worldgen.pipeline.Isostasy
import com.cartogenesis.worldgen.pipeline.OrogenyKind
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.TectonicHistory
import com.cartogenesis.worldgen.pipeline.TerrainStage
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The continents' shields stand as flat as Earth's (docs/DESIGN_LEDGER.md, TH1-3), and their relief
 * lies in the wavebands Earth's does (CP2).
 *
 * **The whole spectrum**, TH1-1c's instrument: a craton interior is wholly continental crust more
 * than [INTERIOR_KM] from the crust's edge, never stretched, never in an orogen and with no back-arc
 * heat left in it; the spread is the area-weighted deviation of its ground about the continent's own
 * mean, submerged ground included. Earth's, on ETOPO5 averaged onto 512 rows, over TH1-1c's nine
 * shield and platform boxes pooled by continent: 134 m in Europe (Fennoscandia and the Russian
 * Platform), 135 in Australia (Yilgarn-Pilbara), 161 in North America (the Canadian Shield), 189 in
 * Asia (West Siberia and Dharwar), 193 in South America (Guiana-Amazonia) and 439 in Africa (the West
 * African craton and Kalahari-Congo, whose plateaus stand 700 m apart on the mean); all nine pooled,
 * 385 m. The standard four's continents at the median inside that range.
 *
 * **By band**, [ShieldBands]' instrument: Earth's nine boxes and windows of their ground extents
 * placed inside each continent's craton interiors, each parted by disc means masked to itself into
 * the held band, between the texture's corner and the craton's flexural wavelength
 * (`PlateStage.cratonFlexuralWavelengthKm`, 1,046 km), and the long band beyond it, each window about
 * its own mean. A continent's figure pools its windows of one size by area and its sizes by Earth's
 * mixture of them ([ShieldBands.frozenMixture]). The held band reads every window and is held
 * continent by continent: the standard four's continents at the median inside Earth's continents'
 * range. The long band reads only the windows that hold one whole disc of its diameter, and since
 * even those truncate it at about twice their shorter side, it is held pooled: the standard four's
 * windows pooled by size and mixed as Earth's are, within Earth's spread between its continents of
 * Earth's own pooled figure. Earth's figures, read before any world was: see [EARTH_HELD_LEAST_METRES]
 * and [EARTH_LONG_POOLED_METERS].
 *
 * The base relief carried its regional floor's continent-wide tilt inside every craton until CP2;
 * the controls below are that craton and that floor, each alone. What this instrument reads, the
 * long band's clause left failing for the owner: the model's interiors hold windows of only Earth's
 * three smallest extents (Dharwar's, Yilgarn-Pilbara's and Fennoscandia's), and of those only
 * Fennoscandia's holds a whole disc of the wavelength, one window on one world, so the long band's
 * pooled figure reads under Earth's on every tree: 66 m on CA1's head, 58 on CP2's worlds, 56 with
 * the one figure alone and 37 with the floor alone. Size for size the head's windows carried 1.3 to
 * 3.6 times Earth's long band and CP2's 1.1 to 2.1 times (docs/DESIGN_LEDGER.md and docs/TODO.md,
 * CP2). The held band's median reads 80, 87, 126 and 51 m, inside Earth's on every one.
 *
 * On 455d43f1 the cratons carried 550 m of relief and every world's continents read 490 m or more.
 */
class ShieldReliefTest {

    @Test
    fun `the shields are as flat as Earth's continents' shields`() {
        val spreads = standardReading().continents.map { it.spread.total }
        val median = ShieldBands.median(spreads)
        println("SHIELDS the standard four's %d continents: median spread %.0f m (Earth's continents %.0f to %.0f m)".format(Locale.ROOT, spreads.size, median, EARTH_LEAST_METRES, EARTH_MOST_METRES))
        assertTrue("the continents' shields spread $median m at the median", median in EARTH_LEAST_METRES..EARTH_MOST_METRES)
    }

    /**
     * The held band, the relief between the texture's corner and the craton's flexural wavelength,
     * as loud as Earth's shields' in it: the standard four's continents, each its windows pooled under
     * Earth's mixture of sizes, at the median inside Earth's continents' range.
     */
    @Test
    fun `the craton's held band is as loud as Earth's shields'`() {
        val reading = standardReading()
        val held = reading.heldByContinent.filter { !it.isNaN() }
        assertTrue("no continent of the standard four holds a window of positive area", held.isNotEmpty())
        val median = ShieldBands.median(held)
        println(
            "SHIELDS BY BAND the standard four's %d continents with windows: the held band's median %.0f m (Earth's continents %.0f to %.0f m); %d continents outside"
                .format(Locale.ROOT, held.size, median, EARTH_HELD_LEAST_METRES, EARTH_HELD_MOST_METRES, held.count { it !in EARTH_HELD_LEAST_METRES..EARTH_HELD_MOST_METRES })
        )
        assertTrue("the craton interiors' held band spreads $median m at the median", median in EARTH_HELD_LEAST_METRES..EARTH_HELD_MOST_METRES)
    }

    /**
     * The long band, the relief broader than the craton's flexural wavelength, no louder and no
     * quieter than Earth's shields' within one shield: the standard four's windows that carry it,
     * pooled as Earth's are, within Earth's spread between continents of Earth's pooled figure.
     */
    @Test
    fun `the craton's long band is as loud as Earth's shields'`() {
        val pooled = standardReading().longPooled
        assertTrue("no window of the standard four carries the long band", !pooled.isNaN())
        println(
            "SHIELDS BY BAND the standard four's windows that carry the long band, pooled: %.0f m (Earth's pooled %.0f m, its spread between continents %.0f m: %.0f to %.0f m)"
                .format(Locale.ROOT, pooled, EARTH_LONG_POOLED_METERS, EARTH_LONG_SPREAD_METERS, EARTH_LONG_POOLED_METERS - EARTH_LONG_SPREAD_METERS, EARTH_LONG_POOLED_METERS + EARTH_LONG_SPREAD_METERS)
        )
        assertTrue("the craton interiors' long band reads $pooled m pooled", isEarthsLongBand(pooled))
    }

    /**
     * The control: the craton as it was drawn before CP2 ([CratonReliefSeam]), its shape at one
     * deviation over every wavelength, with the floor off as it is now. The long band's clause fails
     * on it.
     */
    @Test
    fun `the long band's clause fails on the craton's one figure alone`() {
        val pooled = controlReading("the seam alone") { config ->
            PlateStage.generate(config, TerrainStage.generate(config), CratonReliefSeam())
        }.longPooled
        assertTrue("the one-figure craton's long band reads $pooled m", pooled.isFinite())
        assertTrue("the one-figure craton's long band reads $pooled m, Earth's", !isEarthsLongBand(pooled))
    }

    /**
     * The other control: the base relief's regional floor (`TerrainConfig.regionalReliefShare` at
     * [CratonReliefSeam.HEAD_REGIONAL_RELIEF_SHARE]) with the craton parted as it is now. The floor's
     * tilt grows with its wavelength without bound and reaches into the interiors through the
     * margin's field; the long band's clause fails on it too.
     */
    @Test
    fun `the long band's clause fails on the regional floor alone`() {
        val pooled = controlReading("the floor alone") { config ->
            val floored = config.copy(terrain = config.terrain.copy(regionalReliefShare = CratonReliefSeam.HEAD_REGIONAL_RELIEF_SHARE))
            PlateStage.generate(floored, TerrainStage.generate(floored))
        }.longPooled
        assertTrue("the floor's long band reads $pooled m", pooled.isFinite())
        assertTrue("the floor's long band reads $pooled m, Earth's", !isEarthsLongBand(pooled))
    }

    private fun controlReading(label: String, plates: (WorldGenConfig) -> PlateResult): Reading {
        val configs = SharedWorlds.STANDARD_SEEDS.map { WorldGenConfig.forRows(it, SharedWorlds.DETAIL_ROWS) }
        val reading = readingOf(configs.map { config -> Triple(config, plates(config), "$label seed ${config.seed}") })
        println(
            "SHIELDS BY BAND %s: the held band's median %.0f m over %d continents, the long band %.0f m pooled (Earth's %.0f to %.0f m)"
                .format(Locale.ROOT, label, ShieldBands.median(reading.heldByContinent.filter { !it.isNaN() }), reading.heldByContinent.size,
                    reading.longPooled, EARTH_LONG_POOLED_METERS - EARTH_LONG_SPREAD_METERS, EARTH_LONG_POOLED_METERS + EARTH_LONG_SPREAD_METERS)
        )
        return reading
    }

    /** A continent's craton interiors: their mean and their whole spread, TH1-1c's reading. */
    internal class Continent(val id: Int, val meanMetres: Double, val spread: ShieldBands.Spread)

    /** One window's reading at the flexural wavelength and at the other scales. */
    internal class WindowReading(val placement: ShieldBands.Placement, val spread: ShieldBands.Spread, val atScales: Map<Double, ShieldBands.Spread>)

    /**
     * The standard four (or a control's worlds) read: each continent's whole spread, each continent's
     * held band under Earth's mixture of sizes, and the long band pooled over every world's windows
     * that carry it, at the wavelength and at the other scales.
     */
    internal class Reading(
        val continents: List<Continent>,
        val heldByContinent: List<Double>,
        val longPooled: Double,
        val longPooledAtScales: Map<Double, Double>
    )

    internal companion object {
        private const val CONTINENT_SHARE = 0.5f

        /**
         * TH1-1c's craton interior, kept as it read so the two chunks' figures compare: a share of
         * continent of 0.99 or more, farther than 400 km from the crust's edge, and less than 50 m of
         * back-arc buoyancy left in it.
         */
        private const val WHOLLY_CONTINENTAL = 0.99f
        private const val INTERIOR_KM = 400.0
        private const val HEAT_LEFT_METRES = 50f

        /** A continent's shields are read where its craton interiors cover at least this much, km²: Earth's smallest pool, Australia's, 1.51 million. */
        private const val LEAST_SHIELD_KM2 = 1.5e6

        private const val EARTH_LEAST_METRES = 134.0
        private const val EARTH_MOST_METRES = 439.0

        /**
         * Earth's six continents' held band by [ShieldBands]' windows (docs/DESIGN_LEDGER.md, CP2),
         * read before any world was: ETOPO5 averaged onto 512 rows, each of TH1-1c's nine boxes its
         * crust above the 2,000 m isobath beyond 400 km of it, the disc means masked to that ground,
         * each box about its own mean, pooled by continent by area. Asia 43 (West Siberia and
         * Dharwar), Europe 76, Australia 82, South America 106, North America 107 and Africa 128 m;
         * the median 94. At 0.7 and 1.4 times the wavelength the six read 38 to 94 m and 48 to 159.
         */
        const val EARTH_HELD_LEAST_METRES = 43.0
        const val EARTH_HELD_MOST_METRES = 128.0

        /**
         * Earth's long band by the same windows: the seven boxes that hold one whole disc of the
         * flexural wavelength (Dharwar and Yilgarn-Pilbara do not), pooled by area, 138 m; and its
         * spread between continents, the area-weighted root-mean-square deviation of Earth's
         * continents' pooled figures from that, 66 m. The continents read Asia 7 (West Siberia alone,
         * its window barely a disc wide), Europe 35, South America 100, North America 156 and Africa
         * 182 m; Australia's one box holds no whole disc. At 0.7 times the wavelength, where every
         * box holds one, the pooled figure is 155 m and the spread 71; at 1.4, where four do, 121
         * and 52.
         */
        const val EARTH_LONG_POOLED_METERS = 138.0
        const val EARTH_LONG_SPREAD_METERS = 66.0

        /** The other scales the bands are printed at, as shares of the flexural wavelength: the split is a chosen scale, and these say how much it matters. */
        private val OTHER_SCALES = listOf(0.7, 1.4)

        /** Whether a pooled long band lies within Earth's spread between continents of Earth's pooled figure. */
        fun isEarthsLongBand(pooledMetres: Double): Boolean = abs(pooledMetres - EARTH_LONG_POOLED_METERS) <= EARTH_LONG_SPREAD_METERS

        private var standard: Reading? = null

        /** The standard four, read once a run and printed as they are. */
        @Synchronized
        fun standardReading(): Reading = standard ?: readingOf(SharedWorlds.STANDARD_SEEDS.map { seed ->
            val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)
            Triple(config, SharedWorlds.world(config).plates, "seed $seed")
        }).also { standard = it }

        /** [worlds] read and printed: each its plate stage and the label it is printed under. */
        fun readingOf(worlds: List<Triple<WorldGenConfig, PlateResult, String>>): Reading {
            val continents = ArrayList<Continent>()
            val heldByContinent = ArrayList<Double>()
            val windowsBySize = HashMap<ShieldBands.ShieldBox, MutableList<WindowReading>>()
            for ((config, plates, label) in worlds) {
                val world = continentsOf(config, plates, label)
                continents += world.first
                for ((continent, windows) in world.second) {
                    val held = ShieldBands.frozenMixture(windows.groupBy { it.placement.box }.mapValues { (_, ofSize) ->
                        ShieldBands.pooledAboutEachMean(ofSize.map { it.spread }).held
                    })
                    heldByContinent += held
                    windows.forEach { windowsBySize.getOrPut(it.placement.box) { ArrayList() }.add(it) }
                    println("SHIELDS BY BAND %s continent %d: %d windows, the held band %.0f m under Earth's mixture".format(Locale.ROOT, label, continent.id, windows.size, held))
                }
            }
            val radiusKm = worlds.first().first.let { com.cartogenesis.worldgen.math.GroundFrame.of(it).radiusKm }
            val wavelengthKm = PlateStage.cratonFlexuralWavelengthKm(worlds.first().first)
            fun longPooledAt(scale: Double, of: (WindowReading) -> ShieldBands.Spread): Double = ShieldBands.frozenMixture(
                windowsBySize.filterKeys { ShieldBands.carriesLongBand(it, radiusKm, scale * wavelengthKm) }
                    .mapValues { (_, ofSize) -> ShieldBands.pooledAboutEachMean(ofSize.map(of)).long }
            )
            for ((box, ofSize) in windowsBySize.entries.sortedByDescending { it.key.extentKm2(radiusKm) }) {
                val pooled = ShieldBands.pooledAboutEachMean(ofSize.map { it.spread })
                println("SHIELDS BY BAND windows of %s's extent (shorter side %.0f km, %s the long band): %d placed, pooled held %.0f m, long %.0f m".format(Locale.ROOT,
                    box.name, box.shorterSideKm(radiusKm), if (ShieldBands.carriesLongBand(box, radiusKm, wavelengthKm)) "carrying" else "not carrying", ofSize.size, pooled.held, pooled.long))
            }
            val longPooled = longPooledAt(1.0) { it.spread }
            val atScales = OTHER_SCALES.associateWith { scale -> longPooledAt(scale) { it.atScales.getValue(scale) } }
            println("SHIELDS BY BAND the long band pooled under Earth's mixture: %.0f m; at %s the wavelength %s m".format(Locale.ROOT, longPooled,
                OTHER_SCALES.joinToString(" and ") { "%.1f".format(Locale.ROOT, it) }, OTHER_SCALES.joinToString(" and ") { "%.0f".format(Locale.ROOT, atScales.getValue(it)) }))
            return Reading(continents, heldByContinent, longPooled, atScales)
        }

        /**
         * The craton interiors of [plates]' continents of [LEAST_SHIELD_KM2] or more: each continent's
         * whole spread, and the windows placed in its interiors with their bands, printed under [label].
         */
        fun continentsOf(config: WorldGenConfig, plates: PlateResult, label: String): Pair<List<Continent>, List<Pair<Continent, List<WindowReading>>>> {
            val history = TectonicHistory.run(config)
            val crustMap = CrustMap.read(config, history)
            val share = plates.continentalShare.data
            val heat = PlateStage.backArcHeatMetres(config, crustMap, share, Isostasy.Columns(config.isostasy))
            val elevation = DoubleArray(share.size) { config.scale.altitudeAtField(plates.height.data[it]).toDouble() }
            val crust = BooleanArray(share.size) { share[it] >= CONTINENT_SHARE }
            val edgeKm = InlandWater.distanceKm(config, BooleanArray(share.size) { !crust[it] })
            val none = OrogenyKind.NONE.ordinal
            val continentOf = InlandWater.labels(config.width, config.height, crust)
            val interior = BooleanArray(share.size) { cell ->
                share[cell] >= WHOLLY_CONTINENTAL && edgeKm[cell] > INTERIOR_KM && heat[cell] < HEAT_LEFT_METRES &&
                    crustMap.riftAgeMyr[cell] < 0f && crustMap.orogenyKind[cell] == none
            }
            val group = IntArray(share.size) { if (interior[it]) continentOf[it] else -1 }
            val whole = ShieldBands.spreadsByGroup(config, elevation, ShieldBands.Bands(DoubleArray(share.size), DoubleArray(share.size), DoubleArray(share.size)), group)
            val means = HashMap<Int, Double>()
            val weights = HashMap<Int, Double>()
            for (cell in group.indices) {
                if (group[cell] < 0) continue
                val weight = cos(PI / 2 - (cell / config.width + 0.5) / config.height * PI)
                means.merge(group[cell], weight * elevation[cell], Double::plus)
                weights.merge(group[cell], weight, Double::plus)
            }
            val continents = whole.keys.filter { whole.getValue(it).areaKm2 >= LEAST_SHIELD_KM2 }.sortedByDescending { whole.getValue(it).areaKm2 }
                .map { Continent(it, means.getValue(it) / weights.getValue(it), whole.getValue(it)) }
            val wavelengthKm = PlateStage.cratonFlexuralWavelengthKm(config)
            val placements = ShieldBands.placeWindows(config, interior, continentOf, continents.map { it.id }.toSet())
            val radiusKm = com.cartogenesis.worldgen.math.GroundFrame.of(config).radiusKm
            val byContinent = continents.map { continent ->
                val windows = placements.filter { it.continent == continent.id }.map { placement ->
                    WindowReading(placement, ShieldBands.windowSpread(config, elevation, placement.cells, wavelengthKm),
                        OTHER_SCALES.associateWith { ShieldBands.windowSpread(config, elevation, placement.cells, it * wavelengthKm) })
                }
                println(
                    "SHIELDS %s: a continent's craton interiors over %.1f million km2 spread %.0f m about %.0f m; %d windows: %s"
                        .format(Locale.ROOT, label, continent.spread.areaKm2 / 1e6, continent.spread.total, continent.meanMetres, windows.size,
                            windows.joinToString("; ") { window ->
                                "%s %dx%d (shorter side %.0f km) held %.0f long %.0f, at %s held %s long %s".format(Locale.ROOT, window.placement.box.name,
                                    window.placement.rows, window.placement.columns, window.placement.box.shorterSideKm(radiusKm), window.spread.held, window.spread.long,
                                    OTHER_SCALES.joinToString("/") { "%.1f".format(Locale.ROOT, it) },
                                    OTHER_SCALES.joinToString("/") { "%.0f".format(Locale.ROOT, window.atScales.getValue(it).held) },
                                    OTHER_SCALES.joinToString("/") { "%.0f".format(Locale.ROOT, window.atScales.getValue(it).long) })
                            })
                )
                continent to windows
            }
            return continents to byContinent
        }
    }
}
