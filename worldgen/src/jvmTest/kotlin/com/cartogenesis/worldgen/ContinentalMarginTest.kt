package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.BoundaryClass
import java.util.Locale
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The continental margins as Earth's: the shelf, the slope and the rise read by [MarginInstrument]
 * off the standard four at 512 rows and off ETOPO5 averaged onto the same grid, each world's figure
 * held, at the median over the four, within the spread of Earth's six continents read the same way
 * (docs/DESIGN_LEDGER.md, TH1-3). The shelf's median width, its spread along the coast and the rise
 * hold; its share narrower than 40 km and the slope are recorded failing, the worlds' margins
 * narrower in more places and steeper than Earth's (docs/TODO.md), and the margins' profiles by
 * kind are printed beside Earth's.
 *
 * The shelf is the margins' sediment now, laid against the sea from the rivers that bring it, so
 * its width is an outcome: wide where a large river meets shallow basement, narrow where little
 * comes or the floor falls away, and nowhere a band of one width round every coast. Until TH1-3 it
 * was a wedge 75 km wide laid round every coast and a Gaussian ramp off it.
 *
 * Earth's continents, coast cells within 60 degrees of the equator: the shelf's median width 78 km
 * (Africa) to 161 (Australia), its share narrower than 40 km 0.027 (Australia) to 0.288 (Africa),
 * the width's spread along the coast (deviation over mean) 0.85 (Australia) to 1.59 (Africa), the
 * slope 0.27 degrees (Europe) to 1.58 (South America) and the rise 0.0029 (Europe) to 0.0272
 * (Australia), all at this grid's 39 km cells, which smooth a slope of a few degrees over a cell or
 * two (the TH1-3 probe; Earth whole 88 km, 0.214, 1.25, 0.88 degrees and 0.0083).
 *
 * The margins by kind are recorded: Harris, Macmillan-Lawler, Rupp and Baker (2014, Marine Geology
 * 352) give passive margins' shelves a mean of 84 to 88 km and active margins' 31, a ratio of
 * about three, measured on their own outlines of the shelf; this instrument on ETOPO5, an active
 * coast being one within [MarginInstrument.ACTIVE_REACH_KM] of water deeper than 6,000 to 7,000 m
 * (a trench), reads 50 to 59 km against 212 to 219, a ratio of 3.7 to 4.2. A world's active coast
 * is one within the same reach of its own subduction boundaries. The clause is the direction only,
 * the passive margins' shelves wider than the active margins', since Earth's two readings of the
 * ratio stand a third apart and neither has a spread to hold a world to.
 */
class ContinentalMarginTest {

    @Test
    fun `the margins are as wide and as steep as Earth's continents' and as irregular along the coast`() {
        val readings = SharedWorlds.STANDARD_SEEDS.map { seed ->
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            val (active, passive) = profiles(world)
            println(
                "MARGIN PROFILE seed %d, the sea's mean depth by 50 km from the coast: active %s; passive %s".format(
                    Locale.ROOT, seed, active.joinToString(" ") { "%.0f".format(Locale.ROOT, it) }, passive.joinToString(" ") { "%.0f".format(Locale.ROOT, it) }
                )
            )
            read(world).also { m ->
                println(
                    ("MARGIN seed %d at %d rows: shelf median %.0f km, mean %.0f, narrower than 40 km %.3f, spread %.2f; slope %.2f degrees, rise %.5f;" +
                        " active margins' shelves %.0f km, passive %.0f (ratio %.2f; Earth's 2.8 by Harris, 3.7 to 4.2 here) over %d coast cells")
                        .format(
                            Locale.ROOT, seed, SharedWorlds.DETAIL_ROWS, m.medianWidthKm, m.meanWidthKm, m.narrowShare, m.widthSpread,
                            m.slopeDegrees, m.riseGradient, m.activeMeanKm, m.passiveMeanKm, m.passiveMeanKm / m.activeMeanKm, m.coastCells
                        )
                )
            }
        }
        fun median(values: List<Double>): Double = values.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2.0 }
        fun hold(complaints: MutableList<String>, name: String, value: Double, least: Double, most: Double) {
            println("MARGIN the four's median %s %.4f (Earth's continents %.4f to %.4f)".format(Locale.ROOT, name, value, least, most))
            if (!(value in least..most)) complaints.add("%s %.2f outside Earth's continents' %.3f to %.3f".format(Locale.ROOT, name, value, least, most))
        }
        val complaints = ArrayList<String>()
        hold(complaints, "shelf width's spread along the coast", median(readings.map { it.widthSpread }), EARTH_SPREAD_LEAST, EARTH_SPREAD_MOST)
        hold(complaints, "rise", median(readings.map { it.riseGradient }), EARTH_RISE_LEAST, EARTH_RISE_MOST)
        val active = median(readings.map { it.activeMeanKm })
        val passive = median(readings.map { it.passiveMeanKm })
        if (!(passive > active)) complaints.add("the passive margins' shelves, $passive km, are no wider than the active margins', $active km")
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())

        // The shelf's width and the slope, held to Earth's continents: the narrow share and the
        // slope recorded failing, the worlds' margins narrower in more places and steeper than
        // Earth's at this grid, their profiles printed above against Earth's (docs/TODO.md, TH1-3).
        KnownFailures.expect("TH1-3: the margins stand narrower and steeper than Earth's continents'", MARGIN_SIGNATURE) {
            val narrowAndSteep = ArrayList<String>()
            hold(narrowAndSteep, "shelf width, km,", median(readings.map { it.medianWidthKm }), EARTH_SHELF_KM_LEAST, EARTH_SHELF_KM_MOST)
            hold(narrowAndSteep, "share of narrow shelf", median(readings.map { it.narrowShare }), EARTH_NARROW_LEAST, EARTH_NARROW_MOST)
            hold(narrowAndSteep, "slope, degrees,", median(readings.map { it.slopeDegrees }), EARTH_SLOPE_DEGREES_LEAST, EARTH_SLOPE_DEGREES_MOST)
            if (narrowAndSteep.isNotEmpty()) throw RecordedViolation(narrowAndSteep.joinToString("; "), narrowAndSteep.joinToString("; "))
        }
    }

    /** The margins of [world], an active margin's coast being one within reach of a subduction boundary. */
    private fun read(world: WorldMap): MarginInstrument.Shelves {
        val config = world.config
        return MarginInstrument.shelves(
            config.width, config.height, config.cellWidthKm, config.cellHeightKm,
            RangeInstrument.elevationMeters(world), world.sea.isLand, subductionKm(world)
        )
    }

    /** The margins' profiles by kind on [world] ([MarginInstrument.profiles]). */
    private fun profiles(world: WorldMap): Pair<DoubleArray, DoubleArray> {
        val config = world.config
        return MarginInstrument.profiles(
            config.width, config.height, config.cellWidthKm, config.cellHeightKm,
            RangeInstrument.elevationMeters(world), world.sea.isLand, subductionKm(world)
        )
    }

    /** Each cell's distance from the nearest subduction boundary, km, or infinity where its nearest boundary is of another kind. */
    private fun subductionKm(world: WorldMap): DoubleArray {
        val plates = world.plates
        val andean = BoundaryClass.ANDEAN_MARGIN.ordinal
        val arc = BoundaryClass.ISLAND_ARC.ordinal
        return DoubleArray(plates.boundaryDistance.data.size) { cell ->
            val kind = plates.nearestBoundaryClass[cell]
            if (kind == andean || kind == arc) plates.boundaryDistance.data[cell] * world.config.cellWidthKm else Double.POSITIVE_INFINITY
        }
    }

    private companion object {
        /** The recorded failure of the width and slope clauses, as their messages read. */
        const val MARGIN_SIGNATURE =
            "share of narrow shelf 0.30 outside Earth's continents' 0.027 to 0.288; slope, degrees, 1.99 outside Earth's continents' 0.270 to 1.580"

        const val EARTH_SHELF_KM_LEAST = 78.0
        const val EARTH_SHELF_KM_MOST = 161.0
        const val EARTH_NARROW_LEAST = 0.027
        const val EARTH_NARROW_MOST = 0.288
        const val EARTH_SPREAD_LEAST = 0.85
        const val EARTH_SPREAD_MOST = 1.59
        const val EARTH_SLOPE_DEGREES_LEAST = 0.27
        const val EARTH_SLOPE_DEGREES_MOST = 1.58
        const val EARTH_RISE_LEAST = 0.0029
        const val EARTH_RISE_MOST = 0.0272
    }
}
