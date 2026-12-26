package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.MoistureMarch
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The eddies carry water across a line where the zonal wind turns as they carry it across any other.
 *
 * On a world that is the same at every longitude, a sea with a cap of land, under a wind that is the
 * same along each row, nothing can tell east from west: what each row rains depends on its zonal
 * wind's speed and not on its sign. So a world whose wind turns from west to east inland rains what
 * the same world does with one zonal wind throughout, row by row, and so does its rain of water that
 * last left the land. What stands between the two is the march's own exchange between its two
 * sweeps, which only the first of the worlds has ([MoistureMarch]).
 */
class WindReversalExchangeTest {

    private companion object {
        const val ROWS = 256

        /** A light wind, meters a second: near a line where it turns the wind is light, and the eddies matter most there. */
        const val WIND_MPS = 1f

        /** The land's edge and the line the wind turns on, degrees north; and another, for a free troposphere that turns elsewhere. */
        const val COAST = 50f
        const val REVERSAL = 60f
        const val FREE_REVERSAL = 70f

        /** A mean wind across the rows, meters a second, toward the pole: a fifth of the wind along them. */
        const val POLEWARD_MPS = 0.2f

        /** How many times over the settled march is started again. */
        const val RESTARTS = 2

        /** Rows either side of the line printed for its step. */
        const val BESIDE = 3

        /**
         * How far a row's rain may stand from the one-wind world's, as a share. Each march stops when
         * the land's mean rain moves by less than [MoistureMarch.CONVERGED_SHARE] a lap, which leaves
         * single rows farther than that from where they would settle; so the bar is set from what is
         * measured: a quarter of the 0.12 by which a march with a wall at the line missed (538ccb9a),
         * three times the farthest any row stands without one (docs/DESIGN_LEDGER.md, PF).
         */
        const val BAR = 0.03
    }

    /** A zonal wind along the rows in each layer at a latitude, meters a second, and one across them. */
    private class Winds(val surface: (Float) -> Float, val free: (Float) -> Float = surface, val southwardMps: Float = 0f)

    private val config = WorldGenConfig.forRows(42L, ROWS)
    private val landRows = (0 until config.height).filter { ClimateStage.latitudeOf(it, config.height) > COAST }
    private val turning: (Float) -> Float = { latitude -> if (latitude > REVERSAL) -WIND_MPS else WIND_MPS }

    @Test
    fun `a world whose wind turns on a row rains what it rains under one wind`() {
        val still = march(Winds({ WIND_MPS }))
        holds("the wind turns once", march(Winds(turning)), still)
        // The free troposphere's faces between sweeps stand on another row than the boundary layer's.
        holds(
            "the free troposphere turns elsewhere",
            march(Winds(turning, { latitude -> if (latitude > FREE_REVERSAL) -WIND_MPS else WIND_MPS })), still
        )
        // One row of the other wind: a face between sweeps above it and another below.
        val alone = landRows.last { ClimateStage.latitudeOf(it, config.height) > REVERSAL }
        holds("one row turns", march(Winds({ latitude -> if (latitude == ClimateStage.latitudeOf(alone, config.height)) -WIND_MPS else WIND_MPS })), still)
    }

    @Test
    fun `and under a mean wind across the line`() {
        holds("a mean wind crosses the line", march(Winds(turning, southwardMps = -POLEWARD_MPS)), march(Winds({ WIND_MPS }, southwardMps = -POLEWARD_MPS)))
    }

    /**
     * A march started where another of the same world settled has settled: started so [RESTARTS]
     * times over, its second lap moves the land's rain by less than the bar the laps stop at. A start
     * that leaves behind what the sweeps last had at the faces between them draws the rows beside the
     * line down in its first lap, every time, and the laps after fill them again: 0.199 of the
     * land's rain at the second lap on 280e64e9, where this one moves 0.004.
     */
    @Test
    fun `a march started where another settled is settled`() {
        var again = march(Winds(turning))
        repeat(RESTARTS) {
            again = march(Winds(turning), again.endState)
            println("WIND REVERSAL: started where it settled, the land's rain moves %s".format(again.landRainChanges.drop(1).joinToString { "%.5f".format(it) }))
        }
        val moved = again.landRainChanges[1]
        assertTrue(moved < MoistureMarch.CONVERGED_SHARE, "the second lap moves the land's rain by %.5f".format(moved))
    }

    private fun holds(name: String, turning: MoistureMarch.Result, oneWind: MoistureMarch.Result) {
        assertTrue(turning.laps < MoistureMarch.MAX_LAPS, "$name: not settled in ${turning.laps} laps")
        for ((what, rain, reference) in listOf(
            Triple("rain", turning.julyHalfRainMm, oneWind.julyHalfRainMm),
            Triple("rain from the land", turning.landOriginRainMm, oneWind.landOriginRainMm)
        )) {
            fun departure(row: Int) = rowMean(rain, row) / rowMean(reference, row) - 1
            val worst = landRows.maxBy { abs(departure(it)) }
            val line = landRows.last { ClimateStage.latitudeOf(it, config.height) > REVERSAL }
            val beside = line - BESIDE + 1..line + BESIDE
            println(
                "WIND REVERSAL %s, %s: at most %.4f off the one-wind world's, at %.1f; across the line %s mm against %s; %d laps against %d".format(
                    name, what, departure(worst), ClimateStage.latitudeOf(worst, config.height),
                    beside.joinToString(" ") { "%.0f".format(rowMean(rain, it)) },
                    beside.joinToString(" ") { "%.0f".format(rowMean(reference, it)) }, turning.laps, oneWind.laps
                )
            )
            assertTrue(abs(departure(worst)) < BAR, "$name: a row's $what stands %.4f off the one-wind world's, over %.4f".format(departure(worst), BAR))
        }
    }

    private fun rowMean(field: FloatField, row: Int): Double =
        (0 until config.width).sumOf { field.data[row * config.width + it].toDouble() } / config.width

    /** The march over a sea with land north of [COAST], at one temperature, under [winds], from [start] or from nothing. */
    private fun march(winds: Winds, start: MoistureMarch.StartState? = null): MoistureMarch.Result {
        val cells = config.width * config.height
        fun latitude(cell: Int) = ClimateStage.latitudeOf(cell / config.width, config.height)
        val isLand = BooleanArray(cells) { latitude(it) > COAST }
        fun season() = MoistureMarch.Season(
            airTemperatureC = FloatArray(cells) { 15f },
            seaSurfaceC = FloatArray(cells) { 15f },
            seaIce = BooleanArray(cells),
            eastwardMps = FloatArray(cells) { winds.surface(latitude(it)) },
            southwardMps = FloatArray(cells) { winds.southwardMps },
            inversionSuppression = null,
            extraterrestrialOfRow = DoubleArray(config.height) { 10.0 },
            freeEastwardMps = FloatArray(cells) { winds.free(latitude(it)) },
            freeSouthwardMps = FloatArray(cells) { winds.southwardMps }
        )
        return MoistureMarch.run(
            MoistureMarch.Inputs(config, isLand, FloatArray(cells) { if (isLand[it]) 0.01f else -0.5f }, FloatArray(cells), 0f, 0.0),
            start = start
        ) { season() to season() }
    }
}
