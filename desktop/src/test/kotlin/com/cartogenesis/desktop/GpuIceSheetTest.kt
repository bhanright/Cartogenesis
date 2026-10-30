package com.cartogenesis.desktop

import com.cartogenesis.worldgen.pipeline.IceSheet
import com.cartogenesis.worldgen.pipeline.IceSheetParity
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Rule 8's parity clause for the ice sheet: the card's profile and flow against [IceSheet]'s own.
 *
 * The CPU path is the reference and the card is asked to agree with it, not the other way round.
 * Neither half of this iterates, so there is nothing for a rounding difference to compound
 * through — a thickness is one square root and one subtraction, and a receiver is the largest of
 * eight quotients. The thickness is therefore held to a relative bar a float's own precision
 * explains, and the receivers are asked to agree outright on all but the cells where two
 * neighbors are within that bar of being equally steep, which is a tie the two are entitled to
 * break differently: every such cell is read, its two slopes printed and held to a float's tie,
 * and the refill the receivers feed is held to the same frozen ground either way.
 *
 * Skipped rather than failed where there is no device: a machine with no graphics card has
 * nothing to be in parity with, and `GlContext` says so.
 */
class GpuIceSheetTest {

    @Test
    fun `the card draws the same sheet the processor does`() {
        val probe = GpuIceSheet.createOrNull()
        val accelerator = probe.accelerator
        assumeTrue(accelerator != null, "no graphics device: ${probe.unavailableBecause}")

        // A synthetic bed and a synthetic mask rather than a generated world: the seam takes
        // arrays, so what is being measured is the arithmetic and not the pipeline that feeds it.
        // The browser's self-test measures its device on the same fixture.
        val fixture = IceSheetParity.fixture()
        val onTheCard = runBlocking { fixture.askDevice(accelerator!!) }
        assumeTrue(onTheCard != null, "the device declined the job")
        val gap = fixture.compare(onTheCard!!)
        val sheetCells = gap.sheetCells
        val worstThickness = gap.worstThicknessMetres
        val relative = gap.worstThicknessShare
        val disagreedShare = gap.receiversDifferingShare
        println(
            ("I1 PARITY %d sheet cells on %dx%d square cells: the thickness is at worst %.4f m apart, %.2e of the" +
                " thickest %.0f m; %d receivers differ, %.4f%% of them")
                .format(
                    sheetCells, fixture.cellsAcross, fixture.cellsDown, worstThickness, relative, gap.thickestMetres,
                    gap.receiversDiffering, disagreedShare * 100
                )
        )
        assertTrue(sheetCells > 0, "the synthetic mask left no sheet to measure")
        val disagreements = fixture.receiverDisagreements(onTheCard)
        for (cell in disagreements) {
            println(
                "I1 PARITY cell (%d,%d): the processor takes %d at %.9e per km, the card %d at %.9e, %.2e apart".format(
                    cell.cell % fixture.cellsAcross, cell.cell / fixture.cellsAcross, cell.processorReceiver,
                    cell.processorSlope, cell.deviceReceiver, cell.deviceSlope, cell.relativeGap
                )
            )
        }
        val widest = disagreements.maxByOrNull { it.relativeGap }
        assertTrue(
            widest == null || widest.relativeGap <= FLOAT_TIE,
            "a receiver differs where its two slopes are ${"%.2e".format(widest?.relativeGap ?: 0f)} apart," +
                " over the ${"%.1e".format(FLOAT_TIE)} a float's tie explains, so the card's rule is not the processor's"
        )
        val refilledByProcessor = fixture.refilledMaskWith(fixture.processorFlowReceiver)
        val refilledByCard = fixture.refilledMaskWith(onTheCard.flowReceiver)
        val refillsDiffering = refilledByProcessor.indices.count { refilledByProcessor[it] != refilledByCard[it] }
        println(
            "I1 PARITY the refill freezes %d cells by the processor's receivers and %d by the card's; %d differ".format(
                refilledByProcessor.count { it } - fixture.onTheSheet.count { it },
                refilledByCard.count { it } - fixture.onTheSheet.count { it }, refillsDiffering
            )
        )
        assertTrue(refillsDiffering == 0, "the card's receivers freeze $refillsDiffering cells of the refill differently")
        assertTrue(
            relative <= THICKNESS_PARITY,
            "the card's thickness is ${"%.4f".format(worstThickness)} m off the processor's," +
                " ${"%.2e".format(relative)} of the thickest ice, over the" +
                " ${"%.0e".format(THICKNESS_PARITY)} a float's own precision explains"
        )
        assertTrue(
            disagreedShare <= FLOW_DISAGREEMENT,
            "${"%.4f".format(disagreedShare * 100)}% of the card's flow receivers differ from the" +
                " processor's, over the ${"%.2f".format(FLOW_DISAGREEMENT * 100)}% two all but" +
                " equally steep neighbours explain"
        )
    }

    /**
     * The refill, held to the same bar as the thickness: a subtraction, a multiply, an add and a
     * floor, each of which may round its last bit the other way and nothing more.
     */
    @Test
    fun `the card fills the cut bed with the same ice the processor does`() {
        val probe = GpuIceSheet.createOrNull()
        val accelerator = probe.accelerator
        assumeTrue(accelerator != null, "no graphics device: ${probe.unavailableBecause}")
        val fixture = IceSheetParity.fixture()
        val onTheCard = runBlocking { fixture.askDeviceToRefill(accelerator!!) }
        assumeTrue(onTheCard != null, "the device declined the job")
        val gap = fixture.refillGapShare(onTheCard!!)
        println("REFILL PARITY the refilled thickness is at worst %.2e of the thickest ice apart".format(gap))
        assertTrue(
            gap <= THICKNESS_PARITY,
            "the card's refilled thickness is ${"%.2e".format(gap)} of the thickest ice off the" +
                " processor's, over the ${"%.0e".format(THICKNESS_PARITY)} a float's own precision explains"
        )
    }

    private companion object {
        /**
         * How far the card's thickness may sit from the processor's, as a share of the thickest
         * ice on the grid.
         *
         * A float carries about seven decimal digits, and the profile is a square root, a
         * multiply, a subtract and a max — four operations, each of which may round the last bit
         * the other way. A part in a million is several times that and is nowhere near a metre.
         */
        const val THICKNESS_PARITY = 1e-6f

        /**
         * How many receivers may differ, as a share of the sheet.
         *
         * A receiver differs only where two of the eight neighbours are within a float's last bit
         * of being equally steep, which on a bed with real relief is rare and on a flat one is
         * everywhere. A part in a thousand is the former with room to spare; anything above it is
         * a different rule rather than a different rounding.
         */
        const val FLOW_DISAGREEMENT = 1e-3f

        /**
         * How far apart two slopes may be and still be a tie the two devices break differently, as
         * a share of the steeper: a part in a million. A slope is a fall over a chord, the chord a
         * table sum, a multiply and a square root, and the specification gives a card's square root
         * the error of its reciprocal square root's reciprocal, a few units in the last place, and
         * its division two and a half; eight units in the last place of a float, 2^-20, is all of
         * it with room, and a different rule would put two slopes percents apart.
         */
        const val FLOAT_TIE = 1e-6f
    }
}
