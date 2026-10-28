package com.cartogenesis.worldgen

import java.util.Locale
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
 * Earth's read the same way on ETOPO5 averaged onto the same grid.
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
        println("DROWNED PITS pooled %.6f of the land (Earth %.6f)".format(Locale.ROOT, pooled, EARTH_SHARE_OF_LAND))
        assertTrue(
            "sea deeper than 200 m the land closes round %.6f of the land, over Earth's %.6f".format(Locale.ROOT, pooled, EARTH_SHARE_OF_LAND),
            pooled <= EARTH_SHARE_OF_LAND
        )
    }

    private companion object {
        /** The application's grid, where the site's pits were seen. */
        const val ROWS = 1024

        /** Earth's, on ETOPO5 averaged onto 1,024 rows through the same instrument (the TH1-3c probe; 0.000077 at 512). */
        const val EARTH_SHARE_OF_LAND = 0.000050
    }
}
