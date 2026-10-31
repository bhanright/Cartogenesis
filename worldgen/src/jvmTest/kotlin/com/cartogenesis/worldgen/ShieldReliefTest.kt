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
import kotlin.math.cos
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The continents' shields stand as flat as Earth's (docs/DESIGN_LEDGER.md, TH1-3), and their relief
 * lies in the wavebands Earth's does (CP2): the spread of the plate stage's ground over each
 * continent's craton interiors, pooled over the standard four's continents at the median, within
 * the spread of Earth's continents' shields.
 *
 * TH1-1c's instrument: a craton interior is wholly continental crust more than [INTERIOR_KM] from
 * the crust's edge, never stretched, never in an orogen and with no back-arc heat left in it; the
 * spread is the area-weighted deviation of its ground about the continent's own mean, submerged
 * ground included. Earth's, on ETOPO5 averaged onto 512 rows, over TH1-1c's nine shield and
 * platform boxes pooled by continent: 134 m in Europe (Fennoscandia and the Russian Platform), 135
 * in Australia (Yilgarn-Pilbara), 161 in North America (the Canadian Shield), 189 in Asia (West
 * Siberia and Dharwar), 193 in South America (Guiana-Amazonia) and 439 in Africa (the West African
 * craton and Kalahari-Congo, whose plateaus stand 700 m apart on the mean); all nine pooled, 385 m.
 * Read here continent by continent, since a world's cratons pooled whole are several continents'
 * shields at their own heights, as Earth's nine are.
 *
 * By band, the same craton interiors parted by [ShieldBands]: the held band, between the texture's
 * corner and the craton's flexural wavelength (`PlateStage.cratonFlexuralWavelengthKm`, 1,046 km),
 * and the long band beyond it, each about the continent's own mean. Earth's by the same instrument,
 * its nine boxes cut at 400 km from the 2,000 m isobath with their submerged ground, each box about
 * its own mean and pooled by continent: the held band 80 to 162 m (median 103), the long band 39 to
 * 176 m (median 97). The base relief carried its regional floor's continent-wide tilt inside every
 * craton until CP2, and its long band read far over Earth's. Both band clauses fail on CP2's worlds
 * too: the box means are masked to the crust, so an interior's bands read the belts within half a
 * wavelength of it, which the model's continents carry nearer their interiors than Earth's nine boxes
 * do (docs/DESIGN_LEDGER.md and docs/TODO.md, CP2).
 *
 * On 455d43f1 the cratons carried 550 m of relief and every world's continents read 490 m or more.
 */
class ShieldReliefTest {

    @Test
    fun `the shields are as flat as Earth's continents' shields`() {
        val spreads = standardContinents().map { it.spread.total }
        val median = ShieldBands.median(spreads)
        println("SHIELDS the standard four's %d continents: median spread %.0f m (Earth's continents %.0f to %.0f m)".format(Locale.ROOT, spreads.size, median, EARTH_LEAST_METRES, EARTH_MOST_METRES))
        assertTrue("the continents' shields spread $median m at the median", median in EARTH_LEAST_METRES..EARTH_MOST_METRES)
    }

    /**
     * The held band, the relief between the texture's corner and the craton's flexural wavelength,
     * as loud as Earth's shields' in it: the standard four's continents at the median inside Earth's
     * six continents' range.
     */
    @Test
    fun `the craton's held band is as loud as Earth's shields'`() {
        val held = standardContinents().map { it.spread.held }
        val median = ShieldBands.median(held)
        val outside = held.count { it !in EARTH_HELD_LEAST_METRES..EARTH_HELD_MOST_METRES }
        println(
            "SHIELDS BY BAND the standard four's %d continents: the held band's median spread %.0f m (Earth's continents %.0f to %.0f m); %d continents outside"
                .format(Locale.ROOT, held.size, median, EARTH_HELD_LEAST_METRES, EARTH_HELD_MOST_METRES, outside)
        )
        assertTrue("the craton interiors' held band spreads $median m at the median", median in EARTH_HELD_LEAST_METRES..EARTH_HELD_MOST_METRES)
    }

    /**
     * The long band, the relief broader than the craton's flexural wavelength, no louder and no
     * quieter than Earth's shields' within one shield: the standard four's continents at the median
     * inside Earth's six continents' range.
     */
    @Test
    fun `the craton's long band is as loud as Earth's shields'`() {
        val long = standardContinents().map { it.spread.long }
        val median = ShieldBands.median(long)
        val outside = long.count { it !in EARTH_LONG_LEAST_METRES..EARTH_LONG_MOST_METRES }
        println(
            "SHIELDS BY BAND the standard four's %d continents: the long band's median spread %.0f m (Earth's continents %.0f to %.0f m); %d continents outside"
                .format(Locale.ROOT, long.size, median, EARTH_LONG_LEAST_METRES, EARTH_LONG_MOST_METRES, outside)
        )
        assertTrue("the craton interiors' long band spreads $median m at the median", median in EARTH_LONG_LEAST_METRES..EARTH_LONG_MOST_METRES)
    }

    /**
     * The control: the craton as it was drawn before CP2 ([CratonReliefSeam]), the base relief with
     * its regional floor and its shape at one deviation over every wavelength inside a craton, puts
     * the long band over Earth's, so the clause above can tell the two apart.
     */
    @Test
    fun `the long band's clause fails on the craton's one figure`() {
        val long = SharedWorlds.STANDARD_SEEDS.flatMap { seed ->
            val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS).let {
                it.copy(terrain = it.terrain.copy(regionalReliefShare = CratonReliefSeam.HEAD_REGIONAL_RELIEF_SHARE))
            }
            val plates = PlateStage.generate(config, TerrainStage.generate(config), CratonReliefSeam())
            continentsOf(config, plates, label = "one figure seed $seed")
        }.map { it.spread.long }
        val median = ShieldBands.median(long)
        println(
            "SHIELDS BY BAND the craton's one figure: the long band's median spread %.0f m over %d continents (Earth's continents %.0f to %.0f m)"
                .format(Locale.ROOT, median, long.size, EARTH_LONG_LEAST_METRES, EARTH_LONG_MOST_METRES)
        )
        assertTrue("the one-figure craton's long band reads $median m, inside Earth's range", median !in EARTH_LONG_LEAST_METRES..EARTH_LONG_MOST_METRES)
    }

    /** A continent's craton interiors: their mean, their spreads by band, and the same bands read at the other scales. */
    internal class Continent(val meanMetres: Double, val spread: ShieldBands.Spread, val atScales: Map<Double, ShieldBands.Spread>)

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
         * Earth's six continents' held and long bands by [ShieldBands] (docs/DESIGN_LEDGER.md, CP2):
         * ETOPO5 averaged onto 512 rows, TH1-1c's nine boxes cut at 400 km from the 2,000 m isobath,
         * submerged ground included, each box about its own mean, pooled by continent. Held: Asia 80,
         * Australia 102, Europe 94, North America 104, South America 111, Africa 162 m. Long: Europe
         * 39, Asia 56, South America 88, Australia 106, North America 154, Africa 176 m.
         */
        const val EARTH_HELD_LEAST_METRES = 80.0
        const val EARTH_HELD_MOST_METRES = 162.0
        const val EARTH_LONG_LEAST_METRES = 39.0
        const val EARTH_LONG_MOST_METRES = 176.0

        /** The other scales the bands are printed at, as shares of the flexural wavelength: the split is a chosen scale, and these say how much it matters. */
        private val OTHER_SCALES = listOf(0.7, 1.4)

        private var standard: List<Continent>? = null

        /** The standard four's continents, read once a run and printed as they are. */
        @Synchronized
        fun standardContinents(): List<Continent> = standard ?: SharedWorlds.STANDARD_SEEDS.flatMap { seed ->
            val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)
            continentsOf(config, SharedWorlds.world(config).plates, label = "seed $seed")
        }.also { standard = it }

        /**
         * The craton interiors of [plates]' continents, each continent's spreads by band, printed under
         * [label]. Continents whose interiors cover less than [LEAST_SHIELD_KM2] are left out.
         */
        fun continentsOf(config: WorldGenConfig, plates: PlateResult, label: String): List<Continent> {
            val history = TectonicHistory.run(config)
            val crustMap = CrustMap.read(config, history)
            val share = plates.continentalShare.data
            val heat = PlateStage.backArcHeatMetres(config, crustMap, share, Isostasy.Columns(config.isostasy))
            val elevation = DoubleArray(share.size) { config.scale.altitudeAtField(plates.height.data[it]).toDouble() }
            val crust = BooleanArray(share.size) { share[it] >= CONTINENT_SHARE }
            val edgeKm = InlandWater.distanceKm(config, BooleanArray(share.size) { !crust[it] })
            val none = OrogenyKind.NONE.ordinal
            val continentOf = InlandWater.labels(config.width, config.height, crust)
            val group = IntArray(share.size) { cell ->
                val interior = share[cell] >= WHOLLY_CONTINENTAL && edgeKm[cell] > INTERIOR_KM && heat[cell] < HEAT_LEFT_METRES &&
                    crustMap.riftAgeMyr[cell] < 0f && crustMap.orogenyKind[cell] == none
                if (interior) continentOf[cell] else -1
            }
            val wavelengthKm = PlateStage.cratonFlexuralWavelengthKm(config)
            val bands = ShieldBands.spreadsByGroup(config, elevation, ShieldBands.bandsAt(config, elevation, crust, wavelengthKm), group)
            val others = OTHER_SCALES.associateWith { scale ->
                ShieldBands.spreadsByGroup(config, elevation, ShieldBands.bandsAt(config, elevation, crust, scale * wavelengthKm), group)
            }
            val means = HashMap<Int, Double>()
            val weights = HashMap<Int, Double>()
            for (cell in group.indices) {
                if (group[cell] < 0) continue
                val weight = cos(PI / 2 - (cell / config.width + 0.5) / config.height * PI)
                means.merge(group[cell], weight * elevation[cell], Double::plus)
                weights.merge(group[cell], weight, Double::plus)
            }
            val continents = ArrayList<Continent>()
            for (id in bands.keys.sortedByDescending { bands.getValue(it).areaKm2 }) {
                val spread = bands.getValue(id)
                if (spread.areaKm2 < LEAST_SHIELD_KM2) continue
                val continent = Continent(means.getValue(id) / weights.getValue(id), spread, others.mapValues { it.value.getValue(id) })
                continents.add(continent)
                val shares = spread.varianceShares()
                println(
                    ("SHIELDS %s: a continent's craton interiors over %.1f million km2 spread %.0f m about %.0f m;" +
                        " by band texture %.0f, held %.0f, long %.0f m (variance shares %.2f / %.2f / %.2f);" +
                        " cut at %s the held band %s m and the long band %s m")
                        .format(Locale.ROOT, label, spread.areaKm2 / 1e6, spread.total, continent.meanMetres, spread.texture, spread.held, spread.long,
                            shares[0], shares[1], shares[2], OTHER_SCALES.joinToString(" and ") { "%.1f".format(Locale.ROOT, it) },
                            OTHER_SCALES.joinToString(" and ") { "%.0f".format(Locale.ROOT, continent.atScales.getValue(it).held) },
                            OTHER_SCALES.joinToString(" and ") { "%.0f".format(Locale.ROOT, continent.atScales.getValue(it).long) })
                )
            }
            return continents
        }
    }
}
