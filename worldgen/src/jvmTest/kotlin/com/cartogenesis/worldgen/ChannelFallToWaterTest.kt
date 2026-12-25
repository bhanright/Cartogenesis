package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ChannelInitiation
import com.cartogenesis.worldgen.pipeline.Lake
import com.cartogenesis.worldgen.pipeline.LakeResult
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A cell draining into water falls to the water's surface, not to the floor beneath it.
 *
 * The channel-head criterion reads the fall from each land cell to its receiver. Where the
 * receiver was the sea, the fall was taken to the sea floor, and the sea floor read on the land's
 * ruler besides: a coastal cell a few meters above the shoreline was credited with hundreds of
 * meters of fall into a sea a few hundred meters deep, and the criterion started channels all
 * along the coast on the strength of it. Where the receiver was a lake, the fall was taken to the
 * lake's floor. Both are the depth of the water, and neither is a slope a river runs down.
 *
 * One row of a made world: a coastal cell beside the sea, and a shore cell beside a lake whose
 * surface stands above its floor.
 */
class ChannelFallToWaterTest {

    @Test
    fun `a coastal cell falls to the shoreline and a lakeshore cell to the lake's surface`() {
        val config = WorldGenConfig(seed = 1L, width = CELLS_ACROSS, height = CELLS_DOWN)
        val scale = config.scale
        val cellCount = CELLS_ACROSS * CELLS_DOWN
        val isLand = BooleanArray(cellCount) { it % CELLS_ACROSS != SEA_COLUMN }
        val ground = FloatField(CELLS_ACROSS, CELLS_DOWN)
        val flowTarget = IntArray(cellCount) { -1 }
        val row = CELLS_DOWN / 2
        fun at(column: Int) = row * CELLS_ACROSS + column

        // The sea: a cell 400 m deep on the sea's ruler, and the coast beside it 6 m up.
        ground.data[at(SEA_COLUMN)] = -scale.depthShareOfMetres(SEA_DEPTH_METERS)
        ground.data[at(COAST_COLUMN)] = scale.reliefShareOfMetres(COAST_METERS)
        flowTarget[at(COAST_COLUMN)] = at(SEA_COLUMN)

        // The lake: one cell whose floor is 300 m and whose surface is 330 m, and its shore at 340 m.
        ground.data[at(LAKE_COLUMN)] = scale.reliefShareOfMetres(LAKE_FLOOR_METERS)
        ground.data[at(LAKESHORE_COLUMN)] = scale.reliefShareOfMetres(LAKESHORE_METERS)
        flowTarget[at(LAKESHORE_COLUMN)] = at(LAKE_COLUMN)
        val lakeId = IntArray(cellCount) { LakeResult.NO_LAKE }
        lakeId[at(LAKE_COLUMN)] = 0
        val lakes = LakeResult(
            lakeId,
            listOf(Lake(0, 1, scale.reliefShareOfMetres(LAKE_SURFACE_METERS), at(LAKE_COLUMN))),
            cellsAcross = CELLS_ACROSS
        )

        val gradient = ChannelInitiation.gradientToReceiver(config, isLand, ground, flowTarget, lakes)
        val cellWidthMeters = (config.cellWidthKm * 1000.0).toFloat()
        val coastExpected = COAST_METERS / cellWidthMeters
        val lakeshoreExpected = (LAKESHORE_METERS - LAKE_SURFACE_METERS) / cellWidthMeters
        println(
            "CHANNEL FALL the coastal cell's gradient %.3g against %.3g to the shoreline; the lakeshore's %.3g against %.3g to the surface"
                .format(gradient[at(COAST_COLUMN)], coastExpected, gradient[at(LAKESHORE_COLUMN)], lakeshoreExpected)
        )
        assertTrue(
            abs(gradient[at(COAST_COLUMN)] - coastExpected) <= coastExpected * TOLERANCE,
            "the coastal cell's gradient is %.3g, against %.3g for its 6 m of fall to the shoreline: the fall was taken to the sea floor"
                .format(gradient[at(COAST_COLUMN)], coastExpected)
        )
        assertTrue(
            abs(gradient[at(LAKESHORE_COLUMN)] - lakeshoreExpected) <= lakeshoreExpected * TOLERANCE,
            "the lakeshore cell's gradient is %.3g, against %.3g for its 10 m of fall to the lake's surface: the fall was taken to the lake's floor"
                .format(gradient[at(LAKESHORE_COLUMN)], lakeshoreExpected)
        )
    }

    private companion object {
        const val CELLS_ACROSS = 16
        const val CELLS_DOWN = 8
        const val SEA_COLUMN = 0
        const val COAST_COLUMN = 1
        const val LAKESHORE_COLUMN = 8
        const val LAKE_COLUMN = 9
        const val SEA_DEPTH_METERS = 400f
        const val COAST_METERS = 6f
        const val LAKE_FLOOR_METERS = 300f
        const val LAKE_SURFACE_METERS = 330f
        const val LAKESHORE_METERS = 340f

        /** Float rounding of a few meters taken through a ruler of thousands, and nothing more. */
        const val TOLERANCE = 1e-3f
    }
}
