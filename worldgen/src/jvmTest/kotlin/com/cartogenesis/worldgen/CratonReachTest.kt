package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.PlateStage
import kotlin.math.abs
import kotlin.math.exp
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * A craton thickens over the same four hundred kilometres whichever way you walk off the coast.
 *
 * `TectonicsConfig.cratonReachKm` is a length on the ground — Watts's 200 to 500 km of margin
 * thinning — and the profile that spends it is read off a jump-flood distance field. That field
 * counts cells, and this map's cells are not square: at 512 by 512 on a world 12,000 km round and
 * 6,000 from pole to pole, a cell is 23.4 km across and 11.7 km down. Converting the count with the
 * cell's *width* therefore calls 34 rows 797 km when they are 398, so the craton reaches full
 * thickness over half the distance northward that it takes westward and every continent carries an
 * ellipse instead of a profile.
 *
 * Measured on two synthetic crusts, one whose edge runs east-west and one whose edge runs
 * north-south, at the cell that stands as far inside the crust in each as the grid's rows and
 * columns allow, near the equator. Since the distances are the sphere's (docs/DESIGN_LEDGER.md,
 * TH1-3e1) a column there is the cosine of its row's latitude of the equator's width, half a row
 * south of the equator a few millionths short, so each reading is held to the profile at its own
 * distance on the ground, the great circle to the nearest cell of oceanic crust: the same
 * function of kilometers whichever way you walk.
 */
class CratonReachTest {

    @Test
    fun `the craton profile is the same walking inland in either direction`() = listOf(
        WorldGenConfig(seed = 1L, width = 512, height = 512),
        WorldGenConfig.forRows(1L, 512)
    ).forEach { config ->
        val rowsInland = kotlin.math.round(config.rowsFor(INLAND_KM)).toInt()
        val columnsInland = kotlin.math.round(config.cellsFor(INLAND_KM)).toInt()
        val kilometresDown = rowsInland * config.cellHeightKm
        val kilometresAcross = columnsInland * config.cellWidthKm

        // The last oceanic cell is the row or column before the edge, so a point that stands n
        // cells from the crust's own edge is n - 1 cells inside the first continental one.
        val acrossTheEdge = PlateStage.cratonInteriorShare(config, crustBelowRow(config))[
            (EDGE_ROW + rowsInland - 1) * config.width + config.width / 2
        ]
        val downTheEdge = PlateStage.cratonInteriorShare(config, crustRightOfColumn(config))[
            config.height / 2 * config.width + EDGE_COLUMN + columnsInland - 1
        ]
        val frame = GroundFrame.of(config)
        val downGroundKm = groundKmToOcean(frame, (EDGE_ROW + rowsInland - 1) * config.width + config.width / 2) { _, row -> row < EDGE_ROW }
        val acrossGroundKm = groundKmToOcean(frame, config.height / 2 * config.width + EDGE_COLUMN + columnsInland - 1) { column, _ -> column < EDGE_COLUMN }
        val reachKm = config.tectonics.cratonReachKm
        val acrossTheEdgeOff = abs(acrossTheEdge - (1.0 - exp(-downGroundKm / reachKm)))
        val downTheEdgeOff = abs(downTheEdge - (1.0 - exp(-acrossGroundKm / reachKm)))
        val gap = maxOf(acrossTheEdgeOff, downTheEdgeOff)
        println(
            ("CRATON %d rows inland (%.4f km on the ground) the interior share is %.6f; %d columns inland" +
                " (%.4f km on the ground) it is %.6f; each off the profile at its own distance by at most %.2e")
                .format(
                    rowsInland, downGroundKm, acrossTheEdge,
                    columnsInland, acrossGroundKm, downTheEdge, gap
                )
        )

        assertTrue(
            "the two points are ${"%.3f".format(kilometresDown)} km and" +
                " ${"%.3f".format(kilometresAcross)} km from their own crust edge, which is not" +
                " the same distance, so the two readings are not comparable",
            abs(kilometresDown - kilometresAcross) < SAME_DISTANCE_KM
        )
        assertTrue(
            "walking north off the crust's edge the craton is ${"%.6f".format(acrossTheEdge)} of" +
                " the way to full thickness and walking west it is" +
                " ${"%.6f".format(downTheEdge)}, one of them ${"%.2e".format(gap)} off the profile at its own" +
                " distance on the ground, over the bar of $ORIENTATION_GAP: the reach is being measured in" +
                " cells rather than kilometres",
            gap < ORIENTATION_GAP
        )
    }

    /** The great circle from [cell] to the nearest cell [isOcean] calls oceanic, km, by brute force. */
    private fun groundKmToOcean(frame: GroundFrame, cell: Int, isOcean: (Int, Int) -> Boolean): Double {
        var nearestKm = Double.MAX_VALUE
        for (other in 0 until frame.cellCount) {
            if (isOcean(frame.columnOf(other), frame.rowOf(other))) nearestKm = minOf(nearestKm, frame.distanceKm(cell, other))
        }
        return nearestKm
    }

    /** Oceanic crust above [EDGE_ROW] and continental below it: an edge running east-west. */
    private fun crustBelowRow(config: WorldGenConfig): FloatField =
        FloatField(
            config.width,
            config.height,
            FloatArray(config.width * config.height) {
                if (it / config.width < EDGE_ROW) OCEANIC else CONTINENTAL
            }
        )

    /** Oceanic crust left of [EDGE_COLUMN] and continental right of it: an edge running north-south. */
    private fun crustRightOfColumn(config: WorldGenConfig): FloatField =
        FloatField(
            config.width,
            config.height,
            FloatArray(config.width * config.height) {
                if (it % config.width < EDGE_COLUMN) OCEANIC else CONTINENTAL
            }
        )

    private companion object {
        const val OCEANIC = 0f
        const val CONTINENTAL = 1f

        /**
         * Where each synthetic crust starts, and how far inland the profile is read.
         *
         * A quarter of the way in, so neither edge is near a pole or near the far side of its own
         * crust. 398.4375 km because it is a whole number of rows and of columns: at 512 by 512 on
         * a 12,000 by 6,000 km world a row is 11.71875 km and a column 23.4375, so 34 rows and 17
         * columns, and on the square cells of 1,024 by 512 thirty-four of each, all come to
         * 398.4375 km — a whisker inside the 400 km `cratonReachKm` asks for, and near enough the
         * knee of `1 - exp(-distance / reach)` that the two orientations are as far apart there as
         * they ever get.
         */
        const val EDGE_ROW = 128
        const val EDGE_COLUMN = 128
        const val INLAND_KM = 398.4375

        /**
         * How far apart the two readings' own distances from the edge may be, in kilometres.
         *
         * They are the same distance exactly, by the arithmetic above; this only refuses a grid on
         * which they would not be, so that the clause below cannot be read as comparing two
         * different walks. A metre is far under a cell and far over the rounding of a double.
         */
        const val SAME_DISTANCE_KM = 1e-3

        /**
         * How far each orientation's interior share may stand from the profile at its own distance
         * on the ground.
         *
         * Zero, to the resolution of the arithmetic: the jump flood reports each point's great
         * circle to its nearest oceanic cell, and `1 - exp(-d / reach)` is then the expression this
         * test evaluates. A millionth is a few float steps beside a share of about 0.63, and nothing
         * between that and the 0.233 the unscaled flood put between the two orientations is
         * anything but the defect.
         */
        const val ORIENTATION_GAP = 1e-6
    }
}
