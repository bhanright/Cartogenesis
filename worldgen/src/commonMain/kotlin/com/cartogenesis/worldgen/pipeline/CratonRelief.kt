package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.GroundDiscMean
import com.cartogenesis.worldgen.math.GroundDiscMeanInputs
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.sqrt

/**
 * Everything the crust's relief pass reads, flattened for a device: the base relief's shape and its
 * two bands about the craton's flexural wavelength, the profile and shares that weigh them, one
 * entry per cell, row-major, and the deviations in meters each carries. Built by
 * [CratonRelief.inputs].
 */
class CratonReliefInputs internal constructor(
    val mapColumns: Int,
    val mapRows: Int,
    /** The base relief's shape, the noise broader than the texture's corner, as a standard score. */
    val shapeNoise: FloatArray,
    /** The shape's held band, between the texture's corner and the craton's flexural wavelength, as a standard score of its own. */
    val heldNoise: FloatArray,
    /** The shape's long band, broader than the craton's flexural wavelength, as a standard score of its own. */
    val longNoise: FloatArray,
    /** How far in from its crust's edge each cell is, 0 at the edge and toward 1 in a craton ([PlateStage.cratonInteriorShare]). */
    val interiorShare: FloatArray,
    /** The cell's share of continental crust, 0 to 1. */
    val continentalShare: FloatArray,
    /** How much of the cell a present belt's stamp makes orogenic, 0 to 1. */
    val orogenShare: FloatArray,
    /** The deviations, meters: the margin's, the craton's held and long bands', the ocean floor's and a stamped belt's. */
    val marginReliefMetres: Float,
    val heldBandMetres: Float,
    val longBandMetres: Float,
    val oceanicReliefMetres: Float,
    val orogenReliefMetres: Float
)

/**
 * The base relief the crust carries, cell by cell, in meters: the shape of the country before the
 * belts are laid on it (docs/DESIGN_LEDGER.md, CP2).
 *
 * At a continent's margin the shape carries the margin's one deviation over every wavelength
 * (`TectonicsConfig.marginReliefStandardDeviationMetres`). Inside a craton it is parted at the
 * craton's flexural wavelength (`PlateStage.cratonFlexuralWavelengthKm`): the band narrower than
 * that, which a stiff plate holds up, carries `TectonicsConfig.cratonHeldBandMetres`, and the band
 * broader, which the mantle carries, `TectonicsConfig.cratonLongBandMetres`, each Earth's shields'
 * measured spread in it. The two are joined by the craton's profile, `w` the interior share, as the
 * one figure always was, so the margin's own field is untouched and nothing draws a ring:
 * `crust = (1 - w) * shape * margin + w * (held * heldBand + long * longBand)`. The ocean floor and a
 * stamped belt keep the shape at their own deviations, by the cell's shares, as before.
 *
 * A cell an invocation with nothing shared between them, so the plate stage offers the pass to the
 * crust's card ([CrustMapAccelerator.cratonRelief]) as it does the belts' and the sediment's. The
 * processor's [readOnProcessor] is the reference, and a device is held to it by [CratonReliefParity].
 * The bands are parted before it by a disc mean on the ground ([GroundDiscMean]), a window and not a
 * cell's own arithmetic, which the stage offers on the same seam (`CrustMapAccelerator.groundDiscMean`)
 * and the processor runs today.
 */
internal object CratonRelief {

    /**
     * The long band's pass on [config]'s map: [shapeNoise] and the disc that parts it, half the
     * craton's flexural wavelength on the ground ([GroundDiscMean]), flattened for the device the
     * plate stage offers it to (`CrustMapAccelerator.groundDiscMean`).
     */
    fun longBandInputs(config: WorldGenConfig, shapeNoise: FloatArray): GroundDiscMeanInputs =
        GroundDiscMeanInputs(
            config.width, config.height, config.cellWidthKm, config.cellHeightKm,
            PlateStage.cratonFlexuralWavelengthKm(config) / 2.0, shapeNoise
        )

    /**
     * The inputs on [config]'s map, the long band read on the processor ([longBandInputs]).
     */
    fun inputs(
        config: WorldGenConfig,
        shapeNoise: FloatArray,
        interiorShare: FloatArray,
        continentalShare: FloatArray,
        orogenShare: FloatArray
    ): CratonReliefInputs =
        inputs(config, shapeNoise, longBandInputs(config, shapeNoise).readOnProcessor(), interiorShare, continentalShare, orogenShare)

    /**
     * The inputs on [config]'s map: [shapeNoise] parted into its held and long bands, [longBand] the
     * shape's disc mean on the ground half the craton's flexural wavelength round each cell
     * ([longBandInputs]), each band divided by its own deviation over the map so the figures it is
     * given are the deviations it carries, as the texture's is.
     */
    fun inputs(
        config: WorldGenConfig,
        shapeNoise: FloatArray,
        longBand: FloatArray,
        interiorShare: FloatArray,
        continentalShare: FloatArray,
        orogenShare: FloatArray
    ): CratonReliefInputs {
        val tectonics = config.tectonics
        val held = FloatArray(shapeNoise.size) { shapeNoise[it] - longBand[it] }
        return CratonReliefInputs(
            mapColumns = config.width,
            mapRows = config.height,
            shapeNoise = shapeNoise,
            heldNoise = toUnitDeviation(held),
            longNoise = toUnitDeviation(longBand.copyOf()),
            interiorShare = interiorShare,
            continentalShare = continentalShare,
            orogenShare = orogenShare,
            marginReliefMetres = tectonics.marginReliefStandardDeviationMetres,
            heldBandMetres = tectonics.cratonHeldBandMetres,
            longBandMetres = tectonics.cratonLongBandMetres,
            oceanicReliefMetres = tectonics.oceanicReliefStandardDeviationMetres,
            orogenReliefMetres = tectonics.orogenReliefStandardDeviationMetres
        )
    }

    /** The base relief on every cell, meters, on the processor: the reference a device is held to. */
    fun readOnProcessor(inputs: CratonReliefInputs): FloatArray = FloatArray(inputs.mapColumns * inputs.mapRows) { cell ->
        reliefMetres(
            inputs.shapeNoise[cell], inputs.heldNoise[cell], inputs.longNoise[cell],
            inputs.interiorShare[cell], inputs.continentalShare[cell], inputs.orogenShare[cell], inputs
        )
    }

    /** One cell's base relief, meters, in the order of operations the device's pass keeps. */
    fun reliefMetres(
        shape: Float,
        held: Float,
        long: Float,
        interior: Float,
        share: Float,
        orogen: Float,
        inputs: CratonReliefInputs
    ): Float {
        val crustMetres = (1f - interior) * inputs.marginReliefMetres * shape +
            interior * (held * inputs.heldBandMetres + long * inputs.longBandMetres)
        val oceanMetres = inputs.oceanicReliefMetres * shape
        return oceanMetres + share * (crustMetres - oceanMetres) + orogen * inputs.orogenReliefMetres * shape
    }

    /**
     * The most a cell's relief can be out by in single precision, meters, as a share of its terms'
     * own sizes: what [CratonReliefParity] holds a device to.
     */
    fun magnitudeMetres(cell: Int, inputs: CratonReliefInputs): Double {
        val shape = kotlin.math.abs(inputs.shapeNoise[cell].toDouble())
        val interior = inputs.interiorShare[cell].toDouble()
        val crust = (1.0 - interior) * inputs.marginReliefMetres * shape +
            interior * (kotlin.math.abs(inputs.heldNoise[cell].toDouble()) * inputs.heldBandMetres +
                kotlin.math.abs(inputs.longNoise[cell].toDouble()) * inputs.longBandMetres)
        val ocean = inputs.oceanicReliefMetres * shape
        return ocean + inputs.continentalShare[cell] * (crust + ocean) + inputs.orogenShare[cell] * inputs.orogenReliefMetres * shape
    }

    /** [values] divided by their deviation about their mean; a field with none comes back as it is. */
    private fun toUnitDeviation(values: FloatArray): FloatArray {
        var sum = 0.0
        for (value in values) sum += value.toDouble()
        val mean = sum / values.size
        var squares = 0.0
        for (value in values) {
            val offset = value.toDouble() - mean
            squares += offset * offset
        }
        val deviation = sqrt(squares / values.size).toFloat()
        if (deviation <= 0f) return values
        for (cell in values.indices) values[cell] /= deviation
        return values
    }
}

/**
 * The craton's relief as it was drawn before CP2, for the guards alone: the base relief's shape at
 * one deviation over every wavelength inside a craton, [oneFigureMetres], with no part at the
 * flexural wavelength. No world is made with it; the clauses that hold a craton's relief by band
 * and its interiors' drowning to Earth's are shown failing on it (docs/DESIGN_LEDGER.md, CP2).
 */
internal class CratonReliefSeam(val oneFigureMetres: Float = HEAD_CRATON_RELIEF_METRES) {
    companion object {
        /**
         * The figure the craton carried until CP2: Earth's nine shields' land pooled over every
         * wavelength, 386 m (docs/DESIGN_LEDGER.md, TH1-3).
         */
        const val HEAD_CRATON_RELIEF_METRES = 386f

        /**
         * The base relief's regional floor until CP2 (`TerrainConfig.regionalReliefShare`): a
         * control's settings carry it with the seam to draw the ground as it was drawn then.
         */
        const val HEAD_REGIONAL_RELIEF_SHARE = 0.16
    }
}
