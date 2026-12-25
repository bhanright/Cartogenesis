package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.EnergyBalance
import com.cartogenesis.worldgen.pipeline.Season
import com.cartogenesis.worldgen.pipeline.ZonalClimate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A cell's warmest and coldest month are its own blended year's, not a blend of the land's and the
 * sea's extremes, which fall in different months ([ZonalClimate.blendedMonthExtreme]).
 */
class BlendedMonthTest {

    /**
     * A land column whose year peaks in the sixth month at 19 C either side of its mean and a sea
     * column that peaks two months later at 6.8 C, the half-ranges the audit read off the model's
     * heat capacities. Air half of each has a warmest month that is the largest month-long mean of
     * the half-and-half year, which the blend of the two extremes overstates by 1.3 C, and a coldest
     * month it understates by as much; the bar is a thousandth of a degree, the floats' rounding
     * over twelve windows. Every marine share is checked, since the extreme is a different window
     * of the year at each.
     */
    @Test
    fun `the warmest and coldest month are the blended year's own`() {
        val landYear = year(halfRangeC = 19.0, peakStep = 5 * EnergyBalance.MONTH_STEPS)
        val seaYear = year(halfRangeC = 6.8, peakStep = 7 * EnergyBalance.MONTH_STEPS)
        val zonal = ZonalClimate(
            land = EnergyBalance.splitIntoSeasons(landYear),
            sea = EnergyBalance.splitIntoSeasons(seaYear),
            water = EnergyBalance.splitIntoSeasons(seaYear),
            globalMeanC = 0f,
            spinUpResidualC = 0f,
            waterOpenShare = FloatArray(EnergyBalance.BANDS) { 1f },
            waterOpenC = FloatArray(EnergyBalance.BANDS),
            landShare = FloatArray(EnergyBalance.BANDS) { 0.3f }
        )
        val config = WorldGenConfig.forRows(1, ROWS)
        val shares = FloatArray(config.width) { column -> column.toFloat() / (config.width - 1) }
        val marine = FloatField(config.width, config.height, FloatArray(config.width * config.height) { shares[it % config.width] })
        val annual = FloatField(config.width, config.height)
        val warmest = ClimateStage.seasonalTemperature(config, annual, zonal, marine, Season.SUMMER)
        val coldest = ClimateStage.seasonalTemperature(config, annual, zonal, marine, Season.WINTER)

        var worst = 0.0
        var blendedExtremesAtHalf = 0.0
        var ownExtremeAtHalf = 0.0
        for (column in 0 until config.width) {
            val share = shares[column].toDouble()
            val months = monthMeans(DoubleArray(landYear.size) { (1 - share) * landYear[it] + share * seaYear[it] })
            val ownWarmest = months.max()
            val ownColdest = months.min()
            for (row in 0 until config.height) {
                val cell = row * config.width + column
                worst = maxOf(worst, abs(warmest.data[cell] - ownWarmest), abs(coldest.data[cell] - ownColdest))
            }
            if (column == config.width / 2) {
                val landMonths = monthMeans(landYear)
                val seaMonths = monthMeans(seaYear)
                blendedExtremesAtHalf = (1 - share) * landMonths.max() + share * seaMonths.max()
                ownExtremeAtHalf = ownWarmest
            }
        }
        println(
            "BLENDED MONTH half-and-half air: its own warmest month %.2f C, the blend of the two columns' %.2f C; worst miss at any share %.2e C"
                .format(ownExtremeAtHalf, blendedExtremesAtHalf, worst)
        )
        assertTrue(blendedExtremesAtHalf - ownExtremeAtHalf > 1.0, "the columns' extremes are not a month apart, so the test shows nothing")
        assertTrue(worst < BAR_C, "a cell's warmest or coldest month is off its own year's by $worst C")
    }

    /** One band-major year, every band the same: a cosine of [halfRangeC] about zero, highest at [peakStep]. */
    private fun year(halfRangeC: Double, peakStep: Int) = DoubleArray(EnergyBalance.STEPS_PER_YEAR * EnergyBalance.BANDS) { slot ->
        val step = slot / EnergyBalance.BANDS
        halfRangeC * cos(2 * PI * (step - peakStep) / EnergyBalance.STEPS_PER_YEAR)
    }

    /** The mean over every month-long window of one band of a band-major [year], round the year. */
    private fun monthMeans(year: DoubleArray) = DoubleArray(EnergyBalance.STEPS_PER_YEAR) { start ->
        var total = 0.0
        for (offset in 0 until EnergyBalance.MONTH_STEPS) total += year[((start + offset) % EnergyBalance.STEPS_PER_YEAR) * EnergyBalance.BANDS]
        total / EnergyBalance.MONTH_STEPS
    }

    private companion object {
        /** Rows of the test's map: enough to read several bands, too few to cost anything. */
        const val ROWS = 16

        /** A thousandth of a degree; see the test's own comment. */
        const val BAR_C = 1e-3
    }
}
