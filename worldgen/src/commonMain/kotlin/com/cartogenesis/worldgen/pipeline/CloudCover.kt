package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.model.FloatField
import kotlin.math.exp

/**
 * How much of the sky over each cell is covered by cloud, as a fraction of it, in one season.
 *
 * ### What Earth measures, and what this is held to
 *
 * The yardstick is ISCCP, the International Satellite Cloud Climatology Project, as summarised by
 * Rossow and Schiffer (*Advances in understanding clouds from ISCCP*, Bull. Amer. Meteor. Soc. 80,
 * 1999): the global mean total cloud amount is about **0.67** — about 0.70 over ocean and 0.58 over
 * land — the zonal mean peaks near **0.75** over the intertropical convergence zone and again near
 * **0.75** under the storm tracks at 60 degrees, and it falls to about **0.50** in the subtropical
 * highs, where the great deserts sit under the clearest skies on the planet at about **0.30**.
 * Those figures are the whole of the calibration; every constant below is one of them, and
 * `CloudCoverTest` measures the zonal profile against them on four seeds.
 *
 * Cloud amount is a *narrow* field — Earth's zonal mean never leaves the span between 0.5 and 0.8 —
 * which is worth saying because it is the opposite of what a photograph of clouds suggests. What
 * makes a satellite picture read as scattered cloud rather than as a wash is the texture at the
 * scale of a single cloud, not swings in the zonal mean; that texture is the drawing's business
 * (`com.cartogenesis.cartography.CloudMasses`), not this field's.
 *
 * ### Three things the march knows, and what each is worth
 *
 *  - **[skyBelt]**, the circulation belt the row sits in. This carries the zonal profile, because
 *    the zonal profile *is* the circulation: air rising at the convergence and under the storm
 *    track makes cloud, and air descending in the subtropical high burns it off.
 *  - **The surface's supply.** Over water it is unlimited — the air immediately above a sea is
 *    close to its own saturation, which is why every ocean on Earth is cloudy — so what is left to
 *    say is how full the marching air mass's bucket is against [saturationFraction], and over a
 *    warm sea that is nearly all of it. Over land the supply is what the ground gives back, and the
 *    march's own measure of that is the rain: see [surfaceSupply].
 *  - **[stratusCover]**, the marine deck over cold water. Cold sea under warmer air makes a capping
 *    inversion and a persistent sheet of stratocumulus, which is why the Peruvian and Namibian
 *    coasts are among the cloudiest places on the ocean while the deserts a few tens of kilometres
 *    inland are among the clearest. `TODO.md` has been asking for this inversion since H4 gave the
 *    ocean stage a temperature anomaly to hang it on.
 *
 * The first two make one deck, because they are the same deck: [deckCover] spends the surface's
 * supply between the clearest sky anywhere and the full cover the belt allows. The stratus is a
 * separate layer and is overlapped with it by the random-overlap rule radiation schemes use for
 * independent cloud layers (Geleyn and Hollingsworth, *An economical analytical approximation for
 * the interaction of short wave radiation with clouds*, Beitr. Phys. Atmos. 52, 1979): the sky is
 * clear only where both are, so `total = 1 - (1 - a)(1 - b)`.
 *
 * ### What was tried and does not work
 *
 * Modulating the whole field by the bucket's fill as a relative humidity — the obvious reading of
 * "the moisture the air carries against what it can hold" — was the first version and measured
 * backwards. The march refills its bucket by evaporation and by evapotranspiration, and both are
 * suppressed by the belt, so a subtropical desert's air arrives off the ocean nearly full and stays
 * that way: the bucket's fill by band came out 0.72 over the convergence and 0.83 over the
 * subtropical high, the wrong way round, and the resulting zonal profile sat inside four hundredths
 * of flat. A desert in this model is dry because it does not *rain*, not because its air is empty,
 * and the rain is therefore what the land's term reads.
 */
object CloudCover {

    /**
     * The two ends [skyBelt] maps the circulation belt onto: ISCCP's zonal-mean cloud amount **over
     * water** in the subtropical high, and under the intertropical convergence zone.
     *
     * Over water and not over the map as a whole, and that distinction is worth its own paragraph,
     * because getting it wrong was the second thing this field got wrong. ISCCP's all-surface zonal
     * profile runs from about 0.50 in the subtropical highs to about 0.75 at the convergence, but
     * those are a *mixture* of a cloudy ocean and a much clearer land — 0.70 against 0.58 either
     * side of the 0.67 global mean. The belt term is the whole of what an ocean cell gets, since
     * ocean air is at saturation and the belt is then the only thing left that varies; hand the
     * ocean the all-surface figures, reduce the land below them, and every zonal mean lands below
     * ISCCP by the width of the ocean-land gap. So these are the ocean profile's own two ends, and
     * the all-surface profile is what falls out once the land is mixed back in.
     */
    const val SUBTROPICAL_COVER = 0.62f
    const val CONVERGENCE_COVER = 0.80f

    /**
     * The clearest sky ISCCP measures anywhere: the great subtropical deserts, at about 0.30.
     *
     * The floor [deckCover] starts from. A rainless desert is not a cloudless one — the Sahara's
     * annual mean cloud amount is roughly three tenths, not zero — and a model that drew it at zero
     * would be as wrong in one direction as the green Sahara F13 removed was in the other.
     */
    const val CLEAREST_COVER = 0.30f

    /** ISCCP's global mean, for the guard to measure the whole field against. */
    const val GLOBAL_MEAN_COVER = 0.67f

    /**
     * The aridity index at which the land's supply is `1 - 1/e` of the way from the clearest sky to
     * the full cover its belt allows: De Martonne's own sub-humid limit, 20.
     *
     * The index is `annual millimetres / (mean °C + 10)` — the same one `ClimateTint` reads to
     * decide how bare the ground is drawn, restated here rather than shared because the cartography
     * module depends on this one and not the other way round. Rainfall alone will not do: four
     * hundred millimetres is a steppe at 15 C and a wet subarctic forest at -5, because what
     * matters to the sky is the rain against the evaporative demand, and De Martonne's denominator
     * is the oldest and simplest statement of that demand. Measured, the difference is the whole of
     * the storm-track band: on plain millimetres the 60-70 degree band came out 0.14 below ISCCP,
     * because high-latitude land is cloudy on rainfall a subtropical desert would also record.
     *
     * The saturating exponential is the shape, because a sky cannot be more than covered and
     * doubling the rain over a rainforest does not double anything.
     */
    const val ARIDITY_SCALE = 20f

    /** The ten in De Martonne's `P / (T + 10)`, in degrees Celsius. His own. */
    private const val DE_MARTONNE_OFFSET_C = 10f

    /** The smallest denominator the index is evaluated at, so -10 C does not divide by zero. */
    private const val COLDEST_DENOMINATOR = 1f

    /**
     * How much of the sky a marine stratus deck takes at its fullest.
     *
     * Klein and Hartmann (*The seasonal cycle of low stratiform clouds*, J. Climate 6, 1993) measure
     * the great subtropical stratus regions at 0.45 to 0.70 seasonal-mean low-cloud amount, the
     * Peruvian deck being the deepest. The top of that range is what a fully developed inversion
     * gives, so that is what this term reaches at [STRATUS_FULL_ANOMALY_C].
     */
    const val STRATUS_COVER = 0.70f

    /**
     * How cold the water has to be, against its own latitude, for the inversion to be fully made.
     *
     * The same paper's stratus regions sit over water 4 to 6 degrees below the zonal mean for their
     * latitude; five is the middle of that, and it is the same quantity `OceanResult.anomaly`
     * already holds — a departure in degrees Celsius from the latitude's own mean, which is exactly
     * what H4 built it to be.
     */
    const val STRATUS_FULL_ANOMALY_C = 5f

    /**
     * How much water air at [airTemperatureC] can hold before it condenses, as a fraction of a full
     * bucket on the march's own 0..1 scale.
     *
     * The same physical curve as [ClimateStage.moistureCapacity] and deliberately not the same
     * function. The march's cap is a straight line with a floor at a fifteenth of the bucket, and
     * the floor is there because the march is running a *reservoir*: an air mass whose capacity fell
     * to a thousandth would carry no water across a polar sea at all and the model would stop moving
     * moisture. A sky asks the opposite question — polar air holds almost nothing and is at its own
     * saturation nearly all the time — so the curve here is the real one, and follows it down.
     *
     * The Magnus form of the saturation vapour pressure over water, `es = 6.112 exp(17.67 T /
     * (T + 243.5))` hPa (Bolton, *The computation of equivalent potential temperature*, Mon. Wea.
     * Rev. 108, 1980), as a ratio to its value at [ClimateStage.SATURATED_ABOVE_C] — which is where
     * the march's own cap reaches a full bucket, so the two agree at the warm end by construction
     * and the constant is the march's rather than a new one. The 6.112 cancels in the ratio.
     *
     * Capped at 1 because the bucket is: above 20 C the march has no more room to give, and letting
     * the denominator climb past 1 would report the warmest, wettest air on the map as the furthest
     * from saturation.
     */
    fun saturationFraction(airTemperatureC: Float): Float =
        (magnus(airTemperatureC) / magnus(ClimateStage.SATURATED_ABOVE_C))
            .coerceIn(SATURATION_FLOOR, 1f)

    private fun magnus(airTemperatureC: Float): Float {
        // Bolton's denominator vanishes at -243.5 C, well below anything a world produces; the
        // guard is here so a nonsensical setting returns a tiny capacity rather than a NaN.
        val denominator = airTemperatureC + MAGNUS_OFFSET_C
        if (denominator <= 1f) return 0f
        return exp((MAGNUS_SLOPE * airTemperatureC / denominator).toDouble()).toFloat()
    }

    private const val MAGNUS_SLOPE = 17.67f
    private const val MAGNUS_OFFSET_C = 243.5f

    /**
     * The smallest saturation fraction a bucket's fill is measured against: a thousandth of a full
     * bucket, which the Magnus curve reaches at about -60 C. Below that the division is meaningless
     * rather than merely small, and the answer is "saturated" either way.
     */
    private const val SATURATION_FLOOR = 0.001f

    /**
     * The full cover this row's circulation belt allows, between ISCCP's two oceanic extremes.
     *
     * [band] is the belt factor for the row and [driest] and [wettest] the smallest and largest the
     * season's own rows produced, so the mapping is between the belt's realised extremes and
     * ISCCP's, with nothing chosen in between.
     *
     * The belt read here is [ClimateStage.latitudeBandAt] with its polar term set to zero, and that
     * is the one place the sky's circulation and the rain's differ. The polar cell descends and
     * dries, which is why the Antarctic plateau is a desert, and the rain's belt is right to
     * suppress rainfall there — but descending air that is already at its own saturation clears
     * nothing, and the Arctic is among the cloudiest places on Earth rather than among the clearest.
     * Left in, the polar term put the 60-70 degree band 0.16 below ISCCP; taken out, it lands within
     * the envelope.
     */
    fun skyBelt(band: Float, driest: Float, wettest: Float): Float {
        val span = wettest - driest
        // A configuration flat enough to have no belts at all leaves every row at the midpoint
        // rather than dividing by nothing.
        val alongTheBelts = if (span <= 0f) 0.5f else ((band - driest) / span).coerceIn(0f, 1f)
        return SUBTROPICAL_COVER + (CONVERGENCE_COVER - SUBTROPICAL_COVER) * alongTheBelts
    }

    /**
     * How freely the surface under the cell supplies the air above it with water, 0 to 1.
     *
     * Over water, unlimited in principle, so what is left to ask is how full the air arriving over
     * it already is: the march's bucket against [saturationFraction]. Over a warm sea that is close
     * to 1, which is the answer a sea should give.
     *
     * Over land, the rain against the evaporative demand — De Martonne's aridity index, saturating
     * at [ARIDITY_SCALE]. A desert's air is not empty in this model (see the class comment) so the
     * bucket cannot say which ground is dry; the rain can, and rainfall is in any case the surface
     * property that decides whether there is standing water and growing cover to evaporate from.
     */
    fun surfaceSupply(
        land: Boolean,
        airMoisture: Float,
        airTemperatureC: Float,
        annualEquivalentMm: Float
    ): Float = if (land) {
        val demand = (airTemperatureC + DE_MARTONNE_OFFSET_C).coerceAtLeast(COLDEST_DENOMINATOR)
        val index = annualEquivalentMm.coerceAtLeast(0f) / demand
        1f - exp(-(index / ARIDITY_SCALE).toDouble()).toFloat()
    } else {
        (airMoisture / saturationFraction(airTemperatureC)).coerceIn(0f, 1f)
    }

    /**
     * The deck: the surface's supply spent between the clearest sky anywhere and the full cover this
     * belt allows.
     *
     * Coerced upward at [CLEAREST_COVER] rather than interpolated blindly, because a belt can be
     * drier than a desert's sky — the subtropical high's own cover is 0.62 and nothing stops a
     * setting pushing it lower — and a cell should not be drawn clearer than the clearest place on
     * Earth for being both.
     */
    fun deckCover(belt: Float, supply: Float): Float =
        (CLEAREST_COVER + (belt - CLEAREST_COVER) * supply.coerceIn(0f, 1f))
            .coerceIn(0f, 1f)

    /**
     * The marine deck over cold water, from the current anomaly in degrees Celsius.
     *
     * Only where the water is colder than its latitude: warm water under cool air is unstable and
     * makes towering convection, not a sheet, and that case is already the rain's.
     */
    fun stratusCover(currentAnomalyC: Float): Float {
        if (currentAnomalyC >= 0f) return 0f
        return STRATUS_COVER * (-currentAnomalyC / STRATUS_FULL_ANOMALY_C).coerceAtMost(1f)
    }

    /** Two layers overlapped: the sky is clear only where both are. */
    fun total(deck: Float, stratus: Float): Float =
        1f - (1f - deck.coerceIn(0f, 1f)) * (1f - stratus.coerceIn(0f, 1f))

    /**
     * The whole field for one season.
     *
     * [airMoisture] is the march's own bucket at each cell — the moisture the air was carrying as it
     * arrived, before this cell rained. [rainMm] is the season's rainfall in the annual-equivalent
     * millimetres the rest of the stage speaks in, and [skyBandOfRow] the belt factor per row read
     * for the sky, both as [ClimateStage] computed them.
     */
    fun field(
        isLand: BooleanArray,
        airMoisture: FloatField,
        temperature: FloatField,
        rainMm: FloatField,
        currentAnomaly: FloatField?,
        skyBandOfRow: FloatArray
    ): FloatField {
        val width = airMoisture.width
        val height = airMoisture.height
        val cover = FloatField(width, height)
        var driest = Float.MAX_VALUE
        var wettest = -Float.MAX_VALUE
        for (band in skyBandOfRow) {
            if (band < driest) driest = band
            if (band > wettest) wettest = band
        }
        parallelChunks(0, height) { firstRow, lastRow ->
            for (y in firstRow until lastRow) {
                val belt = skyBelt(skyBandOfRow[y], driest, wettest)
                for (x in 0 until width) {
                    val i = y * width + x
                    val land = isLand[i]
                    val supply = surfaceSupply(
                        land, airMoisture.data[i], temperature.data[i], rainMm.data[i]
                    )
                    val stratus = if (!land && currentAnomaly != null) {
                        stratusCover(currentAnomaly.data[i])
                    } else {
                        0f
                    }
                    cover.data[i] = total(deckCover(belt, supply), stratus)
                }
            }
        }
        return cover
    }
}
