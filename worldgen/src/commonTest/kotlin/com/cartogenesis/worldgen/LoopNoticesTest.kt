package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.IceSheet
import com.cartogenesis.worldgen.pipeline.MoistureAccelerator
import com.cartogenesis.worldgen.pipeline.MoistureDevice
import com.cartogenesis.worldgen.pipeline.MoistureDeviceRun
import com.cartogenesis.worldgen.pipeline.MoistureMarch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * A capped iteration that stops at its cap unsettled says so to its generation's notices, and one
 * that settles says nothing.
 *
 * The loop driven to its cap is the moisture march, through the seam the atmosphere's coupling
 * already is ([MoistureMarch.Coupling]): a coupling whose heating never settles keeps the march
 * lapping until [MoistureMarch.MAX_LAPS], over a sea of one temperature under a wind along its rows
 * whose rain settles in the first few. The same march with no coupling is the control.
 *
 * Shown failing on a march that stops at its cap without reporting: no notice where one is asked
 * for.
 *
 * A run that is thrown away says nothing. A device can fail at the read of its march's end, after
 * the last lap, and the climate stage marches that run again on the processor with the same
 * notices: shown failing on a march that reports where its laps stop, which leaves the abandoned
 * run's notice behind.
 *
 * The domes' measure is read off [IceSheet.dome] alone, on a body whose passes alternate between
 * two heights, one that settles, and one whose height is not a number: shown failing on a last-pass
 * share that compares the height with itself, and on one that reads a height that is not a number
 * as settled.
 */
class LoopNoticesTest {

    private companion object {
        const val ROWS = 32
        const val WIND_MPS = 7.5

        /** What the coupling that never settles says its heating stood off by: forty times the bar. */
        const val HEATING_RESIDUAL_SHARE = 40 * MoistureMarch.CONVERGED_SHARE

        /** The default world's lapse rate, ice density and gravity, which the domes' bodies are read under. */
        const val LAPSE_RATE_C_PER_KM = 6.5f
        const val ICE_DENSITY_KG_PER_M3 = 917f
        const val GRAVITY_M_PER_S2 = 9.81f
    }

    private val config = WorldGenConfig.forRows(42L, ROWS)
    private val cells = config.width * config.height

    private fun season() = MoistureMarch.Season(
        airTemperatureC = FloatArray(cells) { 15f },
        seaSurfaceC = FloatArray(cells) { 15f },
        seaIce = BooleanArray(cells),
        eastwardMps = FloatArray(cells) { cell ->
            (WIND_MPS * cos(ClimateStage.latitudeOf(cell / config.width, config.height) * PI / 180)).toFloat()
        },
        southwardMps = FloatArray(cells),
        inversionSuppression = null,
        extraterrestrialOfRow = DoubleArray(config.height) { 10.0 }
    )

    private fun inputs() = MoistureMarch.Inputs(config, BooleanArray(cells), FloatArray(cells) { -0.5f }, FloatArray(cells), 0f, 0.0)

    private object NeverSettled : MoistureMarch.Coupling {
        var seasons: (() -> Pair<MoistureMarch.Season, MoistureMarch.Season>)? = null
        override fun settledAfter(julyHalfCondensationMm: FloatArray, januaryHalfCondensationMm: FloatArray) = false
        override fun nextSeasons() = checkNotNull(seasons)()
        override fun lastHeatingResidualShare() = HEATING_RESIDUAL_SHARE
    }

    /** A device that takes the run, marches nothing, and reads its march's end or fails to ([readsItsEnd]). */
    private class IdleDevice(private val readsItsEnd: Boolean) : MoistureAccelerator {
        override val name = "an idle device"
        var lapsFinished = 0
        override fun open(run: MoistureDeviceRun): MoistureDevice = object : MoistureDevice {
            override fun startLap(fixedFieldsChanged: Boolean) = true
            override fun finishLap(): Boolean {
                lapsFinished++
                return true
            }
            override fun readState() = readsItsEnd
            override fun close() {}
        }
    }

    @Test
    fun `a march whose device fails at its last read says nothing and one that reads it says so`() {
        NeverSettled.seasons = { season() to season() }
        val abandoned = GenerationNotices()
        val failing = IdleDevice(readsItsEnd = false)
        assertFailsWith<MoistureMarch.DeviceFailed> {
            MoistureMarch.run(
                inputs(), coupling = NeverSettled, accelerator = failing, notices = abandoned.during(GenerationStage.CLIMATE)
            ) { season() to season() }
        }
        assertEquals(MoistureMarch.MAX_LAPS, failing.lapsFinished, "the device did not march the run to its cap before its read failed")
        assertTrue(abandoned.unsettledLoops.isEmpty(), "a run that was thrown away left ${abandoned.unsettledLoops}")

        val kept = GenerationNotices()
        MoistureMarch.run(
            inputs(), coupling = NeverSettled, accelerator = IdleDevice(readsItsEnd = true), notices = kept.during(GenerationStage.CLIMATE)
        ) { season() to season() }
        assertEquals(1, kept.unsettledLoops.size, "a device run that returned at its cap unsettled reported ${kept.unsettledLoops}")
    }

    @Test
    fun `a dome's last pass is read as far as it moved, and a height that is not a number is not settled`() {
        val alternating = IceSheet.dome(1_500f, 1f, -70f, LAPSE_RATE_C_PER_KM, ICE_DENSITY_KG_PER_M3, GRAVITY_M_PER_S2)
        val settling = IceSheet.dome(2_000f, 100f, -15f, LAPSE_RATE_C_PER_KM, ICE_DENSITY_KG_PER_M3, GRAVITY_M_PER_S2)
        val notANumber = IceSheet.dome(2_000f, 100f, Float.NaN, LAPSE_RATE_C_PER_KM, ICE_DENSITY_KG_PER_M3, GRAVITY_M_PER_S2)
        println("LOOP NOTICE domes: alternating ${alternating.metres} m, last pass ${alternating.lastPassShare}; settling ${settling.metres} m, ${settling.lastPassShare}; not a number ${notANumber.metres}, ${notANumber.lastPassShare}")
        assertTrue(alternating.lastPassShare > 10 * IceSheet.DOME_SETTLED_SHARE, "the alternating body's last pass moved it by ${alternating.lastPassShare}")
        assertTrue(settling.metres > 0f && settling.lastPassShare < IceSheet.DOME_SETTLED_SHARE / 10, "the settling body's last pass moved it by ${settling.lastPassShare}")
        assertTrue(notANumber.metres.isNaN(), "the fixture's height is a number: ${notANumber.metres}")
        assertTrue(!(notANumber.lastPassShare < IceSheet.DOME_SETTLED_SHARE), "a height that is not a number read as settled: ${notANumber.lastPassShare}")
        assertEquals(0.0, IceSheet.dome(0f, 100f, -15f, LAPSE_RATE_C_PER_KM, ICE_DENSITY_KG_PER_M3, GRAVITY_M_PER_S2).lastPassShare, "no dome moved")
    }

    @Test
    fun `a march that runs out its laps unsettled says so and one that settles says nothing`() {
        val settledNotices = GenerationNotices()
        val settled = MoistureMarch.run(inputs(), notices = settledNotices.during(GenerationStage.CLIMATE)) { season() to season() }
        assertTrue(settled.laps < MoistureMarch.MAX_LAPS, "the control ran out its laps: ${settled.laps}")
        assertTrue(settledNotices.unsettledLoops.isEmpty(), "a march that settled in ${settled.laps} laps reported ${settledNotices.unsettledLoops}")

        NeverSettled.seasons = { season() to season() }
        val notices = GenerationNotices()
        val capped = MoistureMarch.run(inputs(), coupling = NeverSettled, notices = notices.during(GenerationStage.EROSION)) { season() to season() }
        assertEquals(MoistureMarch.MAX_LAPS, capped.laps, "the coupling that never settles did not hold the march to its cap")
        assertEquals(1, notices.unsettledLoops.size, "a march stopped at its cap unsettled and reported ${notices.unsettledLoops}")
        val notice = notices.unsettledLoops.single()
        println("LOOP NOTICE $notice")
        assertEquals(GenerationStage.EROSION, notice.stage, "the notice names the stage it was reported under")
        assertEquals("the moisture march", notice.loop)
        assertEquals(MoistureMarch.MAX_LAPS, notice.cap)
        // The rain settled, so the heating is what the march stood unsettled by and how far.
        assertTrue(capped.landRainChanges.last() < MoistureMarch.CONVERGED_SHARE, "the fixture's rain did not settle: ${capped.landRainChanges.last()}")
        assertEquals(HEATING_RESIDUAL_SHARE, notice.reached)
        assertEquals(MoistureMarch.CONVERGED_SHARE, notice.settledBelow)
        assertTrue(notice.reached >= notice.settledBelow, "a notice of a loop that had settled: $notice")
        assertTrue(settledNotices.unsettledLoops.isEmpty(), "one generation's notice reached another's")
    }
}
