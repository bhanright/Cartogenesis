package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundSteps
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.FlowRouting
import com.cartogenesis.worldgen.pipeline.HydraulicErosion
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What a sill lying level to the water is cut by: its height over the water's surface, along the
 * ground its outflow crosses.
 *
 * One basin behind one sill on a drawn coast, taken through production's fill, routing and spill
 * selection, and the notch run on it alone. The sea's surface is the base level the outflow grades
 * to, so how deep the water stands offshore is no part of the fall, and each step of the channel is
 * ground it crosses once.
 */
class OutletFallTest {

    @Test
    fun `the sea's depth offshore does not change what a level sill is cut by`() {
        for (belowSea in listOf(false, true)) {
            val cuts = OFFSHORE_DEPTHS_METRES.map { depth -> depth to notched(SILL_CELLS, depth, belowSea).loweredMetres }
            println("SILL depth, belowSea=$belowSea: " + cuts.joinToString { "%.0f m offshore cuts %.3f m".format(it.first, it.second) })
            val shallowest = cuts.first().second
            for ((depth, lowered) in cuts) {
                assertEquals(
                    shallowest, lowered, METRES_OF_ROUNDING,
                    "with the sea $depth m deep offshore the same sill is cut by $lowered m, " +
                        "against $shallowest m where it is ${cuts.first().first} m deep (belowSea=$belowSea)"
                )
            }
        }
    }

    @Test
    fun `a level sill is cut by its height over the water along its own length`() {
        for (belowSea in listOf(false, true)) for (sillCells in listOf(SILL_CELLS, SILL_CELLS * 2)) {
            val notch = notched(sillCells, OFFSHORE_DEPTHS_METRES.first(), belowSea)
            println(
                "SILL length, belowSea=$belowSea: $sillCells cells, cut %.3f m where the law asks %.3f m"
                    .format(notch.loweredMetres, notch.lawMetres)
            )
            assertTrue(
                notch.lawMetres > LEAST_TELLING_CUT_METRES && notch.lawMetres < SILL_METRES - BASIN_FLOOR_METRES,
                "the law asks ${notch.lawMetres} m of this sill, so the cut is a bound's and not the law's"
            )
            assertEquals(
                notch.lawMetres, notch.loweredMetres, METRES_OF_ROUNDING,
                "a level sill $sillCells cells long is cut by ${notch.loweredMetres} m where its height over " +
                    "the water along that length asks ${notch.lawMetres} m (belowSea=$belowSea)"
            )
        }
    }

    @Test
    fun `without the step into the water a level sill is not cut`() {
        val notch = notched(SILL_CELLS, OFFSHORE_DEPTHS_METRES.first(), belowSea = false, fallToTheWater = false)
        assertTrue(
            notch.loweredMetres < METRES_OF_ROUNDING,
            "the sill lost ${notch.loweredMetres} m with the fall read to the last cell of land, so it is not level"
        )
    }

    private class Notch(val loweredMetres: Double, val lawMetres: Double)

    /**
     * One pass of the notch over the drawn basin, whose sill is [sillCells] cells long and whose sea
     * is [offshoreMetres] deep, and what stream power asks of that sill: the ordinary rate times the
     * outlet's ratio, over the catchment gathered at the lip and the sill's height over the water
     * along its length.
     */
    private fun notched(
        sillCells: Int,
        offshoreMetres: Float,
        belowSea: Boolean,
        fallToTheWater: Boolean = true
    ): Notch {
        val drawn = WorldGenConfig.forRows(seed = 7L, rows = ROWS)
        val config = drawn.copy(erosion = drawn.erosion.copy(outletFallToTheWater = fallToTheWater))
        val scale = config.scale
        val cellsAcross = config.width
        val cellsDown = config.height
        val basinColumns = SEA_COLUMNS + sillCells until SEA_COLUMNS + sillCells + BASIN_CELLS
        val basinRows = SILL_ROW - BASIN_CELLS / 2..SILL_ROW + BASIN_CELLS / 2
        val lip = SILL_ROW * cellsAcross + SEA_COLUMNS + sillCells - 1

        val isLand = BooleanArray(cellsAcross * cellsDown) { it % cellsAcross >= SEA_COLUMNS }
        val relative = FloatArray(cellsAcross * cellsDown) { cell ->
            val column = cell % cellsAcross
            val row = cell / cellsAcross
            when {
                !isLand[cell] -> scale.depthShareOfMetres(-offshoreMetres)
                // Level for the outlet's purpose: it falls by less a cell than the fill's own step.
                row == SILL_ROW && column < basinColumns.first ->
                    scale.reliefShareOfMetres(SILL_METRES) - LEVEL_FALL_PER_CELL * (basinColumns.first - 1 - column)
                row in basinRows && column in basinColumns -> scale.reliefShareOfMetres(BASIN_FLOOR_METRES)
                // A rim that falls away from the basin on every side, so what the lip gathers is the
                // basin and its rim.
                else -> {
                    val across = max(basinColumns.first - column, column - basinColumns.last).coerceAtLeast(0)
                    val down = max(basinRows.first - row, row - basinRows.last).coerceAtLeast(0)
                    scale.reliefShareOfMetres(RIM_METRES - RIM_FALL_PER_CELL_METRES * (across + down))
                }
            }
        }

        val field = FloatField(cellsAcross, cellsDown, relative.copyOf())
        val filled = FlowRouting.fillDepressions(cellsAcross, cellsDown, isLand, field)
        val flow = FlowRouting.flowDirections(
            cellsAcross, cellsDown, isLand, field, filled, config.seed, config.cellHeightInCellWidths,
            FlowRouting.smoothFieldLatticeColumns(config)
        )
        val landCells = isLand.count { it }
        val area = FlowRouting.accumulate(cellsAcross, cellsDown, isLand, filled, flow, landCells) { 1f }
        val rates = HydraulicErosion.Rates(config)
        val spillways = FlowRouting.spillways(cellsAcross, cellsDown, isLand, relative, filled.data, flow, rates.pondDepth)
        val basin = spillways.spill.take(spillways.count).indexOf(lip)
        assertTrue(basin >= 0, "no basin spills at the sill's lip, so this case does not pose the question")

        // The way the water takes from the lip: along the sill and into the sea, and nowhere else.
        var channelCellWidths = 0.0
        var cell = lip
        repeat(sillCells) {
            assertEquals(SILL_ROW, cell / cellsAcross, "the outflow leaves the sill")
            channelCellWidths += GroundSteps(config.cellHeightInCellWidths).between(cell, flow[cell], cellsAcross)
            cell = flow[cell]
        }
        assertTrue(!isLand[cell], "the sill's channel does not end in the sea")

        val lawShare = rates.relativeIncisionCoefficient * config.erosion.outletIncisionRatio *
            sqrt(area.data[lip].toDouble() / landCells) *
            (spillways.level[basin] - FlowRouting.WATER_LEVEL) / channelCellWidths * cellsAcross

        val before = relative[lip]
        val surface = FloatArray(relative.size) { scale.shorelineFieldLevel + relative[it] * scale.landHalfOfField }
        HydraulicErosion.breach(
            config.erosion, rates, cellsAcross, spillways, isLand, relative, filled.data.copyOf(), flow, area.data,
            landCells.toFloat(), scale.landHalfOfField, surface, settled = null, load = null, belowSea = belowSea
        )
        val metresPerUnit = scale.highestLandMetres.toDouble()
        return Notch(abs(before - relative[lip]) * metresPerUnit, lawShare * metresPerUnit)
    }

    private companion object {
        /** Square cells of 78 km, on which the notch's 1,500 km reach is nineteen of them. */
        const val ROWS = 256
        const val SEA_COLUMNS = 4
        const val SILL_ROW = 128
        const val SILL_CELLS = 4
        const val SILL_METRES = 60f

        /** Under half the fill's step a cell, so the walk down the sill reads it as level. */
        const val LEVEL_FALL_PER_CELL = FlowRouting.FLAT_GRADIENT_STEP * 0.4f

        /** The basin is this many cells each way, and deeper below its lip than the pond depth. */
        const val BASIN_CELLS = 7
        const val BASIN_FLOOR_METRES = 5f
        const val RIM_METRES = 3_000f
        const val RIM_FALL_PER_CELL_METRES = 2f

        /** From an inshore bank to the edge of an abyssal plain. */
        val OFFSHORE_DEPTHS_METRES = listOf(10f, 100f, 4_000f)

        /** The height field's own last digits: a float near 0.6 steps by 1e-3 m of 16,000. */
        const val METRES_OF_ROUNDING = 0.01
        const val LEAST_TELLING_CUT_METRES = 5.0
    }
}
