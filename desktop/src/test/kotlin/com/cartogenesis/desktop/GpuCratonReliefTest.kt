package com.cartogenesis.desktop

import com.cartogenesis.worldgen.pipeline.CratonReliefParity
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

/**
 * The GPU rule's parity clause for the crust's base relief (docs/DESIGN_LEDGER.md, CP2): the card's
 * relief of every cell against `CratonRelief`'s own, on [CratonReliefParity]'s fixture and to its
 * bar.
 *
 * Skipped rather than failed where there is no device.
 */
class GpuCratonReliefTest {

    @Test
    fun `the card lays the crust's base relief as the processor does`() {
        val probe = GpuCrustMap.createOrNull()
        val accelerator = probe.accelerator
        assumeTrue(accelerator != null, "no graphics device: ${probe.unavailableBecause}")
        val fixture = CratonReliefParity.fixture()
        val onTheCard = runBlocking { fixture.askDevice(accelerator!!) }
        assumeTrue(onTheCard != null, "the device declined the job")
        val gap = fixture.compare(onTheCard!!)
        println(
            "CP2 CRATON RELIEF PARITY %dx%d cells: at worst %.2e of the terms' sizes apart (bar %.2e); %d cells past it, %d not finite"
                .format(fixture.cellsAcross, fixture.cellsDown, gap.worstRelative, gap.bar, gap.cellsPastBar, gap.nonFiniteCells)
        )
        assertTrue(gap.cells > 0, "the fixture has no cells to compare")
        assertTrue(gap.withinBars, "the card's relief is past the bar on ${gap.cellsPastBar} cells, at worst ${gap.worstRelative} of the terms' sizes")
    }
}
