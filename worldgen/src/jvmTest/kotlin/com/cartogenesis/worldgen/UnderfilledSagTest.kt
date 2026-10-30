package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.SedimentFill
import java.util.Locale
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * An underfilled cratonic sag fills from its shores, and its deep water far from them starves
 * (docs/DESIGN_LEDGER.md, TH1-3e4).
 *
 * An epicontinental sea its rivers cannot fill builds out from where the grain comes in: deltas
 * and their clinoforms prograde from the land, and the deep center is left (Hudson Bay, the Black
 * Sea, the Gulf of Mexico). Until TH1-3e4 the sag's plain was lowered as a whole until the grain
 * under it was what it was owed, which fills the deepest ground first wherever it lies: on seed 99
 * at 1,024 rows sag 189 put up to 4,400 m into a stray hole of ocean floor at its north and left a
 * shallow strait beside its land (rows 469 to 501, columns 1,036 to 1,046) an open pit.
 *
 * The bar is a front with its foreset allowed. The sag's cells and the valleys its plain backfills
 * are measured by their distance on the ground from the sag's land, through the plain itself; the
 * front is the nearest of them that stands below the plain's graded surface. No cell beyond that
 * front may stand above a delta's foreset hung from the surface there
 * ([SedimentFill.DELTA_FORESET_METRES_PER_KM]), while nearer cells wait unfilled.
 */
class UnderfilledSagTest {

    @Test
    fun `an underfilled sag fills from its shore and leaves its far deeps starved`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val world = SharedWorlds.world(config)
        val drawn = FilledPlains.drawn(world)
        val frame = GroundFrame.of(config)
        val sag = drawn.plains.filter { it.isCratonicSea }.maxByOrNull { plain ->
            plain.cells.indices.count { plain.isOwn[it] && inTheStrait(frame, plain.cells[it]) }
        }
        assertTrue("seed $SEED has no cratonic sag at its strait", sag != null && sag.cells.indices.any { sag.isOwn[it] && inTheStrait(frame, sag.cells[it]) })
        sag!!
        val front = SagFront.read(config, world.erosion.height.data, drawn, sag) { inTheStrait(frame, it) }
        println(
            "UNDERFILLED SAG seed %d at %d rows: basin %d, %d cells (%d its own); the front %.1f km from the land; %d cells beyond it above the foreset, the most %.0f m above it at (%d, %d); the strait's deepest %.0f m below the sea, raised %.0f m there; the deepest ground under the sag %.0f m, raised %.0f m"
                .format(Locale.ROOT, SEED, ROWS, sag.basin, sag.cells.size, sag.isOwn.count { it }, front.frontKm, front.aboveTheForeset,
                    front.mostAboveMetres, front.mostAboveColumn, front.mostAboveRow, front.straitDeepestMetres, front.straitLaidMetres,
                    front.deepestGroundMetres, front.deepestLaidMetres)
        )
        assertTrue(
            "%d cells of seed %d's sag stand above the foreset hung from its front %.1f km out, the most by %.0f m at (%d, %d), while nearer cells stand unfilled"
                .format(Locale.ROOT, front.aboveTheForeset, SEED, front.frontKm, front.mostAboveMetres, front.mostAboveColumn, front.mostAboveRow),
            front.aboveTheForeset == 0
        )
    }

    private fun inTheStrait(frame: GroundFrame, cell: Int): Boolean =
        frame.rowOf(cell) in STRAIT_ROWS && frame.columnOf(cell) in STRAIT_COLUMNS

    private companion object {
        const val SEED = 99L

        /** The grid seed 99's strait was traced on, and the strait itself there. */
        const val ROWS = 1_024
        val STRAIT_ROWS = 469..501
        val STRAIT_COLUMNS = 1_036..1_046
    }
}

/** How a sag's fill stands against its front: see [UnderfilledSagTest]. */
internal class SagFront(
    val frontKm: Double,
    val aboveTheForeset: Int,
    val mostAboveMetres: Double,
    val mostAboveColumn: Int,
    val mostAboveRow: Int,
    val straitDeepestMetres: Double,
    val straitLaidMetres: Double,
    val deepestGroundMetres: Double,
    val deepestLaidMetres: Double
) {
    companion object {
        /**
         * How far a laid top may stand from the surface it was laid to and still be at it, meters:
         * the grain table's step. A top is read back from the grain laid through two tables of
         * grain, thickness and rise at decimeter steps, linear between them, so it comes back within
         * a step of where it was laid.
         */
        const val READBACK_METRES = 0.1

        /**
         * [sag]'s front and what stands beyond it, on the [ground] the sediment was laid on; the
         * strait's figures are read over the cells [inStrait] names.
         */
        fun read(
            config: WorldGenConfig,
            ground: FloatArray,
            drawn: FilledPlains.Drawn,
            sag: SedimentFill.DrawnPlain,
            inStrait: (Int) -> Boolean
        ): SagFront {
            val frame = GroundFrame.of(config)
            val metresPerField = config.scale.reliefSpanMetres.toDouble()
            val sea = drawn.laid.fill.seaLaidAgainst
            // The basins' laying alone: the margins' fronts build into a sag's deep water too.
            val laid = drawn.laid.fill.heightAfterBasins
            val distanceKm = distanceFromLandKm(frame, sea, sag)
            val toleranceField = READBACK_METRES / metresPerField
            var frontKm = Double.POSITIVE_INFINITY
            for ((index, cell) in sag.cells.withIndex()) {
                if (distanceKm[cell] == FastMarchingDistance.UNREACHED) continue
                if (laid[cell] < sag.surface[index] - toleranceField) frontKm = minOf(frontKm, distanceKm[cell].toDouble())
            }
            val foresetPerKm = SedimentFill.DELTA_FORESET_METRES_PER_KM / metresPerField
            var above = 0
            var mostAbove = 0.0
            var mostAboveCell = -1
            var straitDeepest = 0.0
            var straitLaid = 0.0
            var deepestGround = 0.0
            var deepestLaid = 0.0
            val shoreline = drawn.laid.sea.shorelineHeight
            for ((index, cell) in sag.cells.withIndex()) {
                val groundMetres = (ground[cell] - shoreline) * metresPerField
                val raisedMetres = (laid[cell] - ground[cell]) * metresPerField
                if (sag.isOwn[index] && groundMetres < deepestGround) {
                    deepestGround = groundMetres
                    deepestLaid = raisedMetres
                }
                if (sag.isOwn[index] && inStrait(cell)) {
                    val standing = (laid[cell] - shoreline) * metresPerField
                    if (standing < straitDeepest) {
                        straitDeepest = standing
                        straitLaid = raisedMetres
                    }
                }
                val distance = distanceKm[cell].toDouble()
                if (distance == FastMarchingDistance.UNREACHED.toDouble() || distance <= frontKm || raisedMetres <= READBACK_METRES) continue
                val foresetTop = sag.surface[index] - foresetPerKm * (distance - frontKm)
                val excess = (laid[cell] - foresetTop - toleranceField) * metresPerField
                if (excess > 0.0) {
                    above++
                    if (excess > mostAbove) {
                        mostAbove = excess
                        mostAboveCell = cell
                    }
                }
            }
            return SagFront(
                frontKm, above, mostAbove,
                if (mostAboveCell >= 0) frame.columnOf(mostAboveCell) else -1, if (mostAboveCell >= 0) frame.rowOf(mostAboveCell) else -1,
                -straitDeepest, straitLaid, -deepestGround, deepestLaid
            )
        }

        /**
         * Each cell's distance from [sag]'s land through its plain, km, [FastMarchingDistance.UNREACHED]
         * where no path reaches: its cells on land, and its own cells of [sea] beside land, are where
         * the grain comes in. One entry per cell of the grid.
         */
        fun distanceFromLandKm(frame: GroundFrame, sea: BooleanArray, sag: SedimentFill.DrawnPlain): FloatArray {
            val inPlain = BooleanArray(frame.cellCount)
            sag.cells.forEach { inPlain[it] = true }
            val distanceKm = FloatArray(frame.cellCount) { FastMarchingDistance.UNREACHED }
            for ((index, cell) in sag.cells.withIndex()) {
                if (!sea[cell] || (sag.isOwn[index] && touchesLand(frame, cell, sea))) distanceKm[cell] = 0f
            }
            FastMarchingDistance.run(frame, distanceKm, inPlain)
            return distanceKm
        }

        /** Whether any of [cell]'s eight neighbors on the sphere is land, not [sea]. */
        fun touchesLand(frame: GroundFrame, cell: Int, sea: BooleanArray): Boolean {
            val column = frame.columnOf(cell)
            val row = frame.rowOf(cell)
            for (rowStep in -1..1) for (columnStep in -1..1) {
                if (rowStep == 0 && columnStep == 0) continue
                val neighbor = frame.cellAt(column, row, columnStep, rowStep)
                if (neighbor >= 0 && !sea[neighbor]) return true
            }
            return false
        }
    }
}
