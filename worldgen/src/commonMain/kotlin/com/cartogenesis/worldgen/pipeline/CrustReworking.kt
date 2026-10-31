package com.cartogenesis.worldgen.pipeline

import kotlin.math.exp

/**
 * The crust's age record as a mixture: how much of it the history's thickening and thinning have
 * reworked and when, beside the protolith's own age (docs/DESIGN_LEDGER.md, CA1).
 *
 * A collisional belt does not give its crust one new age. The protolith's formation survives in its
 * zircons, and the overprint resets the lower-temperature clocks by degrees, so the crust across a
 * belt is a mixture of the protolith's age and the orogeny's, graded over tens to a hundred-odd
 * kilometers. This is the mixture's bookkeeping and not a model of the resetting: each step's
 * tectonic change of thickness `|dE|`, thickening or thinning, replaces the share
 * `1 - exp(-|dE| / E_c)` of the record with the present,
 *
 *     r <- 1 - (1 - r) exp(-|dE| / E_c),   M <- M exp(-|dE| / E_c) + (1 - exp(-|dE| / E_c)) t,
 *
 * `r` the reworked share, `M` its moment (the share times the reworked part's mean age, Myr ago,
 * so a share of nothing carries a moment of nothing and never an age) and `t` when the step ended.
 * The protolith's moment is `(1 - r)` times its age, and the apparent age, the mean of the whole
 * record, is the sum of the two moments. `r` is `1 - exp(-L / E_c)` of the lifetime change `L`, so
 * no step in the share comes without a step in the thickening.
 *
 * A reader whose use of an age is linear reads the apparent age; one that reads an age through a
 * response that is not, a threshold or a decay, reads each part by it and adds them weighted by
 * their shares ([blend]), which on a craton and on a belt wholly reworked is what it read before.
 */
object CrustReworking {

    /**
     * `E_c`, km: an assumed scale, the burial that carries a surface to biotite's closure on
     * Earth's continental geotherm. Dodson's (*Closure temperature in cooling geochronological and
     * petrological systems*, Contrib. Mineral. Petrol. 40, 1973, abstract) closure gives the depth,
     * not the law: 280 to 300 C for Rb-Sr in Alpine biotites of half a millimeter, so
     * [BIOTITE_CLOSURE_C]. The geotherm is Lachenbruch's with heat production falling with depth,
     * `T(z) = T0 + q_m z / K + A0 b^2 (1 - exp(-z / b)) / K`, `q_m = q0 - A0 b`, as Blackwell (*The
     * thermal structure of the continental crust*, AGU Geophysical Monograph 14, 1971, equation 4,
     * read) writes it: the surface flow Pollack, Hurter and Johnson's (1993) continental mean,
     * [IceSheet.GEOTHERMAL_FLUX_W_PER_M2]; Blackwell's conductivity and surface heat production;
     * the surface at Earth's mean, [EnergyBalance.EARTH_MEAN_SURFACE_C]. The depth where `T` reaches
     * the closure, found by halving, is 13.7 km: inside the 12 to 15 the design took from the same
     * papers, and near the 14 km that Blackwell's own temperatures (his Table 2, from a surface at
     * nothing) give for 290 C halfway between his eastern United States, 50 mW/m², and his Basin and
     * Range, 80, as Pollack's 65 is. Nothing about a world sets it.
     */
    val REWORKING_BURIAL_KM: Double = closureDepthKm()

    /**
     * Below this share a part of the record is too small to read through a response: its term is
     * left out of [blend], since its age, a moment over a share near nothing, is a ratio of two
     * roundings.
     */
    const val SMALLEST_READ_SHARE = 1e-3f

    /** The share of a record that a tectonic change of [changeKm], either way, leaves as it was. */
    fun shareKept(changeKm: Double): Double = exp(-kotlin.math.abs(changeKm) / REWORKING_BURIAL_KM)

    /**
     * A reading of a mixed record through [response], a function of an age in Myr: the protolith's
     * part read at its own age, `(apparent - moment) / (1 - share)`, and the reworked part at its,
     * `moment / share`, each weighted by its share and left out under [SMALLEST_READ_SHARE].
     * [share] is the reworked share, [momentMyr] its moment and [apparentMyr] the apparent age, as
     * `PlateResult` carries them.
     */
    inline fun blend(share: Float, momentMyr: Float, apparentMyr: Float, response: (ageMyr: Float) -> Float): Float {
        val reworked = share.coerceIn(0f, 1f)
        val protolith = 1f - reworked
        var reading = 0f
        if (protolith >= SMALLEST_READ_SHARE) reading += protolith * response((apparentMyr - momentMyr) / protolith)
        if (reworked >= SMALLEST_READ_SHARE) reading += reworked * response(momentMyr / reworked)
        return reading
    }

    /**
     * Biotite's Rb-Sr closure, C: the middle of the 280 to 300 Dodson calculates for Alpine biotites
     * of half a millimeter from their measured diffusion.
     */
    private const val BIOTITE_CLOSURE_C = 290.0

    /**
     * The upper crust's conductivity, W/(m K): Blackwell's 6.5 thousandths of a calorie per
     * centimeter, second and degree, Roy and others' (1968) mean of about 100 plutonic sites, 7.0,
     * lowered for its fall with temperature.
     */
    private const val UPPER_CRUST_CONDUCTIVITY_W_PER_M_K = 6.5e-3 * 418.4

    /**
     * The heat the surface's rock makes, W/m³, and the depth over which it falls by e, m:
     * Blackwell's 5.3 heat generation units (10^-13 cal/cm³ s each) and 10 km, his layer's depth
     * for the Sierra Nevada and the Basin and Range.
     */
    private const val SURFACE_HEAT_PRODUCTION_W_PER_M3 = 5.3e-13 * 4.184e6
    private const val HEAT_PRODUCTION_DEPTH_M = 10_000.0

    /** How deep the halving looks for the closure, m, and how many times it halves: to a millimeter. */
    private const val DEEPEST_CLOSURE_M = 100_000.0
    private const val HALVINGS = 60

    private fun closureDepthKm(): Double {
        val conductivity = UPPER_CRUST_CONDUCTIVITY_W_PER_M_K
        val production = SURFACE_HEAT_PRODUCTION_W_PER_M3
        val depthScale = HEAT_PRODUCTION_DEPTH_M
        val reducedFlow = IceSheet.GEOTHERMAL_FLUX_W_PER_M2 - production * depthScale
        fun temperatureC(depthM: Double): Double =
            EnergyBalance.EARTH_MEAN_SURFACE_C + reducedFlow * depthM / conductivity +
                production * depthScale * depthScale * (1.0 - exp(-depthM / depthScale)) / conductivity
        var shallow = 0.0
        var deep = DEEPEST_CLOSURE_M
        repeat(HALVINGS) {
            val middle = 0.5 * (shallow + deep)
            if (temperatureC(middle) < BIOTITE_CLOSURE_C) shallow = middle else deep = middle
        }
        return 0.5 * (shallow + deep) / 1_000.0
    }
}
