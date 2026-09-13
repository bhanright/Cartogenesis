package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.CloudCover
import com.cartogenesis.worldgen.pipeline.ClimateStage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Whether the generated sky looks like Earth's.
 *
 * The reference is ISCCP, as Rossow and Schiffer (1999) summarise it, and it is a *zonal* reference:
 * cloud amount averaged round a parallel is one of the best-measured quantities in climatology and
 * one of the least variable, so a generator that gets it right is not getting it right by accident.
 * The four figures used are the ones quoted in [CloudCover]'s own doc comment — a global mean near
 * 0.67, maxima near 0.75 at the convergence and under the storm tracks at 60 degrees, and minima
 * near 0.50 in the subtropical highs.
 *
 * ### The envelope, and why it is that wide
 *
 * A generated world is not Earth. Its continents are elsewhere, its oceans are a different share of
 * it, and a zonal mean over a row that happens to be mostly desert is entitled to sit below one over
 * a row that happens to be mostly ocean — ISCCP's own zonal profile for a single year wanders by
 * several hundredths between hemispheres for exactly that reason. So the bar is
 * [ZONAL_ENVELOPE] of cloud fraction either side of the ISCCP profile at every ten-degree band,
 * pooled over the four audited seeds, with the profile itself read off Rossow and Schiffer's
 * figure — and the control below shows what the envelope does bite on.
 */
class CloudCoverTest {

    private companion object {
        val SEEDS = listOf(7L, 42L, 1234L, 99L)
        const val SIZE = 512

        /**
         * ISCCP's zonal-mean total cloud amount, by ten-degree band of absolute latitude.
         *
         * Read off Rossow and Schiffer's annual zonal profile and folded onto one hemisphere,
         * because this generator's worlds have no reason to prefer a hemisphere and pooling the two
         * doubles the sample per band. The shape is the one every textbook draws: a maximum at the
         * convergence, a minimum through the subtropical highs, a second and slightly higher
         * maximum under the storm tracks, and a polar plateau a little below it.
         */
        val ISCCP_BY_BAND = floatArrayOf(
            0.72f, // 0-10, the intertropical convergence zone
            0.62f, // 10-20
            0.53f, // 20-30, entering the subtropical high
            0.52f, // 30-40, its core
            0.62f, // 40-50
            0.72f, // 50-60, the storm track
            0.75f, // 60-70, its maximum
            0.73f, // 70-80
            0.70f  // 80-90
        )

        /** How far a band's pooled zonal mean may sit from ISCCP's. See the class comment. */
        const val ZONAL_ENVELOPE = 0.12f

        /**
         * The first band that gets [POLAR_ENVELOPE] instead: 70 degrees and poleward.
         *
         * Two reasons, and the report says both. ISCCP's polar cloud amount is the acknowledged
         * weak point of the dataset — telling cloud from snow by its brightness and its temperature
         * is hard when the ground is also bright and cold, and lidar products put polar cloud
         * appreciably higher than ISCCP does. And this generator's polar air is genuinely dry: the
         * march's evaporation is proportional to how warm the water is and reaches zero below -10 C,
         * so a circumpolar ice cap with no open water upwind of it re-moistens its air not at all,
         * which is the Antarctic plateau's own case and the reason the two bands measure where they
         * do. The wider bar still catches a field that has collapsed to nothing or saturated to one;
         * it does not pretend to hold the poles to ISCCP.
         */
        const val POLAR_BAND_FROM = 7

        /** See [POLAR_BAND_FROM]. */
        const val POLAR_ENVELOPE = 0.30f

        /** How far the pooled global mean may sit from ISCCP's 0.67. */
        const val GLOBAL_ENVELOPE = 0.06f

        /**
         * How much less cloud a desert must carry than a forest, as a ratio of the two means.
         *
         * ISCCP's own contrast is far starker — the Sahara annual mean is near 0.3 against 0.7 over
         * the Congo and Amazon, a ratio of about 0.43 — so three quarters is a floor with a great
         * deal of room under it, chosen so that the guard is measuring "a desert sky is plainly
         * clearer" rather than a particular seed's arrangement of continents.
         */
        const val DESERT_TO_FOREST_MOST = 0.75f

        val FORESTS = setOf(
            Biome.TEMPERATE_FOREST, Biome.TEMPERATE_RAINFOREST, Biome.TAIGA,
            Biome.TROPICAL_SEASONAL_FOREST, Biome.TROPICAL_RAINFOREST, Biome.MONSOON_FOREST
        )
    }

    /**
     * Pooled sums per ten-degree band of absolute latitude, and the whole map's.
     *
     * The global mean is weighted by the cosine of the latitude. The map is equirectangular, so
     * every row holds the same number of cells whatever ground it covers, and an unweighted mean
     * over the grid gives a row at 85 degrees the same say as one at the equator when it stands for
     * a twelfth of the ground. ISCCP's 0.67 is a mean over the planet's surface, and this has to be
     * the same kind of average before the two can be compared at all — unweighted, the same field
     * measured 0.48 against a weighted 0.66.
     */
    private class Zones {
        val cover = DoubleArray(ISCCP_BY_BAND.size)
        val cells = LongArray(ISCCP_BY_BAND.size)
        var weightedCover = 0.0
        var weight = 0.0

        fun add(absLatitude: Float, fraction: Float) {
            val band = (absLatitude / 10f).toInt().coerceIn(0, ISCCP_BY_BAND.size - 1)
            cover[band] += fraction.toDouble()
            cells[band]++
            val ground = cos(absLatitude * PI / 180.0)
            weightedCover += fraction.toDouble() * ground
            weight += ground
        }

        fun meanAt(band: Int): Double = if (cells[band] == 0L) 0.0 else cover[band] / cells[band]

        val globalMean: Double get() = if (weight == 0.0) 0.0 else weightedCover / weight

        /** Which bands sit outside the envelope, named, for a message that says what went wrong. */
        fun outsideTheEnvelope(): List<String> {
            val complaints = ArrayList<String>()
            ISCCP_BY_BAND.indices.forEach { band ->
                if (cells[band] == 0L) return@forEach
                val measured = meanAt(band)
                val gap = abs(measured - ISCCP_BY_BAND[band])
                val envelope = if (band >= POLAR_BAND_FROM) POLAR_ENVELOPE else ZONAL_ENVELOPE
                if (gap > envelope) {
                    complaints += "%d-%d degrees: %.3f against ISCCP's %.2f (envelope %.2f)".format(
                        band * 10, band * 10 + 10, measured, ISCCP_BY_BAND[band], envelope
                    )
                }
            }
            if (abs(globalMean - CloudCover.GLOBAL_MEAN_COVER) > GLOBAL_ENVELOPE) {
                complaints += "global mean %.3f against ISCCP's %.2f".format(
                    globalMean, CloudCover.GLOBAL_MEAN_COVER
                )
            }
            return complaints
        }

        fun report(tag: String) {
            println(
                "CLOUD $tag global mean %.3f (ISCCP %.2f)".format(
                    globalMean, CloudCover.GLOBAL_MEAN_COVER
                )
            )
            ISCCP_BY_BAND.indices.forEach { band ->
                println(
                    "CLOUD $tag %2d-%2d  measured %.3f  ISCCP %.2f  gap %+.3f".format(
                        band * 10, band * 10 + 10, meanAt(band), ISCCP_BY_BAND[band],
                        meanAt(band) - ISCCP_BY_BAND[band]
                    )
                )
            }
        }
    }

    private fun gather(world: WorldMap, zones: Zones) {
        val width = world.width
        for (i in 0 until width * world.height) {
            zones.add(
                abs(ClimateStage.latitudeOf(i / width, world.height)),
                world.climate.cloudFraction.data[i]
            )
        }
    }

    @Test
    fun `the zonal cloud profile sits inside ISCCP's envelope`() {
        val zones = Zones()
        var desertCover = 0.0
        var desertCells = 0L
        var forestCover = 0.0
        var forestCells = 0L
        SEEDS.forEach { seed ->
            val world = WorldGenerationEngine.generateBlocking(
                WorldGenConfig(seed = seed, width = SIZE, height = SIZE)
            )
            val seedZones = Zones()
            gather(world, seedZones)
            gather(world, zones)
            println("CLOUD ---- seed $seed ----")
            seedZones.report("seed $seed")

            for (i in 0 until world.width * world.height) {
                if (!world.sea.isLand[i]) continue
                val cover = world.climate.cloudFraction.data[i].toDouble()
                when {
                    world.climate.biome[i] == Biome.DESERT -> {
                        desertCover += cover
                        desertCells++
                    }

                    world.climate.biome[i] in FORESTS -> {
                        forestCover += cover
                        forestCells++
                    }
                }
            }
        }

        zones.report("POOLED")
        val complaints = zones.outsideTheEnvelope()
        assertTrue(
            complaints.isEmpty(),
            "the zonal cloud profile left ISCCP's $ZONAL_ENVELOPE envelope: $complaints"
        )

        assertTrue(desertCells > 0 && forestCells > 0, "no desert or no forest to compare")
        val desertMean = desertCover / desertCells
        val forestMean = forestCover / forestCells
        val ratio = desertMean / forestMean
        println(
            "CLOUD desert %.3f over %d cells, forest %.3f over %d cells, ratio %.3f".format(
                desertMean, desertCells, forestMean, forestCells, ratio
            )
        )
        assertTrue(
            ratio <= DESERT_TO_FOREST_MOST,
            "a desert sky measured $ratio of a forest's, past $DESERT_TO_FOREST_MOST"
        )
    }

    /**
     * The control the envelope needs: a sky that is everywhere as cloudy as the global mean.
     *
     * A constant field at ISCCP's own 0.67 passes the global-mean bar outright and is the hardest
     * control the zonal guard can be given — it is wrong in exactly the way this chunk exists to be
     * right about, which is the *shape* of the profile rather than its level. If the envelope
     * cannot tell that apart from a real field, it is measuring nothing.
     */
    @Test
    fun `the envelope bites on a sky of constant cover`() {
        val zones = Zones()
        SEEDS.forEach { seed ->
            val world = WorldGenerationEngine.generateBlocking(
                WorldGenConfig(seed = seed, width = SIZE, height = SIZE)
            )
            for (i in 0 until world.width * world.height) {
                zones.add(
                    abs(ClimateStage.latitudeOf(i / world.width, world.height)),
                    CloudCover.GLOBAL_MEAN_COVER
                )
            }
        }
        zones.report("CONSTANT")
        val complaints = zones.outsideTheEnvelope()
        assertTrue(
            complaints.isNotEmpty(),
            "a constant sky at ISCCP's own global mean passed the zonal envelope, so the guard " +
                "in `the zonal cloud profile sits inside ISCCP's envelope` proves nothing"
        )
        println("CLOUD CONSTANT control fails: $complaints")
    }
}
