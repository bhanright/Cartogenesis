package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.MoistureMarch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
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
 */
class LoopNoticesTest {

    private companion object {
        const val ROWS = 32
        const val WIND_MPS = 7.5

        /** What the coupling that never settles says its heating stood off by: forty times the bar. */
        const val HEATING_RESIDUAL_SHARE = 40 * MoistureMarch.CONVERGED_SHARE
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
