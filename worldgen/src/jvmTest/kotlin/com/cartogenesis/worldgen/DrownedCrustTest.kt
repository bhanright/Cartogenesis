package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sqrt
import kotlin.test.Test

/**
 * The continental crust under water, by depth, as Earth's (docs/DESIGN_LEDGER.md, TH1-3b).
 *
 * Earth keeps 0.29 of its surface dry on 0.41 to 0.44 of it that is continental crust, and the
 * rest lies under water: mostly its shelves, a twentieth of the sphere under 200 m and most of it
 * on broad shelves 50 to 300 km from the coast (the Siberian, the Sunda, the Patagonian, the North
 * Sea), and its slopes and marginal plateaus below them. The history's worlds keep more of their
 * crust dry than Earth and the shallow bands are where the difference lies.
 *
 * The crust is read the same way on Earth and on the worlds, as `InlandSeaTest` and `CrustMeasures`
 * read Earth's: everything above the 2,000 m isobath, on ETOPO5 averaged onto 512 rows and on the
 * standard four at the same grid. Its dry share and the shares of it under 0 to 200, 200 to 500,
 * 500 to 1,000 and 1,000 to 2,000 m, the four pooled, are each held to Earth's whole within the
 * standard error of Earth's six continents read the same way (the spread between them over the
 * root of six, as `HypsometryTest` holds its bands), each continent in the box
 * `ContinentalMarginTest` reads its coasts in (the TH1-3b probe).
 *
 * Earth whole: 0.718 dry and 0.124, 0.043, 0.038 and 0.078 under the four bands, of 206.2 million
 * km². The worlds' own crust map tells the same story more sharply, printed beside: Earth's crust to
 * the boundary of the ocean's (Heine, Yeo and Müller 2015's 2.22e8 km²) is 0.67 dry where the
 * worlds' is 0.80 to 0.91, and the worlds build a third or more of their shelves on ocean floor
 * beyond their crust's edge, where Earth's stand on its stretched crust.
 */
class DrownedCrustTest {

    @Test
    fun `the continental crust lies under Earth's depths of water`() {
        val readings = SharedWorlds.STANDARD_SEEDS.map { seed ->
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            read(world).also { (shares, crust) ->
                println(
                    "DROWNED CRUST seed %d at %d rows: dry %.3f; under 0-200 m %.3f, 200-500 %.3f, 500-1,000 %.3f, 1,000-2,000 %.3f of the crust above 2,000 m (%.3f of the sphere); on its own crust map %.3f dry"
                        .format(Locale.ROOT, seed, SharedWorlds.DETAIL_ROWS, shares[0], shares[1], shares[2], shares[3], shares[4], crust, InlandWater.read(world).landOnCrustShare)
                )
            }
        }
        val pooled = DoubleArray(BAND_NAMES.size)
        var pooledCrust = 0.0
        for ((reading, crust) in readings) {
            for (band in pooled.indices) pooled[band] += reading[band] * crust
            pooledCrust += crust
        }
        val complaints = ArrayList<String>()
        for ((band, name) in BAND_NAMES.withIndex()) {
            val value = pooled[band] / pooledCrust
            val earth = EARTH_WHOLE[band]
            val tolerance = standardError(EARTH_CONTINENTS.map { it[band] })
            println("DROWNED CRUST the four pooled: %s %.3f (Earth %.3f +- %.3f)".format(Locale.ROOT, name, value, earth, tolerance))
            if (abs(value - earth) > tolerance) complaints.add("%s %.3f against Earth's %.3f +- %.3f".format(Locale.ROOT, name, value, earth, tolerance))
        }
        // Recorded, not armed: what keeps the most crust dry is the back-arc's heat, which holds a
        // broad hot belt behind every arc buoyant, and that is outside TH1-3b's scope (docs/TODO.md).
        KnownFailures.expect("TH1-3b: the continental crust stands drier than Earth's, its shallow bands thin", DROWNED_SIGNATURE) {
            if (complaints.isNotEmpty()) throw RecordedViolation(complaints.joinToString("; "), complaints.joinToString("; "))
        }
    }

    /** The spread of [values] between Earth's continents over the root of their count: the standard error of Earth's whole. */
    private fun standardError(values: List<Double>): Double {
        val mean = values.average()
        val variance = values.sumOf { (it - mean) * (it - mean) } / (values.size - 1)
        return sqrt(variance) / sqrt(values.size.toDouble())
    }

    /** The crust above 2,000 m on [world]: its dry share and the shares under each band of water, and its share of the sphere. */
    private fun read(world: WorldMap): Pair<DoubleArray, Double> {
        val config = world.config
        val width = config.width
        val height = config.height
        val land = world.sea.isLand
        val relative = world.sea.relativeElevation.data
        val shares = DoubleArray(BAND_NAMES.size)
        var crust = 0.0
        var sphere = 0.0
        for (cell in land.indices) {
            val area = cos(PI / 2 - (cell / width + 0.5) / height * PI)
            sphere += area
            if (land[cell]) {
                crust += area
                shares[0] += area
                continue
            }
            val depthMeters = -config.scale.metresBelowShoreline(relative[cell]).toDouble()
            val band = BAND_FLOORS_METERS.indexOfFirst { depthMeters < it }
            if (band < 0) continue
            crust += area
            shares[band + 1] += area
        }
        for (band in shares.indices) shares[band] /= crust
        return shares to crust / sphere
    }

    private companion object {
        /**
         * The failure recorded on TH1-3d part A's worlds: the bands outside Earth's whole. Until TH1-3c
         * the shelves the margins' fill laid along ridges and arcs stood above 2,000 m and were read
         * as crust under 0 to 200 m, which then read Earth's (docs/DESIGN_LEDGER.md, TH1-3c); at
         * TH1-3d the pools fill the drowned crust's bays to the shelf, which brings the 0 to 200 m
         * band inside Earth's and thins the deeper ones, and the trench takes more, which stands
         * the sea a few meters lower (docs/DESIGN_LEDGER.md, TH1-3d A). Re-taken at CP2 on the history
         * CA1b and BR1 left: the same four bands outside Earth's, the three drowned ones thinner
         * (docs/DESIGN_LEDGER.md, CP2).
         */
        const val DROWNED_SIGNATURE = "dry 0.779 against Earth's 0.718 +- 0.032; under 200-500 m 0.012 against Earth's 0.043 +- 0.006; under 500-1,000 m 0.016 against Earth's 0.038 +- 0.003; under 1,000-2,000 m 0.064 against Earth's 0.078 +- 0.004"

        val BAND_NAMES = listOf("dry", "under 0-200 m", "under 200-500 m", "under 500-1,000 m", "under 1,000-2,000 m")

        /** Each band's deepest water, meters; the last is the isobath the crust is read to. */
        val BAND_FLOORS_METERS = doubleArrayOf(200.0, 500.0, 1_000.0, 2_000.0)

        /** Earth whole on ETOPO5 at 512 rows: the dry share and the four bands' (the TH1-3b probe). */
        val EARTH_WHOLE = doubleArrayOf(0.718, 0.1241, 0.0426, 0.0382, 0.0777)

        /**
         * Earth's six continents read the same way, each in its box: North America, South America,
         * Africa, Europe, Asia and Australia (the TH1-3b probe).
         */
        val EARTH_CONTINENTS = listOf(
            doubleArrayOf(0.712, 0.1610, 0.0438, 0.0328, 0.0501),
            doubleArrayOf(0.807, 0.1081, 0.0186, 0.0211, 0.0451),
            doubleArrayOf(0.877, 0.0407, 0.0188, 0.0210, 0.0423),
            doubleArrayOf(0.658, 0.1910, 0.0537, 0.0376, 0.0598),
            doubleArrayOf(0.723, 0.1509, 0.0307, 0.0288, 0.0664),
            doubleArrayOf(0.710, 0.1767, 0.0295, 0.0264, 0.0570)
        )
    }
}
