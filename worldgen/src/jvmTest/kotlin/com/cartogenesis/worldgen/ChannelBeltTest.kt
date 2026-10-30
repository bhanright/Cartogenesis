package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ChannelBelt
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The catchment a filled plain's cells are graded by ([ChannelBelt]), on a control of one trunk:
 * a trunk one cell wide keeps its own catchment at its axis on every grid, and the ground beside it
 * takes the trunk's catchment discounted by e every `CATCHMENT_FALLOFF_KM` of ground
 * (docs/DESIGN_LEDGER.md, TH1-3e4c; docs/CONVENTIONS.md, rule 14).
 *
 * A Gaussian mean of the catchment, the belt before it, handed the axis of a 10⁶ km² trunk 0.52 of
 * its catchment at 512 rows and 0.26 at 1,024, a cell's width over the belt's, so the same river
 * graded steeper the finer the grid.
 */
class ChannelBeltTest {

    @Test
    fun `a trunk one cell wide keeps its own catchment at its axis on every grid, and its belt falls off on the ground`() {
        for (rows in GRIDS) {
            val frame = GroundFrame.of(WorldGenConfig.forRows(0L, rows))
            val cells = IntArray(frame.cellCount) { it }
            val ownKm2 = DoubleArray(frame.cellCount) { frame.eastWestStepKm[frame.rowOf(it)] * frame.cellHeightKm }
            val column = frame.cellsAcross / 3
            for (row in (rows * 2 / 5) until (rows * 3 / 5)) ownKm2[row * frame.cellsAcross + column] = TRUNK_KM2
            val beltKm2 = DoubleArray(frame.cellCount)
            ChannelBelt(FastMarchingDistance.OverCells(frame)).catchmentsKm2(cells, cells.size, ownKm2, beltKm2)
            val axis = (rows / 2) * frame.cellsAcross + column
            val besideColumns = (BESIDE_KM / frame.eastWestStepKm[rows / 2]).toInt()
            val beside = (rows / 2) * frame.cellsAcross + column + besideColumns
            val besideKm = besideColumns * frame.eastWestStepKm[rows / 2]
            val expected = TRUNK_KM2 * exp(-besideKm / ChannelBelt.CATCHMENT_FALLOFF_KM)
            println("CHANNEL BELT at %d rows: the axis's belt catchment %.6f of its own; %.0f km beside it %.0f km2 against the cone's %.0f".format(
                Locale.ROOT, rows, beltKm2[axis] / TRUNK_KM2, besideKm, beltKm2[beside], expected))
            assertEquals(TRUNK_KM2, beltKm2[axis], "the trunk's axis at $rows rows takes ${beltKm2[axis]} km2 of its own $TRUNK_KM2")
            assertTrue(abs(beltKm2[beside] / expected - 1.0) <= SIDE_AGREEMENT, "$besideKm km beside the trunk at $rows rows takes ${beltKm2[beside]} km2, not ${expected}")
        }
    }

    private companion object {
        /** The grids the trunk is read on: the census's and the application's. */
        val GRIDS = listOf(512, 1_024)

        /** The trunk's catchment, km²: a great river's, 10⁶. */
        const val TRUNK_KM2 = 1e6

        /** How far beside the trunk the falloff is read, km. */
        const val BESIDE_KM = 60.0

        /**
         * How near the belt beside a straight trunk must come to the exact cone: a part in a thousand.
         * Square to a straight source line the march's update is exact on a flat grid; here the rows
         * beside the one read are a hair shorter east, by the square of a row's span of latitude, and
         * the update leans on them a little.
         */
        const val SIDE_AGREEMENT = 1e-3
    }
}
