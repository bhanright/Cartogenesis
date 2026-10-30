package com.cartogenesis.cartography

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.GaussianBlur
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.FloatField
import kotlin.math.ceil
import kotlin.math.exp

/**
 * A Gaussian of one spread on the ground, [sigmaKm], on every row of [frame]'s grid.
 *
 * `GaussianBlur` takes one east-west spread in columns for the whole map, which is the spread on
 * the ground only at the equator: a row at 60 degrees is half as long, so the same columns there
 * reach twice as far, and near a pole a disc of columns is a wedge (`GroundFrame`'s note). Here each
 * row has taps of its own, `sigmaKm` over that row's east-west step, and north-south the spread is
 * `sigmaKm` over a row's height on every row, so the kernel is round on the ground everywhere
 * (conventions rule 13) to the sampling of its taps.
 *
 * A row's taps are the continuous Gaussian at cell centers out to `GaussianBlur.TRUNCATION_SIGMAS`
 * and normalized to one. Where they would reach round the row and past themselves, near a pole,
 * they are folded onto the row's own circle: the parallel is that short, and averaging round it is
 * what the ground there asks. Rows clamp at the poles, as `GaussianBlur`'s do. Sums are in double
 * and each output cell is written once, so the result does not depend on how rows are shared out.
 */
internal class GroundGaussian(private val frame: GroundFrame, sigmaKm: Double) {

    /** Each row's east-west taps, centered: index `radius` is the cell itself. */
    private val rowTaps: Array<DoubleArray> = Array(frame.cellsDown) { row ->
        rowTapsOf(sigmaKm / frame.eastWestStepKm[row], frame.cellsAcross)
    }

    /** The north-south taps, the same on every row. */
    private val downTaps: DoubleArray = GaussianBlur.weights(sigmaKm / frame.cellHeightKm)

    /** Blurs [field] in place. */
    fun apply(field: FloatField) {
        across(field)
        down(field)
    }

    /**
     * [field]'s average over [land] alone, the blur of the field over the blur of the mask, so a
     * coast does not average its ground with the sea's zeros; 0 where no land is in reach.
     */
    fun landAverage(field: FloatField, land: BooleanArray): FloatArray {
        val sum = FloatField(field.width, field.height)
        val weight = FloatField(field.width, field.height)
        for (cell in land.indices) {
            if (!land[cell]) continue
            sum.data[cell] = field.data[cell]
            weight.data[cell] = 1f
        }
        apply(sum)
        apply(weight)
        return FloatArray(land.size) { cell ->
            if (weight.data[cell] > 0f) sum.data[cell] / weight.data[cell] else 0f
        }
    }

    private fun across(field: FloatField) {
        val cellsAcross = field.width
        val data = field.data
        val blurred = FloatArray(data.size)
        parallelChunks(0, field.height) { startRow, endRow ->
            for (row in startRow until endRow) {
                val taps = rowTaps[row]
                val radius = taps.size / 2
                val rowStart = row * cellsAcross
                for (column in 0 until cellsAcross) {
                    var sum = 0.0
                    var source = column - radius
                    while (source < 0) source += cellsAcross
                    for (tap in taps.indices) {
                        sum += taps[tap] * data[rowStart + source]
                        source++
                        if (source == cellsAcross) source = 0
                    }
                    blurred[rowStart + column] = sum.toFloat()
                }
            }
        }
        blurred.copyInto(data)
    }

    private fun down(field: FloatField) {
        val cellsAcross = field.width
        val cellsDown = field.height
        val radius = downTaps.size / 2
        val data = field.data
        val blurred = FloatArray(data.size)
        parallelChunks(0, cellsDown) { startRow, endRow ->
            val sums = DoubleArray(cellsAcross)
            for (row in startRow until endRow) {
                sums.fill(0.0)
                for (tap in downTaps.indices) {
                    val sourceStart = (row + tap - radius).coerceIn(0, cellsDown - 1) * cellsAcross
                    val weight = downTaps[tap]
                    for (column in 0 until cellsAcross) sums[column] += weight * data[sourceStart + column]
                }
                val rowStart = row * cellsAcross
                for (column in 0 until cellsAcross) blurred[rowStart + column] = sums[column].toFloat()
            }
        }
        blurred.copyInto(data)
    }

    private companion object {
        /**
         * The taps of a Gaussian of [sigmaCells] columns, folded onto a row of [cellsAcross] where
         * they would reach round it: an odd count no longer than the row, the cell itself in the
         * middle.
         */
        fun rowTapsOf(sigmaCells: Double, cellsAcross: Int): DoubleArray {
            val radius = ceil(GaussianBlur.TRUNCATION_SIGMAS * sigmaCells).toInt().coerceAtLeast(1)
            // The longest odd kernel the row holds: past it, taps land on cells already counted.
            val foldedRadius = minOf(radius, (cellsAcross - 1) / 2)
            val taps = DoubleArray(2 * foldedRadius + 1)
            var total = 0.0
            for (offset in -radius..radius) {
                val standardised = offset / sigmaCells
                val weight = exp(-0.5 * standardised * standardised)
                var folded = (offset + foldedRadius).mod(cellsAcross)
                // A row of even length has one cell the odd kernel cannot center on; it takes the
                // nearer side's share, half the turn away.
                if (folded >= taps.size) folded = taps.size - 1
                taps[folded] += weight
                total += weight
            }
            for (tap in taps.indices) taps[tap] /= total
            return taps
        }
    }
}
