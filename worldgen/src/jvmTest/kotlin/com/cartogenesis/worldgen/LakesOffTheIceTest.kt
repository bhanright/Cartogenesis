package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.FlowRouting
import com.cartogenesis.worldgen.pipeline.GlacialMass
import com.cartogenesis.worldgen.pipeline.GlaciationStage
import com.cartogenesis.worldgen.pipeline.OceanStage
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * No lake stands on a sheet's ice, and the ice's surface has no closed hollow for one to stand in.
 *
 * The elevation field carries the top of the sheet. When that top was the envelope's thickness
 * laid on the carved bed and then lowered by the ice's own load, everything the stage cut under
 * the ice came back as a groove in its surface and the load's bend closed hollows near every
 * summit, and the river stage, which sees only the surface, filled the closed ones with water: a
 * lake a kilometre up on top of an ice sheet. The ice and its load are now solved together, which
 * takes the load's own hollows out. It does not take out the ones the envelope's geometry makes —
 * a straight-line distance through a ridge of bare rock, an unfrozen hole inside the sheet treated
 * as a margin — and this clause fails on them; see docs/TODO.md and docs/DESIGN_LEDGER.md, X1a.
 *
 * Two invariants, both cell by cell, on the six audited worlds. A lake cell carries no sheet ice:
 * on the old surface seeds 99 and 718106 put 94 and 301 lake cells on it, and this clause fails
 * there. And no cell of sheet ice lies more than [CLOSED_HOLLOW_METRES] under the brim of the
 * hollow it stands in. Water dammed against the ice's edge on bare ground is a lake and is
 * allowed, since that is what an ice-marginal lake is.
 */
class LakesOffTheIceTest {

    private companion object {
        val AUDITED_SEEDS = listOf(7L, 42L, 1234L, 99L, 718106L, 59758L)

        /**
         * How far under its brim a cell of ice may lie before it counts as a closed hollow, in
         * metres. The depression fill steps a flat by a float's width a cell, a few millimetres
         * here, and a metre is the floor the stage's own bend is written to; a hollow shallower
         * than that is the fill's arithmetic and not a basin.
         */
        const val CLOSED_HOLLOW_METRES = 1f
    }

    @Test
    fun `no lake cell carries sheet ice and the ice holds no closed hollow`() {
        val failures = ArrayList<String>()
        var worldsWithIce = 0
        AUDITED_SEEDS.forEach { seed ->
            val config = WorldGenConfig(seed = seed, width = 512, height = 512)
            val lakeId: IntArray
            val finished: SeaLevelResult
            val mass: GlacialMass
            run {
                val world = WorldGenerationEngine.generateBlocking(config)
                lakeId = world.rivers.lakes.lakeId
                finished = world.sea
                val bed = SeaLevelStage.apply(world.erosion.height, config)
                val balance = ClimateStage.provisionalSnowBalance(
                    config, bed, OceanStage.withoutCurrents(config, bed)
                )
                var tally: GlacialMass? = null
                runBlocking { GlaciationStage.apply(config, bed, balance, null) { tally = it } }
                mass = tally!!
            }
            val thickness = mass.iceThicknessMetres
            var lakeCells = 0
            var onTheIce = 0
            var iceCells = 0
            for (cell in thickness.indices) {
                if (thickness[cell] > 0f) iceCells++
                if (lakeId[cell] < 0) continue
                lakeCells++
                if (thickness[cell] > 0f) onTheIce++
            }
            val hollows = closedIceHollows(config, finished, mass.sheetIce, CLOSED_HOLLOW_METRES)
            if (iceCells > 0) worldsWithIce++
            println(
                ("X1 LAKES seed %d at 512: %d lake cells, %d of them on sheet ice; %d cells carry" +
                    " sheet ice, %d of them more than %.0f m under a closed brim, the deepest" +
                    " %.2f m; the ice and its load took %d rounds, the last moving the bend %.2f m")
                    .format(
                        seed, lakeCells, onTheIce, iceCells, hollows.cells, CLOSED_HOLLOW_METRES,
                        hollows.deepestMetres, mass.loadRounds, mass.loadResidualMetres
                    )
            )
            if (onTheIce > 0) failures += "seed $seed puts $onTheIce lake cells on sheet ice"
            if (hollows.cells > 0) {
                failures += "seed $seed leaves ${hollows.cells} cells of ice in a closed hollow," +
                    " the deepest ${"%.1f".format(hollows.deepestMetres)} m under its brim"
            }
        }
        assertTrue(
            "none of the worlds carries sheet ice, so this clause is asserting nothing",
            worldsWithIce > 0
        )
        assertEquals("the ice holds water: ${failures.joinToString("; ")}", 0, failures.size)
    }
}

/** How many cells of ice lie in a closed hollow deeper than a threshold, and the deepest. */
internal class IceHollows(val cells: Int, val deepestMetres: Float)

/**
 * The cells of [sheetIce] whose finished surface lies more than [thresholdMetres] under the brim
 * of the hollow they stand in, by the river stage's own depression fill over the whole map.
 */
internal fun closedIceHollows(
    config: WorldGenConfig,
    finished: SeaLevelResult,
    sheetIce: BooleanArray,
    thresholdMetres: Float
): IceHollows {
    val filled = FlowRouting.fillDepressions(
        config.width, config.height, finished.isLand, finished.relativeElevation
    ).data
    val metres = config.scale.highestLandMetres
    var cells = 0
    var deepest = 0f
    for (cell in sheetIce.indices) {
        if (!sheetIce[cell]) continue
        val underMetres = (filled[cell] - finished.relativeElevation.data[cell]) * metres
        if (underMetres > deepest) deepest = underMetres
        if (underMetres > thresholdMetres) cells++
    }
    return IceHollows(cells, deepest)
}
