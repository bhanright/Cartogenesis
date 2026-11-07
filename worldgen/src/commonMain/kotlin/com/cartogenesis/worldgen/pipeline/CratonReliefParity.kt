package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.model.TectonicsConfig
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * The floor every device's crust relief pass ([CrustMapAccelerator.cratonRelief]) is held to the
 * processor on, and the measure of how far its answer sits from [CratonRelief]'s own
 * (docs/DESIGN_LEDGER.md, CP2).
 *
 * The pass is a closed form of six numbers a cell, so its fixture runs every one of them over its
 * range: a map of [ROWS] rows on which the three noises are standard scores out to [LARGEST_SCORE]
 * deviations, drawn from sines of the cell index so that no two neighbors match, and the three
 * shares run from nothing to whole across the columns, down the rows and along the cells, each
 * exactly 0 and exactly 1 somewhere.
 *
 * The bar is single precision's: fifteen operations, each rounding to half a unit in the last place
 * of `2^24` of its result, on the processor and on the device, which may also fuse a product into a
 * sum and so round in other places. Every partial result is bounded by the sum of the terms' sizes
 * ([CratonRelief.magnitudeMetres]), so the two answers stand at most fifteen units of that sum
 * apart, and a cell is held to [RELATIVE_BAR] of it.
 */
class CratonReliefParity private constructor(private val inputs: CratonReliefInputs, private val reference: FloatArray) {

    val cellsAcross: Int get() = inputs.mapColumns
    val cellsDown: Int get() = inputs.mapRows

    /** The device's answer on the fixture, or null where it declined. */
    suspend fun askDevice(device: CrustMapAccelerator): FloatArray? = device.cratonRelief(inputs)

    /**
     * How far a device's answer sits from the processor's: the worst gap over the terms' sizes among
     * the cells whose gap is a number, the cells past the bar, and how many cells' gaps are not finite.
     */
    class Gap(val worstRelative: Double, val bar: Double, val cellsPastBar: Int, val cells: Int, val nonFiniteCells: Int) {
        val withinBars: Boolean get() = cellsPastBar == 0
    }

    /**
     * [device] against the reference, cell by cell. A cell is past the bar wherever its gap is not at
     * or under it, which counts a gap that is not a number as well as one too large: `gap > bar` is
     * false for NaN, and a device answering NaN on a cell of positive size is a broken pass. The worst
     * gap is read over the finite gaps, so one NaN or infinity does not hide the rest, and the
     * non-finite ones are counted beside it.
     */
    fun compare(device: FloatArray): Gap {
        var worst = 0.0
        var past = 0
        var nonFinite = 0
        for (cell in reference.indices) {
            val magnitude = CratonRelief.magnitudeMetres(cell, inputs)
            if (magnitude <= 0.0) {
                if (device[cell] != 0f) past++
                if (!device[cell].isFinite()) nonFinite++
                continue
            }
            val gap = abs((device[cell] - reference[cell]).toDouble()) / magnitude
            if (gap.isFinite()) worst = max(worst, gap) else nonFinite++
            if (!(gap <= RELATIVE_BAR)) past++
        }
        return Gap(worst, RELATIVE_BAR, past, reference.size, nonFinite)
    }

    companion object {
        const val ROWS = 512

        /** The noises' largest standard score on the fixture: past any a Gaussian field of a million cells reaches. */
        const val LARGEST_SCORE = 6.0

        /** Fifteen roundings of half a unit on either side, rounded up to sixteen units in `2^24`. */
        const val RELATIVE_BAR = 16.0 / 16_777_216.0

        fun fixture(): CratonReliefParity {
            val columns = 2 * ROWS
            val rows = ROWS
            val cells = columns * rows
            fun score(cell: Int, phase: Double) = (LARGEST_SCORE * sin(cell * phase + phase)).toFloat()
            fun ramp(position: Int, length: Int) = (position.toFloat() / (length - 1)).coerceIn(0f, 1f)
            val defaults = TectonicsConfig()
            val inputs = CratonReliefInputs(
                mapColumns = columns,
                mapRows = rows,
                shapeNoise = FloatArray(cells) { score(it, 0.7548776662) },
                heldNoise = FloatArray(cells) { score(it, 0.5698402910) },
                longNoise = FloatArray(cells) { score(it, 0.3247179572) },
                interiorShare = FloatArray(cells) { ramp(it % columns, columns) },
                continentalShare = FloatArray(cells) { ramp(it / columns, rows) },
                orogenShare = FloatArray(cells) { ramp(it % 97, 97) },
                marginReliefMetres = defaults.marginReliefStandardDeviationMetres,
                heldBandMetres = defaults.cratonHeldBandMetres,
                longBandMetres = defaults.cratonLongBandMetres,
                oceanicReliefMetres = defaults.oceanicReliefStandardDeviationMetres,
                orogenReliefMetres = defaults.orogenReliefStandardDeviationMetres
            )
            return CratonReliefParity(inputs, CratonRelief.readOnProcessor(inputs))
        }
    }
}
