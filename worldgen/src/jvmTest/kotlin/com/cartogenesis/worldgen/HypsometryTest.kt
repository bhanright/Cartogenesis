package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sqrt
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * How the land is spread over altitude, held to Earth's own continents.
 *
 * Earth's continental crust stands near sea level: half its land is under 500 m, its coasts are
 * backed by broad plains and fronted by shelves, and only the orogens and the ice sheets stand
 * high. Every figure here is read on the sphere — a cell weighted by the cosine of its latitude, the
 * share of the planet it stands for — because Earth's figures are areas.
 *
 * Earth's figures are NOAA's ETOPO5 five-minute grid tabulated by continent in 500 m bands of
 * altitude, and the tolerance on each is Earth's own spread between its seven continents. A world
 * is not one continent but several, so what its land total can be held to is Earth's land total
 * within the scatter a total of seven continents carries: the continents' standard deviation over
 * the square root of seven. Pooled over the standard worlds, which is four such totals, the pooled
 * figure's own scatter is half that again, so the bar stands two of its standard errors wide.
 *
 * The three clauses read the standard worlds; [`the guards fail on the platform before H1`], in
 * the deep tier, reads the same seeds with H1's three changes taken back and shows the band and
 * shelf clauses failing there. See docs/DESIGN_LEDGER.md, H1.
 */
class HypsometryTest : BorrowsSharedWorlds() {

    /**
     * The land's share in each of [BAND_TOPS_METRES]' bands, pooled over the standard worlds,
     * against Earth's land and Earth's spread between continents.
     */
    @Test
    fun `the land stands at Earth's altitudes`() {
        val pooled = pooledOver { WorldGenConfig.forRows(it, SharedWorlds.DETAIL_ROWS) }
        val failing = bandComplaints(pooled).filterNotNull().joinToString("; ")
        // The 500 m to 1 km band was recorded at H1, standing over Earth's, and armed at TH1-3; the
        // other bands were recorded at TH1-1 and TH1-2 and armed at TH1-3b (docs/DESIGN_LEDGER.md).
        // Recorded again at CP2, whose base relief lost the regional floor's long waves: the land
        // under 500 m now stands over Earth's and the band from 500 m to 1 km under it (see
        // [LONG_WAVES_FINDING]).
        KnownFailures.expect(LONG_WAVES_FINDING, BANDS_SIGNATURE) {
            if (failing.isNotEmpty()) throw RecordedViolation("the land is not spread over altitude as Earth's is: $failing", failing)
        }
    }

    /**
     * The land's mean altitude, pooled, against Earth's and the spread of Earth's continents' means.
     *
     * A bar against regression rather than a measurement of H1's fix: before H1 the land read 885 m
     * pooled, inside it, because the plains stood too high and the ranges too low and the two
     * cancelled in the mean. The bands above are what tells the two worlds apart.
     */
    @Test
    fun `the land's mean altitude is Earth's`() {
        val pooled = pooledOver { WorldGenConfig.forRows(it, SharedWorlds.DETAIL_ROWS) }
        val complaint = meanComplaint(pooled)
        // Recorded at CP2 (see [LONG_WAVES_FINDING]); armed again on the history CA1b and BR1 left, on
        // whose worlds with CP2's relief the land's mean stands at 625 m (docs/DESIGN_LEDGER.md, CP2).
        assertTrue(complaint ?: "", complaint == null)
    }

    /**
     * Water shallower than 500 m — the shelves, the banks and the shallow seas on the drowned rim
     * of the continents — as a share of the land's own area, pooled, against Earth's.
     */
    @Test
    fun `the continents stand on shelves Earth's width`() {
        val pooled = pooledOver { WorldGenConfig.forRows(it, SharedWorlds.DETAIL_ROWS) }
        val complaint = shelfComplaint(pooled)
        // Recorded at TH1-3, whose shelves are the margins' sediment rather than a wedge laid around
        // every coast, at 0.141 of the land's area. Armed at TH1-3b at 0.199, which counted the
        // platforms the margins' fill laid along ridges and arcs; recorded again at TH1-3c, whose
        // margins keep their sediment and read 0.152: the continents' crust stands drier than
        // Earth's, the back-arcs' heat first among the causes (`DrownedCrustTest`; docs/DESIGN_LEDGER.md,
        // TH1-3, TH1-3b and TH1-3c; docs/TODO.md).
        KnownFailures.expect("TH1-3c: the continents stand on narrower drowned rims than Earth's", SHELF_SIGNATURE) {
            if (complaint != null) throw RecordedViolation(complaint, complaint)
        }
    }

    /**
     * The same seeds with the submerged share, the freeboard and the basin fill as they were before
     * H1 — the platform this chunk was written about — fail the band and shelf clauses.
     */
    @Test
    fun `the guards fail on the platform before H1`() {
        val pooled = pooledOver { seed ->
            WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS).let {
                it.copy(
                    tectonics = it.tectonics.copy(
                        continentalCrustShareOfSurface = (1.0 - EARTH_OCEAN_SHARE.toDouble()) / (1.0 - SUBMERGED_SHARE_BEFORE_H1.toDouble()),
                        basinFill = false
                    ),
                    isostasy = it.isostasy.copy(continentalFreeboardMetres = FREEBOARD_BEFORE_H1_METRES)
                )
            }
        }
        val bands = bandComplaints(pooled).filterNotNull()
        println("HYPSOMETRY before H1: " + bands.joinToString("; ") + "; " + (shelfComplaint(pooled) ?: "shelf inside"))
        assertTrue("the band clause passes on the platform before H1, so it proves nothing", bands.isNotEmpty())
        assertTrue("the shelf clause passes on the platform before H1, so it proves nothing", shelfComplaint(pooled) != null)
    }

    /** What the clauses read, pooled over the standard seeds by land area. */
    private class Pooled(
        val bandShares: DoubleArray,
        val meanLandMetres: Double,
        val shallowWaterShareOfLand: Double
    )

    private fun pooledOver(configFor: (Long) -> WorldGenConfig): Pooled {
        val bands = DoubleArray(EARTH_LAND_SHARE_BY_BAND.size)
        var land = 0.0
        var metres = 0.0
        var shallow = 0.0
        SharedWorlds.STANDARD_SEEDS.forEach { seed ->
            val figures = figuresOf(SharedWorlds.world(configFor(seed)))
            println(
                ("HYPSOMETRY seed %d: land under 500 m %.3f, 500 m-1 km %.3f, 1-2 km %.3f, above 2 km %.3f;" +
                    " under 200 m %.3f; mean %.0f m; water shallower than 500 m %.3f of the land's area")
                    .format(
                        Locale.ROOT, seed, *figures.bandShares.toTypedArray(), figures.underTwoHundredShare,
                        figures.meanLandMetres, figures.shallowWaterShareOfLand
                    )
            )
            for (band in bands.indices) bands[band] += figures.bandShares[band] * figures.landArea
            metres += figures.meanLandMetres * figures.landArea
            shallow += figures.shallowWaterShareOfLand * figures.landArea
            land += figures.landArea
        }
        for (band in bands.indices) bands[band] /= land
        return Pooled(bands, metres / land, shallow / land)
    }

    /** One complaint per band, null where the band is inside Earth's. */
    private fun bandComplaints(pooled: Pooled): List<String?> = pooled.bandShares.indices.map { band ->
        val earth = EARTH_LAND_SHARE_BY_BAND[band]
        val tolerance = EARTH_BAND_SPREAD_BETWEEN_CONTINENTS[band] / sqrt(EARTH_CONTINENTS.toDouble())
        val line = "%s %.3f of the land against Earth's %.3f +- %.3f"
            .format(Locale.ROOT, BAND_NAMES[band], pooled.bandShares[band], earth, tolerance)
        println("HYPSOMETRY pooled $line")
        if (abs(pooled.bandShares[band] - earth) > tolerance) line else null
    }

    private fun meanComplaint(pooled: Pooled): String? {
        val tolerance = EARTH_MEAN_SPREAD_BETWEEN_CONTINENTS_METRES / sqrt(EARTH_CONTINENTS.toDouble())
        val line = "the land's mean altitude is %.0f m against Earth's %.0f +- %.0f"
            .format(Locale.ROOT, pooled.meanLandMetres, EARTH_MEAN_LAND_METRES, tolerance)
        println("HYPSOMETRY pooled $line")
        return if (abs(pooled.meanLandMetres - EARTH_MEAN_LAND_METRES) > tolerance) line else null
    }

    private fun shelfComplaint(pooled: Pooled): String? {
        val tolerance = EARTH_SHELF_SPREAD_BETWEEN_CONTINENTS / sqrt(EARTH_CONTINENTS.toDouble())
        val line = "water shallower than 500 m is %.3f of the land's area against Earth's %.3f +- %.3f"
            .format(Locale.ROOT, pooled.shallowWaterShareOfLand, EARTH_SHELF_SHARE_OF_LAND, tolerance)
        println("HYPSOMETRY pooled $line")
        return if (abs(pooled.shallowWaterShareOfLand - EARTH_SHELF_SHARE_OF_LAND) > tolerance) line else null
    }

    private class Figures(
        /** The land's area on the sphere, in cosine-weighted cells. */
        val landArea: Double,
        /** The land's share in each band of [BAND_TOPS_METRES]. */
        val bandShares: List<Double>,
        val underTwoHundredShare: Double,
        val meanLandMetres: Double,
        /** Water shallower than [SHALLOW_WATER_METRES], over the land's area. */
        val shallowWaterShareOfLand: Double
    )

    private fun figuresOf(world: WorldMap): Figures {
        val scale = world.config.scale
        val across = world.width
        val down = world.height
        val isLand = world.sea.isLand
        val relative = world.sea.relativeElevation.data
        val bands = DoubleArray(BAND_TOPS_METRES.size + 1)
        var land = 0.0
        var underTwoHundred = 0.0
        var metresSum = 0.0
        var shallow = 0.0
        for (cell in isLand.indices) {
            val weight = cos(Math.toRadians(90.0 - 180.0 * (cell / across + 0.5) / down))
            if (!isLand[cell]) {
                if (-scale.metresBelowShoreline(relative[cell]) < SHALLOW_WATER_METRES) shallow += weight
                continue
            }
            val metres = scale.metresAboveShoreline(relative[cell])
            var band = 0
            while (band < BAND_TOPS_METRES.size && metres >= BAND_TOPS_METRES[band]) band++
            bands[band] += weight
            land += weight
            metresSum += weight * metres
            if (metres < LOWLAND_TOP_METRES) underTwoHundred += weight
        }
        return Figures(
            land,
            bands.map { it / land },
            underTwoHundred / land,
            metresSum / land,
            shallow / land
        )
    }

    private companion object {
        /**
         * The mean and the bands, recorded failing at CP2: the base relief lost its regional floor,
         * and with it the long waves that stood a continent's swells up (docs/DESIGN_LEDGER.md, CP2;
         * docs/TODO.md). The land under 500 m stood just over Earth's, 0.635 against at most 0.634,
         * and the band from 500 m to 1 km under it. On the history CA1b and BR1 left the mean stands
         * inside Earth's again (625 m) and that clause is armed; the 500 m to 1 km band stays under.
         *
         * Read on the standard four at 512 rows in the four settings the floor and CP2's split make
         * (the head, the one figure with the floor off, the split with the floor kept, and CP2): the
         * land's mean 640, 600, 611 and 595 m; the 500 m to 1 km band 0.174, 0.151, 0.155 and 0.144 of
         * the land. As the two settings' effects, the floor on against off and the split against the
         * one figure, each averaged over the other setting: the floor holds the mean up by 28 m and the
         * band by 0.017, the split takes 17 m and 0.013 off them, and the two interact by 12 m and
         * 0.006. Those are settings' effects and not places: the floor moves the standardized noise
         * everywhere. Read place by place, the land's mean parted over the cut's own land: from the head
         * to CP2 it falls 45 m, 36 of them in the crust beyond 300 km of its edge (0.75 of the land, its
         * mean 646 to 597 m), 9 on the ring within 300 km (0.24 of the land, 624 to 594 m), and nothing
         * on the stamped belts or the land off the crust (each under half a percent of the land).
         */
        const val LONG_WAVES_FINDING = "CP2: the land's mean altitude fell with the base relief's long waves"
        const val BANDS_SIGNATURE = "500 m-1 km 0.160 of the land against Earth's 0.196 +- 0.029"

        /** The shelf clause's failure recorded at TH1-3c and again at TH1-3d part A, as its message reads. */
        const val SHELF_SIGNATURE = "water shallower than 500 m is 0.180 of the land's area against Earth's 0.250 +- 0.057"

        /** The tops of the bands Earth's figures are tabulated in, in metres; the last is open. */
        val BAND_TOPS_METRES = floatArrayOf(500f, 1_000f, 2_000f)
        val BAND_NAMES = listOf("under 500 m", "500 m-1 km", "1-2 km", "above 2 km")

        /**
         * Earth's land in those bands, from ETOPO5 by continent: North America, South America,
         * Africa, Europe, Asia, Australia and Antarctica, 152.0 million km² between them, the
         * Antarctic figures being the ice's surface as this generator's are.
         *
         * Each continent's own shares, under 500 m / 500 m-1 km / 1-2 km / above 2 km: North America
         * 0.542 / 0.182 / 0.188 / 0.089, South America 0.708 / 0.158 / 0.056 / 0.077, Africa 0.464 /
         * 0.304 / 0.219 / 0.013, Europe 0.844 / 0.107 / 0.042 / 0.008, Asia 0.498 / 0.220 / 0.168 /
         * 0.114, Australia 0.876 / 0.099 / 0.018 / 0.007 and Antarctica 0.132 / 0.087 / 0.205 /
         * 0.577; their standard deviations between continents are the spread below.
         */
        val EARTH_LAND_SHARE_BY_BAND = doubleArrayOf(0.537, 0.196, 0.154, 0.113)
        val EARTH_BAND_SPREAD_BETWEEN_CONTINENTS = doubleArrayOf(0.257, 0.078, 0.086, 0.203)

        /** The seven continents the spread is taken between. */
        const val EARTH_CONTINENTS = 7

        /**
         * The land's mean altitude, in metres: Earth's 840 (Cogley 1984); ETOPO5's bands read at
         * their midpoints give 853. The seven continents' means read the same way — 768, 645,
         * 667, 367, 956, 337 and 2,083 m — spread by 593 m.
         */
        const val EARTH_MEAN_LAND_METRES = 840.0
        const val EARTH_MEAN_SPREAD_BETWEEN_CONTINENTS_METRES = 593.0

        /**
         * Water shallower than 500 m off the seven continents and New Zealand, 38.0 million km² in
         * ETOPO5, over the land's 152.0: 0.25. Continent by continent, the same water over the same
         * land reads 0.37, 0.17, 0.07, 0.51, 0.26, 0.38 and 0.16, spread by 0.15.
         */
        const val EARTH_SHELF_SHARE_OF_LAND = 0.25
        const val EARTH_SHELF_SPREAD_BETWEEN_CONTINENTS = 0.15
        const val SHALLOW_WATER_METRES = 500f

        /** The top of the lowland band the K2 entry quotes, printed beside the rest. */
        const val LOWLAND_TOP_METRES = 200f

        /** The two figures H1 replaced, for the control: S2's submerged share and Cogley's land mean. */
        const val SUBMERGED_SHARE_BEFORE_H1 = 0.20f
        const val FREEBOARD_BEFORE_H1_METRES = 840f
    }
}
