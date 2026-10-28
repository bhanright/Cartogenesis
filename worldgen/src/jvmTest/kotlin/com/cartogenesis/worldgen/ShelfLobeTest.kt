package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import java.util.Locale
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * A river's shelf stands where its sediment can reach, and the open ocean's shallows are no more
 * drawn out than Earth's island shelves (docs/DESIGN_LEDGER.md, TH1-3d). Read by [ShelfLobes] on
 * the standard four at 512 rows.
 *
 * Until TH1-3d the margins' fill stopped its fronts at the cells a trench takes sediment from,
 * which have gaps wherever the crust map counts a cell continental, and let a front step across a
 * corner the trench's cells closed; fronts crossed the trench there. On 8c091190 0.0050 of the
 * four's shelf on ocean crust stood across a trench from every mouth of its shelf (seed 7 0.0007,
 * seed 42 0.0138), 203 to 644 of each world's trench-line cells taken; and 0.00121 of the sphere
 * of open-ocean shallows stood in pieces more drawn out than any of Earth's island shelves.
 */
class ShelfLobeTest {

    @Test
    fun `no shelf stands across a trench from the mouths that built it`() {
        var unreachable = 0
        var counted = 0
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            val config = world.config
            val fill = SeaLevelStage.layAndCut(world.erosion, world.plates, config).fill
            val share = world.plates.continentalShare.data
            val (cut, cells) = ShelfLobes.unreachableAcrossTheTrench(
                config.width, config.height, fill.shelfSource, fill.shelfOwner,
                BooleanArray(share.size) { share[it] < CRUST_SHARE }, ShelfLobes.trenchLine(world),
                BooleanArray(share.size) { !fill.seaLaidAgainst[it] }
            )
            unreachable += cut
            counted += cells
            println(
                "SHELF LOBES seed %d at %d rows: %d of %d shelf cells on ocean crust across a trench from their mouths"
                    .format(Locale.ROOT, seed, SharedWorlds.DETAIL_ROWS, cut, cells)
            )
        }
        val share = unreachable.toDouble() / maxOf(counted, 1)
        println("SHELF LOBES the four pooled: %.5f of the shelf on ocean crust across a trench from its mouths (Earth nothing)".format(Locale.ROOT, share))
        assertTrue("%.5f of the shelf on ocean crust stands across a trench from its mouths".format(Locale.ROOT, share), unreachable == 0)
    }

    @Test
    fun `the open ocean's shallows are no more drawn out than Earth's island shelves`() {
        var drawnOut = 0.0
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS))
            val config = world.config
            val share = world.plates.continentalShare.data
            val pieces = ShelfLobes.islandShelves(
                config.width, config.height, config.cellWidthKm, config.cellHeightKm, RangeInstrument.elevationMeters(world),
                world.sea.isLand, BooleanArray(share.size) { share[it] >= CRUST_SHARE }, 1
            )
            val area = pieces.sumOf { it.areaKm2 }
            val beyond = pieces.filter { it.elongation > EARTH_MOST_ELONGATED }.sumOf { it.areaKm2 } / sphereKm2(config)
            drawnOut += beyond / SharedWorlds.STANDARD_SEEDS.size
            println(
                (
                    "SHELF LOBES seed %d at %d rows: %d pieces of open-ocean shallows, the most drawn out %.2f lengths of its width," +
                        " %.6f of the sphere in pieces more drawn out than Earth's most (%.2f); quotient 4 pi A / P^2 area-weighted %.3f (Earth %.3f)"
                    ).format(
                    Locale.ROOT, seed, SharedWorlds.DETAIL_ROWS, pieces.size, pieces.maxOfOrNull { it.elongation } ?: 0.0, beyond,
                    EARTH_MOST_ELONGATED, if (area > 0.0) pieces.sumOf { it.isoperimetricQuotient * it.areaKm2 } / area else 0.0, EARTH_QUOTIENT
                )
            )
        }
        println("SHELF LOBES the four pooled: %.6f of the sphere in open-ocean shallows more drawn out than Earth's (Earth nothing)".format(Locale.ROOT, drawnOut))
        KnownFailures.expect(TONGUE_FINDING, TONGUE_SIGNATURE) {
            if (drawnOut > 0.0) {
                val found = "open-ocean shallows more drawn out than Earth's island shelves %.4f of the sphere".format(Locale.ROOT, drawnOut)
                throw RecordedViolation("$found, where Earth has none", found)
            }
        }
    }

    private fun sphereKm2(config: WorldGenConfig): Double {
        var sum = 0.0
        for (row in 0 until config.height) {
            sum += config.width * config.cellWidthKm * config.cellHeightKm * kotlin.math.cos(kotlin.math.PI / 2 - (row + 0.5) / config.height * kotlin.math.PI)
        }
        return sum
    }

    private companion object {
        /** The crust map's share at and above which a cell is the continent's, as the plate stage reads it. */
        const val CRUST_SHARE = 0.5f

        /**
         * Earth's most drawn-out island shelf through [ShelfLobes.islandShelves], ETOPO5 averaged onto
         * 512 rows with its continents' crust ([OpenOceanShallows.earthContinents]), lengths of its
         * mean width: 4.63, over 30 pieces holding 0.00045 of the sphere (the TH1-3d probe; at 1,024
         * rows, where an arc's narrow shelves resolve, 13.6 over 97 pieces).
         */
        const val EARTH_MOST_ELONGATED = 4.63

        /** Earth's island shelves' quotient 4 pi A / P^2, area-weighted, the same reading: reported, not barred. */
        const val EARTH_QUOTIENT = 0.686

        /**
         * Recorded at TH1-3d: islands' shelves still run out along the crests they stand on, the
         * topset's flux not yet solved (docs/TODO.md).
         */
        const val TONGUE_FINDING = "TH1-3d: islands' shelves run out along ridges' crests"
        const val TONGUE_SIGNATURE = "open-ocean shallows more drawn out than Earth's island shelves 0.0006 of the sphere"
    }
}
