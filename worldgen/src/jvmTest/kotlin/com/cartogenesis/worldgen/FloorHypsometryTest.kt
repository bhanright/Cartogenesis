package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Isostasy
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The ocean's floor stands as deep as Earth's (docs/DESIGN_LEDGER.md, TH1-3): the ocean the planet's
 * water fills has Earth's mean depth and Earth's share of deep floor, each within the spread of
 * Earth's three oceans read on ETOPO5 averaged onto the same 512 rows, the Pacific, the Atlantic
 * and the Indian taken between 60 S and 60 to 65 N and divided at 70 W, 20 E and 120 E.
 *
 * The sea now stands where the water fills the basins, so a floor that stands too deep holds the
 * water in too little ocean, and one too shallow spreads it over too much: the floor is checked
 * before the cut is trusted. Read over the standard four pooled, as Earth's three oceans are one
 * dispersal's: a world's own floor is older or younger as its cycle stands, and an assembled
 * world's old floor stands deeper, as Pangaea's did (`SeaByPhaseTest`); seed 1234, one continent
 * holding most of its crust, reads 0.834 of its ocean deeper than 3,000 m.
 *
 * On 455d43f1 the worlds' oceans at 71% of the surface held 1.44e9 to 1.54e9 km³ against Earth's
 * 1.33e9, the floor's old branch (Parsons and Sclater's) deeper than Crosby and McKenzie's and no
 * sediment on it. That floor read inside the bars there, cut at the old share; the control below
 * puts it back under the planet's water, which is how the floor is cut now, and the guard must
 * fail it (docs/DESIGN_LEDGER.md, TH1-3b).
 */
class FloorHypsometryTest {

    @Test
    fun `the ocean floor stands as deep as Earth's oceans`() {
        val readings = SharedWorlds.STANDARD_SEEDS.map { seed ->
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            read(world.sea, world.config).also {
                println(
                    "FLOOR seed %d at %d rows: the ocean's mean depth %.0f m (Earth's oceans %.0f to %.0f), deeper than %.0f m %.3f of it (Earth's %.3f to %.3f)"
                        .format(Locale.ROOT, seed, SharedWorlds.DETAIL_ROWS, it.meanDepth, EARTH_MEAN_DEPTH_LEAST, EARTH_MEAN_DEPTH_MOST, DEEP_METERS, it.deepShare, EARTH_DEEP_SHARE_LEAST, EARTH_DEEP_SHARE_MOST)
                )
            }
        }
        val pooled = Floor.pooled(readings)
        println("FLOOR the four pooled: mean depth %.0f m, deeper than %.0f m %.3f".format(Locale.ROOT, pooled.meanDepth, DEEP_METERS, pooled.deepShare))
        val complaints = complaintsAbout(pooled)
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())
    }

    /**
     * The control: the same four worlds' ground with the ocean floor put back on Parsons and
     * Sclater's curve and its pelagic sediment taken off, the floor the generator had until TH1-3,
     * and the planet's water poured on it again. The guard must fail it, or it is not holding the
     * floor's depth.
     */
    @Test
    fun `the guard fails the old floor under the same water`() {
        val readings = SharedWorlds.STANDARD_SEEDS.map { seed ->
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            read(SeaLevelStage.oceanHoldingTheWater(onTheOldFloor(world), world.config), world.config)
        }
        val pooled = Floor.pooled(readings)
        println("FLOOR CONTROL the four pooled on the old floor: mean depth %.0f m, deeper than %.0f m %.3f".format(Locale.ROOT, pooled.meanDepth, DEEP_METERS, pooled.deepShare))
        assertTrue("the guard passes the old floor under the same water, so it is not holding the floor", complaintsAbout(pooled).isNotEmpty())
    }

    /** An ocean's area, its depth summed over it and its area deeper than [DEEP_METERS], each cell weighing its row's cosine. */
    private class Floor(val area: Double, val depthSum: Double, val deep: Double) {
        val meanDepth: Double get() = depthSum / area
        val deepShare: Double get() = deep / area

        companion object {
            fun pooled(readings: List<Floor>) = Floor(readings.sumOf { it.area }, readings.sumOf { it.depthSum }, readings.sumOf { it.deep })
        }
    }

    /** The ocean [sea] draws on [config]'s world. */
    private fun read(sea: SeaLevelResult, config: WorldGenConfig): Floor {
        val width = config.width
        val height = config.height
        var area = 0.0
        var depthSum = 0.0
        var deep = 0.0
        for (cell in sea.isLand.indices) {
            if (sea.isLand[cell]) continue
            val weight = cos(PI / 2 - (cell / width + 0.5) / height * PI)
            val depthMeters = maxOf(0.0, -config.scale.metresBelowShoreline(sea.relativeElevation.data[cell]).toDouble())
            area += weight
            depthSum += weight * depthMeters
            if (depthMeters >= DEEP_METERS) deep += weight
        }
        return Floor(area, depthSum, deep)
    }

    private fun complaintsAbout(floor: Floor): List<String> {
        val complaints = ArrayList<String>()
        if (floor.meanDepth !in EARTH_MEAN_DEPTH_LEAST..EARTH_MEAN_DEPTH_MOST) complaints.add("the four's ocean is ${floor.meanDepth} m deep on the mean")
        if (floor.deepShare !in EARTH_DEEP_SHARE_LEAST..EARTH_DEEP_SHARE_MOST) complaints.add("the four's ocean is ${floor.deepShare} deeper than $DEEP_METERS m")
        return complaints
    }

    /**
     * [world]'s finished ground with every cell's ocean floor moved from Crosby and McKenzie's curve
     * with its pelagic sediment to Parsons and Sclater's bare one, in the ocean floor's share of the
     * cell, in the height field's units: a column under water moves by that share of the change in
     * its oceanic part's depth ([Isostasy.Columns.altitudeMetres]).
     */
    private fun onTheOldFloor(world: WorldMap): FloatField {
        val config = world.config
        val scale = config.scale
        val columns = Isostasy.Columns(config.isostasy)
        val sea = world.sea
        val share = world.plates.continentalShare.data
        val age = world.plates.seafloorAgeMyr.data
        val width = config.width
        val height = config.height
        return FloatField(width, height, FloatArray(share.size) { cell ->
            val ground = sea.shorelineHeight + sea.relativeElevation.data[cell] * if (sea.isLand[cell]) scale.landHalfOfField else scale.seaHalfOfField
            val latitudeDegrees = 90.0 - (cell / width + 0.5) * 180.0 / height
            val years = age[cell].coerceAtLeast(0f)
            val oldDepth = minOf(
                OLD_RIDGE_METERS + OLD_SUBSIDENCE_METERS_PER_ROOT_MYR * sqrt(years),
                OLD_ASYMPTOTE_METERS - OLD_RANGE_METERS * exp(-years / OLD_PLATE_TIME_MYR)
            )
            val newDepth = -columns.seafloorDepthMetres(years)
            val moveMetres = (1f - share[cell]) * (oldDepth - newDepth + columns.pelagicSedimentRiseMetres(years, latitudeDegrees))
            ground - moveMetres / scale.reliefSpanMetres
        })
    }

    private companion object {
        /**
         * Parsons and Sclater's curve, the floor until TH1-3 (*An analysis of the variation of ocean
         * floor bathymetry and heat flow with age*, JGR 82, 1977): `2,500 + 350 sqrt(t)` and
         * `6,400 - 3,200 exp(-t / 62.8)`, the shallower of the two, meters.
         */
        const val OLD_RIDGE_METERS = 2_500f
        const val OLD_SUBSIDENCE_METERS_PER_ROOT_MYR = 350f
        const val OLD_ASYMPTOTE_METERS = 6_400f
        const val OLD_RANGE_METERS = 3_200f
        const val OLD_PLATE_TIME_MYR = 62.8f

        /** Deep floor: below the continental rise's foot at 3,000 m, the abyss and the trenches. */
        const val DEEP_METERS = 3_000.0

        /**
         * Earth's oceans on ETOPO5 averaged onto 512 rows (the TH1-3 probe): mean depth 3,610 m in
         * the Indian, 3,758 in the Atlantic and 3,973 in the Pacific (the whole ocean 3,702, against
         * Charette and Smith's 3,682 at 30 arc seconds); deeper than 3,000 m, 0.750, 0.766 and 0.820
         * of each (the whole 0.759).
         */
        const val EARTH_MEAN_DEPTH_LEAST = 3_610.0
        const val EARTH_MEAN_DEPTH_MOST = 3_973.0
        const val EARTH_DEEP_SHARE_LEAST = 0.750
        const val EARTH_DEEP_SHARE_MOST = 0.820
    }
}
