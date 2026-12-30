package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import java.util.Locale
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B1: continental shelves.
 *
 * A percentile cut through one height field drops the sea floor straight off the coast unless the
 * ocean floor gets a distinct hypsometric mode -- a shallow band near the coast, then a genuinely
 * deep floor. That shows up here as the share of *ocean* cells the climate stage already calls
 * [com.cartogenesis.worldgen.pipeline.Biome.SHALLOW_OCEAN] (`relativeElevation > -0.12`): high
 * near the coast, low once well clear of it.
 *
 * [com.cartogenesis.worldgen.pipeline.SeaLevelStage] remaps the ocean floor *after* the percentile
 * cut has already fixed the coastline, keyed on distance-to-land, and never touches a land cell.
 * That is the point of doing it here rather than as an extra depression in [com.cartogenesis.
 * worldgen.pipeline.PlateStage] before sea level runs: shaping the shelf earlier moved the
 * threshold itself, so any depth strong enough to be visible also reshuffled which cells were
 * land -- closing straits into land bridges and merging landmasses that should have stayed apart.
 * [`the shelf never touches land`] is the guard for that regression specifically.
 */
class ContinentalShelfTest : BorrowsSharedWorlds() {

    private val seeds = listOf(7L, 42L, 1234L)

    private companion object {
        /** The share of the water within a shelf's width of land that has to read shallow. */
        const val NEAR_SHALLOW_SHARE = 0.90

        /**
         * The share of the facing clause's band that has to stand on the plateau where no ice has cut
         * it: all of it but a hundredth, for a cell at the break itself.
         */
        const val UNCUT_SHARE = 0.99

        /** A plateau cell at the break itself, read back through a float, in relative units. */
        const val BREAK_ROUNDING = 1e-6f

        /**
         * The band of the shelf the facing clause reads, as shares of its width: clear of the
         * coast's own cells, where the depth is the coast's and not the plateau's, and short of the
         * break, where a cell's own rounding decides which side it falls.
         */
        const val BAND_FROM = 0.3f
        const val BAND_TO = 0.9f
    }

    /**
     * Within a shelf's width of the coast, on the ground, the water is shallow; twice that out over
     * oceanic crust, it is deep.
     *
     * The distance is measured in kilometres — a row is half as tall as a column is wide — because
     * the shelf's width is a length on the ground and the question is whether the ground has one.
     * Measured in cells, with a row as tall as a column, the near clause was the remap restated in
     * the remap's own metric (Audit III's C I6): every cell within the shelf's width in cells is
     * written shallower than the cut by construction, whatever the shelf is off a northern coast.
     *
     * Two depths are asked of that band. The map's: water the climate draws as shallow sea
     * (`relativeElevation > -0.12`, 1,200 m), which holds on the ground too, because what lies past
     * a short plateau is the upper slope and still shallower than that. And the shelf's own: water
     * no deeper than its break, `SeaConfig.shelfDepthMetres`, which is what the plateau promises out
     * to the shelf's width. That one failed on the ground while the stage measured its distance
     * with a row as tall as a column, since off a coast facing north or south the plateau reached
     * half the width and the slope began inside the band: Audit III's C7, 80.4%, 76.2% and 85.4% on
     * the three seeds, run as a known failure until the stage was given the row scale.
     */
    @Test
    fun `shallow water hugs the coast and the open ocean is deep`() {
        val measured = seeds.map { seed ->
            val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)
            val shelfWidthCells = config.cellsFor(config.sea.shelfWidthKm)
            val world = SharedWorlds.world(config)
            val (near, far) = shallowShares(world, shelfWidthCells)
            val breakDepth = -config.scale.depthShareOfMetres(config.sea.shelfDepthMetres)
            val (onTheShelf, _) = shallowShares(world, shelfWidthCells, shallowerThan = breakDepth - BREAK_ROUNDING)
            println(
                ("SHELF seed $seed: shelfWidthCells=%.1f (%.0f km) near-coast shallow=%.1f%% " +
                    "(no deeper than the %.0f m break %.1f%%) far-from-coast shallow=%.1f%%, distances on the ground")
                    .format(
                        shelfWidthCells, config.sea.shelfWidthKm, near * 100,
                        config.sea.shelfDepthMetres, onTheShelf * 100, far * 100
                    )
            )
            assertTrue(
                near > NEAR_SHALLOW_SHARE,
                "seed $seed: only ${(near * 100).toInt()}% of ocean within $shelfWidthCells cells of " +
                    "the coast on the ground is shallow"
            )
            // Beyond twice the shelf's width over oceanic crust the floor is the isostasy's and the
            // shelf has no business there, in any metric.
            assertTrue(
                far < 0.10,
                "seed $seed: ${(far * 100).toInt()}% of ocean beyond ${2 * shelfWidthCells} cells from " +
                    "the coast is still shallow"
            )
            seed to onTheShelf
        }
        // The plateau runs from 30 m at the coast to the break at the shelf's width, so on the
        // ground the band should stand no deeper than the break nearly throughout; the same tenth
        // is room for the fjords the ice cuts across it.
        val short = measured.filter { it.second <= NEAR_SHALLOW_SHARE }
        // Recorded at A1-6b, seeds 7 and 42 holding 89.3% and 87.7% on the seasonal circulation's
        // ground; armed at A1-6c, whose rain cut it back inside; recorded again at F1, whose rain by
        // longitude moved the ground; armed at W2b, whose rain moved it back inside (docs/DESIGN_LEDGER.md).
        // Recorded at BR, traced: the replay's new ground moved some of seed 1234's fjords and the ice cut
        // more, 1,627 deep cells of 16,106 where 1,529 of 16,029 stood, every added one poleward of 60
        // degrees, and with the ice off the band stands whole (docs/KNOWN_FAILURES.md).
        val shares = short.joinToString { (seed, near) -> String.format(Locale.ROOT, "seed %d %.1f%%", seed, near * 100) }
        KnownFailures.expect("BR: the ice sheets' fjords take more than a tenth of the shelf's near band", "seed 1234 89.9%") {
            if (short.isNotEmpty()) {
                throw RecordedViolation(
                    "within a shelf's width of the coast on the ground, only $shares of the water stands no deeper " +
                        "than the shelf break, against ${NEAR_SHALLOW_SHARE * 100}%",
                    shares
                )
            }
        }
    }

    /**
     * The shelf is as wide off a coast facing north or south as off one facing east or west, on the
     * ground.
     *
     * The water between three tenths and nine tenths of the shelf's width from land, split by which
     * way the coast it is nearest faces: north or south where the step to that land runs more than
     * twice as far north-south as east-west on the ground, east or west the other way round, and the
     * diagonals left out. Each half must stand no deeper than the shelf break nearly throughout, the
     * tenth being the same room for the fjords the clause above leaves. A stage that counts a row as
     * a column ends a north-facing plateau at half the shelf's width, so most of that band off a
     * northern coast is already down the slope.
     *
     * Read twice. With the ice off, nothing has cut the shelf since its stage laid it, and the band
     * must stand on the plateau all but whole ([UNCUT_SHARE]): that is the stage's own metric. With
     * the ice on, what the first reading holds and this one lacks is fjords.
     */
    @Test
    fun `the shelf is as wide off a coast facing north as off one facing east`() {
        val uncut = facingShortfalls(ice = false, UNCUT_SHARE)
        assertTrue(uncut.isEmpty(), "with no ice to cut it: " + uncut.joinToString("; "))
        val failures = facingShortfalls(ice = true, NEAR_SHALLOW_SHARE)
        // Recorded at A1-4: the provisional climates' new wind moved the ground the erosion cut, and
        // seed 42's east- and west-facing shelf held 88% of its band. Armed again when H1's ground
        // came under the coupled climate, whose shelves clear it (docs/DESIGN_LEDGER.md, M1).
        // Recorded again at A1-6b, whose seasonal circulation's rain moved the ground; armed at W2b,
        // whose rain moved it back inside (docs/DESIGN_LEDGER.md). Recorded at PF, traced: the rain
        // that now crosses the polar front feeds larger sheets, whose fjords are every deep cell of
        // the band, the band standing whole with the ice off (docs/DESIGN_LEDGER.md, PF).
        KnownFailures.expect(
            "PF: the larger ice sheets' fjords take more than a tenth of the shelf off north- and south-facing coasts",
            "seed 7: the shelf's plateau holds 87% of its band off north- and south-facing coasts and 95% off east- and west-facing ones; " +
                "seed 1234: the shelf's plateau holds 86% of its band off north- and south-facing coasts and 93% off east- and west-facing ones"
        ) {
            if (failures.isNotEmpty()) {
                throw RecordedViolation(failures.joinToString(System.lineSeparator()), failures.joinToString("; "))
            }
        }
    }

    /** The seeds whose band holds [least] or less of itself on the plateau off either facing, with the [ice] or without. */
    private fun facingShortfalls(ice: Boolean, least: Double): List<String> {
        val failures = ArrayList<String>()
        seeds.forEach { seed ->
            val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS).let {
                it.copy(glaciation = it.glaciation.copy(enabled = ice))
            }
            val world = SharedWorlds.world(config)
            val breakDepth = -config.scale.depthShareOfMetres(config.sea.shelfDepthMetres) - BREAK_ROUNDING
            val shelfWidthCells = config.cellsFor(config.sea.shelfWidthKm)
            val facing = byFacing(world, shelfWidthCells * BAND_FROM, shelfWidthCells * BAND_TO) { cell ->
                world.sea.relativeElevation.data[cell] > breakDepth
            }
            println(
                ("SHELF seed $seed${if (ice) "" else " with no ice"}: between %.0f%% and %.0f%% of the shelf's width from land, on the ground, " +
                    "%.1f%% of the water off north- and south-facing coasts (%d cells) and %.1f%% off east- and " +
                    "west-facing ones (%d cells) stands no deeper than the break").format(
                    BAND_FROM * 100, BAND_TO * 100, facing.northSouth * 100, facing.northSouthCells,
                    facing.eastWest * 100, facing.eastWestCells
                )
            )
            if (!(facing.northSouth > least && facing.eastWest > least)) {
                failures += "seed $seed: the shelf's plateau holds ${(facing.northSouth * 100).toInt()}% of its band off " +
                    "north- and south-facing coasts and ${(facing.eastWest * 100).toInt()}% off east- and west-facing ones"
            }
        }
        return failures
    }

    private class Facing(val northSouth: Double, val northSouthCells: Int, val eastWest: Double, val eastWestCells: Int)

    /**
     * Of the water between [fromCellWidths] and [toCellWidths] from land on the ground, the share
     * [holds] is true of, off coasts facing north or south and off coasts facing east or west.
     */
    private fun byFacing(world: WorldMap, fromCellWidths: Float, toCellWidths: Float, holds: (Int) -> Boolean): Facing {
        val w = world.width
        val h = world.height
        val rowScale = world.config.cellHeightInCellWidths
        val dist = FloatArray(w * h) { JumpFloodDistance.INFINITE }
        val label = IntArray(w * h) { -1 }
        for (i in 0 until w * h) {
            if (world.sea.isLand[i]) {
                dist[i] = 0f
                label[i] = i
            }
        }
        JumpFloodDistance.run(w, h, dist, label, rowScale)
        var northSouthHeld = 0
        var northSouthCells = 0
        var eastWestHeld = 0
        var eastWestCells = 0
        for (cell in 0 until w * h) {
            if (world.sea.isLand[cell]) continue
            val d = dist[cell]
            if (d < fromCellWidths || d > toCellWidths) continue
            val land = label[cell]
            var across = (cell % w - land % w).toDouble()
            if (across > w / 2) across -= w
            if (across < -w / 2) across += w
            val down = (cell / w - land / w) * rowScale
            when {
                abs(down) > 2 * abs(across) -> { northSouthCells++; if (holds(cell)) northSouthHeld++ }
                abs(across) > 2 * abs(down) -> { eastWestCells++; if (holds(cell)) eastWestHeld++ }
            }
        }
        return Facing(
            northSouthHeld.toDouble() / northSouthCells.coerceAtLeast(1), northSouthCells,
            eastWestHeld.toDouble() / eastWestCells.coerceAtLeast(1), eastWestCells
        )
    }

    /** Ground rule 2: shown failing without the fix, at exactly the width the guard above uses. */
    @Test
    fun `the near-coast share fails without the shelf`() {
        val defaultWidth = WorldGenConfig().let { it.cellsFor(it.sea.shelfWidthKm) }
        val config = WorldGenConfig.forRows(42L, SharedWorlds.DETAIL_ROWS).let {
            it.copy(sea = it.sea.copy(shelfWidthKm = 0.0))
        }
        val world = SharedWorlds.world(config)
        val (near, far) = shallowShares(world, defaultWidth)
        println(
            "SHELF shelfWidthCells=0 control: near-coast shallow=%.1f%% far-from-coast shallow=%.1f%%"
                .format(near * 100, far * 100)
        )
        assertTrue(
            near <= NEAR_SHALLOW_SHARE,
            "expected the shelfWidthCells=0 control to fail the near-coast guard, but got " +
                "${(near * 100).toInt()}% shallow"
        )
    }

    /**
     * The reason this chunk was redesigned: the earlier version shaped the shelf as an extra
     * depression on oceanic crust *before* sea level was chosen, so any depth strong enough to be
     * visible also moved the percentile threshold and reshuffled which cells were land. Remapping
     * the ocean floor after the cut, and skipping every land cell outright, has to leave land
     * completely alone -- not approximately, exactly -- whatever the shelf settings are.
     */
    @Test
    fun `the shelf never touches land`() {
        seeds.forEach { seed ->
            // Glaciation off on both sides, because it is a second stage writing to the same field
            // and it *is* legitimately sensitive to the shelf: a coastal glacier picks its outlet
            // by steepest descent, ocean neighbours are compared at their true depth (see
            // `FlowRouting.flowDirections`), and remapping the sea floor can therefore send a
            // trough down the next valley along. Measured with it on, that reached 130 of seed 7's
            // hundred thousand land cells. Real, and nothing to do with the invariant this case is
            // about, which is that `SeaLevelStage`'s own remap touches only water. At
            // [SharedWorlds.COARSE_ROWS], since an equality between two land masks holds or fails
            // cell by cell on any grid; the shelf's own width, 75 km, is 3.2 of those cells, which
            // is why the clauses above that read its band stay at [SharedWorlds.DETAIL_ROWS].
            val base = WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS).let {
                it.copy(glaciation = it.glaciation.copy(enabled = false))
            }
            val withShelf = SharedWorlds.world(base)
            val noShelf = SharedWorlds.world(
                base.copy(sea = base.sea.copy(shelfWidthKm = 0.0))
            )

            assertTrue(
                withShelf.sea.isLand.contentEquals(noShelf.sea.isLand),
                "seed $seed: the shelf setting changed which cells are land"
            )

            var mismatches = 0
            var worst = 0f
            for (i in withShelf.sea.isLand.indices) {
                if (!withShelf.sea.isLand[i]) continue
                val a = withShelf.sea.relativeElevation.data[i]
                val b = noShelf.sea.relativeElevation.data[i]
                if (a != b) {
                    mismatches++
                    worst = maxOf(worst, abs(a - b))
                }
            }
            println("SHELF seed $seed: land-invariance check, $mismatches / ${withShelf.sea.landCellCount} land cells differ (worst $worst)")
            assertTrue(
                mismatches == 0,
                "seed $seed: the shelf changed $mismatches land cells' relativeElevation (worst $worst)"
            )

            // The fingerprint the report asks for: land count is identical, but the whole-field
            // relativeElevation checksum is not, because the shelf legitimately remaps ocean
            // cells. Recording both makes that distinction explicit rather than implied.
            println(
                "SHELF seed $seed: land=${withShelf.sea.landCellCount} (no-shelf " +
                    "${noShelf.sea.landCellCount}), relativeElevation checksum " +
                    "${checksum(withShelf.sea.relativeElevation.data)} (no-shelf " +
                    "${checksum(noShelf.sea.relativeElevation.data)})"
            )
        }
    }

    private fun checksum(values: FloatArray): Long {
        var sum = 0L
        for (v in values) sum = sum * 31 + v.toRawBits()
        return sum
    }

    /**
     * @return (share of ocean within [shelfWidthCells] cells of the coast that is shallow, share of
     *   ocean beyond `2 * shelfWidthCells` cells that is shallow)
     */
    private fun shallowShares(
        world: WorldMap,
        shelfWidthCells: Float,
        /** What counts as shallow, in relative elevation: by default the climate's shallow sea. */
        shallowerThan: Float = -0.12f
    ): Pair<Double, Double> {
        val w = world.width
        val h = world.height
        val land = world.sea.isLand

        // Distance from every ocean cell to the nearest land on the ground, in cell widths: a row
        // counts for its own height, a half, which is what makes this a length and not a count of
        // cells. Euclidean, by the flood the stage uses, so the only difference between this and
        // the stage's own field is the row scale.
        val dist = FloatArray(w * h) { JumpFloodDistance.INFINITE }
        val label = IntArray(w * h) { -1 }
        for (i in 0 until w * h) {
            if (land[i]) {
                dist[i] = 0f
                label[i] = i
            }
        }
        JumpFloodDistance.run(w, h, dist, label, world.config.cellHeightInCellWidths)

        var nearShallow = 0
        var nearTotal = 0
        var farShallow = 0
        var farTotal = 0
        for (i in 0 until w * h) {
            if (land[i]) continue
            val shallow = world.sea.relativeElevation.data[i] > shallowerThan
            val d = dist[i]
            if (d <= shelfWidthCells) {
                nearTotal++
                if (shallow) nearShallow++
            } else if (d > 2f * shelfWidthCells && world.plates.continentalShare.data[i] < 0.5f) {
                // Ocean floor, and not the drowned half of a continent. The two are different
                // things and only since S2 does the model know it: the wedge this class guards is
                // sediment laid over whatever the crust puts under it, and what the crust puts
                // under a drowned platform is continental rock standing a hundred metres down for
                // as far inland as the platform runs. Counting that as "open ocean still shallow"
                // read 12.9% on seed 1234 against a bar of 10% and was measuring the continent.
                farTotal++
                if (shallow) farShallow++
            }
        }
        val near = if (nearTotal == 0) 0.0 else nearShallow.toDouble() / nearTotal
        val far = if (farTotal == 0) 0.0 else farShallow.toDouble() / farTotal
        return near to far
    }
}
