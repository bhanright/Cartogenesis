package com.cartogenesis.desktop

import com.cartogenesis.worldgen.pipeline.SeafloorSedimentParity
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

/**
 * The GPU rule's parity clause for the ocean floor's pelagic sediment (docs/DESIGN_LEDGER.md,
 * TH1-3): the card's lift of every cell against `SeafloorSediment`'s own, on
 * [SeafloorSedimentParity]'s fixture and to its bar.
 *
 * Skipped rather than failed where there is no device.
 */
class GpuSeafloorSedimentTest {

    @Test
    fun `the card lays the floor's sediment as the processor does`() {
        val probe = GpuCrustMap.createOrNull()
        val accelerator = probe.accelerator
        assumeTrue(accelerator != null, "no graphics device: ${probe.unavailableBecause}")
        val fixture = SeafloorSedimentParity.fixture()
        val onTheCard = runBlocking { fixture.askDevice(accelerator!!) }
        assumeTrue(onTheCard != null, "the device declined the job")
        val gap = fixture.compare(onTheCard!!)
        println(
            "TH1-3 SEAFLOOR SEDIMENT PARITY %dx%d cells, %d covered: the lift at worst %.2e of itself apart (bar %.2e); %d bare cells covered"
                .format(fixture.cellsAcross, fixture.cellsDown, gap.coveredCells, gap.worstRelative, gap.bar, gap.bareCovered)
        )
        assertTrue(gap.coveredCells > 0, "the fixture has no floor to compare")
        assertTrue(gap.bareCovered == 0, "the card laid sediment on ${gap.bareCovered} bare cells")
        assertTrue(gap.worstRelative <= gap.bar, "the card's lift is ${gap.worstRelative} of itself off")
    }
}
