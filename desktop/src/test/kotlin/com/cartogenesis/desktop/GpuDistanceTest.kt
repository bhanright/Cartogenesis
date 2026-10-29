package com.cartogenesis.desktop

import com.cartogenesis.worldgen.pipeline.DistanceParity
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

/**
 * Rule 8's parity clause for the jump flood on the ground: the card's winners against the
 * processor's, on [DistanceParity]'s fixture, whose sources stand by both poles, across them and on
 * the seam.
 *
 * The processor is the reference. The card compares haversines in float, so where two candidates
 * stand within a float's rounding of each other it may pick the other; the plain flood's bar is a
 * hundred-thousandth of an equatorial cell between the two winners' distances, and the weighted
 * flood's is what its repair rule leaves the processor itself from brute force, the fixture's own
 * measure (see [DistanceParity]).
 *
 * Skipped rather than failed where there is no device: a machine with no graphics card has
 * nothing to be in parity with, and `GlContext` says so.
 */
class GpuDistanceTest {

    @Test
    fun `the card floods the ground as the processor does`() {
        val probe = GpuDistance.createOrNull()
        val accelerator = probe.accelerator
        assumeTrue(accelerator != null, "no graphics device: ${probe.unavailableBecause}")
        val fixture = DistanceParity.fixture()

        val nearest = runBlocking { fixture.askDeviceForNearest(accelerator!!) }
        assumeTrue(nearest != null, "the device declined the plain flood")
        val plain = fixture.plainGap(nearest!!)
        println(
            "TH1-3e1 PARITY plain flood on %dx%d cells: %d winners differ (%.2e), the two at worst %.2e of an equatorial cell apart (bar %.0e)".format(
                fixture.frame.cellsAcross, fixture.frame.cellsDown, plain.differing, plain.differingShare, plain.worst, plain.bar
            )
        )
        assertTrue(plain.holds, "the card's plain winners stand ${plain.worst} of a cell from the processor's, over ${plain.bar}")

        val lowest = runBlocking { fixture.askDeviceForLowest(accelerator!!) }
        assumeTrue(lowest != null, "the device declined the weighted flood")
        val weighted = fixture.weightedGap(lowest!!)
        println(
            ("TH1-3e1 PARITY weighted flood: %d winners differ (%.2e), their surfaces at worst %.3f m apart;" +
                " the bar %.3f m, the processor's own worst excess over brute force and a float's rounding").format(
                weighted.differing, weighted.differingShare, weighted.worst, weighted.bar
            )
        )
        assertTrue(weighted.holds, "the card's weighted winners stand ${weighted.worst} m from the processor's, over ${weighted.bar}")
    }

    /** The ice sheet's own device hands out this flood, so the glaciation stage reaches it. */
    @Test
    fun `the ice sheet's device carries the flood`() {
        val probe = GpuIceSheet.createOrNull()
        assumeTrue(probe.accelerator != null, "no graphics device: ${probe.unavailableBecause}")
        assertTrue(probe.accelerator!!.distances != null, "the ice sheet's device has no jump flood")
    }
}
