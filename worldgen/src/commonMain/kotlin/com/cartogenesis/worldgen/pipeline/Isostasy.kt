package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.Fft2D
import com.cartogenesis.worldgen.model.IsostasyConfig
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The crust floating on the mantle, and the crust bending under what is put on it.
 *
 * Two readings of one equation, and the pipeline needs both. [Columns] is the local reading —
 * Airy's — which asks what altitude a column of crust of a given thickness and density floats at,
 * and answers the question the generator could not previously ask at all: where is sea level? It
 * is what gives [PlateStage]'s height field an absolute vertical scale, and with it Earth's two
 * hypsometric modes, which are an isostatic fact about two crusts and not a percentile.
 *
 * [Flexure] is the regional reading: a plate with strength does not sink only where the load
 * stands, it bends around it. Every consequence of that is a landform the generator lacked. A
 * mountain belt carries a moat in front of it, which is a foreland basin; a range that erodes
 * unloads and rebounds, so its peaks rise as its mass falls; a delta subsides under its own
 * sediment; and an ice sheet holds its bed down until it melts, after which the bed comes back up
 * for ten thousand years.
 *
 * See `REALISM_AUDIT.md` 1.2 and docs/DESIGN_LEDGER.md, S2. The equation and both derivations are
 * Turcotte & Schubert, *Geodynamics*, chapters 2 and 3.
 */
internal object Isostasy {

    /**
     * Airy isostasy: what altitude a crustal column floats at, in metres above the waterline.
     *
     * Every column is weighed down to a compensation depth below the deepest root, and the columns
     * that balance are the ones carrying the same mass. Write `N` for a column's mass above that
     * depth less the mass of the mantle it displaces, and the altitude falls straight out:
     *
     *     N = datum + thickness * (mantleDensity - crustDensity) + mantleDensity * buoyancy
     *     altitude = N / mantleDensity                    where the column stands in air
     *     altitude = N / (mantleDensity - waterDensity)   where it stands under water
     *
     * The two cases differ because water is not nothing. A column that would float at 1,000 m in
     * air floats 1.45 times deeper than that once the hollow above it fills with sea, since the
     * water it now carries is itself a load — which is why the ocean floor is so much further below
     * the continents than the difference in the two crusts alone would put it.
     *
     * `datum` is the constant of integration, and isostasy does not supply it: what fixes where
     * sea level sits among the columns is how much water the planet has. So it is solved from one
     * declared figure, [IsostasyConfig.continentalFreeboardMetres], and everything else is relative
     * to that.
     *
     * `buoyancy` is the air-equivalent height a column gains from being hot rather than from being
     * thick. Continental crust gets none; oceanic crust gets whatever amount puts a column of its
     * own age at the depth Parsons and Sclater's curve says floor of that age lies at — 2,823 m
     * of buoyancy at a spreading ridge, falling as the root of the age to 266 m on the oldest
     * floor there is. See [IsostasyConfig.seafloorRidgeDepthMetres].
     *
     * Reading the depth-age curve backwards through Airy rather than writing it onto the map is
     * what keeps a continental margin a mixture: a cell halfway across one carries a column
     * halfway between the two crusts in thickness, in density *and* in heat, and there is no
     * special case anywhere for the shelf, the slope or the rise.
     */
    class Columns(private val isostasy: IsostasyConfig) {

        private val mantleDensity = isostasy.mantleDensity
        private val waterDensity = isostasy.seaWaterDensity
        private val continentalThicknessMetres = isostasy.continentalCrustThicknessKm * METRES_PER_KM
        private val oceanicThicknessMetres = isostasy.oceanicCrustThicknessKm * METRES_PER_KM

        /** The column mass a continental column of standard thickness contributes, less the mantle. */
        private val continentalBuoyantMass =
            continentalThicknessMetres * (mantleDensity - isostasy.continentalCrustDensity)

        private val oceanicBuoyantMass =
            oceanicThicknessMetres * (mantleDensity - isostasy.oceanicCrustDensity)

        /** Solved so a standard continental column floats at the declared freeboard. */
        val datum: Float = isostasy.continentalFreeboardMetres * mantleDensity - continentalBuoyantMass

        /**
         * How deep Parsons and Sclater put sea floor of [ageMyr] millions of years, in metres and
         * so negative.
         *
         * The root branch below the flattening age, their exponential above it. The two agree to
         * within a few tens of metres where they meet, which is the fit's own business and not
         * something this blends over.
         */
        fun seafloorDepthMetres(ageMyr: Float): Float {
            val age = ageMyr.coerceAtLeast(0f)
            val root = isostasy.seafloorRidgeDepthMetres +
                isostasy.seafloorSubsidenceMetresPerRootMyr * sqrt(age)
            val flattened = isostasy.seafloorAbyssalAsymptoteMetres -
                isostasy.seafloorFlatteningRangeMetres * exp(-age / isostasy.seafloorFlatteningTimeMyr)
            // Whichever is shallower, which is where the two branches actually meet. Parsons and
            // Sclater fitted them to different halves of their data and quote a crossover "near 70
            // Myr"; evaluated, their root runs a little above their exponential from about 50 Myr
            // on, so switching at a declared age would step the floor up by three hundred metres
            // and make it younger the deeper it got. The shallower of two curves that both rise
            // with age rises with age, and it is continuous by construction.
            return -(if (root < flattened) root else flattened)
        }

        /**
         * The age, in millions of years, at which sea floor lies [depthMetres] below the water —
         * [seafloorDepthMetres] read backwards.
         *
         * Only the root branch is inverted, because the only caller wants an age near the mean and
         * the mean of any ocean this generator draws is well inside the flattening age. A depth
         * shallower than the ridge itself comes back as brand new floor.
         */
        fun seafloorAgeAtDepth(depthMetres: Float): Float {
            val below = depthMetres - isostasy.seafloorRidgeDepthMetres
            if (below <= 0f) return 0f
            val roots = below / isostasy.seafloorSubsidenceMetresPerRootMyr
            return roots * roots
        }

        /**
         * The heat in sea floor of [ageMyr], as the air-equivalent metres of buoyancy it is worth.
         *
         * Solved rather than declared: it is whatever makes an oceanic column of that age float at
         * [seafloorDepthMetres]. At the ridge it comes to 2,823 m and on the oldest floor to 266 m,
         * which is the same statement as the curve it was read out of.
         */
        fun oceanicThermalBuoyancyMetres(ageMyr: Float): Float =
            (seafloorDepthMetres(ageMyr) * (mantleDensity - waterDensity) - datum -
                oceanicBuoyantMass) / mantleDensity

        /**
         * The heat still in continental lithosphere stretched [riftAgeMyr] million years ago, as the
         * air-equivalent metres of buoyancy it is worth: McKenzie's thermal subsidence still to come
         * (*Some remarks on the development of sedimentary basins*, EPSL 40, 1978).
         *
         * Stretching by beta thins the mantle lithosphere with the crust and hot asthenosphere wells
         * up under it, so a margin first subsides only by what its thinner crust takes away less
         * what the heat gives back, and sinks the rest of the way as the heat leaves it: by
         * `E0 (beta / pi) sin(pi / beta) (1 - exp(-t / tau))` under water, `tau` the plate's thermal
         * time constant and `E0 = 4 a rho_m alpha T1 / (pi^2 (rho_m - rho_w))`. The same plate
         * cooling under a ridge sinks the ocean floor from its ridge depth to its abyssal asymptote,
         * `rho_m alpha T1 a / (2 (rho_m - rho_w))`, so `E0` is `8 / pi^2` of Parsons and Sclater's
         * 3,900 m and `tau` is their 62.8 Myr: the margin's heat is read off the same plate as the
         * ocean's, and a margin that has cooled for good stands where the crust's thinning alone puts
         * it, as [altitudeMetres]'s Airy column did before this term. Beta is the standard column's
         * thickness over the crust's, at least one. Zero where the crust was never stretched.
         */
        fun stretchedThermalBuoyancyMetres(thicknessKm: Float, riftAgeMyr: Float): Float {
            if (riftAgeMyr < 0f || thicknessKm <= 0f) return 0f
            val beta = (isostasy.continentalCrustThicknessKm / thicknessKm).coerceAtLeast(1f)
            if (beta <= 1f) return 0f
            val plateSubsidenceMetres = isostasy.seafloorAbyssalAsymptoteMetres - isostasy.seafloorRidgeDepthMetres
            val initialWaterLoadedMetres = MCKENZIE_THERMAL_SHARE_OF_PLATE * plateSubsidenceMetres
            val remaining = (beta / PI.toFloat()) * sin(PI.toFloat() / beta) *
                exp(-riftAgeMyr / isostasy.seafloorFlatteningTimeMyr)
            return initialWaterLoadedMetres * remaining * (mantleDensity - waterDensity) / mantleDensity
        }

        /**
         * The heat of a back-arc's mantle, as the air-equivalent metres of buoyancy it is worth over
         * a craton's, for crust whose subduction stopped [backArcAgeMyr] million years ago (0 where
         * its trench is live); zero where it never stood behind one.
         *
         * Back-arcs are hot across their whole width, extended or not, their lithosphere about 60 km
         * thick over a mantle the slab's water keeps convecting, where a craton's is 200 to 250 km
         * (Hyndman, Currie and Mazzotti, *Subduction zone backarcs, mobile belts, and orogenic heat*,
         * GSA Today 15(2), 2005; Currie and Hyndman, *The thermal structure of subduction zone back
         * arcs*, JGR 111, 2006). They stand high on thin crust for it: the North American
         * Cordillera stands [HOT_BACK_ARC_BUOYANCY_METRES] above the Canadian Shield at the same
         * crustal thickness, and western Europe as far above the Fennoscandian Shield (Hyndman,
         * *Tectonic consequences of a uniformly hot backarc and why is the Cordillera mountain belt
         * high?*, Geoscience Canada 42, 2015, figure 6, after Hyndman and Currie 2011).
         *
         * When the subduction stops the convection stops with it, within a few tens of millions of
         * years, and the back-arc cools by conduction toward a craton's lithosphere: Currie and
         * Hyndman's model is a plate 250 km thick cooling from the back-arc's geotherm, the same
         * problem as the ocean floor's plate. Its time constant is the plate's thickness squared
         * over `pi^2 kappa`, so it is Parsons and Sclater's for their 125 km plate scaled by the
         * square of the thicknesses ([backArcCoolingTimeMyr], 251 Myr). Their compilations of heat
         * flow against the last thermotectonic event give "about 300 Myr" (2006) and 300 to 500 Myr
         * (2015); the northern Canadian Cordillera, cut off at 40 to 50 Ma, is as hot as a live
         * back-arc, and the Appalachians, about 260 Myr on, keep 600 to 800 m of it.
         */
        fun hotBackArcBuoyancyMetres(backArcAgeMyr: Float): Float {
            if (backArcAgeMyr < 0f) return 0f
            return HOT_BACK_ARC_BUOYANCY_METRES * exp(-backArcAgeMyr / backArcCoolingTimeMyr)
        }

        /**
         * The back-arc's cooling time constant, Myr: the ocean floor's plate time constant
         * ([IsostasyConfig.seafloorFlatteningTimeMyr], Parsons and Sclater's 62.8 Myr for a plate
         * of [OCEAN_PLATE_THICKNESS_KM]) times the square of [CRATON_LITHOSPHERE_THICKNESS_KM] over
         * it, the diffusion time of the thicker plate at the same diffusivity.
         */
        val backArcCoolingTimeMyr: Float =
            isostasy.seafloorFlatteningTimeMyr * (CRATON_LITHOSPHERE_THICKNESS_KM / OCEAN_PLATE_THICKNESS_KM).let { it * it }

        /**
         * The altitude a column floats at, for a cell that is [continentalShare] continental crust
         * of the rest oceanic and [seafloorAgeMyr] million years old where it is oceanic, carrying
         * [extraContinentalThicknessKm] of crust beyond the standard continental column.
         *
         * The share is not a label but a mixture, and the mixture is the point: a continental
         * margin is crust that has been stretched and thinned on its way out to the ocean floor,
         * so a cell halfway across one carries a column halfway between the two in thickness, in
         * density and in heat. That is where the shelf, the slope and the rise come from, and it
         * is why the map pass reads the share as a mixture of the tectonic history's crust rather
         * than stepping it ([CrustMap]).
         *
         * The extra thickness is the history's own: the crust's thickness against the standard
         * column, thinned where a margin was stretched and thickened where orogeny piled crust on
         * ([PlateResult.crustThicknessKm]; docs/DESIGN_LEDGER.md, TH1-1). It buoys in proportion to
         * the share, because it is continental crust that is being added and there is none of it
         * to add on the ocean floor. [continentalHeatMetres] is the continent's own thermal buoyancy,
         * [stretchedThermalBuoyancyMetres] where it was stretched, carried in the same proportion.
         */
        fun altitudeMetres(
            continentalShare: Float,
            seafloorAgeMyr: Float,
            extraContinentalThicknessKm: Float = 0f,
            continentalHeatMetres: Float = 0f
        ): Float {
            val share = continentalShare.coerceIn(0f, 1f)
            val extraBuoyantMass = share * extraContinentalThicknessKm * METRES_PER_KM *
                (mantleDensity - isostasy.continentalCrustDensity)
            val buoyantMass = extraBuoyantMass +
                oceanicBuoyantMass + share * (continentalBuoyantMass - oceanicBuoyantMass)
            val buoyancy = (1f - share) * oceanicThermalBuoyancyMetres(seafloorAgeMyr) + share * continentalHeatMetres
            val columnMass = datum + buoyantMass + mantleDensity * buoyancy
            return if (columnMass >= 0f) columnMass / mantleDensity
            else columnMass / (mantleDensity - waterDensity)
        }

        /**
         * What a cold oceanic column would float at, in metres — the depth the sea floor would
         * reach if the heat ran all the way out of it.
         *
         * Reported rather than used, and it is the check on the whole scheme: -6,604 m, against
         * Parsons and Sclater's cold asymptote of -6,400 measured on Earth's oldest floor. The two
         * agree to within 3% (8% while the datum was Earth's mean land elevation, before H1), which
         * is as close as two independent readings of the same physics come, and it is why the
         * thermal buoyancy above is a measurement rather than a free parameter.
         */
        val coldOceanicFloorMetres: Float
            get() = (datum + oceanicBuoyantMass) / (mantleDensity - waterDensity)
    }

    /**
     * Flexure of an elastic plate under a load, solved in the frequency domain.
     *
     * A thin elastic plate resting on a fluid mantle and carrying a load `L` bends by `w`, where
     *
     *     D * grad^4(w) + dRho * g * w = L
     *
     * with `D` the flexural rigidity and `dRho` the density contrast between the mantle that flows
     * out from under the plate and whatever flows into the moat above it. Transformed, the fourth
     * derivative is a fourth power and the equation stops being a differential one:
     *
     *     w(k) = L(k) / (dRho * g + D * k^4)
     *
     * which is a low-pass filter on the load, with a corner at the flexural parameter
     * `(4D / (dRho * g))^(1/4)`. Short-wavelength loads are held up by the plate's own stiffness
     * and barely deflect it; loads much broader than the corner sink until they float, which is
     * Airy isostasy again. That is the whole physics of a foreland basin, of post-glacial rebound,
     * and of why a delta subsides but a sand dune does not.
     *
     * One transform pair over a grid twice the map's height per call, which is the same machinery
     * [TerrainStage.integrate] uses for Frankot-Chellappa and the reason rule 8 of the plan calls
     * this a G-track candidate at 4096 rather than a per-cell pass needing a kernel today.
     *
     * The doubled height is what keeps the poles apart. An FFT is periodic on both axes and the
     * world is a cylinder, not a torus: x wraps and y does not, so run on the map's own grid the
     * filter would let a load on the top row bend the bottom row as though the two were
     * neighbours. They are not neighbours, they are half a world apart, and both poles carry ice.
     * See [mirrorPadded] for which continuation is used past a pole and why.
     */
    class Flexure(config: WorldGenConfig) {

        private val cellsAcross = config.width
        private val cellsDown = config.height

        /** The height the load is mirrored out to before the transform. See [mirrorPadded]. */
        private val paddedRows = cellsDown * 2
        private val isostasy = config.isostasy

        /** `dRho * g`, the restoring term: what the mantle pushes back with per metre of bend. */
        private val restoringPerMetre =
            (isostasy.mantleDensity - isostasy.deflectionFillDensity).toDouble() * isostasy.gravity

        /**
         * `D = E * Te^3 / (12 * (1 - v^2))`, in newton-metres: how hard the plate is to bend.
         */
        val rigidity: Double = run {
            val elasticThicknessMetres = isostasy.elasticThicknessKm.toDouble() * METRES_PER_KM
            val youngsModulus = isostasy.youngsModulusGPa.toDouble() * PASCALS_PER_GPA
            val poisson = isostasy.poissonRatio.toDouble()
            youngsModulus * elasticThicknessMetres * elasticThicknessMetres * elasticThicknessMetres /
                (12.0 * (1.0 - poisson * poisson))
        }

        /** `(4D / (dRho * g))^(1/4)`, in metres: how far a load is felt. */
        val flexuralParameterMetres: Double
            get() = kotlin.math.sqrt(kotlin.math.sqrt(4.0 * rigidity / restoringPerMetre))

        private val transform = Fft2D(cellsAcross, paddedRows)
        private var real: DoubleArray? = null
        private var imaginary: DoubleArray? = null

        /**
         * Releases the padded FFT scratch buffers so another memory-heavy stage (such as erosion's
         * midpoint provisional climate at 2,048 rows) does not share the heap with them; the next
         * [deflectionMetres] call allocates them again.
         */
        fun releaseWorkBuffers() {
            real = null
            imaginary = null
        }

        // Angular wavenumbers, in radians per metre, per cycle across the transformed grid. The two
        // axes have their own cell size — an equirectangular map is twice as wide as it is tall and
        // its cells are only square when the grid is — so a load is not filtered isotropically in
        // cells but is in kilometers at the equator. Every row's period across is the equator's
        // circumference, where on the ground it is `cos(latitude)` of it, so off the equator a load
        // is felt too far east-west on the ground; the latitude correction is missing. Down, the
        // period is the padded
        // height rather than the map's, because that is what the transform actually repeats over.
        private val radiansPerCycleAcross =
            2.0 * PI / (cellsAcross * config.cellWidthKm * METRES_PER_KM)
        private val radiansPerCycleDown =
            2.0 * PI / (paddedRows * config.cellHeightKm * METRES_PER_KM)

        /**
         * How much of the surface a load bends downward, in metres, one entry per cell.
         *
         * [loadPascals] is the weight per unit area the plate is carrying beyond the state it was
         * in equilibrium with — positive where mass has been added, negative where it has been
         * taken away, so an eroded range comes back with a negative deflection and rises.
         * [deflection] is written in place and is positive downward.
         *
         * The mean of the load is removed before the transform and the zero-frequency term is left
         * at zero. That is not a numerical convenience: a uniform load over a whole planet does not
         * bend anything, it changes where the datum is, and the datum is [Columns]' business. Left
         * in, the term would sink or raise the entire map by the average of whatever erosion had
         * done that round. The mirrored half carries the same mean as the map does, so removing it
         * over the padded grid removes it over the map.
         */
        fun deflectionMetres(loadPascals: FloatArray, deflection: FloatArray) {
            val realBuffer = real ?: DoubleArray(cellsAcross * paddedRows).also { real = it }
            val imaginaryBuffer = imaginary ?: DoubleArray(cellsAcross * paddedRows).also { imaginary = it }
            val cellCount = cellsAcross * cellsDown
            var loadSum = 0.0
            for (cell in 0 until cellCount) loadSum += loadPascals[cell].toDouble()
            val meanLoad = loadSum / cellCount
            mirrorPadded(loadPascals, meanLoad, realBuffer, imaginaryBuffer)

            transform.forward(realBuffer, imaginaryBuffer)

            parallelChunks(0, paddedRows) { startRow, endRow ->
                for (row in startRow until endRow) {
                    val cyclesDown = if (row <= paddedRows / 2) row else row - paddedRows
                    val wavenumberDown = cyclesDown * radiansPerCycleDown
                    for (column in 0 until cellsAcross) {
                        val cyclesAcross =
                            if (column <= cellsAcross / 2) column else column - cellsAcross
                        val wavenumberAcross = cyclesAcross * radiansPerCycleAcross
                        val cell = row * cellsAcross + column
                        val squared =
                            wavenumberAcross * wavenumberAcross + wavenumberDown * wavenumberDown
                        if (squared == 0.0) {
                            realBuffer[cell] = 0.0
                            imaginaryBuffer[cell] = 0.0
                            continue
                        }
                        val response = 1.0 / (restoringPerMetre + rigidity * squared * squared)
                        realBuffer[cell] *= response
                        imaginaryBuffer[cell] *= response
                    }
                }
            }

            transform.inverse(realBuffer, imaginaryBuffer)
            // Only the map's own half is read back; the mirrored half was scaffolding for the
            // transform's periodicity and says nothing the map's half does not.
            for (cell in 0 until cellCount) deflection[cell] = realBuffer[cell].toFloat()
        }

        /**
         * Writes [loadPascals] less [meanLoad] into [real], with the map reflected about each pole
         * to fill the second half of the padded grid, and clears [imaginary].
         *
         * Padded row `paddedRows - 1 - row` takes the load of map row `row`, so the grid the
         * transform sees is even about the top row and about the bottom one, and its period down is
         * a whole meridian out and back rather than a single crossing of the map.
         *
         * Mirroring rather than zero-filling, for two reasons. The ground does not stop at row 0:
         * this world is 12,000 km around and 6,000 km from pole to pole, so a meridian is a closed
         * loop of the same length as the equator, and what lies immediately past the north pole is
         * the world coming back down the other side. Reflecting the load about the polar row is that
         * continuation for anything roughly zonal, which a polar ice cap is, and it gives the pole
         * the symmetry it must have — no slope across it. Zero-filling would instead tell the plate
         * that the far side of the pole is bare, and a cap sitting on the pole would sag into the
         * hole as if it were standing on the edge of a continent. The mirrored half also carries the
         * map's own mean, so the zero-frequency term the filter drops is still the map's mean and
         * not half of it.
         *
         * What is *not* modelled is the half-turn in longitude: the true continuation past the
         * north pole is the far side of the world, a reflection in y together with a shift of half
         * the map in x. That refinement is in `TODO.md`; it is invisible to a zonal load and this
         * solver treats the grid as a plane with a constant cell width anyway.
         */
        private fun mirrorPadded(
            loadPascals: FloatArray,
            meanLoad: Double,
            realBuffer: DoubleArray,
            imaginaryBuffer: DoubleArray
        ) {
            parallelChunks(0, cellsDown) { startRow, endRow ->
                for (row in startRow until endRow) {
                    val mapRowStart = row * cellsAcross
                    val mirrorRowStart = (paddedRows - 1 - row) * cellsAcross
                    for (column in 0 until cellsAcross) {
                        val load = loadPascals[mapRowStart + column].toDouble() - meanLoad
                        realBuffer[mapRowStart + column] = load
                        realBuffer[mirrorRowStart + column] = load
                        imaginaryBuffer[mapRowStart + column] = 0.0
                        imaginaryBuffer[mirrorRowStart + column] = 0.0
                    }
                }
            }
        }
    }

    /** The weight per unit area of [metres] of rock at [density], in pascals. */
    fun loadPascals(metres: Float, density: Float, gravity: Float): Float = metres * density * gravity
}

/** Metres in a kilometre, for the thicknesses this file is handed in kilometres. */
private const val METRES_PER_KM = 1_000.0f

/**
 * McKenzie's thermal subsidence of a stretched margin as a share of a plate's whole cooling
 * subsidence: `E0 = 4 a rho_m alpha T1 / (pi^2 (rho_m - rho_w))` against a plate's
 * `rho_m alpha T1 a / (2 (rho_m - rho_w))`, so `8 / pi^2`. See [Isostasy.Columns.stretchedThermalBuoyancyMetres].
 */
private val MCKENZIE_THERMAL_SHARE_OF_PLATE = 8f / (PI.toFloat() * PI.toFloat())

/**
 * A hot back-arc's elevation over a craton's at the same crustal thickness, metres: the offset
 * between the North American Cordillera's and the Canadian Shield's lines of elevation against
 * crustal thickness, about 1,600 m (Hyndman and Currie 2011, as Hyndman 2015 gives it in his figure
 * 6), the measured figure for what Hyndman, Currie and Mazzotti (2005) first estimated from a
 * mean 200 C to 150 km at 3.5e-5 a degree as "approximately ... 1 km". Thermal isostasy is the
 * cause they give; a craton's lithosphere is cold and also chemically depleted, which is why its
 * deficit is not the whole of its cold mantle's contraction.
 */
private const val HOT_BACK_ARC_BUOYANCY_METRES = 1_600f

/**
 * The plates the two thermal time constants belong to, km: Parsons and Sclater's ocean plate, 125
 * km (*An analysis of the variation of ocean floor bathymetry and heat flow with age*, JGR 82,
 * 1977, abstract), and the craton's lithosphere a back-arc cools toward, 250 km, the plate Currie
 * and Hyndman (2006) let a back-arc cool in.
 */
private const val OCEAN_PLATE_THICKNESS_KM = 125f
private const val CRATON_LITHOSPHERE_THICKNESS_KM = 250f

/** Pascals in a gigapascal, for Young's modulus. */
private const val PASCALS_PER_GPA = 1e9
