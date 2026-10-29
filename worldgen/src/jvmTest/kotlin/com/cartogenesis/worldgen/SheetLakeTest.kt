package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.GlacialMass
import com.cartogenesis.worldgen.pipeline.GlaciationStage
import com.cartogenesis.worldgen.pipeline.OceanStage
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import java.util.Locale
import kotlin.test.Test
import kotlinx.coroutines.runBlocking

/**
 * No lake stands on an ice sheet's surface (docs/DESIGN_LEDGER.md, TH1-3d B).
 *
 * A sheet's surface is set by the flux through it: ice under a positive balance flows down its own
 * surface, so a closed hollow in it takes ice from every side and passes none on, and continuity
 * fills it. Earth's sheets carry lakes only in their summer ablation zones, the largest measured on
 * Greenland's 8.9 km² (Box and Ski 2007, *J. Glaciol.* 53(181)), a fortieth of one cell of the
 * application's grid; so at that grid Earth's figure is no cell at all. The clause counts the lake
 * cells the river stage finds where the glaciation stage left ice thicker than nothing, the
 * standard four and the site's world at 1,024 rows, against none.
 *
 * Before TH1-3d the stage cut its bowls into the bed after drawing the thickness, so every bowl under
 * the sheet showed through its surface, and a cell the snow balance left a hair under the
 * glaciation floor inside a sheet was a margin the profile fell to, a round funnel a lake filled
 * (the site world's round pool in its southern ice).
 */
class SheetLakeTest {

    @Test
    fun `no lake stands on the ice`() {
        val readings = FilledPlains.worlds(ROWS).map { (name, config) -> name to read(config) }
        var lakeOnIce = 0
        var sheetCells = 0
        val failures = ArrayList<String>()
        for ((name, reading) in readings) {
            lakeOnIce += reading.lakeOnIceCells
            sheetCells += reading.sheetCells
            println(
                "SHEET LAKES %s at %d rows: %d lake cells over ice of %d sheet cells, %.5f; the largest lake over ice %d cells".format(
                    Locale.ROOT, name, ROWS, reading.lakeOnIceCells, reading.sheetCells,
                    reading.lakeOnIceCells.toDouble() / reading.sheetCells.coerceAtLeast(1), reading.largestLakeOnIceCells
                )
            )
            if (reading.lakeOnIceCells > EARTH_LAKE_CELLS_ON_ICE) failures += "$name: ${reading.lakeOnIceCells} of ${reading.sheetCells}"
        }
        println("SHEET LAKES pooled %d lake cells over ice of %d sheet cells (Earth %d)".format(Locale.ROOT, lakeOnIce, sheetCells, EARTH_LAKE_CELLS_ON_ICE))
        // Recorded at TH1-3d, on whose worlds 147 lake cells stand on the ice of 493,064 (8c091190:
        // 1,297, the site world's 947 among them). Seed 42's 114 lay within four degrees of the
        // north pole on 2,700 m of ice and were gone with the load off; seed 99's 26 by (785, 76),
        // 10 of them without the load; one of seed 7's lakes lapped a sheet cell (docs/DESIGN_LEDGER.md,
        // TH1-3d B; docs/TODO.md). Moved at TH1-3e, the plate bent on the sphere: 137 cells, all of
        // them seed 42's, 97 at 89.0 degrees north and 34 at 83.0, on the flat summits of its
        // northern domes, where the bend, within a hundredth of a plane's at the pole, is deepest
        // under the thickest ice and the surface, which sinks by it, holds a hollow ten to twenty
        // meters deep (docs/DESIGN_LEDGER.md, TH1-3e2; docs/TODO.md).
        KnownFailures.expect(
            "TH1-3d: lakes stand on the ice by the poles",
            "seed 7: 1 of 20283; seed 42: 120 of 172392; seed 99: 26 of 33285"
        ) {
            if (failures.isNotEmpty()) {
                throw RecordedViolation(
                    "lakes stand on the ice: ${failures.joinToString("; ")}, against Earth's $EARTH_LAKE_CELLS_ON_ICE",
                    failures.joinToString("; ")
                )
            }
        }
    }

    private class Reading(val sheetCells: Int, val lakeOnIceCells: Int, val largestLakeOnIceCells: Int)

    /**
     * The world's ice, run again on the ground the engine ran it on, and the world's own lakes over
     * it. The engine's call is this one, so the tally is the world's ice.
     */
    private fun read(config: WorldGenConfig): Reading {
        val world = SharedWorlds.world(config)
        val bed = SeaLevelStage.apply(world.erosion, world.plates, config)
        val balance = ClimateStage.provisionalSnowBalance(config, bed, OceanStage.withoutCurrents(config, bed))
        var mass: GlacialMass? = null
        runBlocking { GlaciationStage.apply(config, bed, balance, null) { mass = it } }
        val ice = mass ?: return Reading(0, 0, 0)
        val lakeId = world.rivers.lakes.lakeId
        var sheetCells = 0
        val onIceByLake = HashMap<Int, Int>()
        for (cell in lakeId.indices) {
            if (!ice.onTheSheet[cell]) continue
            sheetCells++
            if (lakeId[cell] >= 0 && ice.iceThicknessMetres[cell] > 0f) onIceByLake.merge(lakeId[cell], 1, Int::plus)
        }
        return Reading(sheetCells, onIceByLake.values.sum(), onIceByLake.values.maxOrNull() ?: 0)
    }

    private companion object {
        /** The application's grid, where the site's pool was seen. */
        const val ROWS = 1024

        /** Earth's lake cells on its sheets at this grid: none (Box and Ski's largest is 0.023 of a cell). */
        const val EARTH_LAKE_CELLS_ON_ICE = 0
    }
}
