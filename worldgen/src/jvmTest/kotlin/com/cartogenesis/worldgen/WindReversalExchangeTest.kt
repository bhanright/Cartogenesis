package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.MoistureMarch
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The eddies carry water across a line where the zonal wind turns as they carry it across any other.
 *
 * On a world that is the same at every longitude, a sea with a cap of land, under a wind that blows
 * along the rows, nothing can tell east from west: what each row rains depends on its wind's speed
 * and not on its sign, and the land's water comes across the rows by the eddies' mixing alone. So a
 * world whose wind turns from west to east on a row inland rains what the same world does with one
 * wind throughout, row by row. What stands between the two is the march's own exchange between its
 * two sweeps, which only the first of the worlds has ([MoistureMarch]).
 *
 * **Shown failing on the march that solved a face between the sweeps with the other sweep's nearest
 * row alone** (538ccb9a): the figures are in docs/DESIGN_LEDGER.md, PF. A row there could take no more
 * from beyond the line than that row held, so the line was a wall, the rain stepped across it, and on
 * the generated worlds the wall ran along the polar front for as long as there was land.
 */
class WindReversalExchangeTest {

    private companion object {
        const val ROWS = 256

        /** A light wind, meters a second: near a line where it turns the wind is light, and the eddies matter most there. */
        const val WIND_MPS = 1f

        /** The land's edge and the line the wind turns on, degrees north. */
        const val COAST = 50f
        const val REVERSAL = 60f

        /** The farthest row read: poleward of it the land is over 2,500 km from the sea and its rows are the last to settle. */
        const val FARTHEST = 75f

        /** Rows either side of the line read for its step. */
        const val BESIDE = 3

        /**
         * How far a row's rain may stand from the one-wind world's, as a share: twice the march's
         * convergence bound, each world being that near its own steady state.
         */
        const val BAR = 2 * MoistureMarch.CONVERGED_SHARE
    }

    @Test
    fun `a world whose wind turns on a row rains what it rains under one wind`() {
        val config = WorldGenConfig.forRows(42L, ROWS)
        val oneWind = march(config) { WIND_MPS }
        val turning = march(config) { latitude -> if (latitude > REVERSAL) -WIND_MPS else WIND_MPS }
        val rows = (0 until config.height).filter { ClimateStage.latitudeOf(it, config.height) in COAST..FARTHEST }
        fun rain(result: MoistureMarch.Result, row: Int) = result.julyHalfRainMm.data[row * config.width].toDouble()
        val worst = rows.maxBy { abs(rain(turning, it) / rain(oneWind, it) - 1) }
        val departure = rain(turning, worst) / rain(oneWind, worst) - 1
        val line = rows.last { ClimateStage.latitudeOf(it, config.height) > REVERSAL }
        println(
            "WIND REVERSAL: the land's rows stand at most %.4f from the one-wind world's, at %.1f; across the line %s mm against %s; %d laps against %d".format(
                departure, ClimateStage.latitudeOf(worst, config.height),
                (line - BESIDE + 1..line + BESIDE).joinToString(" ") { "%.0f".format(rain(turning, it)) },
                (line - BESIDE + 1..line + BESIDE).joinToString(" ") { "%.0f".format(rain(oneWind, it)) },
                turning.laps, oneWind.laps
            )
        )
        assertTrue(turning.laps < MoistureMarch.MAX_LAPS, "the world whose wind turns did not settle in ${turning.laps} laps")
        assertTrue(abs(departure) < BAR, "a row rains %.4f off the one-wind world's, over %.4f".format(departure, BAR))
    }

    /** The march over a sea with land north of [COAST], at one temperature, under a wind along the rows of [windMps] at each latitude. */
    private fun march(config: WorldGenConfig, windMps: (Float) -> Float): MoistureMarch.Result {
        val cells = config.width * config.height
        fun latitude(cell: Int) = ClimateStage.latitudeOf(cell / config.width, config.height)
        val isLand = BooleanArray(cells) { latitude(it) > COAST }
        fun season() = MoistureMarch.Season(
            airTemperatureC = FloatArray(cells) { 15f },
            seaSurfaceC = FloatArray(cells) { 15f },
            seaIce = BooleanArray(cells),
            eastwardMps = FloatArray(cells) { windMps(latitude(it)) },
            southwardMps = FloatArray(cells),
            inversionSuppression = null,
            extraterrestrialOfRow = DoubleArray(config.height) { 10.0 }
        )
        return MoistureMarch.run(
            MoistureMarch.Inputs(config, isLand, FloatArray(cells) { if (isLand[it]) 0.01f else -0.5f }, FloatArray(cells), 0f, 0.0)
        ) { season() to season() }
    }
}
