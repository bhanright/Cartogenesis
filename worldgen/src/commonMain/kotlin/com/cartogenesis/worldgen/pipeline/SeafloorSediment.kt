package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.model.IsostasyConfig
import com.cartogenesis.worldgen.model.WorldGenConfig

/**
 * Everything the pelagic sediment's pass reads, flattened for a device: the floor's age cell by
 * cell, the map's size, and the constants of [MarineSediment] the pass is made of. Built by
 * [SeafloorSediment.inputs].
 */
class SeafloorSedimentInputs internal constructor(
    val mapColumns: Int,
    val mapRows: Int,
    /** The ocean floor's age, Myr, one entry per cell, row-major; none at or under zero. */
    val seafloorAgeMyr: FloatArray,
    /** Straume and others' equation 2a: meters per root of a million years at the equator, per degree of latitude and per square degree. */
    val equatorMetresPerRootMyr: Double,
    val metresPerRootMyrPerDegree: Double,
    val metresPerRootMyrPerSquareDegree: Double,
    /** The abyss's compaction ([MarineSediment.Domain.ABYSS]): its surface porosity and the depth it falls by a factor `e` over, meters. */
    val surfacePorosity: Double,
    val compactionLengthMetres: Double,
    /** The densities the column floats by, kg/m³: its grains, the sea water in its pores and over it, and the mantle under it. */
    val grainDensity: Double,
    val waterDensity: Double,
    val mantleDensity: Double,
    internal val isostasy: IsostasyConfig
)

/**
 * The pelagic sediment's lift of the ocean floor, cell by cell, in meters: Straume and others'
 * cover on floor of the cell's age and latitude, compacted under its own weight and floated on the
 * mantle ([MarineSediment.pelagicThicknessMetres], [MarineSediment.surfaceRiseMetres] in the abyss's
 * domain), which the plate stage adds to the ocean floor's datum.
 *
 * A cell an invocation with nothing shared between them, so the plate stage's third per-cell pass
 * is offered to the crust's card ([CrustMapAccelerator.seafloorSediment]) as the belts' pass is.
 * The processor's [readOnProcessor] is the reference, and a device is held to it by
 * [SeafloorSedimentParity] (docs/DESIGN_LEDGER.md, TH1-3).
 */
internal object SeafloorSediment {

    fun inputs(config: WorldGenConfig, seafloorAgeMyr: FloatArray): SeafloorSedimentInputs {
        val abyss = MarineSediment.Domain.ABYSS
        val isostasy = config.isostasy
        return SeafloorSedimentInputs(
            mapColumns = config.width,
            mapRows = config.height,
            seafloorAgeMyr = seafloorAgeMyr,
            equatorMetresPerRootMyr = MarineSediment.PELAGIC_EQUATOR_METRES_PER_ROOT_MYR,
            metresPerRootMyrPerDegree = MarineSediment.PELAGIC_METRES_PER_ROOT_MYR_PER_DEGREE,
            metresPerRootMyrPerSquareDegree = MarineSediment.PELAGIC_METRES_PER_ROOT_MYR_PER_SQUARE_DEGREE,
            surfacePorosity = abyss.surfacePorosity,
            compactionLengthMetres = abyss.compactionLengthMetres,
            grainDensity = MarineSediment.GRAIN_DENSITY,
            waterDensity = isostasy.seaWaterDensity.toDouble(),
            mantleDensity = isostasy.mantleDensity.toDouble(),
            isostasy = isostasy
        )
    }

    /** The lift on every cell, meters, on the processor: the reference a device is held to. */
    fun readOnProcessor(inputs: SeafloorSedimentInputs): FloatArray {
        val columns = inputs.mapColumns
        val rows = inputs.mapRows
        return FloatArray(columns * rows) { cell ->
            val latitudeDegrees = ClimateStage.latitudeOf(cell / columns, rows).toDouble()
            val thickness = MarineSediment.pelagicThicknessMetres(inputs.seafloorAgeMyr[cell], latitudeDegrees)
            MarineSediment.surfaceRiseMetres(thickness, MarineSediment.Domain.ABYSS, inputs.isostasy).toFloat()
        }
    }
}
