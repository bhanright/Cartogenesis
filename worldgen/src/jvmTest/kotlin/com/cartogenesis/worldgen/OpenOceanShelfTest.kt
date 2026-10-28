package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import java.util.Locale
import kotlin.test.Test

/**
 * The shallows stand at the continents' margins, not out on the ocean (docs/DESIGN_LEDGER.md, TH1-3c).
 *
 * A river's sediment builds the shelf, the slope and the rise off its own mouth and goes no further
 * than what carries it; Earth's ridges and arcs carry no shelf, and the only shallow water its ocean
 * floor holds is round its own islands. Read by [OpenOceanShallows]: water under 200 m on ocean crust
 * (the crust map's continental share under a half) beyond a margin's width of the continental crust,
 * as a share of the sphere, the standard four pooled at 512 rows, against Earth's read the same way
 * on ETOPO5 averaged onto the same grid, its crust the platform above the 2,000 m isobath holding a
 * continent's land ([OpenOceanShallows.earthContinents]).
 *
 * Until TH1-3c each mouth's sediment filled the cheapest room anywhere its shelf reached, and the
 * shelves that met pooled what they had, so a continent's rivers built platforms along ridges'
 * crests thousands of kilometers away: 0.0094 to 0.021 of the sphere on the four, against Earth's
 * figure under a twentieth of that. Until TH1-3d a pool spent what it was passed round whichever of
 * its cells its members' clock reached first, as discs in the open sea: 0.0025 pooled.
 */
class OpenOceanShelfTest {

    @Test
    fun `no shelf stands on the open ocean's crust`() {
        var pooled = 0.0
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            val config = world.config
            val share = world.plates.continentalShare.data
            val reading = OpenOceanShallows.shareOfSphere(
                config.width, config.height, config.cellWidthKm, config.cellHeightKm,
                RangeInstrument.elevationMeters(world), world.sea.isLand, BooleanArray(share.size) { share[it] >= CRUST_SHARE }
            )
            pooled += reading / SharedWorlds.STANDARD_SEEDS.size
            println("OPEN OCEAN seed %d at %d rows: water under 200 m on ocean crust beyond %.0f km of the crust %.5f of the sphere"
                .format(Locale.ROOT, seed, SharedWorlds.DETAIL_ROWS, OpenOceanShallows.MARGIN_REACH_KM, reading))
        }
        println("OPEN OCEAN the four pooled %.5f of the sphere (Earth %.5f)".format(Locale.ROOT, pooled, EARTH_SHARE_OF_SPHERE))
        KnownFailures.expect(OPEN_OCEAN_FINDING, OPEN_OCEAN_SIGNATURE) {
            if (pooled > EARTH_SHARE_OF_SPHERE) {
                val found = "water under 200 m on ocean crust beyond a margin's reach %.4f of the sphere".format(Locale.ROOT, pooled)
                throw RecordedViolation("$found, over Earth's %.5f".format(Locale.ROOT, EARTH_SHARE_OF_SPHERE), found)
            }
        }
    }

    private companion object {
        /** The crust map's share at and above which a cell is the continent's, as the plate stage reads it. */
        const val CRUST_SHARE = 0.5f

        /** Earth's, on ETOPO5 averaged onto 512 rows through the same instrument (the TH1-3c probe). */
        const val EARTH_SHARE_OF_SPHERE = 0.00045

        /**
         * Recorded at TH1-3c and again at TH1-3d: an island's shelf still runs out along the crest it
         * stands on, its front fed as evenly along a narrow tongue as along a broad lobe, and a pool
         * spreads what it is passed along its whole edge alike, past a narrow crust's margin
         * (docs/TODO.md).
         */
        const val OPEN_OCEAN_FINDING = "TH1-3c: islands' shelves run out along ridges' crests"
        const val OPEN_OCEAN_SIGNATURE = "water under 200 m on ocean crust beyond a margin's reach 0.0009 of the sphere"
    }
}
