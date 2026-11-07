package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.BeltFieldInputs
import com.cartogenesis.worldgen.pipeline.BeltFields
import com.cartogenesis.worldgen.pipeline.CrustHistory
import com.cartogenesis.worldgen.pipeline.CrustOnMap
import com.cartogenesis.worldgen.pipeline.Isostasy
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.SeafloorSediment
import java.lang.reflect.Method
import kotlin.math.abs

/**
 * What a craton interior must not carry, read cell by cell as the meters of altitude each term
 * floats the plate stage's ground by: the old belts' roots, the heat under the crust, and the
 * present belts (docs/DESIGN_LEDGER.md, CP2). A craton interior is admitted by this state, not by
 * the crust's labels: a rift gone cold and an orogen worn down to its plain are a shield's ground,
 * as Earth's boxes hold the Trans-Hudson and the Amazon's Paleozoic rifts.
 *
 * **The three terms**, each a difference of floated datums through the stage's own column
 * (`Isostasy.Columns.altitudeMetres`), because a thermal buoyancy is an air-equivalent input and a
 * drowned column is water-loaded, so a term's meters depend on the order it is taken in. With the
 * base thickness `thickness - standard - excess`, the stage's thickening `thickness - standard -
 * excess * stampedShare` and `pelagic` the floor's pelagic rise:
 * - [oldBeltsMetres]: the datum with the stage's thickening less the datum with the base thickness,
 *   the unstamped orogenic excess taken after the base, non-negative;
 * - [thermalMetres]: the stage's datum, floated with `maxOf(stretched, backArcHeat)` as the stage
 *   floats it, less the datum with the thickening alone, non-negative;
 * - [presentBeltsMetres]: the magnitudes of the present belts' parts of the stage's belt relief, the
 *   stamped uplift times `TectonicsConfig.beltReliefMetres`, the ridges and the province. The detail
 *   noise the belt relief also carries lies everywhere and is left out.
 *
 * **Why a copy of the stage's steps.** The stage does not hand out its stamps (the uplift before and
 * after the hotspots' cones, and the stamped share it reads from it) or its belt fields, and its
 * code is not this test support's to change, so the steps are reached by reflection and their
 * arithmetic copied from `PlateStage.generate`. The copy is held to the stage it copies on every
 * world it reads: its rate of rock uplift and its nearest boundary class must equal the stage's on
 * every cell, or [of] throws. A rename in the stage fails here loudly, never quietly.
 */
internal class CratonInteriorTerms private constructor(
    /** The crust's continental share, one entry per cell, row-major. */
    val share: FloatArray,
    /** The old belts' term, meters, one entry per cell. */
    val oldBeltsMetres: DoubleArray,
    /** The thermal term, meters, one entry per cell. */
    val thermalMetres: DoubleArray,
    /** The present belts' term, meters, one entry per cell. */
    val presentBeltsMetres: DoubleArray
) {
    /** The three terms together at [cell], meters: what the admission bars. */
    fun jointMetres(cell: Int): Double = oldBeltsMetres[cell] + thermalMetres[cell] + presentBeltsMetres[cell]

    companion object {
        private val stage = PlateStage::class.java

        private fun privateStep(name: String, parameters: Int): Method =
            stage.declaredMethods.first { it.name == name && it.parameterCount == parameters }.also { it.isAccessible = true }

        private val classifyPresentBoundaries by lazy { privateStep("classifyPresentBoundaries", 5) }
        private val segmentRifts by lazy { privateStep("segmentRifts", 4) }
        private val stampEpoch by lazy { privateStep("stampEpoch", 11) }
        private val stampHotspotChains by lazy { privateStep("stampHotspotChains", 5) }
        private val beltFieldInputs by lazy { privateStep("beltFieldInputs", 7) }
        private val beltNoise by lazy {
            Class.forName("com.cartogenesis.worldgen.pipeline.PlateStage\$BeltNoise").getDeclaredConstructor(java.lang.Long.TYPE)
                .also { it.isAccessible = true }
        }

        /** The three terms on the world [plates] was drawn from, its [history] and [crust] as the stage read them. */
        @Suppress("UNCHECKED_CAST")
        fun of(config: WorldGenConfig, history: CrustHistory, crust: CrustOnMap, plates: PlateResult): CratonInteriorTerms {
            val across = config.width
            val down = config.height
            val cells = across * down
            val tectonics = config.tectonics
            val presentPlates = PlateStage.presentPlates(config, history)
            val uplift = FloatField(across, down)
            val upliftRate = FloatField(across, down)
            val share = FloatField(across, down, crust.continentalShare)
            val boundaries = classifyPresentBoundaries.invoke(PlateStage, config, crust.plateId, presentPlates, history, share) as Map<Int, Any>
            segmentRifts.invoke(PlateStage, config, boundaries, presentPlates, null)
            val distance = PlateStage.boundaryDistance(config, boundaries.keys)
            val nearestType = IntArray(cells) { -1 }
            val nearestClass = IntArray(cells) { -1 }
            if (boundaries.isNotEmpty()) {
                stampEpoch.invoke(PlateStage, config, PlateStage.BeltCellWidths.of(config), beltNoise.newInstance(config.seed), boundaries,
                    distance.nearestBoundaryCell, distance.distanceCellWidths, crust.plateId, uplift, nearestType, nearestClass, upliftRate)
            }
            val crustAgeReference = tectonics.crustAgeReference.coerceAtLeast(1e-6f)
            val stampedShare = FloatArray(cells) { (uplift.data[it] / crustAgeReference).coerceIn(0f, 1f) }
            stampHotspotChains.invoke(PlateStage, config, presentPlates, crust.plateId, share.data, uplift)

            val columns = Isostasy.Columns(config.isostasy)
            val isostasy = config.isostasy
            val freeboardShare = (isostasy.mantleDensity - isostasy.continentalCrustDensity) / isostasy.mantleDensity
            val excessForFullOrogen = crustAgeReference * tectonics.beltReliefMetres / (freeboardShare * METRES_PER_KM)
            val backArcHeat = PlateStage.backArcHeatMetres(config, crust, share.data, columns)
            val belts = BeltFields.readOnProcessor(
                beltFieldInputs.invoke(PlateStage, config, crust, share.data, stampedShare, excessForFullOrogen, columns, backArcHeat) as BeltFieldInputs
            )
            val pelagicRise = SeafloorSediment.readOnProcessor(SeafloorSediment.inputs(config, crust.seafloorAgeMyr))

            // Held to the stage: its rate of rock uplift, raised where the history still thickens the crust as the stage raises it.
            for (cell in 0 until cells) {
                val thickening = crust.presentThickeningKmPerMyr[cell]
                if (share.data[cell] <= 0f || thickening <= 0f) continue
                val rate = freeboardShare * thickening * share.data[cell]
                if (rate > upliftRate.data[cell]) upliftRate.data[cell] = rate
            }
            val upliftDiffers = (0 until cells).count { upliftRate.data[it].toRawBits() != plates.upliftRateMmPerYear.data[it].toRawBits() }
            val classDiffers = (0 until cells).count { nearestClass[it] != plates.nearestBoundaryClass[it] }
            check(upliftDiffers == 0 && classDiffers == 0) {
                "the copy of the plate stage's stamps has left the stage: $upliftDiffers cells of the uplift rate and $classDiffers of the nearest boundary class differ"
            }

            val standardKm = isostasy.continentalCrustThicknessKm
            val oldBelts = DoubleArray(cells)
            val thermal = DoubleArray(cells)
            val presentBelts = DoubleArray(cells)
            for (cell in 0 until cells) {
                val cellShare = share.data[cell]
                val ageMyr = crust.seafloorAgeMyr[cell]
                val excessKm = crust.excessKm[cell]
                val pelagicMetres = (1f - cellShare) * pelagicRise[cell]
                val thickeningKm = crust.thicknessKm[cell] - standardKm - excessKm * stampedShare[cell]
                val withBase = columns.altitudeMetres(cellShare, ageMyr, crust.thicknessKm[cell] - standardKm - excessKm, 0f) + pelagicMetres
                val withAll = columns.altitudeMetres(cellShare, ageMyr, thickeningKm, 0f) + pelagicMetres
                val heat = maxOf(columns.stretchedThermalBuoyancyMetres(crust.thicknessKm[cell], crust.riftAgeMyr[cell]), backArcHeat[cell])
                val datum = columns.altitudeMetres(cellShare, ageMyr, thickeningKm, heat) + pelagicMetres
                oldBelts[cell] = (withAll - withBase).toDouble()
                thermal[cell] = (datum - withAll).toDouble()
                presentBelts[cell] = abs(uplift.data[cell] * tectonics.beltReliefMetres).toDouble() +
                    abs(belts.ridgeMeters[cell]).toDouble() + abs(belts.provinceMeters[cell]).toDouble()
            }
            return CratonInteriorTerms(share.data, oldBelts, thermal, presentBelts)
        }

        private const val METRES_PER_KM = 1_000f
    }
}
