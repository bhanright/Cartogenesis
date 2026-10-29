package com.cartogenesis.desktop

import com.cartogenesis.worldgen.pipeline.IsostasyParity
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

/**
 * Rule 8's parity clause for the plate's per-cell passes: the card's caps and bend against the
 * processor's own (`PlateOnTheSphere`), on `IsostasyParity`'s fixture.
 *
 * The processor is the reference and the card is asked to agree with it. Neither pass iterates, so
 * there is nothing for a rounding difference to compound through: a cap node is a tent-weighted mean
 * of a few to a few thousand cells, summed in a float where the processor holds a double, and a map
 * cell is two or three weighted band values and four cap nodes. Both are held to a relative bar a
 * float's own precision explains for such a sum: [PARITY] of the processor's largest value.
 *
 * Skipped rather than failed where there is no device: a machine with no graphics card has nothing
 * to be in parity with, and `GlContext` says so.
 */
class GpuIsostasyTest {

    @Test
    fun `the card gathers and assembles the plate as the processor does`() {
        val probe = GpuIsostasy.createOrNull()
        val accelerator = probe.accelerator
        assumeTrue(accelerator != null, "no graphics device: ${probe.unavailableBecause}")

        // A synthetic load on a world's grid rather than a generated world: the seam takes arrays,
        // so what is measured is the arithmetic and not the pipeline that feeds it.
        val fixture = IsostasyParity.fixture()
        val onTheCard = runBlocking { fixture.askDevice(accelerator!!) }
        assumeTrue(onTheCard != null, "the device declined the job")
        val gap = fixture.compare(onTheCard!!)
        println(
            ("TH1-3e2 PARITY %dx%d cells, caps %d a side: the caps' load %.2e of the largest %.3e Pa apart, the bend %.2e of" +
                " the largest %.1f m").format(
                fixture.cellsAcross, fixture.cellsDown, fixture.capSide, gap.worstCapLoadShare, gap.largestCapLoadPascals,
                gap.worstBendShare, gap.largestBendMeters
            )
        )
        assertTrue(
            gap.worstCapLoadShare <= PARITY,
            "the card's caps are ${"%.2e".format(gap.worstCapLoadShare)} of the largest load off the processor's, over the" +
                " ${"%.0e".format(PARITY)} a float's sum explains"
        )
        assertTrue(
            gap.worstBendShare <= PARITY,
            "the card's bend is ${"%.2e".format(gap.worstBendShare)} of the largest bend off the processor's, over the" +
                " ${"%.0e".format(PARITY)} a float's sum explains"
        )
    }

    private companion object {
        /**
         * A hundred thousandth of the largest value: a float carries seven digits, and a polar
         * node's mean is a sum over a few thousand of the map's cells whose rounding grows as the
         * square root of their count, sixty times a float's last place.
         */
        const val PARITY = 1e-5
    }
}
