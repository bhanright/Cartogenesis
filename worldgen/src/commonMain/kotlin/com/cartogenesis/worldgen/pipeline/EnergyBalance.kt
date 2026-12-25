package com.cartogenesis.worldgen.pipeline

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan

/**
 * The temperature of every latitude in each half of the year, solved rather than drawn.
 *
 * The band arrays are one entry per latitude band, north to south, at the centre latitudes
 * [EnergyBalance.latitudeOfBand] gives; every temperature is in degrees Celsius at sea level.
 * Three temperatures per band. `land` and `sea` are the two *air* columns the model carries — the
 * same insolation and the same imported heat, but different memories and different neighbours,
 * which is the whole of why a continent has a winter and a coast has a cool spell. `water` is the
 * sea surface under the marine air: the ocean's mixed layer, twenty times the memory, which is
 * what freezes and what the moisture march evaporates from. Read the air for what a place feels
 * and the water for what the sea is.
 *
 * Each column carries its year as seven numbers. The annual mean, and the warmest and coldest month,
 * are the column's own and not the calendar's: a southern band's warmest month is the southern
 * summer's, and a maritime column's runs later than the land's beside it, which is the lag heat
 * capacity produces. The other four are the calendar's, the same window for every band: July and
 * January, and the half-years about them. See [ZonalColumn] for why both kinds are kept.
 */
class ZonalClimate internal constructor(
    /** The air over the band's land. */
    val land: ZonalColumn,
    /** The air over the band's sea. */
    val sea: ZonalColumn,
    /** The mixed layer under that air. */
    val water: ZonalColumn,
    /** Area-weighted mean of the annual field over the whole planet, in degrees Celsius. */
    val globalMeanC: Float,
    /**
     * How far the last simulated year's global mean moved from the year before it, in degrees
     * Celsius: the residual drift left in the spin-up, reported by the guards rather than acted on.
     */
    val spinUpResidualC: Float,
    /**
     * Per band, the share of the year the sea surface is open water: the share of the last year's
     * time steps on which the mixed layer sat above [EnergyBalance.SEA_FREEZING_C], the same test
     * the climate stage's sea-ice masks make of a season. 1 where the sea never freezes, 0 where it
     * never thaws.
     */
    internal val waterOpenShare: FloatArray,
    /**
     * Per band, the mean sea-surface temperature over the open-water steps alone, degrees Celsius:
     * the mixed layer's temperature in the months it is open to the air. The freezing point where
     * the sea never thaws, the limit the mean approaches as the open season shrinks to nothing.
     */
    internal val waterOpenC: FloatArray,
    /**
     * Per band, the share of it that is land, the weight its land column carries in the band's
     * mean ([bandC]), as [EnergyBalance.solve] was handed it.
     */
    internal val landShare: FloatArray,
    /**
     * Per band, the open sea's mixed layer's mean depth over the calendar's July and January, meters
     * ([EnergyBalance.MIXED_LAYER_DEPTH_M] in winter, Kraus and Turner's depth under the summer's
     * heating); none where the model was built without its year.
     */
    internal val mixedLayerJulyM: FloatArray? = null,
    internal val mixedLayerJanuaryM: FloatArray? = null
) {

    /**
     * The band's own mean air temperature in [season], per band, degrees Celsius: the land and the
     * marine column by their shares, the temperature the meridional transport moves heat down the
     * gradient of ([EnergyBalance.diffusivityAt]).
     */
    internal fun bandC(season: Season): FloatArray {
        val landColumn = land.at(season)
        val seaColumn = sea.at(season)
        return FloatArray(landColumn.size) { band -> landShare[band] * landColumn[band] + (1f - landShare[band]) * seaColumn[band] }
    }

    /** A band array at [latitudeDegrees], as [landC] reads its own. */
    internal fun bandValueAt(bandValues: FloatArray, latitudeDegrees: Float): Float = interpolate(bandValues, latitudeDegrees)

    /** The share of the year the sea at [latitudeDegrees] is open water, interpolated between band centres. */
    internal fun openWaterShare(latitudeDegrees: Float): Float = interpolate(waterOpenShare, latitudeDegrees)

    /** The sea surface's mean over its open-water steps at [latitudeDegrees], degrees Celsius; see [waterOpenC]. */
    internal fun openWaterC(latitudeDegrees: Float): Float = interpolate(waterOpenC, latitudeDegrees)

    /** The land air temperature at [latitudeDegrees], interpolated between band centres. */
    fun landC(latitudeDegrees: Float, season: Season): Float =
        interpolate(land.at(season), latitudeDegrees)

    /**
     * The **marine air** temperature at [latitudeDegrees], interpolated between band centres:
     * what a ship's deck or a shoreline reads, and what the map's marine blend hands to a coast.
     */
    fun seaC(latitudeDegrees: Float, season: Season): Float =
        interpolate(sea.at(season), latitudeDegrees)

    /**
     * The **sea-surface** temperature at [latitudeDegrees], interpolated between band centres:
     * the mixed layer itself, which is what freezes and what evaporates.
     */
    fun waterC(latitudeDegrees: Float, season: Season): Float =
        interpolate(water.at(season), latitudeDegrees)

    /**
     * The warmest month ([warmest]) or the coldest of the air at [latitudeDegrees] that is part
     * marine and part continental, for every marine share at once; null where either column was
     * built without its year ([ZonalColumn.monthWindowsC]).
     *
     * The extreme of the blended year and not the blend of each column's own extreme: the marine
     * air's warmest month runs a month or two behind the land's, so blending the two extremes
     * describes a month that never happens, warmer than any the blended air has, and its coldest
     * likewise colder. Each month-long window of the blended year is a line in the marine share,
     * the land's departure from its annual mean where the share is nought and the sea's where it
     * is one, so the extreme over the windows is their envelope ([BlendedMonthExtreme]). Both
     * columns' windows are read between band centers as [landC] reads a band array.
     */
    internal fun blendedMonthExtreme(latitudeDegrees: Float, warmest: Boolean): BlendedMonthExtreme? {
        val landWindows = land.monthWindowsC ?: return null
        val seaWindows = sea.monthWindowsC ?: return null
        val bands = land.annualC.size
        val position = (EnergyBalance.POLE_DEGREES - latitudeDegrees) *
            bands / EnergyBalance.POLE_TO_POLE_DEGREES - 0.5f
        val lower = position.toInt().coerceIn(0, bands - 1)
        val upper = (lower + 1).coerceAtMost(bands - 1)
        val within = (position - lower).coerceIn(0f, 1f).toDouble()
        fun between(windows: FloatArray, at: Int): Double =
            windows[at + lower] + (windows[at + upper] - windows[at + lower]) * within
        val landAnnualC = interpolate(land.annualC, latitudeDegrees).toDouble()
        val seaAnnualC = interpolate(sea.annualC, latitudeDegrees).toDouble()
        // The coldest month is the warmest of the year turned upside down.
        val sign = if (warmest) 1.0 else -1.0
        val windowCount = landWindows.size / bands
        val atLand = DoubleArray(windowCount)
        val towardSea = DoubleArray(windowCount)
        for (window in 0 until windowCount) {
            val landDepartureC = between(landWindows, window * bands) - landAnnualC
            val seaDepartureC = between(seaWindows, window * bands) - seaAnnualC
            atLand[window] = sign * landDepartureC
            towardSea[window] = sign * (seaDepartureC - landDepartureC)
        }
        return BlendedMonthExtreme.over(sign, atLand, towardSea)
    }

    /**
     * A band array read at an arbitrary latitude, linearly between the two band centres either
     * side of it and flat beyond the outermost centres.
     *
     * Interpolated rather than nearest-band because the map has up to eight times as many rows as
     * the model has bands, and a nearest-band lookup would draw the band edges onto the map as
     * horizontal steps in the temperature.
     */
    private fun interpolate(bandValues: FloatArray, latitudeDegrees: Float): Float {
        val bands = bandValues.size
        val position = (EnergyBalance.POLE_DEGREES - latitudeDegrees) *
            bands / EnergyBalance.POLE_TO_POLE_DEGREES - 0.5f
        val lower = position.toInt().coerceIn(0, bands - 1)
        val upper = (lower + 1).coerceAtMost(bands - 1)
        val within = (position - lower).coerceIn(0f, 1f)
        return bandValues[lower] + (bandValues[upper] - bandValues[lower]) * within
    }
}

/**
 * The extreme month of air at one latitude as a function of its marine share `w`, 0..1: the upper
 * envelope of one line `atLand + w towardSea` per month-long window of the year, as a departure from
 * the blended air's annual mean in degrees Celsius, times [sign] (minus one for the coldest month).
 * The envelope is convex and piecewise linear; [startShares] holds where each of its pieces begins,
 * rising from nought, and [intercepts] and [slopes] each piece's line.
 */
internal class BlendedMonthExtreme private constructor(
    private val sign: Double,
    private val startShares: DoubleArray,
    private val intercepts: DoubleArray,
    private val slopes: DoubleArray
) {
    /** The extreme month's departure from the annual mean of air [marineShare] marine, degrees Celsius. */
    fun departureC(marineShare: Float): Float {
        val share = marineShare.toDouble()
        var piece = 0
        while (piece + 1 < startShares.size && startShares[piece + 1] <= share) piece++
        return (sign * (intercepts[piece] + slopes[piece] * share)).toFloat()
    }

    companion object {
        /**
         * The envelope of the lines [atLand] + `w` [towardSea] over `w` in 0..1, walked from nought:
         * at each corner the line that overtakes the one on top soonest, the steeper of two that
         * overtake together, is the next piece. Each piece is steeper than the last, so the walk
         * ends after at most one step a line.
         */
        fun over(sign: Double, atLand: DoubleArray, towardSea: DoubleArray): BlendedMonthExtreme {
            var top = 0
            for (line in atLand.indices) {
                if (atLand[line] > atLand[top] || (atLand[line] == atLand[top] && towardSea[line] > towardSea[top])) top = line
            }
            val starts = ArrayList<Double>()
            val pieces = ArrayList<Int>()
            starts += 0.0
            pieces += top
            var from = 0.0
            while (true) {
                var next = -1
                var nextShare = 1.0
                for (line in atLand.indices) {
                    if (towardSea[line] <= towardSea[top]) continue
                    // Where this steeper line meets the one on top; never before the corner already
                    // passed, which only rounding could put it at.
                    val meets = maxOf(from, (atLand[top] - atLand[line]) / (towardSea[line] - towardSea[top]))
                    if (meets < nextShare || (next >= 0 && meets == nextShare && towardSea[line] > towardSea[next])) {
                        next = line
                        nextShare = meets
                    }
                }
                if (next < 0) break
                starts += nextShare
                pieces += next
                top = next
                from = nextShare
            }
            return BlendedMonthExtreme(
                sign,
                starts.toDoubleArray(),
                DoubleArray(pieces.size) { atLand[pieces[it]] },
                DoubleArray(pieces.size) { towardSea[pieces[it]] }
            )
        }
    }
}

/**
 * One surface's year, band by band: the annual mean; the warmest and coldest month, wherever in
 * the year they fall; and four calendar windows, July, January and the half-years about them.
 *
 * The months found by a sliding window are what Koppen's thresholds are stated on — the 10 C tree
 * line, the -3 C continental winter, the 18 C tropical one — so `ClimateStage.classify` reads
 * [warmestMonthC] and [coldestMonthC]. They are each place's own, which keeps the thermal lag: a
 * coast's warmest month runs later than the interior's beside it.
 *
 * Everything else reads the calendar. A season that is marched, frozen or blown is one moment of
 * one planet, the northern summer and the southern winter together; a window chosen per band
 * would have every hemisphere in summer at once, and its thermal equator ten degrees into both.
 * The months are for maps a reader compares with an atlas; the half-years are for what integrates
 * across a season — the snow balance's degree-day sum and the moisture march — because handing
 * either of those a month has it melting and evaporating at the month's rate for half a year. W1's
 * third pass made that mistake for one build and it cost the world a third of its permanent ice.
 * See [EnergyBalance.APRIL_FIRST_STEP] for where the calendar sits in the model's year.
 */
class ZonalColumn internal constructor(
    val annualC: FloatArray,
    val warmestMonthC: FloatArray,
    val coldestMonthC: FloatArray,
    /** The calendar's July, the month of the northern summer. */
    val julyC: FloatArray,
    /** The calendar's January, the month of the southern summer. */
    val januaryC: FloatArray,
    /** April to September, the half-year about July; with [januaryHalfC] it averages to [annualC]. */
    val julyHalfC: FloatArray,
    /** October to March, the half-year about January. */
    val januaryHalfC: FloatArray,
    /**
     * The warmest half-year wherever in the year it falls, each place's own as the warmest month
     * is: what the perennial sea ice is read on, the pack that survives a summer (see
     * `ClimateStage`'s perennial mask for why a half-year and not a month).
     */
    val warmestHalfC: FloatArray,
    /**
     * Every month-long window of the year, band by band: the mean over [EnergyBalance.MONTH_STEPS]
     * steps from each step of the year on, round the year, indexed `start * bands + band`, degrees
     * Celsius; [warmestMonthC] and [coldestMonthC] are its extremes. Kept so air that is part this
     * column's and part another's can take the extreme of its own blended year
     * ([ZonalClimate.blendedMonthExtreme]); null where a column was built without its year.
     */
    internal val monthWindowsC: FloatArray? = null
) {
    internal fun at(season: Season): FloatArray = when (season) {
        Season.ANNUAL -> annualC
        Season.SUMMER -> warmestMonthC
        Season.WINTER -> coldestMonthC
        Season.JULY -> julyC
        Season.JANUARY -> januaryC
        Season.JULY_HALF -> julyHalfC
        Season.JANUARY_HALF -> januaryHalfC
        Season.WARMEST_HALF -> warmestHalfC
    }
}

/**
 * Which reading of a [ZonalColumn]'s year a lookup wants.
 *
 * [SUMMER] and [WINTER] are each place's own warmest and coldest *month*, which is what Koppen's
 * thresholds are stated on. The other four are calendar windows, one moment of the planet for
 * every band: [JULY] and [JANUARY] the months, [JULY_HALF] (April to September) and
 * [JANUARY_HALF] (October to March) the half-years. [WARMEST_HALF] is each place's own warmest
 * half-year, which only the perennial sea ice reads. See [ZonalColumn].
 */
enum class Season { ANNUAL, SUMMER, WINTER, JULY, JANUARY, JULY_HALF, JANUARY_HALF, WARMEST_HALF }

/**
 * A one-dimensional energy-balance model of the atmosphere, solved per season.
 *
 * ### What it replaces
 *
 * A latitude curve with an exponent and two anchors can be made to pass through Earth's equator
 * and Earth's pole, but it cannot do the two things that decide where the interesting climates
 * are. It has no **ice-albedo feedback** — a snow-covered band is colder *because it is white*,
 * which is why polar climates are self-reinforcing, why a cap can be held or lost, and why a
 * cooling is amplified at the poles and barely felt at the equator. And it has no **heat
 * capacity** — the reason a continent has a winter and the ocean beside it does not is that the
 * ocean stores half a year of sunshine in its mixed layer and the land stores a fortnight of it in
 * three metres of soil. Both fall out of the model below; neither can be written as a curve.
 *
 * ### The model
 *
 * Budyko (1969), Sellers (1969) and North (1975): a heat budget per latitude band,
 *
 * ```
 * C dT/dt = Q(latitude, day) (1 - albedo) - (A + B T) + (1/cos p) d/dp [ D cos p dT/dp ]
 * ```
 *
 * with `p` the latitude in radians. The three terms are the sunlight the band absorbs, the
 * infrared it radiates to space ([OUTGOING_OFFSET_W_PER_M2] and
 * [OUTGOING_PER_DEGREE_W_PER_M2_C], North, Cahalan and Coakley's 1981 fit to satellite
 * radiances, less what the ITCZ's tall cloud keeps back, [ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE]), and the heat the atmosphere and ocean carry into it from its neighbours
 * ([DIFFUSION_TROPICS_W_PER_M2_C], which falls off toward the poles). The insolation `Q` is
 * the astronomical daily mean at that latitude
 * and that day, so the seasons are the planet's tilt rather than a prescribed migration.
 *
 * ### Two air columns and a slab of water
 *
 * Each band carries a land column and a marine column with the band's own land fraction as their
 * areas, and beneath the marine column a mixed layer of sea water. Both columns are *air*: they
 * see the same sunlight, radiate the same infrared law, trade heat with each other round the
 * latitude circle, and share what their neighbours send them. They differ only in memory —
 * [LAND_HEAT_CAPACITY_J_PER_M2_C] against [MARINE_AIR_HEAT_CAPACITY_J_PER_M2_C], the land's soil
 * and the sea's damp counted on top of the same atmospheric column — and in what sits under them.
 * Under the marine column is [MIXED_LAYER_HEAT_CAPACITY_J_PER_M2_C], twenty times either, coupled
 * to the air by the bulk surface flux [SURFACE_EXCHANGE_W_PER_M2_C] and taking the sea surface's
 * share of the sunlight's seasonal swing ([SEA_SURFACE_SHARE_OF_ABSORBED_SUN]), and coupled to
 * nothing else.
 *
 * That is the entire land-sea contrast: no continentality setting, no damping factor, only the
 * capacities, the flux, and the world's own geography deciding how much of each band is which.
 * The water buys the marine air its mildness, and the zonal exchange with the continent beside it
 * takes some of that mildness back — which is why the sea's year is not the coast's year, and why
 * the model has to carry both. The three annual means come out within a degree of each other
 * while their years do not, which is the observed thing: Bergen and Yakutsk differ far more in
 * January than they do over the year, and the water off Bergen differs from Bergen too.
 *
 * The heat a band trades with its neighbours moves both *air* columns by the same number of
 * degrees, because the air that carries it has already gone round the latitude circle several
 * times over; the water feels it only through the surface flux above.
 *
 * The simplification is that a band has no *internal* geography. A band that is one percent island
 * still carries a fully continental land column, because nothing tells it that its land is
 * surrounded by its sea. What saves the map from that is the marine blend `ClimateStage` applies
 * when it reads these bands onto cells: an island is entirely within reach of the water and takes
 * the sea column's year.
 *
 * ### The feedback
 *
 * The albedo is not a constant: a band whose year is below the ice line is white
 * ([FROZEN_ALBEDO]) and one above it is not ([ICE_FREE_ALBEDO_BASE]), over a ramp a few degrees
 * wide either side of [ICE_LINE_C], because a band's mean being a degree below the line does not
 * mean every day and every square kilometre of it was. So
 * the model can grow a cap and can lose one, and a forcing applied uniformly comes out
 * polar-amplified without anyone writing the amplification down. That is what
 * [solarScaleForCooling] exists to exploit.
 */
object EnergyBalance {

    /** Latitude of a pole in degrees, and the span from one to the other. */
    internal const val POLE_DEGREES = 90f
    internal const val POLE_TO_POLE_DEGREES = 180f

    /**
     * Latitude bands the planet is divided into, pole to pole.
     *
     * 240 puts a band every three quarters of a degree, which resolves the ice edge to about
     * 80 km — finer than a cell of the coarsest grid the generator draws — while keeping the whole
     * solve at a few hundred thousand arithmetic steps. The model's cost does not grow with the
     * map's resolution, because it does not know the map exists.
     */
    const val BANDS = 240

    /**
     * Time steps per simulated year.
     *
     * 360 rather than 365 so that a month is exactly 30 steps and a half-year exactly 180. A step
     * is a little over a day, and the diffusion is solved implicitly, so nothing here is near a
     * stability limit.
     */
    internal const val STEPS_PER_YEAR = 360

    /**
     * Steps in a month, which is the window "summer" and "winter" are the extremes of, and the
     * length of the calendar's July and January.
     *
     * A month and not a half-year for the extremes, because every threshold they feed is one of
     * Koppen's and Koppen's are monthly means: the 10 C tree line, the -3 C continental winter,
     * the 18 C tropical one. `ClimateStage.classify` says so in as many words, and W1's first two
     * passes handed it half-year means instead — which for a sinusoidal year are 0.64 of the
     * month extremes, so every gate was being asked of a number a third short of the one it was
     * written for.
     */
    internal const val MONTH_STEPS = STEPS_PER_YEAR / 12

    /**
     * Steps in half a year, which is the window the calendar's two half-years are taken over.
     *
     * The other half of the pair above. Everything that integrates across a season rather than
     * testing a threshold reads these: see [ZonalColumn].
     */
    private const val HALF_YEAR_STEPS = STEPS_PER_YEAR / 2

    /**
     * The step the calendar's April begins on, and so where its months and half-years sit in the
     * model's year: April to September is the half about July, October to March the half about
     * January.
     *
     * Step zero is the northern spring equinox ([insolationByBandAndStep]). The Gregorian calendar
     * puts April 1 twelve days after the equinox of March 20, and with 360 steps to 365.25 days
     * that is 11.8 steps, so 12; each month is then [MONTH_STEPS] long from there, which puts
     * July at steps 102 to 131 against the Gregorian's 101.5 to 132.1. The halves are Peel,
     * Finlayson and McMahon's (2007, Hydrol. Earth Syst. Sci. 11, Table 1): "Summer (winter) is
     * defined as the warmer (cooler) six month period of ONDJFM and AMJJAS", the convention of the
     * Koppen map this generator's desert share is read against.
     */
    internal const val APRIL_FIRST_STEP = 12
    internal const val JULY_FIRST_STEP = APRIL_FIRST_STEP + 3 * MONTH_STEPS
    internal const val JANUARY_FIRST_STEP = JULY_FIRST_STEP + HALF_YEAR_STEPS

    /**
     * Whether a moment of the year, given as a fraction of it from the northern spring equinox,
     * falls in the half about July ([APRIL_FIRST_STEP]): for every per-day average that must be
     * taken over the same window this model's half-years are.
     */
    internal fun inJulyHalf(fractionOfYearFromEquinox: Double): Boolean {
        val step = fractionOfYearFromEquinox * STEPS_PER_YEAR
        return step >= APRIL_FIRST_STEP && step < APRIL_FIRST_STEP + HALF_YEAR_STEPS
    }

    /**
     * Years the model is marched before the last one is measured.
     *
     * The ocean column's memory is its heat capacity over the radiative damping,
     * `2.05e8 / 2.09` seconds, or three and a quarter years; the land's is eleven weeks. Starting
     * from the ice-free annual-mean equilibrium ([annualMeanEquilibrium]) rather than from a guess
     * removes all of the drift except the cap the model then grows, and twenty years is six of the
     * ocean's own time constants against that remainder — measured, it leaves three thousandths of
     * a degree. [ZonalClimate.spinUpResidualC] reports what is left, and the guards print it.
     */
    private const val SPIN_UP_YEARS = 20

    /** Seconds in a Julian year, which is what a time step is a three-hundred-and-sixtieth of. */
    private const val SECONDS_PER_YEAR = 3.15576e7

    /**
     * The solar constant, in watts per square metre: Kopp and Lean (2011), *A new, lower value of
     * total solar irradiance*, Geophys. Res. Lett. 38.
     */
    internal const val SOLAR_CONSTANT_W_PER_M2 = 1361.0

    /**
     * Outgoing longwave radiation as `A + B T` in watts per square metre, with `T` in degrees
     * Celsius: North, Cahalan and Coakley (1981), *Energy balance climate models*,
     * Rev. Geophys. 19, fitting satellite radiances against surface temperature.
     *
     * These two numbers carry the greenhouse effect between them. The slope is North's: 2.09 W/m2
     * for every degree, which is the sensitivity and is the better constrained half. The offset is
     * then fixed by Earth's own energy budget rather than copied — Earth absorbs 240 W/m2 and sits
     * at [EARTH_MEAN_SURFACE_C], so `A = 240 - 2.09 x 14 = 210.7`, and then the ITCZ cloud's own
     * longwave ([ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE]) is taken back out of the law's global mean, so
     * that Earth's planet at 14 C still sends out the 240 it absorbs.
     *
     * North's own 203.3 is not used, and the reason is worth stating: it was fitted alongside a
     * flat planetary albedo of 0.32, and with the observed albedo distribution below — which
     * absorbs more, because the tropics are darker than the mean and get most of the sunlight — it
     * leaves the planet four degrees too warm. Taking one paper's `A` with another's albedo is the
     * mistake; the budget is the arbiter.
     */
    private const val OUTGOING_PER_DEGREE_W_PER_M2_C = 2.09

    /** The sunlight Earth absorbs, watts per square meter of the planet. */
    private const val EARTH_ABSORBED_SUNLIGHT_W_PER_M2 = 240.0

    /**
     * Earth's annual mean surface temperature, degrees Celsius: 14.0, Jones, New, Parker, Martin
     * and Rigor's (1999, Rev. Geophys. 37, 173-199, abstract read) absolute climatology for
     * 1961-1990 on a one-degree grid, 14.6 in the northern hemisphere and 13.4 in the southern.
     */
    internal const val EARTH_MEAN_SURFACE_C = 14.0

    /** `A` before the ITCZ cloud's longwave is taken out of it: Earth's budget alone. */
    private const val OUTGOING_OFFSET_W_PER_M2 =
        EARTH_ABSORBED_SUNLIGHT_W_PER_M2 - OUTGOING_PER_DEGREE_W_PER_M2_C * EARTH_MEAN_SURFACE_C

    /**
     * How many times its own longwave trapping the ITCZ's cloud reflects in sunlight: 1.2, the ratio
     * of shortwave to longwave cloud forcing that Yuan, Hartmann and Wood (2008, J. Climate 21,
     * 2337-2351, read) find "nearly constant at about 1.2" over every regime of rising air in the
     * tropics, ERBE against the reanalyses' vertical motion at 500 hPa, and over the warm pool's
     * convecting sea "for vertical velocities from 0 to 110 hPa per day".
     *
     * The albedo below carries the ITCZ's tall cloud as a belt ([CLOUD_ALBEDO_ITCZ]), fitted to
     * CERES's all-sky planetary albedo; the outgoing longwave law, a straight line in the surface
     * temperature, carried none of the same cloud's trapping, so the convecting tropics reflected
     * like a cloud and radiated like a clear sky: the shortwave half of a pair whose two halves
     * nearly cancel, 13.8 W/m2 at the equator taken without the longwave that comes back with it.
     * The cloud's longwave is the belt's reflected sunlight over this ratio, read on the band's own
     * annual sunlight as the belt's albedo is, and on its open share. See docs/DESIGN_LEDGER.md, W2c,
     * for what it moved.
     */
    private const val ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE = 1.2

    /**
     * The ITCZ cloud's longwave trapping averaged over Earth, W/m2: the belt's reflected sunlight
     * over [ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE] at Earth's tilt and sun, ice-free, by area. About 2.1.
     * Added back to [OUTGOING_OFFSET_W_PER_M2] so the law's global budget is still Earth's.
     */
    private val EARTH_ITCZ_CLOUD_LONGWAVE_W_PER_M2: Double = run {
        var weighted = 0.0
        var area = 0.0
        for (band in 0 until BANDS) {
            val latitude = latitudeOfBand(band).toDouble()
            val weight = cos(latitude * PI / 180.0)
            weighted += weight * itczCloudLongwaveW(latitude, annualInsolationW(latitude, EARTH_OBLIQUITY_DEGREES.toDouble(), 1.0))
            area += weight
        }
        weighted / area
    }

    /**
     * The ITCZ cloud's longwave trapping at [latitudeDegrees] under [annualSunlightW] of the year's
     * mean sunlight, W/m2, before any of the band is white: the belt's reflected share over
     * [ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE].
     */
    private fun itczCloudLongwaveW(latitudeDegrees: Double, annualSunlightW: Double): Double =
        CLOUD_ALBEDO_ITCZ * cloudBelt(latitudeDegrees, CLOUD_ITCZ_DEGREES, CLOUD_ITCZ_WIDTH_DEGREES) *
            annualSunlightW / ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE

    /**
     * How far the open sea's surface stands above the marine air over it on the year's mean, degrees
     * Celsius: Kara, Hurlburt and Loh's (2007, J. Geophys. Res. 112, C05020, read) regressions of the
     * annual sea surface on the air over Earth's open ocean, one-degree bin by bin, `Tsst = 0.93 +
     * 1.00 Tair` in ERA-40 and `0.63 + 1.00 Tair` in COADS; their mean, 0.78. Ignoring the high
     * latitudes where sea ice forms, the sea stands warmer "nearly everywhere", because "solar
     * radiation is absorbed more efficiently by the ocean" and so "average sensible heat flux is
     * almost always cooling (warming) the ocean (atmosphere)".
     *
     * The surface flux between the water and the air ([SURFACE_EXCHANGE_W_PER_M2_C]) is neutral at
     * this difference rather than at none: the water's mean sunlight leaves it partly as constant
     * losses, the latent heat of its humidity deficit and its net longwave, and partly as the flux
     * that follows the difference, the sensible heat above all, which only flows while the water is
     * the warmer. The flux is still the same watts leaving one reservoir and entering the other, and
     * the water's year still integrates to no exchange with the air, so no heat is made: the air's
     * budget is the one it always had, and the water stands this far above it on the open share of
     * the band. Under ice the water and the air part company by far more and by other physics, so a
     * white share carries none of it. See docs/DESIGN_LEDGER.md, W2c.
     */
    const val SEA_OVER_MARINE_AIR_C = (0.93 + 0.63) / 2.0

    /**
     * Meridional heat transport as a diffusivity, in watts per square metre per degree Celsius.
     *
     * The published range for this parameter is 0.38 to 0.67 (North 1975 fits 0.382 against the
     * annual mean; North, Cahalan and Coakley 1981 tabulate values up to about 0.67 depending on
     * what the model is asked to reproduce), and every value in it trades one end of the planet
     * against the other: at 0.60 the model reads 26.4 C at the equator and -2.2 at 60 degrees,
     * both right, but 7.7 at 45 where Earth has 12; raise it to 0.65 and 45 gains less than a
     * degree while the pole runs away. The shape is wrong, not the size. Measured as transport
     * rather than as temperature, the constant-D model carries 3.2 PW across 30 degrees where
     * Earth carries 5.3, and about the right amount across 80 — it under-transports in the
     * subtropics and mid-latitudes and nowhere else.
     *
     * **Why `cos^2`.** Earth does not carry its heat poleward by one mechanism. The tropics have
     * the Hadley circulation, a far more efficient conveyor than any eddy and what keeps the
     * tropical troposphere nearly isothermal; the mid-latitudes have baroclinic eddies; the polar
     * cap has weak ones. The total northward transport peaks at about 5.5 PW near 35 degrees and
     * falls to zero at both ends (Trenberth and Caron, *Estimates of meridional atmosphere and
     * ocean heat transports*, J. Climate 14, 2001). A diffusivity falling off as the cosine
     * squared is the simplest shape with that property, and giving an energy-balance model a
     * latitude-dependent diffusion for exactly this reason goes back to Lindzen and Farrell
     * (*Some realistic modifications of simple climate models*, J. Atmos. Sci. 34, 1977).
     *
     * **The two numbers.** Swept against Earth's own land and sea profiles at 0, 20, 40, 60 and
     * 80 degrees: 0.90 and 0.30, with the storm track below carrying the mid-latitudes.
     * `EnergyBalanceTest` states what the three together produce at each. The polar figure sits at
     * the bottom of the published range for a constant diffusivity, which is what a pole with no
     * storms of its own should have; the tropical one is above it, which is what a number standing
     * for the Hadley cell rather than for an eddy should be.
     *
     * The latitude dependence was the smaller of W1's two second-pass corrections and it is honest
     * to say so. The larger was the albedo below, whose shape was wrong; with that fixed and the
     * diffusivity left constant at 0.60 the profile is already close, and what the shape then buys
     * is the equator (26.3 C against 28.1 for a constant one, where Earth has 26), 40 degrees (14.2
     * against 13.0, where Earth has 14.5) and the cold-season ice edge.
     */
    internal const val DIFFUSION_TROPICS_W_PER_M2_C = 0.90
    internal const val DIFFUSION_POLAR_W_PER_M2_C = 0.30

    /**
     * The storm track: how much more heat the mid-latitudes carry than the cosine-squared shape
     * above accounts for, as a share of [DIFFUSION_TROPICS_W_PER_M2_C], and where the extra sits.
     *
     * Earth's atmosphere carries heat poleward by two different machines and they live in
     * different places. The Hadley cell is a mean overturning, strongest at the equator and gone
     * by 30 degrees, and a cosine-squared diffusivity stands in for it well. Baroclinic eddies —
     * the depressions of the mid-latitude storm track — are the other, and they peak near 45-50
     * degrees and fall away to nothing at the pole; Trenberth and Stepaniak (2003) separate the
     * two components and the eddy one carries most of the transport poleward of 35. A single
     * monotonic shape cannot be both, and the cost of pretending it is one shows up as a band of
     * mid-latitude ocean several degrees colder than the reanalysis: 11.0 C at 45 and 3.8 at 55
     * against about 12.5 and 7.5, with the pole several degrees *warmer* than Earth's because the
     * same shape keeps carrying heat past 70 where Earth's eddies have stopped.
     *
     * A Gaussian on the eddy band, therefore, and a lower floor under it. Written as a share of
     * the tropical figure rather than as watts of its own so that a guard which scales the
     * transport down — the no-transport control does, by ten — scales all of it.
     *
     * Fifty degrees and fifteen wide, which is where the North Atlantic and North Pacific storm
     * tracks are and about how broad they are, and 0.30 of the tropical figure. What the three buy,
     * against the same model with the eddy term left out:
     *
     *              45 deg   50 deg   55 deg   60 deg   pole    ice edge
     *   without     11.0      7.6      3.8      0.2   -13.2       58.1
     *   with        11.2      8.3      5.0      1.8   -15.6       60.4
     *   Earth       12.5     10.0      7.5      2.0   -20.0       60.0
     *
     * and a poleward transport of 4.6 / 4.9 / 3.2 PW at 30 / 45 / 60 against Trenberth and Caron's
     * 5.3 / 5.0 / 3.3. It is the difference between a west coast at 55 degrees that is taiga and
     * one that is forest: `ColdCapReportTest` reads 32/48/37% of warm-current west-facing coast as
     * temperate forest without the term and 40/52/51% with it, against A6's recorded 65/53/59.
     */
    private const val DIFFUSION_STORM_TRACK_SHARE = 0.30
    private const val STORM_TRACK_DEGREES = 50.0
    private const val STORM_TRACK_WIDTH_DEGREES = 15.0

    /**
     * The whole diffusivity shape at one latitude, in watts per square metre per degree: the
     * Hadley cosine-squared plus the storm track's Gaussian.
     *
     * Internal so that `EnergyBalanceTest`'s petawatt report reads the same curve the solve uses
     * rather than re-deriving it from the constants and drifting away from it.
     */
    internal fun diffusivityAt(
        latitudeDegrees: Double,
        tropics: Double = DIFFUSION_TROPICS_W_PER_M2_C,
        polar: Double = DIFFUSION_POLAR_W_PER_M2_C
    ): Double {
        val cosine = cos(latitudeDegrees * PI / 180.0)
        return polar + (tropics - polar) * cosine * cosine +
            tropics * DIFFUSION_STORM_TRACK_SHARE *
            cloudBelt(latitudeDegrees, STORM_TRACK_DEGREES, STORM_TRACK_WIDTH_DEGREES)
    }

    /**
     * The eddies' share of [diffusivityAt] at one latitude, in watts per square meter per degree:
     * the polar floor and the storm track's Gaussian, without the cosine-squared term that stands
     * for the Hadley cell's mean overturning.
     *
     * Read by the moisture march, which carries the Hadley cell's water on its own meridional
     * wind and needs from here only what the eddies mix: the same depressions that carry the heat
     * across the mid-latitudes carry the water, and the heat this diffusivity carries includes
     * the latent heat of that water. See [MoistureMarch.eddyMixingShare].
     */
    internal fun eddyDiffusivityAt(latitudeDegrees: Double): Double =
        DIFFUSION_POLAR_W_PER_M2_C +
            DIFFUSION_TROPICS_W_PER_M2_C * DIFFUSION_STORM_TRACK_SHARE *
            cloudBelt(latitudeDegrees, STORM_TRACK_DEGREES, STORM_TRACK_WIDTH_DEGREES)

    /**
     * Planetary albedo of an ice-free surface: a clear-sky base that climbs toward the poles, plus
     * the two cloud belts the circulation puts on it. And the albedo of a frozen surface.
     *
     * Planetary rather than surface figures, because [OUTGOING_OFFSET_W_PER_M2] and its slope are
     * measured at the top of the atmosphere: what matters here is what the whole column, cloud
     * included, sends back.
     *
     * **The cloud belts are not decoration; they are why Earth's tropics are isothermal.** Earth's
     * observed planetary albedo (CERES EBAF, annual zonal means) does not fall monotonically toward
     * the equator: it reads 0.27 *at* the equator, dips to 0.235 near 20 degrees, and climbs again
     * to 0.28 at 40 and 0.33 at 50. The dip is the subtropical highs, which are the clearest, driest
     * skies over the darkest water on the planet; the two rises are the ITCZ's towering cloud and
     * the mid-latitude storm track's. The consequence is that the subtropics *absorb as much as the
     * equator does* — 305 W/m2 against 304 — which is why Earth has 26 C at the equator and 25 at
     * 20 degrees, a drop of one.
     *
     * A monotonic form cannot have that. Written as `0.30 + 0.09 P2(sin latitude)`, the Legendre
     * shape these models are usually given, the albedo is *lowest* at the equator, the subtropics
     * absorb 21 W/m2 less than the equator, and the model came out at 26.2 C on the equator against
     * 22.0 at 20 degrees where Earth has 26 and 25 — the whole tropics tilted, and every latitude
     * poleward of it dragged down with them. Flat at 0.32 was worse again, four degrees cold on the
     * equator itself.
     *
     * So the ITCZ's cloud is written down, at the latitude and width `ClimateStage` already puts
     * its own rain belt on, because it is the same circulation; and the longwave the same cloud
     * keeps from space is written down beside it ([ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE]).
     *
     * **And the clear sky needs two terms, not one.** A single `sin^2` climb was tried and cannot
     * carry the poleward rise: fitted to the tropics it leaves the planet's global albedo at 0.271
     * against Earth's 0.284 once its ice is taken out (Earth's observed 0.294 less the 3.3 W/m2 of
     * shortwave forcing Flanner et al. 2011 attribute to the cryosphere), and the model came out
     * four degrees warm everywhere. The reason is the solar zenith angle: a clear ocean reflects
     * 0.06 with the sun overhead and more than 0.25 at a slant, a rise that is late and steep and
     * that a quadratic cannot make. Written as a `sin^2` term that *dips* — the subtropics really
     * are darker than the equator — and a `sin^4` term that climbs, it can.
     *
     * The four numbers are one least-squares fit to seven observations: the six ice-free zonal
     * values (0.270 at 0 degrees, 0.258 at 10, 0.235 at 20, 0.245 at 30, 0.280 at 40, 0.330 at 50)
     * and the ice-free global mean of 0.284, weighted by the insolation as a planetary albedo is.
     * No residual is over 0.005. The fit is then checked where it was not constrained and is not
     * adjusted to what it finds: it puts 60 degrees at 0.405 against the observed 0.400 and 70 at
     * 0.479 against 0.480, and falls short at 80 and 90 — 0.535 and 0.556 against 0.580 and 0.620 —
     * by about what the term below adds when the sea there freezes.
     *
     * Frozen is North's 0.62, and it replaces the ice-free figure rather than adding to it.
     */
    private const val ICE_FREE_ALBEDO_BASE = 0.239
    private const val ICE_FREE_ALBEDO_SUBTROPICAL_DIP = -0.067
    private const val ICE_FREE_ALBEDO_AT_A_SLANT = 0.384
    private const val CLOUD_ALBEDO_ITCZ = 0.033
    private const val FROZEN_ALBEDO = 0.62

    /**
     * Where the ITCZ's cloud belt sits and how wide it is, in degrees.
     *
     * `ClimateStage.ITCZ_DEGREES` and `ITCZ_WIDTH_DEGREES` hold the same two numbers, because the
     * belt that rains is the belt that reflects. They are repeated rather than shared because that
     * stage's are the *thermal* equator's, migrating with the season, and these are the annual
     * mean's: the albedo here is read on the annual mean, so a migrating belt would average to a
     * wider, shallower one and the fit above would not be to what it was fitted on.
     *
     * A storm-track belt was fitted alongside and came out at -0.006, which is nothing: the
     * zenith-angle rise already carries the mid-latitudes, so the term is not here.
     */
    private const val CLOUD_ITCZ_DEGREES = 0.0
    private const val CLOUD_ITCZ_WIDTH_DEGREES = 12.0

    /**
     * The spread of temperature within one band and one year, in degrees Celsius: how far either
     * side of [ICE_LINE_C] a column's white share ramps from none to all.
     *
     * 4.5, the standard deviation of temperature about a mean that [SnowBalance.PDD_SIGMA_C]
     * already uses for the same reason (Reeh 1991 takes 4.5 for Greenland; Calov and Greve 5.0). A
     * band is three quarters of a degree of latitude but it circles the planet, so a mean a degree
     * below the line describes a surface that was partly white, not a white one — and a step
     * function there would put the ice edge on an isotherm and let the model chatter between two
     * states instead of settling.
     */
    private const val ICE_LINE_SPREAD_C = 4.5

    /**
     * The temperature at which sea water freezes, in degrees Celsius: -1.8, the freezing point of
     * sea water at the ocean's mean salinity of 35 practical salinity units (UNESCO 1978).
     *
     * The sea-ice mask `ClimateStage` saves is this same figure applied per cell; here it is where
     * the sea column's albedo turns.
     */
    const val SEA_FREEZING_C = -1.8f

    /**
     * The annual mean below which a column goes white, in degrees Celsius: -10.
     *
     * Budyko's (1969) and North's (1975) own ice line, and their reason for it: -10 C is where the
     * observed snow and ice cover becomes *permanent* enough to change what the planet reflects.
     *
     * Read on the **annual** mean rather than on the season, which is the same construction the
     * literature uses and matters more here than it does there. A seasonal albedo whitens half the
     * northern land every winter — the sun is low then, but not so low that the planet can afford
     * it — and costs the model some eight degrees of global mean, carrying it over the edge into a
     * frozen planet. Worse, a seasonal albedo on a threshold is a relaxation oscillator: a land
     * column at 36 south, weakly tethered to the ocean around it, was measured cycling nine degrees
     * a year on an unforced planet with an upright axis, whitening and darkening on its own.
     *
     * The cost of the annual mean is that seasonal sea ice reflects nothing here. The sea-ice mask
     * `ClimateStage` saves *is* seasonal, and it is where a season's sea surface is below
     * [SEA_FREEZING_C]; it feeds the moisture march and the biome, but not this model's albedo.
     */
    private const val ICE_LINE_C = -10.0

    /**
     * Heat stored per square metre of land for each degree it warms, in joules.
     *
     * Two parts. The soil that a year's temperature wave actually reaches is about three metres
     * deep — the seasonal damping depth for ordinary ground, from a thermal diffusivity near
     * 7e-7 m2/s — and holds some 2.4 MJ per cubic metre per degree, so 7e6. The air column above
     * it holds `c_p x p / g = 1004 x 101325 / 9.81`, another 1.04e7. Together 1.7e7, which is the
     * 0.2-0.5 W yr/m2/C the energy-balance literature quotes for land.
     */
    private const val LAND_HEAT_CAPACITY_J_PER_M2_C = 1.7e7

    /**
     * The mixed layer's depth through the winter and the year's mean, in meters: the depth the
     * seasonal cycle stirs, which the layer reaches when the surface cools and convection mixes it
     * down, and shoals from when the summer's heating sets in ([KRAUS_TURNER_DEPTH_TIMES_FLUX]). See
     * [MIXED_LAYER_HEAT_CAPACITY_J_PER_M2_C].
     */
    internal const val MIXED_LAYER_DEPTH_M = 50.0

    /** Sea water's density at the surface, kilograms a cubic meter. */
    private const val SEAWATER_DENSITY_KG_PER_M3 = 1025.0

    /**
     * Sea water's coefficient of thermal expansion, per degree: 2 x 10^-4, the value Gaspar (1985,
     * the Naval Postgraduate School's thesis on the tropical Atlantic's equilibrium mixed layer, read)
     * takes with Kraus and Turner's model, near warm surface water's.
     */
    private const val SEAWATER_EXPANSION_PER_C = 2.0e-4

    /**
     * The friction velocity's cube in the water under Earth's mean wind over the ocean, `u*^3`,
     * meters cubed a second cubed: the surface's stress `rho_a C_D U^2` (Large and Pond's 1.2e-3 at
     * Archer and Jacobson's 6.64 m/s, [BoundaryLayer.EARTH_OCEAN_WIND_AT_10_M_MPS]) over the water's
     * density, to the power of three halves. About 5.0e-7.
     */
    private val WATER_FRICTION_VELOCITY_CUBED: Double = run {
        val wind = BoundaryLayer.EARTH_OCEAN_WIND_AT_10_M_MPS
        val stress = PressureWind.AIR_DENSITY_KG_PER_M3 * BoundaryLayer.SEA_DRAG_COEFFICIENT * wind * wind
        val squared = stress / SEAWATER_DENSITY_KG_PER_M3
        squared * kotlin.math.sqrt(squared)
    }

    /**
     * Kraus and Turner's (1967) equilibrium depth of a mixed layer under surface heating, times that
     * heating: meters times watts per square meter. The wind's stirring, `u*^3`, works against the
     * buoyancy the heating puts at the surface, `alpha g Q / (rho c)`, spread over the layer, and
     * the layer stands where the two balance, the Obukhov length `L = 2 rho c u*^3 / (alpha g Q)`
     * (Gaspar 1985, equations 2.15 to 2.19, read: the depth the wind can mix down against a given
     * heating, dissipation neglected as Kraus and Turner neglect it; the factor the thesis fits in
     * place of the two runs from 0.8 to 2.6 against the tropical Atlantic's observed depths, which
     * brackets it). [SEAWATER_HEAT_CAPACITY_J_PER_M3_C] is `rho c`. About 2,050: under the 70 to 100
     * W/m2 a subtropical summer's sea takes in, 20 to 30 m, the summer mixed layer the climatologies
     * give; under weak heating the depth passes [MIXED_LAYER_DEPTH_M], which bounds it.
     */
    private val KRAUS_TURNER_DEPTH_TIMES_FLUX: Double =
        2.0 * SEAWATER_HEAT_CAPACITY_J_PER_M3_C * WATER_FRICTION_VELOCITY_CUBED / (SEAWATER_EXPANSION_PER_C * DryAir.GRAVITY_MPS2)

    /**
     * The thickness of the slices the water beneath the layer is kept in, meters: one, so a summer
     * layer's depth moves by whole meters and the water it leaves behind is kept as it was left.
     */
    private const val MIXED_LAYER_SLICE_M = 1.0

    /** Slices from the surface to [MIXED_LAYER_DEPTH_M]. */
    private val MIXED_LAYER_SLICES: Int = (MIXED_LAYER_DEPTH_M / MIXED_LAYER_SLICE_M).toInt()

    /** Sea water's heat capacity per cubic meter per degree, in joules. */
    private const val SEAWATER_HEAT_CAPACITY_J_PER_M3_C = 4.0e6

    /**
     * Heat stored per square meter of the ocean's **mixed layer** at its full depth for each degree it
     * warms, in joules: a 50 m slab of sea water at 4.0 MJ per cubic meter per degree, the layer's
     * winter and the ocean's annual figure (`OceanStage.RELAXATION_SECONDS`).
     *
     * Fifty meters is the depth the seasonal cycle actually stirs: de Boyer Montegut et al. (2004)
     * put the global mean mixed layer near 60 m over the year, with a summer minimum of 20-30 m and
     * a deep winter tail that the seasonal wave never fills. The summer's shoaling is the layer's own,
     * Kraus and Turner's depth under the heat the surface takes in ([KRAUS_TURNER_DEPTH_TIMES_FLUX]),
     * so the open sea's capacity through a summer is the shallower layer's.
     *
     * The air that sits on it is [MARINE_AIR_HEAT_CAPACITY_J_PER_M2_C] and is a separate reservoir,
     * which is the whole point: twenty times less memory, so it swings while the water does not.
     */
    internal const val MIXED_LAYER_HEAT_CAPACITY_J_PER_M2_C = MIXED_LAYER_DEPTH_M * SEAWATER_HEAT_CAPACITY_J_PER_M3_C

    /**
     * Heat stored per square metre of **marine air** for each degree it warms, in joules: the
     * atmospheric column, `c_p x p / g = 1004 x 101325 / 9.81`, the same one that is lumped into
     * the land's figure.
     *
     * ### Why the sea band has two temperatures and not one
     *
     * W1's first two passes gave each band one sea temperature carrying the water's heat capacity,
     * and the map's marine blend handed it to every coastal cell. That is a category error with a
     * measurable cost. A fifty-metre slab of water barely moves through the year — at 55-60 degrees
     * it swung 4.4 C, which is right for the *water* — but the air over it swings half again as far,
     * because it has a twentieth of the memory and is chilled every winter by the continental air
     * beside it. A shoreline cell is 94% marine air, so it inherited the water's year, and a coast
     * whose warmest month is 6 C is tundra by Koppen's tree line whatever else is true of it: A6's
     * own guard fell from 65/53/59% of warm west-facing coasts as forest to 16/14/6%, taiga went
     * from 1.5% of the map to nothing, and `OceanCurrentTest`'s warm-against-cold coastal
     * habitability went from +13.2% to -2.4%.
     *
     * So the outgoing radiation, the zonal exchange with the land and the meridional transport all
     * belong to the **air**, which is what the atmosphere does with them and what a coast feels,
     * and so does the sunlight but for the sea surface's share of its seasonal swing
     * ([SEA_SURFACE_SHARE_OF_ABSORBED_SUN]); the mixed layer hangs off the air as a buffer,
     * exchanging by the bulk surface flux below. The air's annual mean is untouched by the split —
     * at steady state the flux vanishes, with the water [SEA_OVER_MARINE_AIR_C] above the air on the
     * open sea, and the air's budget is the one the single column always had — and the seasonal
     * cycle is not. See docs/DESIGN_LEDGER.md, W1
     * and A1-1, for the swings measured against Earth's.
     */
    private const val MARINE_AIR_HEAT_CAPACITY_J_PER_M2_C = 1.04e7

    /**
     * The share of the sunlight a marine column absorbs that the sea surface takes: 167.8 of the
     * 247.7 W/m2 the ocean's column absorbs reaches the water, and 78.2 stays in the air
     * (Trenberth, Fasullo and Kiehl 2009, *Earth's global energy budget*, Bull. Amer. Meteor.
     * Soc. 90, Tables 2a and 2b, ocean, the CERES period).
     *
     * The water takes that share of the sunlight's departure from the band's annual mean, on the
     * share of the band's sea that is open, and the air keeps the rest and the mean. The mean surface sunlight goes back up as the surface's own
     * losses, which follow the humidity deficit and the sky's longwave rather than the air-sea
     * difference — over the ocean 97.1 W/m2 of latent heat, 12 of sensible and 57.4 of net
     * longwave against the 167.8 in, the same table — so the model carries them as a constant equal
     * to the mean, and the bulk coefficient [SURFACE_EXCHANGE_W_PER_M2_C] carries the part that
     * follows the difference, which is neutral with the water [SEA_OVER_MARINE_AIR_C] above the air.
     * The water's year therefore still integrates to no exchange with the air, which is the slab's
     * structural limit: nothing carries heat away under the surface, so the water's annual mean is
     * the air's and that difference.
     *
     * Before A1-1 all the sunlight heated the marine air and the water was warmed only through the
     * air, so the air ran several degrees warmer than the water every summer and colder every
     * winter, where over Earth's open ocean the sea surface stands warmer than the air above it by
     * under a degree nearly everywhere "because solar radiation is absorbed more efficiently by the
     * ocean" (Kara, Hurlburt and Loh 2007, J. Geophys. Res. 112, C05020). See
     * docs/DESIGN_LEDGER.md, A1-1, for the figures before and after.
     */
    private const val SEA_SURFACE_SHARE_OF_ABSORBED_SUN = 167.8 / 247.7

    /**
     * How fast the sea surface and the air above it trade heat, in watts per square metre per
     * degree of difference between them.
     *
     * The bulk aerodynamic formulae, sensible plus latent, at a typical marine wind of 8 m/s:
     *
     *   sensible   `rho c_p C_H U = 1.2 x 1004 x 1.2e-3 x 8`                    = 11.6 W/m2/K
     *   latent     `rho L_v C_E U x RH x dq_sat/dT`, at 15 C and 80% humidity,
     *              `1.2 x 2.5e6 x 1.2e-3 x 8 x 0.8 x 7e-4`                      = 13.4 W/m2/K
     *
     * Twenty-five together, the top of the 15-25 the standard formulae give across the range of
     * wind speeds and surface temperatures a planet has. Warmer water couples harder, because the
     * latent term follows Clausius-Clapeyron, about 7% a degree, and that dependence is not
     * modeled here; 25 is the mid-latitude figure, which is
     * where the coasts this matters for are.
     *
     * It sets how fast the air forgets the water: `C_air / 25` is 4.8 days, so marine air tracks
     * the sea surface closely and departs from it only as far as the land beside it and the heat
     * arriving from other latitudes push it.
     */
    internal const val SURFACE_EXCHANGE_W_PER_M2_C = 25.0

    /**
     * How fast the two air columns of one band trade heat with each other, in watts per square
     * metre per degree of difference from the band's mean.
     *
     * This is the westerlies going round the latitude circle. An air mass crossing a continent at
     * mid-latitudes takes one to two weeks, and over that time it takes on the ground beneath it
     * and gives up what it brought; the same air then spends a comparable time over the ocean.
     * Written as a one-box exchange, that is a rate of `C / tau`: with the land column's
     * [LAND_HEAT_CAPACITY_J_PER_M2_C] and a fortnight, 14 W/m2/K, and with a month, 6.5. Eight is
     * in the middle of that bracket — three and a half weeks for the land column, a fortnight for
     * the lighter marine one — and it is what puts the model's seasonal ranges on Earth's:
     *
     *   50-60 deg   land 38.1 C     Earth's continental interiors  34-38
     *               marine air 13.6                                10-13
     *               water 7.0                                       5-8
     *   30-40 deg   land 27.6 C     Earth's continental interiors  24-26
     *
     * W1's first two passes had this at 3.5, which was fitted against the same latitudes and came
     * out half as large — because at the time [splitIntoSeasons] was reporting warm- and cold-half-
     * *year* means and they were being compared against Earth's month-to-month figures. A number
     * fitted against the wrong quantity is worse than an unfitted one, and this is the correction:
     * the timescale is now the argument and the table above is the check.
     */
    private const val ZONAL_EXCHANGE_W_PER_M2_C = 8.0

    /**
     * Heat stored per square metre of *frozen* sea, in joules per degree.
     *
     * Sea ice caps the mixed layer off: the water below it stays near its freezing point and the
     * air above it is talking to a metre or two of ice, not to fifty metres of ocean. So a frozen
     * sea has a land's memory, which is why a polar winter under ice is as cold as a continental
     * one and why the ice edge advances as fast as it does. Two metres of ice at 1.9 MJ per cubic
     * metre per degree; the air column is a reservoir of its own now and is not added here.
     */
    private const val FROZEN_SEA_HEAT_CAPACITY_J_PER_M2_C = 2.0 * 1.9e6

    /**
     * Earth's axial tilt in degrees (IAU), and the zonal-mean migration of its thermal equator
     * over a year.
     *
     * The pair converts `ClimateConfig.seasonalTiltDegrees` — how far this world's thermal equator
     * wanders, which is the number the wind and rain belts have always been built on — into the
     * obliquity that produces it, so one setting drives both the belts and the sunlight. Earth's
     * zonal-mean thermal equator swings roughly ten degrees over the year, which is the setting's
     * default, and Earth's tilt is 23.44: a world given twice the migration is given twice the
     * tilt, and a world given none has no seasons at all because its axis is upright.
     */
    private const val EARTH_OBLIQUITY_DEGREES = 23.44f
    private const val EARTH_THERMAL_EQUATOR_MIGRATION_DEGREES = 10f

    /**
     * Secant passes [solarScaleForCooling] may take, and how close to the asked-for cooling it
     * settles for, in degrees Celsius.
     *
     * The response of the global mean to the sun is smooth and nearly straight over the range a
     * glacial forcing needs, so the secant lands inside a twentieth of a degree in three or four
     * passes; eight is a ceiling rather than a count.
     */
    private const val MAX_SECANT_PASSES = 8
    internal const val SECANT_TOLERANCE_C = 0.05

    /**
     * The least the sun may be dimmed to.
     *
     * Dim the sun by much more than a tenth and the ice-albedo feedback runs away: every solution
     * past that is a frozen planet at about -35 C. The bound keeps a nonsensical setting from
     * asking for one and keeps [solarScaleForCooling] from wandering there while it iterates. A
     * six-degree glacial cooling, for scale, needs three per cent.
     */
    private const val MIN_SOLAR_SCALE = 0.90

    /** The centre latitude of a band, in degrees: +90 at the top, -90 at the bottom. */
    fun latitudeOfBand(band: Int): Float =
        POLE_DEGREES - POLE_TO_POLE_DEGREES * (band + 0.5f) / BANDS

    /**
     * The obliquity in degrees a world has, given how far its thermal equator migrates over the
     * year. See [EARTH_OBLIQUITY_DEGREES].
     */
    fun obliquityDegrees(thermalEquatorMigrationDegrees: Float): Float =
        thermalEquatorMigrationDegrees *
            (EARTH_OBLIQUITY_DEGREES / EARTH_THERMAL_EQUATOR_MIGRATION_DEGREES)

    /**
     * What share of each latitude band is land, from the map's own coastline.
     *
     * One entry per band, 0 for a band of open ocean and 1 for one that circles the planet in
     * land. Rows are pooled into the band their centre latitude falls in, which is exact when the
     * map has more rows than the model has bands — it always does at the resolutions this
     * generator draws — and a band left with no rows takes its neighbour's share so that a very
     * small map cannot leave a hole in the profile.
     */
    fun landFractionByBand(cellsAcross: Int, cellsDown: Int, isLand: BooleanArray): FloatArray {
        val landCellsInBand = IntArray(BANDS)
        val cellsInBand = IntArray(BANDS)
        for (row in 0 until cellsDown) {
            val latitude = ClimateStage.latitudeOf(row, cellsDown)
            val band = (((POLE_DEGREES - latitude) * BANDS / POLE_TO_POLE_DEGREES).toInt())
                .coerceIn(0, BANDS - 1)
            cellsInBand[band] += cellsAcross
            for (column in 0 until cellsAcross) {
                if (isLand[row * cellsAcross + column]) landCellsInBand[band]++
            }
        }
        val fraction = FloatArray(BANDS)
        var lastKnown = 0f
        for (band in 0 until BANDS) {
            if (cellsInBand[band] > 0) {
                lastKnown = landCellsInBand[band].toFloat() / cellsInBand[band]
            }
            fraction[band] = lastKnown
        }
        return fraction
    }

    /**
     * Solves the model and returns every band's year.
     *
     * [landFraction] is one share per band, as [landFractionByBand] produces it.
     * [obliquityDegrees] is the axial tilt the insolation is computed at; zero gives a planet with
     * no seasons at all, where every band's summer and winter are the same number.
     * [solarScale] multiplies the sunlight — 1 is this world's own sun, and less is the colder one
     * a glacial forcing asks for. [outgoingOffsetShiftW] moves `A` in the outgoing-longwave law,
     * negative for a stronger greenhouse and a warmer world.
     */
    fun solve(
        landFraction: FloatArray,
        obliquityDegrees: Float,
        solarScale: Float = 1f,
        outgoingOffsetShiftW: Float = 0f,
        /**
         * Meridional heat transport at the equator and at the pole, in watts per square metre
         * per degree Celsius; between them it follows the cosine squared. The defaults are
         * [DIFFUSION_TROPICS_W_PER_M2_C] and [DIFFUSION_POLAR_W_PER_M2_C]; the guards vary them
         * to show what the transport is doing to the profile — passing the same figure for both
         * is the constant diffusivity the model had before, which is the control the profile
         * guard is measured against — and nothing in the pipeline passes anything else.
         */
        transportTropicsW: Float = DIFFUSION_TROPICS_W_PER_M2_C.toFloat(),
        transportPolarW: Float = DIFFUSION_POLAR_W_PER_M2_C.toFloat(),
        /**
         * Whether the albedo follows the temperature. Off pins every band at its ice-free
         * albedo whatever it is doing, which is the control the ice-albedo guards are measured
         * against: a world with no feedback cools nearly uniformly under a forcing and grows no
         * cap of its own.
         */
        iceAlbedoFeedback: Boolean = true,
        /**
         * The land column's heat capacity, in joules per square metre per degree. The default is
         * [LAND_HEAT_CAPACITY_J_PER_M2_C] and nothing in the pipeline passes anything else; the
         * seasonal-contrast guard passes the mixed layer's own, which is the planet with one heat
         * capacity for both surfaces that its control is about.
         */
        landHeatCapacityJPerM2C: Double = LAND_HEAT_CAPACITY_J_PER_M2_C,
        /**
         * How far the open sea's water stands above its air on the year's mean, degrees Celsius:
         * [SEA_OVER_MARINE_AIR_C], and nothing in the pipeline passes anything else. Zero is the slab
         * whose water sat at its air's mean, the control the sea-surface guards are shown failing on.
         */
        seaOverAirC: Double = SEA_OVER_MARINE_AIR_C,
        /**
         * Whether the ITCZ's cloud traps longwave as well as reflecting sunlight
         * ([ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE]). Off is the law with the cloud's reflection alone,
         * the control; nothing in the pipeline passes it.
         */
        itczCloudLongwave: Boolean = true,
        /**
         * Handed the last simulated year of the land air, the marine air and the water, each
         * indexed `step * BANDS + band` in degrees Celsius, when it is not null: for the guards
         * that hold this model's windows to the year they were cut from. Nothing in the pipeline
         * passes it.
         */
        recordedYear: ((land: DoubleArray, marineAir: DoubleArray, water: DoubleArray) -> Unit)? = null
    ): ZonalClimate {
        val geometry = Geometry(
            transportTropicsW.toDouble(), transportPolarW.toDouble(), iceAlbedoFeedback,
            landHeatCapacityJPerM2C, seaOverAirC, itczCloudLongwave
        )
        val insolation = insolationByBandAndStep(geometry, obliquityDegrees, solarScale.toDouble())
        val annualInsolation = DoubleArray(BANDS) { band ->
            var total = 0.0
            for (step in 0 until STEPS_PER_YEAR) total += insolation[step * BANDS + band]
            total / STEPS_PER_YEAR
        }
        annualInsolation.copyInto(geometry.annualInsolation)
        val outgoingOffset = OUTGOING_OFFSET_W_PER_M2 + outgoingOffsetShiftW +
            if (itczCloudLongwave) EARTH_ITCZ_CLOUD_LONGWAVE_W_PER_M2 else 0.0

        val landC = DoubleArray(BANDS)
        val seaAirC = DoubleArray(BANDS)
        val waterC = DoubleArray(BANDS)
        annualMeanEquilibrium(geometry, annualInsolation, outgoingOffset, landC, seaAirC, waterC)
        refreshSurfaceState(geometry, landFraction, landC, seaAirC)

        // Only the last year is turned into seasons; the year before it is kept as a global mean
        // so the spin-up's remaining drift can be reported rather than assumed away.
        val lastYearLand = DoubleArray(BANDS * STEPS_PER_YEAR)
        val lastYearSeaAir = DoubleArray(BANDS * STEPS_PER_YEAR)
        val lastYearWater = DoubleArray(BANDS * STEPS_PER_YEAR)
        val lastYearMixedM = DoubleArray(BANDS * STEPS_PER_YEAR)
        val landAnnualC = DoubleArray(BANDS)
        val seaAirAnnualC = DoubleArray(BANDS)
        var previousYearMeanC = 0.0
        var lastYearMeanC = 0.0

        for (year in 0 until SPIN_UP_YEARS) {
            val recording = year == SPIN_UP_YEARS - 1
            landAnnualC.fill(0.0)
            seaAirAnnualC.fill(0.0)
            for (step in 0 until STEPS_PER_YEAR) {
                advance(
                    geometry, landFraction, insolation, step, outgoingOffset,
                    landC, seaAirC, waterC
                )
                for (band in 0 until BANDS) {
                    landAnnualC[band] += landC[band] / STEPS_PER_YEAR
                    seaAirAnnualC[band] += seaAirC[band] / STEPS_PER_YEAR
                    if (recording) {
                        lastYearLand[step * BANDS + band] = landC[band]
                        lastYearSeaAir[step * BANDS + band] = seaAirC[band]
                        lastYearWater[step * BANDS + band] = waterC[band]
                        lastYearMixedM[step * BANDS + band] = geometry.mixedSlices[band] * MIXED_LAYER_SLICE_M
                    }
                }
            }
            // The albedo and the heat capacities follow the year that has just been lived, so the
            // ice-albedo feedback is an outer iteration over the years of the spin-up. That is
            // what keeps it from oscillating inside one: see [ICE_LINE_C].
            refreshSurfaceState(geometry, landFraction, landAnnualC, seaAirAnnualC)
            previousYearMeanC = lastYearMeanC
            lastYearMeanC = globalMean(geometry, landFraction, landAnnualC, seaAirAnnualC)
        }

        recordedYear?.invoke(lastYearLand.copyOf(), lastYearSeaAir.copyOf(), lastYearWater.copyOf())
        val waterOpenShare = FloatArray(BANDS)
        val waterOpenC = FloatArray(BANDS)
        openWater(lastYearWater, waterOpenShare, waterOpenC)
        return ZonalClimate(
            land = splitIntoSeasons(lastYearLand),
            sea = splitIntoSeasons(lastYearSeaAir),
            water = splitIntoSeasons(lastYearWater),
            globalMeanC = lastYearMeanC.toFloat(),
            spinUpResidualC = (lastYearMeanC - previousYearMeanC).toFloat(),
            waterOpenShare = waterOpenShare,
            waterOpenC = waterOpenC,
            landShare = landFraction.copyOf(),
            mixedLayerJulyM = FloatArray(BANDS) { band -> (windowTotal(lastYearMixedM, band, JULY_FIRST_STEP, MONTH_STEPS) / MONTH_STEPS).toFloat() },
            mixedLayerJanuaryM = FloatArray(BANDS) { band -> (windowTotal(lastYearMixedM, band, JANUARY_FIRST_STEP, MONTH_STEPS) / MONTH_STEPS).toFloat() }
        )
    }

    /**
     * Fills [share] with the share of the recorded [year]'s steps each band's water is above
     * [SEA_FREEZING_C], and [meanC] with its mean over those steps, the freezing point where there
     * are none. The steps are summed in the same order [splitIntoSeasons] sums the year, so a band
     * that never freezes has an open-water mean equal to its annual mean to the bit.
     */
    private fun openWater(year: DoubleArray, share: FloatArray, meanC: FloatArray) {
        for (band in 0 until BANDS) {
            var openSteps = 0
            var openTotal = 0.0
            for (step in 0 until STEPS_PER_YEAR) {
                val water = year[step * BANDS + band]
                if (water > SEA_FREEZING_C) {
                    openSteps++
                    openTotal += water
                }
            }
            share[band] = openSteps.toFloat() / STEPS_PER_YEAR
            meanC[band] = if (openSteps == 0) SEA_FREEZING_C else (openTotal / openSteps).toFloat()
        }
    }

    /**
     * How far the sun must be dimmed for this world's global mean annual temperature to fall by
     * [coolingC] degrees, as a multiple of its own solar constant.
     *
     * A forcing rather than a redrawn map, which is the point. The model answers it with the
     * ice-albedo feedback running, so the cooling that comes back is amplified toward the poles
     * and barely felt in the tropics — the shape the proxies describe for the last glacial maximum
     * (MARGO 2009 put the tropical oceans 1.5-3 C below present and the high northern latitudes
     * 10-20 C below it) without that shape being written down anywhere.
     *
     * Returns 1 for a cooling of zero or less. Never dims past [MIN_SOLAR_SCALE]; if the model
     * cannot reach the asked-for cooling short of that, the caller gets the coldest sun the bound
     * allows and the world is merely less cold than it asked to be.
     */
    fun solarScaleForCooling(
        landFraction: FloatArray,
        obliquityDegrees: Float,
        coolingC: Float,
        outgoingOffsetShiftW: Float = 0f
    ): Float {
        if (coolingC <= 0f) return 1f
        val presentMeanC =
            solve(landFraction, obliquityDegrees, 1f, outgoingOffsetShiftW).globalMeanC
        val targetC = presentMeanC - coolingC

        // Without any feedback a dimming of `s` costs `(S/4)(1 - albedo) s` watts and the planet
        // cools by that over B. The feedback makes the real answer smaller, so this overshoots and
        // gives the secant a bracket rather than a starting point on one side.
        var scaleA = 1.0
        var missA = (presentMeanC - targetC).toDouble()
        var scaleB = 1.0 - OUTGOING_PER_DEGREE_W_PER_M2_C * coolingC /
            (SOLAR_CONSTANT_W_PER_M2 / 4.0 * (1.0 - ICE_FREE_ALBEDO_BASE))
        scaleB = scaleB.coerceAtLeast(MIN_SOLAR_SCALE)

        for (pass in 0 until MAX_SECANT_PASSES) {
            val missB = (solve(landFraction, obliquityDegrees, scaleB.toFloat(), outgoingOffsetShiftW)
                .globalMeanC - targetC).toDouble()
            if (abs(missB) <= SECANT_TOLERANCE_C) return scaleB.toFloat()
            val slope = (missB - missA) / (scaleB - scaleA)
            if (slope == 0.0) return scaleB.toFloat()
            val next = (scaleB - missB / slope).coerceIn(MIN_SOLAR_SCALE, 1.0)
            scaleA = scaleB
            missA = missB
            scaleB = next
        }
        return scaleB.toFloat()
    }

    /**
     * How far `A` in the outgoing-longwave law must move, in watts per square metre, for this
     * world's global mean annual temperature to sit [shiftC] degrees from where the model's own
     * constants put it. Negative for a warmer world: a stronger greenhouse lets less heat out.
     *
     * Solved the same way [solarScaleForCooling] is, and for the same reason — the feedback
     * amplifies the shift, so a knob marked in degrees has to be asked what it actually produced
     * rather than told.
     */
    fun outgoingOffsetForShift(
        landFraction: FloatArray,
        obliquityDegrees: Float,
        shiftC: Float
    ): Float {
        if (shiftC == 0f) return 0f
        val targetC = solve(landFraction, obliquityDegrees).globalMeanC + shiftC

        var offsetA = 0.0
        var missA = -shiftC.toDouble()
        // Without feedback, `A` moves by `B` watts for every degree.
        var offsetB = -OUTGOING_PER_DEGREE_W_PER_M2_C * shiftC.toDouble()

        for (pass in 0 until MAX_SECANT_PASSES) {
            val missB = (solve(landFraction, obliquityDegrees, 1f, offsetB.toFloat())
                .globalMeanC - targetC).toDouble()
            if (abs(missB) <= SECANT_TOLERANCE_C) return offsetB.toFloat()
            val slope = (missB - missA) / (offsetB - offsetA)
            if (slope == 0.0) return offsetB.toFloat()
            val next = offsetB - missB / slope
            offsetA = offsetB
            missA = missB
            offsetB = next
        }
        return offsetB.toFloat()
    }

    /**
     * The band geometry the diffusion operator needs: the cosine of each band's centre latitude
     * and of each edge between bands, and the band width in radians.
     *
     * The two outermost edges are the poles themselves, where the cosine is zero, so no heat
     * crosses them and the planet is closed by construction rather than by a special case.
     */
    private class Geometry(
        /** See `solve`'s own parameters of the same names. */
        transportTropicsW: Double,
        transportPolarW: Double,
        val iceAlbedoFeedback: Boolean,
        val landHeatCapacity: Double,
        val seaOverAirC: Double,
        val itczCloudLongwave: Boolean
    ) {
        /**
         * The diffusivity on each edge between bands, which is where the flux is evaluated.
         *
         * Entry `i` sits on the edge poleward of band `i - 1`, so that band's poleward coefficient
         * and band `i`'s equatorward one read the same number and the operator stays conservative.
         * See [DIFFUSION_TROPICS_W_PER_M2_C] for the shape and where it comes from.
         */
        val transportAtEdge = DoubleArray(BANDS + 1) { edge ->
            diffusivityAt(
                (POLE_DEGREES - POLE_TO_POLE_DEGREES * edge / BANDS).toDouble(),
                transportTropicsW,
                transportPolarW
            )
        }

        val bandWidthRadians = (POLE_TO_POLE_DEGREES / BANDS) * PI / 180.0
        val cosCentre = DoubleArray(BANDS) {
            cos(latitudeOfBand(it) * PI / 180.0).coerceAtLeast(1e-6)
        }

        /** Entry `i` is the edge poleward of band `i - 1` and equatorward of band `i`. */
        val cosEdge = DoubleArray(BANDS + 1) {
            cos((POLE_DEGREES - POLE_TO_POLE_DEGREES * it / BANDS) * PI / 180.0)
                .coerceAtLeast(0.0)
        }
        val sinCentre = DoubleArray(BANDS) { sin(latitudeOfBand(it) * PI / 180.0) }
        val tanCentre = DoubleArray(BANDS) { tan(latitudeOfBand(it) * PI / 180.0) }

        /** Scratch space for the tridiagonal solve and the time step, reused every step. */
        val subDiagonal = DoubleArray(BANDS)
        val diagonal = DoubleArray(BANDS)
        val superDiagonal = DoubleArray(BANDS)
        val eliminatedSuper = DoubleArray(BANDS)
        val rightHandSide = DoubleArray(BANDS)
        val bandMeanBeforeTransport = DoubleArray(BANDS)
        val meanHeatCapacity = DoubleArray(BANDS)

        /** Each band's open-sea mixed layer's depth, whole slices of [MIXED_LAYER_SLICE_M]. */
        val mixedSlices = IntArray(BANDS)

        /**
         * The water beneath each band's mixed layer, degrees Celsius, slice by slice down to
         * [MIXED_LAYER_DEPTH_M], `band * MIXED_LAYER_SLICES + slice`: the layer's own temperature
         * when it shoaled past that slice, which it takes back when it deepens through it again.
         */
        val beneathC = DoubleArray(BANDS * MIXED_LAYER_SLICES)

        /** The white share the albedo and the capacities are read off, refreshed once a year. */
        val white = DoubleArray(BANDS)

        /**
         * Each band's annual-mean insolation, W/m2, set once a solve; with the band's albedo it
         * gives [meanSeaSurfaceSun].
         */
        val annualInsolation = DoubleArray(BANDS)

        /**
         * The sea surface's share of the band's mean absorbed sunlight, W/m2, refreshed with the
         * albedo once a year: what the water's own losses return to the air on the mean, so that
         * only the sunlight's departure from it moves the water. See
         * [SEA_SURFACE_SHARE_OF_ABSORBED_SUN].
         */
        val meanSeaSurfaceSun = DoubleArray(BANDS)

        /**
         * The share of the absorbed sunlight the band's water takes: the sea surface's, on the
         * share of the band's sea that is open. Refreshed with the white share once a year.
         */
        val openSeaSurfaceShare = DoubleArray(BANDS)

        /** The sunlight the water takes on the step being marched, W/m2, per band. */
        val waterSunThisStep = DoubleArray(BANDS)

        /**
         * The longwave the ITCZ's cloud keeps from space, W/m2, per band, refreshed with the white
         * share once a year: see [ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE].
         */
        val cloudLongwaveW = DoubleArray(BANDS)

        /**
         * How far above its air the band's water stands when the surface flux between them is
         * neutral, degrees, per band: [SEA_OVER_MARINE_AIR_C] on the band's open share, refreshed
         * with the white share once a year.
         */
        val waterOverAirC = DoubleArray(BANDS)

        /**
         * The band's planetary albedo, refreshed with [white] once a year.
         *
         * Held rather than recomputed because it depends only on the white share and the latitude,
         * and neither moves inside a year — where computing it in the step loop asked for a sine
         * and an exponential 1.7 million times per solve, and a world's generation solves this
         * model eight times. That is nothing on a desktop and it is seconds in a browser, which is
         * how it was found: `GenerationProgressTest` on Wasm gives a 128-cell world two seconds and
         * the model was taking longer than that. Bit for bit the same numbers, computed once.
         */
        val bandAlbedo = DoubleArray(BANDS)
    }

    /**
     * The white share of a column whose annual mean is [annualMeanC]: 0 well above
     * [ICE_LINE_C], 1 well below it, ramped over [ICE_LINE_SPREAD_C] either side.
     */
    private fun Geometry.whiteFraction(annualMeanC: Double): Double =
        if (!iceAlbedoFeedback) 0.0
        else ((ICE_LINE_C + ICE_LINE_SPREAD_C - annualMeanC) / (2.0 * ICE_LINE_SPREAD_C))
            .coerceIn(0.0, 1.0)

    /**
     * The planetary albedo of a band that is [white] of the way to frozen, at [latitudeDegrees].
     *
     * The clear-sky curve — flat through the tropics and rising late and steeply — plus the ITCZ's
     * cloud. See [ICE_FREE_ALBEDO_BASE] for the observations these four were fitted to.
     */
    private fun albedoOf(white: Double, latitudeDegrees: Double): Double {
        val sinLatitude = sin(latitudeDegrees * PI / 180.0)
        val towardsPole = sinLatitude * sinLatitude
        val iceFree = ICE_FREE_ALBEDO_BASE +
            ICE_FREE_ALBEDO_SUBTROPICAL_DIP * towardsPole +
            ICE_FREE_ALBEDO_AT_A_SLANT * towardsPole * towardsPole +
            CLOUD_ALBEDO_ITCZ *
            cloudBelt(latitudeDegrees, CLOUD_ITCZ_DEGREES, CLOUD_ITCZ_WIDTH_DEGREES)
        return iceFree + (FROZEN_ALBEDO - iceFree) * white
    }

    /**
     * A cloud belt's weight at a latitude: 1 on its centre, `1/e` one width away, and counted on
     * both sides of the equator because a belt is a pair.
     */
    private fun cloudBelt(
        latitudeDegrees: Double,
        centreDegrees: Double,
        widthDegrees: Double
    ): Double {
        val widths = (abs(latitudeDegrees) - centreDegrees) / widthDegrees
        return exp(-(widths * widths))
    }

    /**
     * The daily-mean insolation for every band on every step of the year, in watts per square
     * metre, indexed `step * BANDS + band`.
     *
     * The standard astronomical expression for the sunlight a latitude receives averaged over one
     * rotation, with the solar declination swinging over the year with the axial tilt. The orbit
     * is taken as circular: eccentricity moves Earth's insolation by about 3.5 per cent between
     * January and July, which is small against the tilt's effect and would need an orbit's worth
     * of settings to describe for a world that has none.
     */
    private fun insolationByBandAndStep(
        geometry: Geometry,
        obliquityDegrees: Float,
        solarScale: Double
    ): DoubleArray {
        val obliquityRadians = obliquityDegrees * PI / 180.0
        val insolation = DoubleArray(STEPS_PER_YEAR * BANDS)
        val solar = SOLAR_CONSTANT_W_PER_M2 * solarScale
        for (step in 0 until STEPS_PER_YEAR) {
            // Step zero is the northern spring equinox, so the northern summer solstice falls a
            // quarter of the way through; the calendar's months sit from APRIL_FIRST_STEP.
            val orbitRadians = 2.0 * PI * step / STEPS_PER_YEAR
            val declinationRadians = asin(sin(obliquityRadians) * sin(orbitRadians))
            val sinDeclination = sin(declinationRadians)
            val cosDeclination = cos(declinationRadians)
            val tanDeclination = tan(declinationRadians)
            for (band in 0 until BANDS) {
                val cosLatitude = geometry.cosCentre[band]
                val sinLatitude = geometry.sinCentre[band]
                val sunsetCosine = -geometry.tanCentre[band] * tanDeclination
                val halfDayRadians = when {
                    sunsetCosine <= -1.0 -> PI
                    sunsetCosine >= 1.0 -> 0.0
                    else -> acos(sunsetCosine)
                }
                insolation[step * BANDS + band] = solar / PI *
                    (halfDayRadians * sinLatitude * sinDeclination +
                        cosLatitude * cosDeclination * sin(halfDayRadians))
            }
        }
        return insolation
    }

    /**
     * The year's mean of the daily-mean sunlight at [latitudeDegrees], W/m2, on the same steps and
     * by the same expression as [insolationByBandAndStep], for an obliquity of [obliquityDegrees] and
     * a sun of [solarScale] times the solar constant.
     */
    private fun annualInsolationW(latitudeDegrees: Double, obliquityDegrees: Double, solarScale: Double): Double {
        val obliquityRadians = obliquityDegrees * PI / 180.0
        val latitudeRadians = latitudeDegrees * PI / 180.0
        val solar = SOLAR_CONSTANT_W_PER_M2 * solarScale
        var total = 0.0
        for (step in 0 until STEPS_PER_YEAR) {
            val declinationRadians = asin(sin(obliquityRadians) * sin(2.0 * PI * step / STEPS_PER_YEAR))
            val sunsetCosine = -tan(latitudeRadians) * tan(declinationRadians)
            val halfDayRadians = when {
                sunsetCosine <= -1.0 -> PI
                sunsetCosine >= 1.0 -> 0.0
                else -> acos(sunsetCosine)
            }
            total += solar / PI * (halfDayRadians * sin(latitudeRadians) * sin(declinationRadians) +
                cos(latitudeRadians) * cos(declinationRadians) * sin(halfDayRadians))
        }
        return total / STEPS_PER_YEAR
    }

    /**
     * Fills [landC] and [seaC] with the ice-free steady state of the annual-mean budget, which is
     * where the seasonal march starts.
     *
     * At steady state the heat capacities drop out and, with the albedo held ice-free, the budget
     * is linear: one tridiagonal solve gives the whole profile and both columns take it.
     *
     * Ice-free, deliberately. This model has two stable states — the one Earth is in and a frozen
     * planet at -35 C — and the albedo feedback is what separates them, so where the spin-up
     * *starts* decides which one it finds. Iterating the albedo here to convergence was tried and
     * overshot into the frozen branch inside four passes, because an undamped fixed point on a
     * positive feedback has no reason not to. Starting warm and letting the march grow the ice
     * cannot do that: the ocean's own heat capacity damps the feedback into something the twenty
     * years of spin-up walk down smoothly.
     */
    private fun annualMeanEquilibrium(
        geometry: Geometry,
        annualInsolation: DoubleArray,
        outgoingOffset: Double,
        landC: DoubleArray,
        seaAirC: DoubleArray,
        waterC: DoubleArray
    ) {
        for (band in 0 until BANDS) {
            val latitude = latitudeOfBand(band).toDouble()
            val cloudLongwave = if (geometry.itczCloudLongwave) itczCloudLongwaveW(latitude, annualInsolation[band]) else 0.0
            geometry.rightHandSide[band] = annualInsolation[band] *
                (1.0 - albedoOf(white = 0.0, latitudeDegrees = latitude)) -
                outgoingOffset + cloudLongwave
        }
        solveDiffusion(
            geometry,
            diagonalBase = OUTGOING_PER_DEGREE_W_PER_M2_C,
            transportWeight = 1.0,
            perBandCapacity = null,
            result = landC
        )
        landC.copyInto(seaAirC)
        for (band in 0 until BANDS) waterC[band] = landC[band] + geometry.seaOverAirC
        for (band in 0 until BANDS) {
            geometry.mixedSlices[band] = MIXED_LAYER_SLICES
            geometry.beneathC.fill(waterC[band], band * MIXED_LAYER_SLICES, (band + 1) * MIXED_LAYER_SLICES)
        }
    }

    /**
     * Carries all three reservoirs of every band forward one time step.
     *
     * Four terms in order. **Radiation**, implicitly in each air column's own temperature, so no
     * step can overshoot the equilibrium it is heading for whatever the step length; the infrared
     * to space is the air's, which is where the model's radiative law lives, and the sea surface's
     * share of the sunlight's seasonal departure is the water's ([SEA_SURFACE_SHARE_OF_ABSORBED_SUN]). **The zonal
     * exchange** between the band's two air columns, at [ZONAL_EXCHANGE_W_PER_M2_C], which keeps a
     * continent and the coast beside it in the same climate over the year while leaving them free
     * to differ within it. **The meridional transport**, implicitly, spreading the watts it brings
     * over the band's whole air — so each column takes the same watts per square metre and turns
     * them into degrees at its own heat capacity, which is why the band capacity used in the solve
     * is the harmonic mean. And last **the surface flux**, marine air against the water beneath
     * it, at [SURFACE_EXCHANGE_W_PER_M2_C].
     *
     * The split changes no annual mean of the air. At steady state the surface flux vanishes, so the
     * water sits at the air's temperature and [SEA_OVER_MARINE_AIR_C] on its open share, and the
     * air's budget is the one the single sea column always had. What it changes is the year: the air's amplitude rises because it is answering
     * for its own small capacity with the water only lagging behind it, and the water's falls
     * because it is driven through a flux rather than by the sun directly.
     *
     * All three couplings are needed, and each fixes what the others cannot. Without the zonal
     * exchange the tropics — which export heat all year — drain their land column, because the same
     * watts leaving both columns cost the land more degrees; it was measured at forty degrees below
     * the sea beside it, cold enough to whiten and stay there. Without the harmonic split, and with
     * the transport instead moving both columns by the same number of degrees, the steady state
     * requires the ocean to run a radiative imbalance many times the land's, which is not a thing
     * an ocean does. And without the surface flux — with the sea a single slab of water handed
     * whole to the coasts — every shoreline in the world inherits the ocean's year and freezes into
     * tundra; see [MARINE_AIR_HEAT_CAPACITY_J_PER_M2_C] for what that cost when it was tried.
     */
    private fun advance(
        geometry: Geometry,
        landFraction: FloatArray,
        insolation: DoubleArray,
        step: Int,
        outgoingOffset: Double,
        landC: DoubleArray,
        seaAirC: DoubleArray,
        waterC: DoubleArray
    ) {
        val stepSeconds = SECONDS_PER_YEAR / STEPS_PER_YEAR
        val landHeat = geometry.landHeatCapacity
        val marineAirHeat = MARINE_AIR_HEAT_CAPACITY_J_PER_M2_C
        val bandMean = geometry.rightHandSide

        for (band in 0 until BANDS) {
            val sunlight = insolation[step * BANDS + band]
            val absorbed = sunlight * (1.0 - geometry.bandAlbedo[band])
            // The sea surface's share of the sunlight's departure from its annual mean goes into
            // the water; the air keeps the rest, so the column's total is what it absorbs.
            val waterSun = absorbed * geometry.openSeaSurfaceShare[band] - geometry.meanSeaSurfaceSun[band]
            geometry.waterSunThisStep[band] = waterSun
            // The cloud's trapped longwave is less sent to space, so it sits with the sunlight.
            val heating = absorbed + geometry.cloudLongwaveW[band] - outgoingOffset
            var land = (landC[band] + stepSeconds / landHeat * heating) /
                (1.0 + stepSeconds * OUTGOING_PER_DEGREE_W_PER_M2_C / landHeat)
            var seaAir =
                (seaAirC[band] + stepSeconds / marineAirHeat * (heating - waterSun)) /
                    (1.0 + stepSeconds * OUTGOING_PER_DEGREE_W_PER_M2_C / marineAirHeat)

            // The zonal exchange, between the two *air* columns, toward the band's own mean and so
            // conservative by construction: what one gives, weighted by its area, the other takes.
            val landShare = landFraction[band].toDouble()
            val mixed = landShare * land + (1.0 - landShare) * seaAir
            land += stepSeconds / landHeat * ZONAL_EXCHANGE_W_PER_M2_C * (mixed - land)
            seaAir += stepSeconds / marineAirHeat * ZONAL_EXCHANGE_W_PER_M2_C * (mixed - seaAir)

            landC[band] = land
            seaAirC[band] = seaAir
            bandMean[band] = landShare * land + (1.0 - landShare) * seaAir
            geometry.bandMeanBeforeTransport[band] = bandMean[band]
        }

        solveDiffusion(
            geometry,
            diagonalBase = 1.0,
            transportWeight = stepSeconds,
            perBandCapacity = geometry.meanHeatCapacity,
            result = bandMean
        )
        for (band in 0 until BANDS) {
            val importedJoules = geometry.meanHeatCapacity[band] *
                (bandMean[band] - geometry.bandMeanBeforeTransport[band])
            landC[band] += importedJoules / landHeat
            val seaAir = seaAirC[band] + importedJoules / marineAirHeat

            // The bulk surface flux last, so that what is recorded for the air and what is
            // recorded for the water are two ends of the same finished exchange. Over a periodic
            // year the flux integrates to nothing, so ordering it here is what makes the two
            // columns' annual means identical rather than a few tenths apart — which matters,
            // because one of them is compared against a marine-air climatology and the other
            // against a sea-surface one. Implicit in the pair, because 4.8 days of air memory
            // against a step of one day is close enough to stiff to matter.
            // The open sea's layer stands at Kraus and Turner's depth for the heat the surface takes
            // in this step, its sunlight and its exchange with the air, entraining the water beneath
            // as it deepens and leaving its own as it shoals; a frozen share is the ice's.
            // The flux is neutral with the water [SEA_OVER_MARINE_AIR_C] above the air, so the pair is
            // solved on the water less that difference and the difference put back after.
            val neutralC = geometry.waterOverAirC[band]
            val takenInW = geometry.waterSunThisStep[band] + SURFACE_EXCHANGE_W_PER_M2_C * (seaAir + neutralC - waterC[band])
            waterC[band] = moveMixedLayerBase(geometry, band, mixedLayerSlicesUnder(takenInW), waterC[band])
            val white = geometry.white[band]
            val waterHeat = SEAWATER_HEAT_CAPACITY_J_PER_M3_C * geometry.mixedSlices[band] * MIXED_LAYER_SLICE_M * (1.0 - white) +
                FROZEN_SEA_HEAT_CAPACITY_J_PER_M2_C * white
            val water = waterC[band] - neutralC + stepSeconds / waterHeat * geometry.waterSunThisStep[band]
            val exchange = stepSeconds * SURFACE_EXCHANGE_W_PER_M2_C
            val determinant =
                waterHeat * marineAirHeat + exchange * waterHeat + exchange * marineAirHeat
            val waterNext = (
                waterHeat * water * (marineAirHeat + exchange) + exchange * marineAirHeat * seaAir
                ) / determinant
            seaAirC[band] =
                (marineAirHeat * seaAir + exchange * waterNext) / (marineAirHeat + exchange)
            waterC[band] = waterNext + neutralC
        }
    }

    /**
     * Sets each band's white share, its mixed-layer heat capacity and the mean heat capacity of
     * its air, from the annual means the year just marched produced.
     *
     * Once a year, not once a step, because the albedo follows the annual mean — see [ICE_LINE_C].
     * The mixed layer's capacity goes with it: a sea that spends its year under ice presents the
     * air a metre or two of ice rather than fifty metres of water, and that is a property of the
     * year too.
     *
     * One white share per **band**, from both columns pooled, rather than one per column. Budyko's
     * and North's ice line is a property of a latitude, and splitting it lets the land column run
     * away on its own: a band's land, having a fortnight's memory against the ocean's three years,
     * settles a dozen degrees colder in the annual mean, whitens, and settles colder still. Earth's
     * high-latitude land is not white in the annual mean — its winters are, and its summers are
     * dark — and pooling the band is what says so.
     */
    private fun refreshSurfaceState(
        geometry: Geometry,
        landFraction: FloatArray,
        landAnnualC: DoubleArray,
        seaAnnualC: DoubleArray
    ) {
        for (band in 0 until BANDS) {
            val landShare = landFraction[band].toDouble()
            val bandAnnualC =
                landShare * landAnnualC[band] + (1.0 - landShare) * seaAnnualC[band]
            val white = geometry.whiteFraction(bandAnnualC)
            geometry.white[band] = white
            geometry.bandAlbedo[band] = albedoOf(white, latitudeOfBand(band).toDouble())
            // Only the open sea's surface: a frozen one spends its sunlight melting ice at the
            // freezing point, a latent heat this model does not carry, so its share stays in the
            // air as it did before the water took any. Given to two meters of ice as warmth
            // instead, the polar summer's sun raised the frozen column past the freezing point
            // and opened the pole's sea while the sea twenty degrees from it stayed frozen.
            geometry.openSeaSurfaceShare[band] = SEA_SURFACE_SHARE_OF_ABSORBED_SUN * (1.0 - white)
            geometry.meanSeaSurfaceSun[band] = geometry.openSeaSurfaceShare[band] *
                geometry.annualInsolation[band] * (1.0 - geometry.bandAlbedo[band])
            // The cloud's longwave goes with its reflection, which a white band's ice takes over.
            geometry.cloudLongwaveW[band] = if (geometry.itczCloudLongwave) {
                itczCloudLongwaveW(latitudeOfBand(band).toDouble(), geometry.annualInsolation[band]) * (1.0 - white)
            } else 0.0
            geometry.waterOverAirC[band] = geometry.seaOverAirC * (1.0 - white)
            // The transport moves air, so the capacity it is spread over is the air's: the
            // harmonic mean of the two columns, which is what makes the watts rather than the
            // degrees the shared quantity. The water is not in it — it takes its share of the
            // imported heat through the surface flux, a step later and much attenuated, which is
            // exactly how an ocean receives what the atmosphere brings.
            geometry.meanHeatCapacity[band] = 1.0 / (
                landShare / geometry.landHeatCapacity +
                    (1.0 - landShare) / MARINE_AIR_HEAT_CAPACITY_J_PER_M2_C
                )
        }
    }

    /**
     * The open sea's mixed layer's depth under a surface taking in [takenInW] watts per square meter,
     * in whole slices: Kraus and Turner's depth ([KRAUS_TURNER_DEPTH_TIMES_FLUX]) while the surface
     * heats the water, at least one slice, and [MIXED_LAYER_DEPTH_M] where that is deeper or the
     * surface cools it, when convection mixes the layer down to the depth the seasonal cycle stirs.
     */
    private fun mixedLayerSlicesUnder(takenInW: Double): Int {
        if (takenInW <= KRAUS_TURNER_DEPTH_TIMES_FLUX / MIXED_LAYER_DEPTH_M) return MIXED_LAYER_SLICES
        val depthM = KRAUS_TURNER_DEPTH_TIMES_FLUX / takenInW
        return kotlin.math.round(depthM / MIXED_LAYER_SLICE_M).toInt().coerceIn(1, MIXED_LAYER_SLICES)
    }

    /**
     * Moves [band]'s mixed layer, at [layerC], to [targetSlices] and returns its temperature after:
     * shoaling leaves the slices it gives up at the layer's temperature, and deepening mixes in the
     * slices it takes back at the temperatures they were left at. The heat of the water down to
     * [MIXED_LAYER_DEPTH_M] is the same before and after, so the slab's year still closes.
     */
    private fun moveMixedLayerBase(geometry: Geometry, band: Int, targetSlices: Int, layerC: Double): Double {
        val slices = geometry.mixedSlices[band]
        val base = band * MIXED_LAYER_SLICES
        geometry.mixedSlices[band] = targetSlices
        if (targetSlices < slices) {
            for (slice in targetSlices until slices) geometry.beneathC[base + slice] = layerC
            return layerC
        }
        if (targetSlices == slices) return layerC
        var heat = layerC * slices
        for (slice in slices until targetSlices) heat += geometry.beneathC[base + slice]
        return heat / targetSlices
    }

    /**
     * Solves `(diagonalBase - transportWeight / capacity * L) T = rightHandSide` for the band
     * temperatures, where `L` is the meridional diffusion operator, by the Thomas algorithm.
     *
     * Two callers with two meanings. The annual-mean equilibrium passes `diagonalBase = B` and
     * `transportWeight = 1`, which is the steady-state budget. A time step passes
     * `diagonalBase = 1` and `transportWeight = dt`, which is backward Euler on the transport
     * alone — unconditionally stable, so the step length is set by how finely the year needs
     * resolving rather than by how narrow a band is.
     */
    private fun solveDiffusion(
        geometry: Geometry,
        diagonalBase: Double,
        transportWeight: Double,
        /** The band's heat capacity the transport is divided by, or null for the steady state. */
        perBandCapacity: DoubleArray?,
        result: DoubleArray
    ) {
        val width = geometry.bandWidthRadians
        for (band in 0 until BANDS) {
            val capacity = perBandCapacity?.get(band) ?: 1.0
            val scale = transportWeight / capacity / (geometry.cosCentre[band] * width * width)
            geometry.subDiagonal[band] =
                -scale * geometry.transportAtEdge[band] * geometry.cosEdge[band]
            geometry.superDiagonal[band] =
                -scale * geometry.transportAtEdge[band + 1] * geometry.cosEdge[band + 1]
            geometry.diagonal[band] =
                diagonalBase - geometry.subDiagonal[band] - geometry.superDiagonal[band]
        }
        // Thomas: one forward sweep eliminating the sub-diagonal, one back-substitution. The
        // right-hand side and the result may be the same array, which is why every read of it
        // happens before the write to the same index.
        var pivot = geometry.diagonal[0]
        result[0] = geometry.rightHandSide[0] / pivot
        for (band in 1 until BANDS) {
            geometry.eliminatedSuper[band] = geometry.superDiagonal[band - 1] / pivot
            pivot = geometry.diagonal[band] - geometry.subDiagonal[band] * geometry.eliminatedSuper[band]
            result[band] =
                (geometry.rightHandSide[band] - geometry.subDiagonal[band] * result[band - 1]) / pivot
        }
        for (band in BANDS - 2 downTo 0) {
            result[band] -= geometry.eliminatedSuper[band + 1] * result[band + 1]
        }
    }

    /** The area-weighted mean of an annual profile over the whole planet, in degrees Celsius. */
    private fun globalMean(
        geometry: Geometry,
        landFraction: FloatArray,
        landC: DoubleArray,
        seaC: DoubleArray
    ): Double {
        var weighted = 0.0
        var weight = 0.0
        for (band in 0 until BANDS) {
            val land = landFraction[band].toDouble()
            weighted += geometry.cosCentre[band] * (land * landC[band] + (1.0 - land) * seaC[band])
            weight += geometry.cosCentre[band]
        }
        return weighted / weight
    }

    /**
     * Turns one surface's recorded year into a [ZonalColumn]: the annual mean, the warmest and
     * coldest month and the warmest half-year, and the calendar's July, January and half-years.
     *
     * The extremes are a sliding window round the year, so a southern band finds the southern
     * summer without being told which hemisphere it is in and a maritime column finds its own
     * later one: the sea's warmest month runs a month or two behind the land's beside it, and that
     * lag is the heat capacity's doing rather than anything written down here. The calendar
     * windows are fixed steps ([APRIL_FIRST_STEP]), the same for every band. The January half is
     * the July half's complement, so those two average exactly to the annual mean; the months do
     * not, and nothing treats them as though they did.
     */
    internal fun splitIntoSeasons(year: DoubleArray): ZonalColumn {
        val annual = FloatArray(BANDS)
        val monthWindows = FloatArray(STEPS_PER_YEAR * BANDS)
        val warmestMonth = FloatArray(BANDS)
        val coldestMonth = FloatArray(BANDS)
        val july = FloatArray(BANDS)
        val january = FloatArray(BANDS)
        val julyHalf = FloatArray(BANDS)
        val januaryHalf = FloatArray(BANDS)
        val warmestHalf = FloatArray(BANDS)
        for (band in 0 until BANDS) {
            var yearTotal = 0.0
            for (step in 0 until STEPS_PER_YEAR) yearTotal += year[step * BANDS + band]
            annual[band] = (yearTotal / STEPS_PER_YEAR).toFloat()

            var monthTotal = 0.0
            for (step in 0 until MONTH_STEPS) monthTotal += year[step * BANDS + band]
            var warmestMonthTotal = monthTotal
            var coldestMonthTotal = monthTotal
            monthWindows[band] = (monthTotal / MONTH_STEPS).toFloat()
            var halfTotal = 0.0
            for (step in 0 until HALF_YEAR_STEPS) halfTotal += year[step * BANDS + band]
            var warmestHalfTotal = halfTotal
            for (start in 1 until STEPS_PER_YEAR) {
                monthTotal += year[((start + MONTH_STEPS - 1) % STEPS_PER_YEAR) * BANDS + band] -
                    year[(start - 1) * BANDS + band]
                monthWindows[start * BANDS + band] = (monthTotal / MONTH_STEPS).toFloat()
                if (monthTotal > warmestMonthTotal) warmestMonthTotal = monthTotal
                if (monthTotal < coldestMonthTotal) coldestMonthTotal = monthTotal
                halfTotal += year[((start + HALF_YEAR_STEPS - 1) % STEPS_PER_YEAR) * BANDS + band] -
                    year[(start - 1) * BANDS + band]
                if (halfTotal > warmestHalfTotal) warmestHalfTotal = halfTotal
            }
            warmestHalf[band] = (warmestHalfTotal / HALF_YEAR_STEPS).toFloat()
            warmestMonth[band] = (warmestMonthTotal / MONTH_STEPS).toFloat()
            coldestMonth[band] = (coldestMonthTotal / MONTH_STEPS).toFloat()

            july[band] = (windowTotal(year, band, JULY_FIRST_STEP, MONTH_STEPS) / MONTH_STEPS).toFloat()
            january[band] =
                (windowTotal(year, band, JANUARY_FIRST_STEP, MONTH_STEPS) / MONTH_STEPS).toFloat()
            val julyHalfTotal = windowTotal(year, band, APRIL_FIRST_STEP, HALF_YEAR_STEPS)
            julyHalf[band] = (julyHalfTotal / HALF_YEAR_STEPS).toFloat()
            januaryHalf[band] = ((yearTotal - julyHalfTotal) / HALF_YEAR_STEPS).toFloat()
        }
        return ZonalColumn(annual, warmestMonth, coldestMonth, july, january, julyHalf, januaryHalf, warmestHalf, monthWindows)
    }

    /** The sum of one band's recorded [year] over [steps] steps from [firstStep], round the year. */
    private fun windowTotal(year: DoubleArray, band: Int, firstStep: Int, steps: Int): Double {
        var total = 0.0
        for (offset in 0 until steps) {
            total += year[((firstStep + offset) % STEPS_PER_YEAR) * BANDS + band]
        }
        return total
    }
}
