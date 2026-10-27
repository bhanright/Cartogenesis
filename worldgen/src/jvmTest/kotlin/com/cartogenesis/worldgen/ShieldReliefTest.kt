package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.CrustMap
import com.cartogenesis.worldgen.pipeline.Isostasy
import com.cartogenesis.worldgen.pipeline.OrogenyKind
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.TectonicHistory
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The continents' shields stand as flat as Earth's (docs/DESIGN_LEDGER.md, TH1-3): the spread of
 * the plate stage's ground over each continent's craton interiors, pooled over the standard four's
 * continents at the median, within the spread of Earth's continents' shields.
 *
 * TH1-1c's instrument: a craton interior is wholly continental crust more than [INTERIOR_KM] from
 * the crust's edge, never stretched, never in an orogen and with no back-arc heat left in it; the
 * spread is the area-weighted deviation of its ground. Earth's, on ETOPO5 averaged onto 512 rows,
 * over TH1-1c's nine shield and platform boxes pooled by continent: 134 m in Europe (Fennoscandia
 * and the Russian Platform), 135 in Australia (Yilgarn-Pilbara), 161 in North America (the Canadian
 * Shield), 189 in Asia (West Siberia and Dharwar), 193 in South America (Guiana-Amazonia) and 439 in
 * Africa (the West African craton and Kalahari-Congo, whose plateaus stand 700 m apart on the
 * mean); all nine pooled, 385 m. Read here continent by continent, since a world's cratons pooled
 * whole are several continents' shields at their own heights, as Earth's nine are.
 *
 * On 455d43f1 the cratons carried 550 m of relief and every world's continents read 490 m or more.
 */
class ShieldReliefTest {

    @Test
    fun `the shields are as flat as Earth's continents' shields`() {
        val spreads = ArrayList<Double>()
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)
            val world = SharedWorlds.world(config)
            val history = TectonicHistory.run(config)
            val crustMap = CrustMap.read(config, history)
            val share = world.plates.continentalShare.data
            val heat = PlateStage.backArcHeatMetres(config, crustMap, share, Isostasy.Columns(config.isostasy))
            val elevation = DoubleArray(share.size) { config.scale.altitudeAtField(world.plates.height.data[it]).toDouble() }
            val crust = BooleanArray(share.size) { share[it] >= CONTINENT_SHARE }
            val edgeKm = InlandWater.distanceKm(config, BooleanArray(share.size) { !crust[it] })
            val none = OrogenyKind.NONE.ordinal
            val label = InlandWater.labels(config.width, config.height, crust)
            val area = HashMap<Int, Double>()
            val sum = HashMap<Int, Double>()
            val squares = HashMap<Int, Double>()
            for (cell in share.indices) {
                val interior = share[cell] >= WHOLLY_CONTINENTAL && edgeKm[cell] > INTERIOR_KM && heat[cell] < HEAT_LEFT_METRES &&
                    crustMap.riftAgeMyr[cell] < 0f && crustMap.orogenyKind[cell] == none
                if (!interior) continue
                val weight = cos(PI / 2 - (cell / config.width + 0.5) / config.height * PI)
                area.merge(label[cell], weight, Double::plus)
                sum.merge(label[cell], weight * elevation[cell], Double::plus)
                squares.merge(label[cell], weight * elevation[cell] * elevation[cell], Double::plus)
            }
            val cellKm2 = config.cellWidthKm * config.cellHeightKm
            for (continent in area.keys.sortedByDescending { area.getValue(it) }) {
                val weight = area.getValue(continent)
                if (weight * cellKm2 < LEAST_SHIELD_KM2) continue
                val mean = sum.getValue(continent) / weight
                val spread = sqrt(maxOf(0.0, squares.getValue(continent) / weight - mean * mean))
                spreads.add(spread)
                println("SHIELDS seed %d: a continent's craton interiors over %.1f million km2 spread %.0f m about %.0f m".format(Locale.ROOT, seed, weight * cellKm2 / 1e6, spread, mean))
            }
        }
        val sorted = spreads.sorted()
        val median = (sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2.0
        println("SHIELDS the standard four's %d continents: median spread %.0f m (Earth's continents %.0f to %.0f m)".format(Locale.ROOT, spreads.size, median, EARTH_LEAST_METRES, EARTH_MOST_METRES))
        assertTrue("the continents' shields spread $median m at the median", median in EARTH_LEAST_METRES..EARTH_MOST_METRES)
    }

    private companion object {
        const val CONTINENT_SHARE = 0.5f

        /**
         * TH1-1c's craton interior, kept as it read so the two chunks' figures compare: a share of
         * continent of 0.99 or more, farther than 400 km from the crust's edge, and less than 50 m of
         * back-arc buoyancy left in it.
         */
        const val WHOLLY_CONTINENTAL = 0.99f
        const val INTERIOR_KM = 400.0
        const val HEAT_LEFT_METRES = 50f

        /** A continent's shields are read where its craton interiors cover at least this much, km²: Earth's smallest pool, Australia's, 1.51 million. */
        const val LEAST_SHIELD_KM2 = 1.5e6

        const val EARTH_LEAST_METRES = 134.0
        const val EARTH_MOST_METRES = 439.0
    }
}
