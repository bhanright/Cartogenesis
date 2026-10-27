package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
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
 * sediment on it.
 */
class FloorHypsometryTest {

    @Test
    fun `the ocean floor stands as deep as Earth's oceans`() {
        var pooledArea = 0.0
        var pooledDepth = 0.0
        var pooledDeep = 0.0
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            val config = world.config
            val width = config.width
            val height = config.height
            val land = world.sea.isLand
            var area = 0.0
            var depthSum = 0.0
            var deep = 0.0
            for (cell in land.indices) {
                if (land[cell]) continue
                val weight = cos(PI / 2 - (cell / width + 0.5) / height * PI)
                val depthMeters = maxOf(0.0, -config.scale.metresBelowShoreline(world.sea.relativeElevation.data[cell]).toDouble())
                area += weight
                depthSum += weight * depthMeters
                if (depthMeters >= DEEP_METERS) deep += weight
            }
            val meanDepth = depthSum / area
            val deepShare = deep / area
            println(
                "FLOOR seed %d at %d rows: the ocean's mean depth %.0f m (Earth's oceans %.0f to %.0f), deeper than %.0f m %.3f of it (Earth's %.3f to %.3f)"
                    .format(Locale.ROOT, seed, SharedWorlds.DETAIL_ROWS, meanDepth, EARTH_MEAN_DEPTH_LEAST, EARTH_MEAN_DEPTH_MOST, DEEP_METERS, deepShare, EARTH_DEEP_SHARE_LEAST, EARTH_DEEP_SHARE_MOST)
            )
            pooledArea += area
            pooledDepth += depthSum
            pooledDeep += deep
        }
        val meanDepth = pooledDepth / pooledArea
        val deepShare = pooledDeep / pooledArea
        println("FLOOR the four pooled: mean depth %.0f m, deeper than %.0f m %.3f".format(Locale.ROOT, meanDepth, DEEP_METERS, deepShare))
        val complaints = ArrayList<String>()
        if (meanDepth !in EARTH_MEAN_DEPTH_LEAST..EARTH_MEAN_DEPTH_MOST) complaints.add("the four's ocean is $meanDepth m deep on the mean")
        if (deepShare !in EARTH_DEEP_SHARE_LEAST..EARTH_DEEP_SHARE_MOST) complaints.add("the four's ocean is $deepShare deeper than $DEEP_METERS m")
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())
    }

    private companion object {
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
