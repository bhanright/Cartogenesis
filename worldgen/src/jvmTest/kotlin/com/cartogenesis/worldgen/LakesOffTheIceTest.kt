package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.GlacialMass
import com.cartogenesis.worldgen.pipeline.GlaciationStage
import com.cartogenesis.worldgen.pipeline.OceanStage
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * No lake stands on a sheet's ice.
 *
 * The elevation field carries the top of the sheet, and the sheet's thickness is measured over the
 * bed the glaciation stage was handed, so if the surface were laid on the carved bed, everything
 * the stage cuts under the ice would come back as a hollow in the ice surface. The river stage sees
 * only that surface and fills a closed hollow in it with water, which puts a lake a kilometre up on
 * top of an ice sheet. See docs/DESIGN_LEDGER.md, X1a.
 *
 * An invariant rather than a figure: a lake cell carries no sheet ice, counted cell by cell. The
 * two worlds are the ones at this grid that had lakes on the ice, 94 cells on seed 99 and 301 on
 * 718106 when the ice surface kept its hollows; the reported world at 2048 had 2,630 and is read
 * in `SheetOccupancyAuditTest`. Shown failing on the stage with the ice's fill switched off. Water dammed against the ice's edge on bare ground is a lake and
 * is allowed, since that is what an ice-marginal lake is.
 */
class LakesOffTheIceTest {

    @Test
    fun `no lake cell carries sheet ice`() {
        val failures = ArrayList<String>()
        var worldsWithIce = 0
        listOf(99L, 718106L).forEach { seed ->
            val config = WorldGenConfig(seed = seed, width = 512, height = 512)
            val lakeId: IntArray
            val thickness: FloatArray
            run {
                val world = WorldGenerationEngine.generateBlocking(config)
                lakeId = world.rivers.lakes.lakeId
                val bed = SeaLevelStage.apply(world.erosion.height, config)
                val balance = ClimateStage.provisionalSnowBalance(
                    config, bed, OceanStage.withoutCurrents(config, bed)
                )
                var mass: GlacialMass? = null
                runBlocking { GlaciationStage.apply(config, bed, balance, null) { mass = it } }
                thickness = mass!!.iceThicknessMetres
            }
            var lakeCells = 0
            var onTheIce = 0
            var iceCells = 0
            for (cell in thickness.indices) {
                if (thickness[cell] > 0f) iceCells++
                if (lakeId[cell] < 0) continue
                lakeCells++
                if (thickness[cell] > 0f) onTheIce++
            }
            if (iceCells > 0) worldsWithIce++
            println(
                "X1 LAKES seed $seed at 512: $lakeCells lake cells, $onTheIce of them on sheet" +
                    " ice; $iceCells cells carry sheet ice"
            )
            if (onTheIce > 0) failures += "seed $seed puts $onTheIce lake cells on sheet ice"
        }
        assertTrue(
            "neither world carries sheet ice, so this clause is asserting nothing",
            worldsWithIce > 0
        )
        assertEquals("lakes stand on the ice: ${failures.joinToString("; ")}", 0, failures.size)
    }
}
