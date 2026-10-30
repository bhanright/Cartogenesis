package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ChannelBelt
import com.cartogenesis.worldgen.pipeline.ChannelTree
import com.cartogenesis.worldgen.pipeline.FlintsLaw
import com.cartogenesis.worldgen.pipeline.PlainApron
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A filled plain's channel and the overbank's apron beside it, on a control of one trunk across a
 * flat floor, graded as the plains grade (docs/DESIGN_LEDGER.md, TH1-3e4d; docs/CONVENTIONS.md,
 * rule 14). Each side of a cell costs the steeper of the overbank's grade ([PlainApron]) and its belt
 * grade ([ChannelBelt]), and each channel is offered its level along the tree ([ChannelTree]).
 *
 * At 512 and 1,024 rows alike:
 * - a one-cell trunk draining 10⁶ km² grades along itself at Flint's grade to the bit;
 * - the ground beside it stands at the planar eikonal solution, the trunk's level plus the distance
 *   across times `√(S_ob² − S_ch²)`, so the apron's own gradient is the overbank's, to a part in a
 *   thousand, out to where the belt's grade overtakes the overbank's, `λ/θ ln(S_ob / S_ch)`, 115 km;
 * - a 10⁴ km² tributary across it, whose own grade is steeper than the apron's, grades at the
 *   apron's.
 *
 * The control is the grading before the overbank, TH1-3e4c's: each cell at its belt's grade and no
 * channel offered. Its ground a cell off the trunk rose 1.35 times the trunk's grade, a meter where
 * the apron stands five.
 */
class PlainApronTest {

    @Test
    fun `a trunk grades along itself at its own law and the ground beside it at the overbank's grade, on every grid`() {
        val trunkGrade = FlintsLaw.gradeMetresPerKm(TRUNK_KM2)
        val overbank = PlainApron.OVERBANK_GRADE_METRES_PER_KM
        val across = sqrt(overbank * overbank - trunkGrade * trunkGrade)
        val reachKm = ChannelBelt.CATCHMENT_FALLOFF_KM / FlintsLaw.CONCAVITY * kotlin.math.ln(overbank / trunkGrade)
        for (rows in GRIDS) {
            val frame = GroundFrame.of(WorldGenConfig.forRows(0L, rows))
            val trunkRow = rows / 2
            val firstColumn = frame.cellsAcross / 4
            val lengthColumns = ceil(TRUNK_LENGTH_KM / frame.eastWestStepKm[trunkRow]).toInt()
            val bandRows = ceil(BAND_KM / frame.cellHeightKm).toInt()
            val tributaryColumn = firstColumn + lengthColumns / 2
            val tributaryRows = ceil(TRIBUTARY_LENGTH_KM / frame.cellHeightKm).toInt()
            fun cellAt(row: Int, column: Int) = row * frame.cellsAcross + column
            val cells = ArrayList<Int>()
            for (row in trunkRow - bandRows..trunkRow + bandRows) for (column in firstColumn..firstColumn + lengthColumns) cells.add(cellAt(row, column))
            val region = cells.toIntArray().also { it.sort() }
            val inRegion = BooleanArray(frame.cellCount).also { mark -> region.forEach { mark[it] = true } }
            // The tree: the trunk east from its mouth, each cell draining to the one west of it; the
            // tributary north from the trunk's middle; every other cell its own.
            val receiver = IntArray(frame.cellCount) { -1 }
            val catchmentKm2 = DoubleArray(frame.cellCount) { frame.eastWestStepKm[frame.rowOf(it)] * frame.cellHeightKm }
            for (column in firstColumn..firstColumn + lengthColumns) {
                catchmentKm2[cellAt(trunkRow, column)] = TRUNK_KM2
                if (column > firstColumn) receiver[cellAt(trunkRow, column)] = cellAt(trunkRow, column - 1)
            }
            for (step in 1..tributaryRows) {
                catchmentKm2[cellAt(trunkRow - step, tributaryColumn)] = TRIBUTARY_KM2
                receiver[cellAt(trunkRow - step, tributaryColumn)] = cellAt(trunkRow - step + 1, tributaryColumn)
            }
            val march = FastMarchingDistance.OverCells(frame)
            val ownKm2 = DoubleArray(region.size) { catchmentKm2[region[it]] }
            val beltKm2 = DoubleArray(region.size)
            ChannelBelt(march).catchmentsKm2(region, region.size, ownKm2, beltKm2)
            val beltGrade = DoubleArray(frame.cellCount)
            region.forEachIndexed { index, cell -> beltGrade[cell] = FlintsLaw.gradeMetresPerKm(beltKm2[index]) }
            val sideCost = DoubleArray(frame.cellCount) { maxOf(overbank, beltGrade[it]) }
            val channels = ChannelTree(frame).also { it.set(region, region.size, { cell -> receiver[cell] }, { cell -> catchmentKm2[cell] }, 1.0) }
            val mouth = cellAt(trunkRow, firstColumn)

            fun grade(costs: DoubleArray, offers: FastMarchingDistance.OverCells.TreeOffers?): Pair<DoubleArray, Array<FastMarchingDistance.OverCells.ArrivedBy?>> {
                val level = DoubleArray(frame.cellCount) { Double.NaN }
                val how = arrayOfNulls<FastMarchingDistance.OverCells.ArrivedBy>(frame.cellCount)
                march.grow(intArrayOf(mouth), 1, doubleArrayOf(0.0), costs, { inRegion[it] }, FastMarchingDistance.OverCells.StepCost.LESSER_OF_THE_TWO, offers) { cell, arrival ->
                    level[cell] = arrival
                    how[cell] = march.arrivedBy(cell)
                    true
                }
                return level to how
            }
            val (level, how) = grade(sideCost, channels)

            // The trunk, along itself at Flint's grade to the bit.
            var trunkLevel = 1.0
            for (column in firstColumn + 1..firstColumn + lengthColumns) {
                val cell = cellAt(trunkRow, column)
                val below = cellAt(trunkRow, column - 1)
                assertEquals(FastMarchingDistance.OverCells.ArrivedBy.TREE, how[cell], "trunk cell at column $column, $rows rows, took the apron's level")
                val expected = level[below] + channels.gradeOf(cell) * channels.stepKm(below, cell)
                assertEquals(expected.toRawBits(), level[cell].toRawBits(), "trunk cell at column $column, $rows rows, is not its receiver's level plus its grade")
                val ratio = (level[cell] - level[below]) / channels.stepKm(below, cell) / trunkGrade
                if (abs(ratio - 1.0) > abs(trunkLevel - 1.0)) trunkLevel = ratio
            }

            // The apron, beside the trunk past its mouth's own fan, on both sides, out to the reach.
            var worstApron = 0.0
            var oneCellOffMetres = 0.0
            val readFrom = firstColumn + ceil(APRON_FROM_THE_MOUTH_KM / frame.eastWestStepKm[trunkRow]).toInt()
            for (column in readFrom..firstColumn + lengthColumns) {
                if (abs(column - tributaryColumn) <= 1) continue
                for (rowStep in -bandRows..bandRows) {
                    val offKm = abs(rowStep) * frame.cellHeightKm
                    if (rowStep == 0 || offKm > reachKm) continue
                    val cell = cellAt(trunkRow + rowStep, column)
                    val expected = level[cellAt(trunkRow, column)] + offKm * across
                    val rise = level[cell] - level[cellAt(trunkRow, column)]
                    worstApron = maxOf(worstApron, abs(rise / (offKm * across) - 1.0))
                    if (abs(rowStep) == 1 && column == readFrom) oneCellOffMetres = rise
                    assertTrue(abs(level[cell] - expected) <= APRON_AGREEMENT * offKm * across,
                        "at $rows rows the apron ${offKm.toInt()} km off the trunk rises ${rise} m, not ${offKm * across}")
                }
            }

            // The tributary, steeper than the apron, at the apron's level and by its sides.
            var tributaryCells = 0
            for (step in 1..tributaryRows) {
                val offKm = step * frame.cellHeightKm
                if (offKm > reachKm) continue
                val cell = cellAt(trunkRow - step, tributaryColumn)
                tributaryCells++
                assertEquals(FastMarchingDistance.OverCells.ArrivedBy.SIDE, how[cell], "the tributary $step rows up at $rows rows took its own law's level")
                val expected = level[cellAt(trunkRow, tributaryColumn)] + offKm * across
                assertTrue(abs(level[cell] - expected) <= APRON_AGREEMENT * offKm * across, "the tributary $step rows up at $rows rows stands at ${level[cell]}, not the apron's $expected")
            }

            // The control: TH1-3e4c's grading, each cell at its belt's grade and no channel offered.
            val (before, _) = grade(beltGrade, null)
            val beforeOneCellOff = before[cellAt(trunkRow - 1, readFrom)] - before[cellAt(trunkRow, readFrom)]
            println(
                "PLAIN APRON at %d rows: the trunk's level %.6f of Flint's; the apron within %.2e of the planar eikonal to %.0f km, %.2f m a cell off where %.2f m is the planar's; the tributary at the apron on %d cells; TH1-3e4c's grading a cell off: %.2f m"
                    .format(Locale.ROOT, rows, trunkLevel, worstApron, reachKm, oneCellOffMetres, frame.cellHeightKm * across, tributaryCells, beforeOneCellOff)
            )
            assertTrue(abs(trunkLevel - 1.0) <= LEVEL_ROUNDING, "the trunk at $rows rows grades at $trunkLevel of Flint's law")
            assertTrue(tributaryCells > 0, "no tributary cell inside the reach at $rows rows")
            assertTrue(abs(beforeOneCellOff / (frame.cellHeightKm * across) - 1.0) > APRON_AGREEMENT,
                "the control at $rows rows stands at the apron's level, so the clause cannot tell the gradings apart")
        }
    }

    private companion object {
        /** The census's grid and the application's. */
        val GRIDS = listOf(512, 1_024)

        /** The trunk's catchment, a great river's, and the tributary's, steeper than the apron at its own law, km². */
        const val TRUNK_KM2 = 1e6
        const val TRIBUTARY_KM2 = 1e4

        /** The trunk's length, the band each side of it, and the tributary's length, km. */
        const val TRUNK_LENGTH_KM = 1_200.0
        const val BAND_KM = 200.0
        const val TRIBUTARY_LENGTH_KM = 160.0

        /**
         * How far up the trunk from its mouth the apron is read from, km: past the fan the mouth's
         * own cell spreads, where the march's ground is a point source's and not the trunk's.
         */
        const val APRON_FROM_THE_MOUTH_KM = 200.0

        /**
         * How near the apron must come to the planar solution: a part in a thousand. The march's
         * update is exact for a plane; the rows beside the trunk are a hair shorter east, by the
         * square of their latitude, and the update leans on them a little.
         */
        const val APRON_AGREEMENT = 1e-3

        /** The trunk's level is its grade over the step to the bit; what is left is the division that reads it. */
        const val LEVEL_ROUNDING = 1e-12
    }
}
