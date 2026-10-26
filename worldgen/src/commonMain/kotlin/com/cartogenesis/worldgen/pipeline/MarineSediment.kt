package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.model.IsostasyConfig
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Sediment on the sea floor: how thick the pelagic cover is on ocean floor of a given age and
 * latitude, how dense a column of sediment is once it has compacted under its own weight, and how
 * far it lifts the sea floor once the mantle has taken its weight.
 *
 * The ocean's water is held by its floor, and Earth's floor is not bare basement: Straume and
 * others (*GlobSed: updated total sediment thickness in the world's oceans*, G3 20, 2019, table 3)
 * count 3.37e8 km³ of sediment under the oceans, 404 m on the mean over the floor more than 200 km
 * from a continent and 3,044 m on the continental margins. Each metre of it stands in for
 * a metre of water less the mantle it pushes down, so a basement-only floor holds the sea
 * a tenth deeper than Earth's (docs/DESIGN_LEDGER.md, TH1-3).
 */
internal object MarineSediment {

    /**
     * Where a column of sediment lies, which decides how it compacts: LaRowe and others' three
     * domains (*Temperature and volume of global marine sediments*, Geology 45, 2017, table 1, after
     * Hantschel and Kauerauf 2009). A shelf's sand and silt start at 0.45 porosity and lose it over
     * 2 km; a margin's sand, silt and shale at 0.74 over 590 m; the abyss's shales and biogenic
     * oozes at 0.70 over 1,180 m. Porosity falls as `porosity0 exp(-depth / compactionLengthMetres)`
     * (Athy 1930).
     */
    enum class Domain(val surfacePorosity: Double, val compactionLengthMetres: Double) {
        SHELF(0.45, 1.0 / 0.5e-3),
        MARGIN(0.74, 1.0 / 1.7e-3),
        ABYSS(0.70, 1.0 / 0.85e-3)
    }

    /**
     * The pelagic sediment on normal ocean floor [ageMyr] million years old at [latitudeDegrees],
     * in metres: Straume and others' equation 2a, `sqrt(t) (52 - 2.46 |lat| + 0.045 lat²)`, their
     * least-squares fit over the world's floor younger than 82 Myr, within 72 degrees of the
     * equator and more than 200 km from a continent. It thickens with age, toward the equator,
     * where the plankton's carbonate and silica rain down, and toward the poles, where the ice
     * and the bottom currents bring it; and it is thinnest near thirty degrees, under the
     * subtropical gyres.
     *
     * Read beyond the ages and latitudes it was fitted over as it stands, which the authors offer it
     * for: "a good approximation for estimating sediment thickness in oceanic basins through time".
     */
    fun pelagicThicknessMetres(ageMyr: Float, latitudeDegrees: Double): Double {
        if (ageMyr <= 0f) return 0.0
        val latitude = abs(latitudeDegrees)
        val perRootMyr = PELAGIC_EQUATOR_METRES_PER_ROOT_MYR +
            PELAGIC_METRES_PER_ROOT_MYR_PER_DEGREE * latitude +
            PELAGIC_METRES_PER_ROOT_MYR_PER_SQUARE_DEGREE * latitude * latitude
        return sqrt(ageMyr.toDouble()) * perRootMyr
    }

    /**
     * The mean porosity of a column [thicknessMetres] thick laid in [domain]: Athy's exponential
     * averaged down the column, `porosity0 L (1 - exp(-h / L)) / h`, and the surface porosity
     * itself for a column too thin to have compacted.
     */
    fun meanPorosity(thicknessMetres: Double, domain: Domain): Double {
        if (thicknessMetres <= 0.0) return domain.surfacePorosity
        val length = domain.compactionLengthMetres
        val ratio = thicknessMetres / length
        // Below a thousandth of the length the series' first term is the whole answer, and the
        // subtraction it replaces would lose its digits.
        val averaged = if (ratio < 1e-3) 1.0 - ratio / 2.0 else (1.0 - exp(-ratio)) / ratio
        return domain.surfacePorosity * averaged
    }

    /** The bulk density of that column, kg/m³: its grains at [GRAIN_DENSITY], its pores full of sea water. */
    fun meanBulkDensity(thicknessMetres: Double, domain: Domain, isostasy: IsostasyConfig): Double {
        val porosity = meanPorosity(thicknessMetres, domain)
        return (1.0 - porosity) * GRAIN_DENSITY + porosity * isostasy.seaWaterDensity
    }

    /**
     * How far [thicknessMetres] of sediment laid under water lifts the sea floor once the mantle
     * has taken its weight, in metres: Airy's balance of a column whose water was replaced by
     * sediment, `h (rho_mantle - rho_sediment) / (rho_mantle - rho_water)`. Between a third and
     * seven tenths of the column, as it is thick and compacted or thin and wet.
     */
    fun surfaceRiseMetres(thicknessMetres: Double, domain: Domain, isostasy: IsostasyConfig): Double {
        if (thicknessMetres <= 0.0) return 0.0
        val mantle = isostasy.mantleDensity.toDouble()
        return thicknessMetres * (mantle - meanBulkDensity(thicknessMetres, domain, isostasy)) /
            (mantle - isostasy.seaWaterDensity)
    }

    /**
     * The column of sediment that lifts the sea floor by [riseMetres] in [domain], metres: the
     * inverse of [surfaceRiseMetres], found by bisection since the rise grows with the column
     * however it compacts (a denser column lifts less per metre, but never less than nothing).
     */
    fun thicknessForRiseMetres(riseMetres: Double, domain: Domain, isostasy: IsostasyConfig): Double {
        if (riseMetres <= 0.0) return 0.0
        val mantle = isostasy.mantleDensity.toDouble()
        // Sediment is denser than water, so the column is thicker than the rise it makes, and no
        // thicker than the rise over the factor of grains alone with no pore at all.
        var low = riseMetres
        var high = riseMetres * (mantle - isostasy.seaWaterDensity) / (mantle - GRAIN_DENSITY)
        repeat(INVERSE_BISECTIONS) {
            val middle = (low + high) / 2.0
            if (surfaceRiseMetres(middle, domain, isostasy) < riseMetres) low = middle else high = middle
        }
        return (low + high) / 2.0
    }

    /** The share of a column [thicknessMetres] thick in [domain] that is grain rather than pore: what the books count. */
    fun grainShare(thicknessMetres: Double, domain: Domain): Double = 1.0 - meanPorosity(thicknessMetres, domain)

    /**
     * The density of the sediment's grains, kg/m³: 2,620 to 2,630 measured on the clays, chalks
     * and marls of ODP Site 1149 in the western Pacific (Leg 185 Initial Reports, chapter 4,
     * physical properties), the deep sea's own sediment.
     */
    const val GRAIN_DENSITY = 2_630.0

    /** Straume and others' equation 2a: metres per root of a million years at the equator, and its slope and curvature in latitude, per degree and per square degree. */
    private const val PELAGIC_EQUATOR_METRES_PER_ROOT_MYR = 52.0
    private const val PELAGIC_METRES_PER_ROOT_MYR_PER_DEGREE = -2.46
    private const val PELAGIC_METRES_PER_ROOT_MYR_PER_SQUARE_DEGREE = 0.045

    /** Halvings of [thicknessForRiseMetres]'s bracket: its span is under three and a half times the answer, so forty take it below a part in a hundred billion. */
    private const val INVERSE_BISECTIONS = 40
}
