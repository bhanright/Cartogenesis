package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.CratonRelief
import com.cartogenesis.worldgen.pipeline.CratonReliefInputs
import com.cartogenesis.worldgen.pipeline.CratonReliefParity
import com.cartogenesis.worldgen.pipeline.CrustMapAccelerator
import com.cartogenesis.worldgen.pipeline.CrustMapInputs
import com.cartogenesis.worldgen.pipeline.CrustMapOutputs
import java.util.Locale
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * [CratonReliefParity] counts a device's cell against it wherever the cell is not at or under its
 * bar, a value that is not a number included (docs/DESIGN_LEDGER.md, CP2). A device answering NaN
 * on a cell with terms of positive size is a broken pass, and a comparison `gap > bar` is false for
 * NaN, so the count once missed it, and the worst gap, a maximum over NaN, read NaN.
 *
 * The device here is the processor's own pass with one cell tampered, on the parity's fixture:
 * untouched, it is within the bars with a finite worst gap; with one cell NaN, past them, its worst
 * gap still finite and read over the finite cells; with one cell infinite, past them on any tree,
 * the control that shows the second case is the NaN's and not the infinity's.
 */
class CratonReliefParityTest {

    /** The processor's answer with [tamper] applied to it: a device whose every cell but the tampered ones is the reference's. */
    private class Tampered(private val tamper: (CratonReliefInputs, FloatArray) -> Unit) : CrustMapAccelerator {
        override val name: String = "the processor, one cell tampered"
        override suspend fun read(inputs: CrustMapInputs): CrustMapOutputs? = null
        override suspend fun cratonRelief(inputs: CratonReliefInputs): FloatArray =
            CratonRelief.readOnProcessor(inputs).also { tamper(inputs, it) }
    }

    /** The fixture's first cell whose terms have a positive size, so a NaN there is a gap and not a nonzero answer on a zero cell. */
    private fun sizedCell(inputs: CratonReliefInputs): Int =
        (0 until inputs.mapColumns * inputs.mapRows).first { CratonRelief.magnitudeMetres(it, inputs) > 0.0 }

    private fun compared(tamper: (CratonReliefInputs, FloatArray) -> Unit): CratonReliefParity.Gap {
        val fixture = CratonReliefParity.fixture()
        val answer = runBlocking { fixture.askDevice(Tampered(tamper)) }!!
        return fixture.compare(answer)
    }

    @Test
    fun `the processor's own answer is within the bars`() {
        val gap = compared { _, _ -> }
        println("CRATON PARITY untouched: within the bars %s, worst %.2e, %d past".format(Locale.ROOT, gap.withinBars, gap.worstRelative, gap.cellsPastBar))
        assertTrue("the processor's answer is past its own bar on ${gap.cellsPastBar} cells", gap.withinBars)
        assertTrue("the worst gap reads ${gap.worstRelative}", gap.worstRelative.isFinite())
    }

    @Test
    fun `a cell that is not a number is past the bar`() {
        val gap = compared { inputs, answer -> answer[sizedCell(inputs)] = Float.NaN }
        println("CRATON PARITY one cell NaN: within the bars %s, worst %.2e, %d past".format(Locale.ROOT, gap.withinBars, gap.worstRelative, gap.cellsPastBar))
        assertFalse("a NaN on a cell of positive size passes the bars", gap.withinBars)
        assertTrue("the worst gap over the finite cells reads ${gap.worstRelative}", gap.worstRelative.isFinite())
    }

    @Test
    fun `an infinite cell is past the bar`() {
        val gap = compared { inputs, answer -> answer[sizedCell(inputs)] = Float.POSITIVE_INFINITY }
        println("CRATON PARITY one cell infinite: within the bars %s, worst %.2e, %d past".format(Locale.ROOT, gap.withinBars, gap.worstRelative, gap.cellsPastBar))
        assertFalse("an infinite cell passes the bars", gap.withinBars)
    }
}
