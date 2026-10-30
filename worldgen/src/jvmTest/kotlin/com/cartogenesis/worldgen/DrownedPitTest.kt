package com.cartogenesis.worldgen

import java.util.Locale
import kotlin.math.sqrt
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * No pit below the stand is joined to the sea inside the land (docs/DESIGN_LEDGER.md, TH1-3c).
 *
 * Low ground joined to the sea is an estuary or a drowned valley, open to the ocean, and a valley's
 * lows near Earth's coasts are filled by its river's sediment; Earth's deep water lies off its
 * margins. Read by [LandlockedDeeps]: sea deeper than 200 m with land on three quarters of the disc
 * of a shelf and a slope's width round it, as a share of the land's area, the standard four and the
 * site's world at 1,024 rows (where the site's chains of round pits were seen) pooled, against
 * Earth's read the same way on ETOPO5 averaged onto the same grid, within two standard errors of a
 * figure pooled over that many worlds, the scatter Earth's own share carries over its hemispheres.
 *
 * Until TH1-3c the history's stray points of ocean floor along old sutures, each a round hole in the
 * crust map as deep as an ocean's, stood inside a sag's flooded plain as the margins' sea, which the
 * shelf grades to its own level from the mouths that reach it; the sag's fill passed them by, and
 * they stood as chains of round pools along the valleys that joined them to the sea.
 */
class DrownedPitTest {

    @Test
    fun `the land closes round no deep water`() {
        var pooled = 0.0
        val worlds = FilledPlains.worlds(ROWS)
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val reading = LandlockedDeeps.shareOfLand(
                config.width, config.height, config.cellWidthKm, config.cellHeightKm, RangeInstrument.elevationMeters(world), world.sea.isLand
            )
            pooled += reading / worlds.size
            println("DROWNED PITS %s at %d rows: sea deeper than 200 m the land closes round %.6f of the land".format(Locale.ROOT, name, ROWS, reading))
        }
        val bar = EARTH_SHARE_OF_LAND + STANDARD_ERRORS * EARTH_SHARE_SPREAD_OVER_A_WORLD / sqrt(worlds.size.toDouble())
        println("DROWNED PITS pooled %.6f of the land (Earth %.6f, bar %.6f)".format(Locale.ROOT, pooled, EARTH_SHARE_OF_LAND, bar))
        assertTrue(
            "sea deeper than 200 m the land closes round %.6f of the land, over Earth's %.6f and its pooled spread's %.6f".format(
                Locale.ROOT, pooled, EARTH_SHARE_OF_LAND, bar
            ),
            pooled <= bar
        )
    }

    private companion object {
        /** The application's grid, where the site's pits were seen. */
        const val ROWS = 1024

        /**
         * Earth's, on ETOPO5 averaged onto 1,024 rows through the same instrument, the water the world
         * ocean does not reach read as land at its own level, as a world's cut reads it
         * (`SeaConfig.enclosedSeaIsLand`): the Dead Sea's floor is a lake's, not the sea's. Every
         * piece Earth keeps is a glacial channel or fjord of the Arctic (docs/DESIGN_LEDGER.md, TH1-3e3).
         */
        const val EARTH_SHARE_OF_LAND = 0.000040

        /**
         * How far one Earth-sized world's share scatters: the standard deviation of Earth's share read
         * inside each of 200 hemispheres whose poles lie evenly over the sphere (a Fibonacci lattice),
         * each deep cell judged on the whole Earth's disc, 0.0000363, over the root of two, since a
         * whole world holds twice a hemisphere's land and a share of independent pieces scatters as
         * the root of the area it is read over.
         */
        val EARTH_SHARE_SPREAD_OVER_A_WORLD = 0.0000363 / sqrt(2.0)

        /**
         * Two standard errors of the pooled figure, one-sided because only an excess is a defect: a
         * pool of worlds as Earth is passes but about one time in forty-four, as `HypsometryTest`
         * holds its pooled bands.
         */
        const val STANDARD_ERRORS = 2.0
    }
}
