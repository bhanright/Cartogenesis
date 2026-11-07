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
     * own age at the depth the ocean's depth-age curve says floor of that age lies at, falling from
     * a spreading ridge to the oldest floor there is. See [IsostasyConfig.seafloorRidgeDepthMetres].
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
         * How deep the ocean's basement lies under sea floor of [ageMyr] millions of years, in
         * meters and so negative: Crosby and McKenzie's global curve
         * ([IsostasyConfig.seafloorRidgeDepthMetres]).
         *
         * The shallowest of the curve's three branches, which is where they meet: the root under 75
         * Myr, the slope with its oscillation to 160, the settled depth beyond. Taken by age at the
         * branches' own ages the curve steps by tens of meters there, and a step in depth at an age
         * draws a contour along an isochron; the shallowest of them is continuous by construction
         * and differs from the formula only within a few million years of each join.
         */
        fun seafloorDepthMetres(ageMyr: Float): Float {
            val age = ageMyr.coerceAtLeast(0f)
            val root = isostasy.seafloorRidgeDepthMetres +
                isostasy.seafloorSubsidenceMetresPerRootMyr * sqrt(age)
            val old = isostasy.seafloorOldFloorInterceptMetres + isostasy.seafloorOldFloorMetresPerMyr * age -
                isostasy.seafloorOscillationMetres *
                sin((age - isostasy.seafloorOscillationOnsetMyr) / isostasy.seafloorOscillationMyrPerRadian)
            // Not gated by age: on young floor the old branch stands a kilometer or more below the
            // root, its sine adding depth there, so the shallowest of the three is the root until
            // the two cross at 73 Myr.
            val settled = isostasy.seafloorAbyssalAsymptoteMetres
            return -minOf(root, old, settled)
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
         * [seafloorDepthMetres], which is the same statement as the curve it was read out of.
         */
        fun oceanicThermalBuoyancyMetres(ageMyr: Float): Float =
            (seafloorDepthMetres(ageMyr) * (mantleDensity - waterDensity) - datum -
                oceanicBuoyantMass) / mantleDensity

        /**
         * How far the pelagic sediment on ocean floor [ageMyr] million years old at
         * [latitudeDegrees] lifts the sea floor above its basement, in meters: Straume and others'
         * thickness ([MarineSediment.pelagicThicknessMetres]) compacted as the abyss's sediment
         * compacts and floated on the mantle. Added to the oceanic part of a column, since
         * [seafloorDepthMetres] is the basement's depth and the water stands over the sediment.
         */
        fun pelagicSedimentRiseMetres(ageMyr: Float, latitudeDegrees: Double): Float =
            MarineSediment.surfaceRiseMetres(
                MarineSediment.pelagicThicknessMetres(ageMyr, latitudeDegrees), MarineSediment.Domain.ABYSS, isostasy
            ).toFloat()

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
         * plate's 3,900 m and `tau` is its 62.8 Myr, as McKenzie took them
         * ([IsostasyConfig.plateThermalTimeMyr]), and a margin that has cooled for good stands where
         * the crust's thinning alone puts it, as [altitudeMetres]'s Airy column did before this term. Beta is the standard column's
         * thickness over the crust's, at least one. Zero where the crust was never stretched.
         */
        fun stretchedThermalBuoyancyMetres(thicknessKm: Float, riftAgeMyr: Float): Float {
            if (riftAgeMyr < 0f || thicknessKm <= 0f) return 0f
            val beta = (isostasy.continentalCrustThicknessKm / thicknessKm).coerceAtLeast(1f)
            if (beta <= 1f) return 0f
            val initialWaterLoadedMetres = MCKENZIE_THERMAL_SHARE_OF_PLATE * isostasy.plateCoolingSubsidenceMetres
            val remaining = (beta / PI.toFloat()) * sin(PI.toFloat() / beta) *
                exp(-riftAgeMyr / isostasy.plateThermalTimeMyr)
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
         * ([IsostasyConfig.plateThermalTimeMyr], Parsons and Sclater's 62.8 Myr for a plate
         * of [OCEAN_PLATE_THICKNESS_KM]) times the square of [CRATON_LITHOSPHERE_THICKNESS_KM] over
         * it, the diffusion time of the thicker plate at the same diffusivity.
         */
        val backArcCoolingTimeMyr: Float =
            isostasy.plateThermalTimeMyr * (CRATON_LITHOSPHERE_THICKNESS_KM / OCEAN_PLATE_THICKNESS_KM).let { it * it }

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
         * the -6,400 Parsons and Sclater's plate sinks to as its heat runs out
         * ([IsostasyConfig.plateCoolingSubsidenceMetres] below their 2,500 m ridge). The two agree
         * to within 3% (8% while the datum was Earth's mean land elevation, before H1), which is as
         * close as two independent readings of the same physics come, and it is why the thermal
         * buoyancy above is a measurement rather than a free parameter.
         */
        val coldOceanicFloorMetres: Float
            get() = (datum + oceanicBuoyantMass) / (mantleDensity - waterDensity)
    }

    /**
     * Flexure of an elastic plate under a load, solved in the frequency domain on the sphere.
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
     * The plate is flat at its own scale, 67 km against a radius of 6,371, but the map's grid is
     * not the ground: a row's cells are the equator's width times the cosine of its latitude. So the
     * equation is solved on [PlateOnTheSphere]'s pieces, two polar caps and the latitude bands
     * between them, each a flat grid within six percent of the ground wherever it is read, and the
     * pieces are blended by row. Each piece keeps the response at zero frequency, Airy's `1 / (dRho
     * g)`: a piece's load has a mean of its own, and a continent broader than a band must still sink.
     *
     * The transforms run on the processor, a pair for each cap pair and each band pair, as the one
     * whole-grid pair before them did; a transform is not a per-cell pass, and it is the same
     * machinery [TerrainStage.integrate] uses. The per-cell work beside them, the load gathered onto
     * the caps and the pieces assembled onto the map, goes to the card through
     * [IsostasyAccelerator] when one is handed in.
     */
    class Flexure internal constructor(config: WorldGenConfig, blendFlexuralParameters: Double) {

        constructor(config: WorldGenConfig) : this(config, FLEXURE_BLEND_FLEXURAL_PARAMETERS)

        private val cellsAcross = config.width
        private val cellsDown = config.height
        private val isostasy = config.isostasy

        /** `dRho * g`, the restoring term: what the mantle pushes back with per meter of bend. */
        private val restoringPerMetre =
            (isostasy.mantleDensity - isostasy.deflectionFillDensity).toDouble() * isostasy.gravity

        /**
         * `D = E * Te^3 / (12 * (1 - v^2))`, in newton-meters: how hard the plate is to bend.
         */
        val rigidity: Double = rigidityOf(isostasy, isostasy.elasticThicknessKm.toDouble())

        /** `(4D / (dRho * g))^(1/4)`, in meters: how far a load is felt. */
        val flexuralParameterMetres: Double
            get() = kotlin.math.sqrt(kotlin.math.sqrt(4.0 * rigidity / restoringPerMetre))

        companion object {
            /**
             * `D = E * Te^3 / (12 * (1 - v^2))`, in newton-meters, of a plate [elasticThicknessKm]
             * thick made of [isostasy]'s rock (its Young's modulus and Poisson's ratio): the one
             * formula every plate this file bends is read by, whatever its thickness.
             */
            fun rigidityOf(isostasy: IsostasyConfig, elasticThicknessKm: Double): Double {
                val elasticThicknessMetres = elasticThicknessKm * METRES_PER_KM
                val youngsModulus = isostasy.youngsModulusGPa.toDouble() * PASCALS_PER_GPA
                val poisson = isostasy.poissonRatio.toDouble()
                return youngsModulus * elasticThicknessMetres * elasticThicknessMetres * elasticThicknessMetres /
                    (12.0 * (1.0 - poisson * poisson))
            }

            /**
             * `(4D / (dRho * g))^(1/4)`, in meters, of a plate [elasticThicknessKm] thick bending
             * against [isostasy]'s mantle with its fill over it ([IsostasyConfig.deflectionFillDensity]):
             * the flexural parameter [Flexure] bends the map's plate by, for a plate of another
             * thickness. A load narrower than about `2 pi` of these stands on the plate's strength;
             * a broader one sinks until the mantle holds it (Watts 2001, chapter 3).
             */
            fun flexuralParameterMetres(isostasy: IsostasyConfig, elasticThicknessKm: Double): Double {
                val restoring = (isostasy.mantleDensity - isostasy.deflectionFillDensity).toDouble() * isostasy.gravity
                return kotlin.math.sqrt(kotlin.math.sqrt(4.0 * rigidityOf(isostasy, elasticThicknessKm) / restoring))
            }
        }

        private val cellWidthMeters = config.cellWidthKm * METRES_PER_KM
        private val cellHeightMeters = config.cellHeightKm * METRES_PER_KM

        /** The pieces the sphere is bent in. See [PlateOnTheSphere]. */
        internal val sphere = PlateOnTheSphere(
            cellsAcross, cellsDown, cellWidthMeters, cellHeightMeters, flexuralParameterMetres, blendFlexuralParameters
        )

        private val capCells = sphere.capSide * sphere.capSide
        private val capTransform = Fft2D(sphere.capSide, sphere.capSide)
        private val capReal = DoubleArray(capCells)
        private val capImaginary = DoubleArray(capCells)

        /** A transform and its two buffers for each band height the bands need, made as they are first asked for. */
        private val bandTransforms = HashMap<Int, Triple<Fft2D, DoubleArray, DoubleArray>>()

        /**
         * How much of the surface a load bends downward, in meters, one entry per cell, on the
         * processor.
         *
         * [loadPascals] is the weight per unit area the plate is carrying beyond the state it was
         * in equilibrium with — positive where mass has been added, negative where it has been
         * taken away, so an eroded range comes back with a negative deflection and rises.
         * [deflection] is written in place, positive downward, and may be [loadPascals] itself.
         *
         * The load's mean over the planet's ground is taken out first. That is not a numerical
         * convenience: a uniform load over a whole planet does not bend anything, it changes where
         * the datum is, and the datum is [Columns]' business. Left in, it would sink or raise the
         * entire map by the average of whatever erosion had done that round. Its mean by ground and
         * not by cell, since a polar row's cells are slivers of ground. What is left bends with its
         * volume kept, so the bend's mean over the ground is nothing and its mean over the map's
         * cells is not.
         *
         * Returns the bend the mean would have made, meters, positive downward: the mean over the
         * restoring term, the uniform part the datum takes. A caller that reads heights against a
         * level fixed before the bend moves that level by it.
         */
        fun deflectionMetres(loadPascals: FloatArray, deflection: FloatArray): Double {
            val meanLoad = groundMeanOf(loadPascals)
            val (_, bands, caps) = piecesOfCentered(centeredBy(loadPascals, meanLoad))
            sphere.assemble(bands, caps, deflection)
            return meanLoad / restoringPerMetre
        }

        /**
         * What the assembly is handed for [loadPascals], all on the processor: the load less its
         * mean on the ground, the bands' bends packed as [PlateOnTheSphere.Band.northOffset] lays
         * them out, and both caps' bends. For the card's parity fixture ([IsostasyParity]).
         */
        internal fun piecesOf(loadPascals: FloatArray): Triple<FloatArray, FloatArray, FloatArray> =
            piecesOfCentered(centeredBy(loadPascals, groundMeanOf(loadPascals)))

        private fun piecesOfCentered(centered: FloatArray): Triple<FloatArray, FloatArray, FloatArray> {
            val caps = FloatArray(2 * capCells)
            sphere.gatherCap(centered, northern = true, out = caps, offset = 0)
            sphere.gatherCap(centered, northern = false, out = caps, offset = capCells)
            bendCaps(caps)
            return Triple(centered, bendBands(centered), caps)
        }

        /**
         * [deflectionMetres], with the per-cell passes on [accelerator] where it is handed one and
         * takes the job; the processor's own passes where it is null or declines. The transforms
         * run on the processor either way. Returns the same uniform bend.
         */
        suspend fun deflectionMetres(loadPascals: FloatArray, deflection: FloatArray, accelerator: IsostasyAccelerator?): Double {
            if (accelerator == null) return deflectionMetres(loadPascals, deflection)
            val meanLoad = groundMeanOf(loadPascals)
            val centered = centeredBy(loadPascals, meanLoad)
            val caps = accelerator.gatherCaps(sphere.capGatherInputs(centered)) ?: FloatArray(2 * capCells).also {
                sphere.gatherCap(centered, northern = true, out = it, offset = 0)
                sphere.gatherCap(centered, northern = false, out = it, offset = capCells)
            }
            bendCaps(caps)
            val bands = bendBands(centered)
            val assembled = accelerator.assemble(sphere.assemblyInputs(bands, caps))
            if (assembled != null) assembled.copyInto(deflection) else sphere.assemble(bands, caps, deflection)
            return meanLoad / restoringPerMetre
        }

        /**
         * [loadPascals]' mean over the planet's ground, each row's cells weighed by the cosine of its
         * latitude, the frame's. Summed row by row in order, so the mean is the same bits however the
         * machine's cores are shared out.
         */
        private fun groundMeanOf(loadPascals: FloatArray): Double {
            var weighed = 0.0
            var ground = 0.0
            for (row in 0 until cellsDown) {
                var rowSum = 0.0
                val rowStart = row * cellsAcross
                for (column in 0 until cellsAcross) rowSum += loadPascals[rowStart + column].toDouble()
                val weight = sphere.frame.cosLatitude[row]
                weighed += weight * rowSum
                ground += weight * cellsAcross
            }
            return weighed / ground
        }

        /** [loadPascals] less [meanLoad]: a new array, so the caller may hand its own array in for the bend. */
        private fun centeredBy(loadPascals: FloatArray, meanLoad: Double): FloatArray =
            FloatArray(cellsAcross * cellsDown) { (loadPascals[it] - meanLoad).toFloat() }

        /**
         * Bends both caps in place, the north's [PlateOnTheSphere.capSide] squared values first and
         * the south's after: one complex transform, the north as its real part and the south as its
         * imaginary, since the plate's response is real and even and so filters each part alone.
         */
        private fun bendCaps(caps: FloatArray) {
            val side = sphere.capSide
            for (cell in 0 until capCells) {
                capReal[cell] = caps[cell].toDouble()
                capImaginary[cell] = caps[capCells + cell].toDouble()
            }
            capTransform.forward(capReal, capImaginary)
            filter(capReal, capImaginary, side, side, 2.0 * PI / (side * cellHeightMeters), 2.0 * PI / (side * cellHeightMeters))
            capTransform.inverse(capReal, capImaginary)
            for (cell in 0 until capCells) {
                caps[cell] = capReal[cell].toFloat()
                caps[capCells + cell] = capImaginary[cell].toFloat()
            }
        }

        /**
         * Bends every band, each northern band with its southern twin as the transform's imaginary
         * part (mirrored row for row, so the two share one grid), and packs the rows each is read on
         * as [PlateOnTheSphere.Band.northOffset] and its twin's lay them out. A band is handed the
         * map's rows from [PlateOnTheSphere.Band.firstInputRow], its pad of real load included; the
         * rest of its transform's height, a power of two, is zeros. With or without them, the wrap in
         * y puts the far edge's load a whole pad from any row the band is read on: the transform's
         * height is at least the rows read and the pad on either side.
         */
        private fun bendBands(centered: FloatArray): FloatArray {
            val values = FloatArray(sphere.bandValueCount)
            for (band in sphere.bands) {
                if (band.outputRows == 0) continue
                val height = band.transformRows
                val (transform, real, imaginary) = bandTransforms.getOrPut(height) {
                    Triple(Fft2D(cellsAcross, height), DoubleArray(cellsAcross * height), DoubleArray(cellsAcross * height))
                }
                real.fill(0.0)
                imaginary.fill(0.0)
                for (row in band.firstInputRow..band.lastInputRow) {
                    val bandRowStart = (row - band.firstInputRow) * cellsAcross
                    val mapRowStart = row * cellsAcross
                    val twinRowStart = (cellsDown - 1 - row) * cellsAcross
                    for (column in 0 until cellsAcross) {
                        real[bandRowStart + column] = centered[mapRowStart + column].toDouble()
                        if (band.twinned) imaginary[bandRowStart + column] = centered[twinRowStart + column].toDouble()
                    }
                }
                transform.forward(real, imaginary)
                filter(
                    real, imaginary, cellsAcross, height,
                    2.0 * PI / (cellsAcross * cellWidthMeters * band.metricCosine), 2.0 * PI / (height * cellHeightMeters)
                )
                transform.inverse(real, imaginary)
                for (row in band.firstOutputRow..band.lastOutputRow) {
                    val bandRowStart = (row - band.firstInputRow) * cellsAcross
                    val packedRowStart = (row - band.firstOutputRow) * cellsAcross
                    for (column in 0 until cellsAcross) {
                        values[band.northOffset + packedRowStart + column] = real[bandRowStart + column].toFloat()
                        if (band.twinned) values[band.southOffset + packedRowStart + column] = imaginary[bandRowStart + column].toFloat()
                    }
                }
            }
            return values
        }

        /**
         * Multiplies a transformed grid [across] by [down] by the plate's response, `1 / (dRho g +
         * D k^4)`, at [radiansPerCycleAcross] and [radiansPerCycleDown] of wavenumber per cycle across
         * the grid, the zero frequency included.
         */
        private fun filter(
            real: DoubleArray,
            imaginary: DoubleArray,
            across: Int,
            down: Int,
            radiansPerCycleAcross: Double,
            radiansPerCycleDown: Double
        ) {
            parallelChunks(0, down) { startRow, endRow ->
                for (row in startRow until endRow) {
                    val wavenumberDown = (if (row <= down / 2) row else row - down) * radiansPerCycleDown
                    for (column in 0 until across) {
                        val wavenumberAcross = (if (column <= across / 2) column else column - across) * radiansPerCycleAcross
                        val squared = wavenumberAcross * wavenumberAcross + wavenumberDown * wavenumberDown
                        val response = 1.0 / (restoringPerMetre + rigidity * squared * squared)
                        val cell = row * across + column
                        real[cell] *= response
                        imaginary[cell] *= response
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
