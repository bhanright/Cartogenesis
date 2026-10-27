package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.abs
import kotlin.math.max

/**
 * The floor every device's pelagic sediment pass ([CrustMapAccelerator.seafloorSediment]) is held
 * to the processor on, and the measure of how far its answer sits from [SeafloorSediment]'s own
 * (docs/DESIGN_LEDGER.md, TH1-3).
 *
 * The pass is a closed form of a cell's age and row and nothing else, so its fixture is every age
 * the history gives a floor at every latitude the map has: a map of [ROWS] rows on which the age
 * runs across the columns from nothing to [OLDEST_AGE_MYR], with every [BARE_EVERY]th cell bare
 * (no floor), which must stay bare.
 *
 * The bar is single precision's: the device's square root, quotients and products each round to
 * half a unit in the last place of `2^24`, and GLSL promises its exponential to within `3 + 2|x|`
 * units, `x` here at most the column over its compaction length, under 4, so 11. The cover's
 * polynomial in latitude cancels near 27 degrees, where its three terms, 52, 67 and 34 m per root
 * Myr, sum to 18: its own roundings are worth eight times as much there. So a lift is held to
 * [RELATIVE_BAR] of itself; measured on the card, 23 units at worst.
 */
class SeafloorSedimentParity private constructor(private val inputs: SeafloorSedimentInputs, private val reference: FloatArray) {

    val cellsAcross: Int get() = inputs.mapColumns
    val cellsDown: Int get() = inputs.mapRows

    /** The device's answer on the fixture, or null where it declined. */
    suspend fun askDevice(device: CrustMapAccelerator): FloatArray? = device.seafloorSediment(inputs)

    /** How far a device's answer sits from the processor's: the worst relative gap where there is sediment, and bare cells the device covered. */
    class Gap(val worstRelative: Double, val bar: Double, val bareCovered: Int, val coveredCells: Int) {
        val withinBars: Boolean get() = worstRelative <= bar && bareCovered == 0
    }

    fun compare(device: FloatArray): Gap {
        var worst = 0.0
        var bareCovered = 0
        var covered = 0
        for (cell in reference.indices) {
            if (reference[cell] <= 0f) {
                if (device[cell] != 0f) bareCovered++
                continue
            }
            covered++
            worst = max(worst, abs((device[cell] - reference[cell]).toDouble()) / reference[cell])
        }
        return Gap(worst, RELATIVE_BAR, bareCovered, covered)
    }

    companion object {
        const val ROWS = 512

        /** The oldest floor the fixture lays, Myr: older than any the history keeps. */
        const val OLDEST_AGE_MYR = 300f

        /** Every this many cells, the fixture's floor is bare. */
        const val BARE_EVERY = 7

        /**
         * A lift's bar, as a share of itself: the exponential's eleven units, the polynomial's three
         * roundings eight times over, and the other half-dozen operations' one each, rounded up to
         * sixty-four units in `2^24`.
         */
        const val RELATIVE_BAR = 64.0 / 16_777_216.0

        fun fixture(): SeafloorSedimentParity {
            val config = WorldGenConfig(seed = 1L, width = 2 * ROWS, height = ROWS)
            val columns = config.width
            val ages = FloatArray(columns * config.height) { cell ->
                if (cell % BARE_EVERY == 0) 0f else OLDEST_AGE_MYR * (cell % columns) / (columns - 1)
            }
            val inputs = SeafloorSediment.inputs(config, ages)
            return SeafloorSedimentParity(inputs, SeafloorSediment.readOnProcessor(inputs))
        }
    }
}
