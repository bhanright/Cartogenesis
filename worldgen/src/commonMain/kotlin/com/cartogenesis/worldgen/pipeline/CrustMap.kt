package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.GroundDiscMeanInputs
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.noise.SphereNoise
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The tectonic history's crust read onto the map, one entry per map cell, row-major.
 *
 * [continentalShare] is the crust's mixture, 0 ocean floor to 1 continent; [thicknessKm] and
 * [excessKm] are the continent's crust where there is any (the standard column where there is
 * none), the second the part orogeny piled on; [seafloorAgeMyr] the ocean floor's age where there
 * is any. [crustAgeMyr] is the crust's apparent age, the mean of its record, Myr: on a continent the
 * mixture of its protolith's age and its reworking's, on the ocean floor the floor's own age; beside
 * it [reworkedShare] and [reworkedMomentMyr], the share of the record the history reworked and that
 * share's moment, Myr, each the kernel's mean over the cell with nothing on the floor's points, so
 * the protolith's moment is `crustAgeMyr - reworkedMomentMyr` ([CrustReworking]). [riftAgeMyr] is when it
 * was stretched (-1 where never), [backArcAgeMyr] how long since it last stood behind a live
 * trench (0 where its trench is live, -1 where never), [orogenyKind] an [OrogenyKind] ordinal, [terrane] the craton,
 * microcontinent or arc a continent began as (-1 for ocean floor), [plateId] the present plate.
 * [windowTectonicKm], [windowWearKm], [windowOnsetMyrAgo] (-1 where nothing thickened) and
 * [presentThickeningKmPerMyr] are the continent's exposure-window books ([CrustHistory]);
 * [strikeEastEast], [strikeEastNorth] and [strikeNorthNorth] the orogenic excess's gradient tensor
 * in the cell's own east and north, km² per km².
 */
internal class CrustOnMap(
    val continentalShare: FloatArray,
    val thicknessKm: FloatArray,
    val excessKm: FloatArray,
    val seafloorAgeMyr: FloatArray,
    val crustAgeMyr: FloatArray,
    val reworkedShare: FloatArray,
    val reworkedMomentMyr: FloatArray,
    val riftAgeMyr: FloatArray,
    val backArcAgeMyr: FloatArray,
    val orogenyKind: IntArray,
    val terrane: IntArray,
    val plateId: IntArray,
    val windowTectonicKm: FloatArray,
    val windowWearKm: FloatArray,
    val windowOnsetMyrAgo: FloatArray,
    val presentThickeningKmPerMyr: FloatArray,
    val strikeEastEast: FloatArray,
    val strikeEastNorth: FloatArray,
    val strikeNorthNorth: FloatArray
)

/**
 * Somewhere other than the processor to read the history's crust onto the map.
 *
 * The pass is per map cell — find the history's points near the cell, weigh them, sum — with no
 * dependence between cells, which is work a graphics card does well, and at 1,024 rows it is two
 * million cells. As with the ocean and the atmosphere, the engine knows nothing about how that is
 * done: this interface is the seam, and the implementation lives with the front end that has the
 * platform's graphics API.
 *
 * **The processor's [CrustMap.read] is the reference.** Anything implementing this is held to its
 * answer by a test, within a stated tolerance: the card sums in single precision, so it does not
 * promise the last bit ([CrustMapParity], `GpuCrustMapTest`).
 *
 * The engine hands it to the plate stage through the same switch as the other cards
 * (`ErosionConfig.acceleration`); the history's own steps stay on the processor, and moving them is
 * TH1-4's (docs/DESIGN_LEDGER.md, TH1-1).
 */
interface CrustMapAccelerator {

    /** Shown to the user, so it should name the actual device where that is knowable. */
    val name: String

    /**
     * [CrustMap.read] of [inputs] on the device, or null if this accelerator cannot do the job
     * after all, in which case the caller runs the processor's. Returning null is a normal outcome.
     */
    suspend fun read(inputs: CrustMapInputs): CrustMapOutputs?

    /**
     * The belts' map pass ([BeltFields.readOnProcessor]) of [inputs] on the device, or null if this
     * accelerator cannot do the job, in which case the caller runs the processor's. The plate
     * stage's other per-cell pass, on the same seam (docs/DESIGN_LEDGER.md, TH1-2).
     */
    suspend fun beltFields(inputs: BeltFieldInputs): BeltFieldOutputs? = null

    /**
     * The pelagic sediment's lift of the ocean floor ([SeafloorSediment.readOnProcessor]) of
     * [inputs] on the device, meters a cell, or null if this accelerator cannot do the job, in which
     * case the caller runs the processor's. The plate stage's third per-cell pass, on the same seam
     * (docs/DESIGN_LEDGER.md, TH1-3).
     */
    suspend fun seafloorSediment(inputs: SeafloorSedimentInputs): FloatArray? = null

    /**
     * The crust's base relief ([CratonRelief.readOnProcessor]) of [inputs] on the device, meters a
     * cell, or null if this accelerator cannot do the job, in which case the caller runs the
     * processor's. The plate stage's fourth per-cell pass, on the same seam (docs/DESIGN_LEDGER.md, CP2).
     */
    suspend fun cratonRelief(inputs: CratonReliefInputs): FloatArray? = null

    /**
     * The disc mean on the ground that parts the craton's base relief into its bands
     * ([GroundDiscMeanInputs.readOnProcessor], `CratonRelief.longBandInputs`) on the device, a cell
     * of the field's long band, or null if this accelerator cannot do the job, in which case the
     * caller runs the processor's. Offered on the same seam as the stage's per-cell passes; no device
     * takes it yet, and one that does is held to the processor's answer as they are
     * (docs/DESIGN_LEDGER.md, CP2; docs/TODO.md).
     */
    suspend fun groundDiscMean(inputs: GroundDiscMeanInputs): FloatArray? = null
}

/**
 * Everything the map pass reads, flattened for a device: the history's points and their fields, the
 * lattice's search bins, the noises' permutation tables, and the map's size. Built by
 * [CrustMap.inputs]; every array is the history's, in its own order.
 */
class CrustMapInputs internal constructor(
    val mapColumns: Int,
    val mapRows: Int,
    val radiusKm: Double,
    val spacingRadians: Double,
    /** The history's points, x, y, z interleaved. */
    val pointXyz: DoubleArray,
    val pointContinental: IntArray,
    val pointPlate: IntArray,
    val pointThicknessKm: FloatArray,
    val pointExcessKm: FloatArray,
    val pointFormedMyrAgo: FloatArray,
    /** The apparent age, Myr: a continent's mixture ([CrustReworking]), the floor's own age on the floor. */
    val pointCrustAgeMyr: FloatArray,
    /** The reworked share and its moment, Myr, a continent's; nothing on the floor. */
    val pointReworkedShare: FloatArray,
    val pointReworkedMomentMyr: FloatArray,
    /** Rift age where stretched, -1 where never: a device has no NaN it can be trusted with. */
    val pointRiftMyrAgo: FloatArray,
    /** When the point last stood in a live back-arc, Myr ago, -1 where never. */
    val pointBackArcMyrAgo: FloatArray,
    val pointOrogenyKind: IntArray,
    val pointTerrane: IntArray,
    /** The exposure window's books at each point: tectonic change and wear, km; onset, Myr ago, -1 where none; the present rate, km per Myr. */
    val pointWindowTectonicKm: FloatArray,
    val pointWindowWearKm: FloatArray,
    val pointWindowOnsetMyrAgo: FloatArray,
    val pointPresentThickeningKmPerMyr: FloatArray,
    /** The strike tensor's six components at each point, six to a point in [CrustHistory.strikeTensor]'s order. */
    val pointStrikeTensor: FloatArray,
    val bandCount: Int,
    val binsInBand: IntArray,
    val firstBinOfBand: IntArray,
    val binStart: IntArray,
    val binPoints: IntArray,
    /** The warp's three noises' and the margin noise's permutation tables, 512 entries each, in that order. */
    val permutations: IntArray,
    val standardThicknessKm: Float,
    /** The kernel's Gaussian spread and how far it is read, radians on the sphere. */
    val kernelSpreadRadians: Double,
    val kernelReachRadians: Double,
    /** How far the reading place is moved, radians, and the warp noise's longest wavelength and octaves. */
    val warpRadians: Double,
    val warpWavelengthKm: Double,
    val warpOctaves: Int,
    /** The margin's roughening: its amplitude in share, its noise's longest wavelength, octaves and persistence. */
    val marginRoughness: Float,
    val marginWavelengthKm: Double,
    val marginOctaves: Int,
    val marginPersistence: Double,
    /** More plates than ever lie within the kernel's reach of one cell. */
    val maxPlatesNear: Int
)

/** What the map pass writes, one entry per map cell, row-major: [CrustOnMap]'s fields, rift age, back-arc age and onset -1 where never. */
class CrustMapOutputs(
    val continentalShare: FloatArray,
    val thicknessKm: FloatArray,
    val excessKm: FloatArray,
    val seafloorAgeMyr: FloatArray,
    val crustAgeMyr: FloatArray,
    val reworkedShare: FloatArray,
    val reworkedMomentMyr: FloatArray,
    val riftAgeMyr: FloatArray,
    val backArcAgeMyr: FloatArray,
    val orogenyKind: IntArray,
    val terrane: IntArray,
    val plateId: IntArray,
    val windowTectonicKm: FloatArray,
    val windowWearKm: FloatArray,
    val windowOnsetMyrAgo: FloatArray,
    val presentThickeningKmPerMyr: FloatArray,
    val strikeEastEast: FloatArray,
    val strikeEastNorth: FloatArray,
    val strikeNorthNorth: FloatArray
)

/**
 * The history's crust read onto the map grid.
 *
 * Each map cell weighs the history's points within [KERNEL_REACH_SPACINGS] of it by a Gaussian of
 * their distance on the sphere, [KERNEL_SPREAD_SPACINGS] of the history's spacing, and reads every
 * field as the weighted mean of the points that carry it: the continental share over all of them,
 * the continent's thickness over its continental points and the floor's age over its oceanic ones;
 * a category (the plate, the kind of orogeny, the terrane) from whichever weighs most. A kernel
 * round on the sphere has no preferred bearing, so the history's lattice does not show through as a
 * grid of its own (docs/CONVENTIONS.md, rule 13), and the map is the same at every grid, drawn
 * finer.
 *
 * The place each cell reads at is moved by a noise on the sphere a few tenths of the history's
 * spacing, and the crust's mixture is roughened inside its own margin by another, as
 * `TectonicsConfig.marginRoughness` sets: what the history resolves is a coast's shape at its 80 km
 * spacing, and below that a coast and a plate boundary are as ragged as their rock.
 */
internal object CrustMap {

    fun read(config: WorldGenConfig, history: CrustHistory): CrustOnMap = onMap(readOnProcessor(inputs(config, history)))

    /** [read] on [accelerator]'s device, or null if it declined, in which case the caller reads on the processor. */
    suspend fun readOn(accelerator: CrustMapAccelerator, config: WorldGenConfig, history: CrustHistory): CrustOnMap? =
        accelerator.read(inputs(config, history))?.let { onMap(it) }

    private fun onMap(outputs: CrustMapOutputs): CrustOnMap =
        CrustOnMap(
            continentalShare = outputs.continentalShare,
            thicknessKm = outputs.thicknessKm,
            excessKm = outputs.excessKm,
            seafloorAgeMyr = outputs.seafloorAgeMyr,
            crustAgeMyr = outputs.crustAgeMyr,
            reworkedShare = outputs.reworkedShare,
            reworkedMomentMyr = outputs.reworkedMomentMyr,
            riftAgeMyr = outputs.riftAgeMyr,
            backArcAgeMyr = outputs.backArcAgeMyr,
            orogenyKind = outputs.orogenyKind,
            terrane = outputs.terrane,
            plateId = outputs.plateId,
            windowTectonicKm = outputs.windowTectonicKm,
            windowWearKm = outputs.windowWearKm,
            windowOnsetMyrAgo = outputs.windowOnsetMyrAgo,
            presentThickeningKmPerMyr = outputs.presentThickeningKmPerMyr,
            strikeEastEast = outputs.strikeEastEast,
            strikeEastNorth = outputs.strikeEastNorth,
            strikeNorthNorth = outputs.strikeNorthNorth
        )

    /** The map pass's inputs for [history] on [config]'s grid. */
    fun inputs(config: WorldGenConfig, history: CrustHistory): CrustMapInputs {
        val sphere = history.sphere
        val count = sphere.cellCount
        val xyz = DoubleArray(3 * count)
        for (point in 0 until count) {
            xyz[3 * point] = sphere.x[point]
            xyz[3 * point + 1] = sphere.y[point]
            xyz[3 * point + 2] = sphere.z[point]
        }
        val noises = (0 until NOISES).map { SphereNoise(config.seed * NOISE_STREAM + it) }
        val permutations = IntArray(NOISES * SphereNoise.PERMUTATION_ENTRIES)
        noises.forEachIndexed { index, noise -> noise.permutationTable().copyInto(permutations, index * SphereNoise.PERMUTATION_ENTRIES) }
        return CrustMapInputs(
            mapColumns = config.width,
            mapRows = config.height,
            radiusKm = sphere.radiusKm,
            spacingRadians = sphere.spacingRadians,
            pointXyz = xyz,
            pointContinental = IntArray(count) { if (history.continental[it]) 1 else 0 },
            pointPlate = history.plateOf.copyOf(),
            pointThicknessKm = FloatArray(count) { history.baseKm[it] + history.excessKm[it] },
            pointExcessKm = history.excessKm.copyOf(),
            pointFormedMyrAgo = history.formedMyrAgo.copyOf(),
            pointCrustAgeMyr = FloatArray(count) {
                if (history.continental[it]) (1f - history.reworkedShare[it]) * history.formedMyrAgo[it] + history.reworkedMomentMyr[it]
                else history.formedMyrAgo[it]
            },
            pointReworkedShare = FloatArray(count) { if (history.continental[it]) history.reworkedShare[it] else 0f },
            pointReworkedMomentMyr = FloatArray(count) { if (history.continental[it]) history.reworkedMomentMyr[it] else 0f },
            pointRiftMyrAgo = FloatArray(count) { if (history.riftMyrAgo[it].isNaN()) -1f else history.riftMyrAgo[it] },
            pointBackArcMyrAgo = FloatArray(count) { if (history.backArcMyrAgo[it].isNaN()) -1f else history.backArcMyrAgo[it] },
            pointOrogenyKind = history.orogenyKind.copyOf(),
            pointTerrane = history.terrane.copyOf(),
            pointWindowTectonicKm = history.windowTectonicKm.copyOf(),
            pointWindowWearKm = history.windowWearKm.copyOf(),
            pointWindowOnsetMyrAgo = history.windowOnsetMyrAgo.copyOf(),
            pointPresentThickeningKmPerMyr = history.presentThickeningKmPerMyr.copyOf(),
            pointStrikeTensor = FloatArray(STRIKE_COMPONENTS * count) { history.strikeTensor[it % STRIKE_COMPONENTS][it / STRIKE_COMPONENTS] },
            bandCount = sphere.bandCount,
            binsInBand = sphere.binsInBand.copyOf(),
            firstBinOfBand = sphere.firstBinOfBand.copyOf(),
            binStart = sphere.binStart.copyOf(),
            binPoints = sphere.binPoints.copyOf(),
            permutations = permutations,
            standardThicknessKm = config.isostasy.continentalCrustThicknessKm,
            kernelSpreadRadians = KERNEL_SPREAD_SPACINGS * sphere.spacingRadians,
            kernelReachRadians = KERNEL_REACH_SPACINGS * sphere.spacingRadians,
            warpRadians = WARP_SPACINGS * sphere.spacingRadians,
            warpWavelengthKm = WARP_WAVELENGTH_SPACINGS * sphere.spacingKm,
            warpOctaves = WARP_OCTAVES,
            marginRoughness = config.tectonics.marginRoughness,
            marginWavelengthKm = MARGIN_WAVELENGTH_KM,
            marginOctaves = MARGIN_OCTAVES,
            marginPersistence = SphereNoise.EARTH_OUTLINE_PERSISTENCE,
            maxPlatesNear = MAX_PLATES_NEAR
        )
    }

    /** The processor's map pass: the reference every accelerator is held to. */
    fun readOnProcessor(inputs: CrustMapInputs): CrustMapOutputs {
        val columns = inputs.mapColumns
        val rows = inputs.mapRows
        val cells = columns * rows
        val share = FloatArray(cells)
        val thickness = FloatArray(cells)
        val excess = FloatArray(cells)
        val floorAge = FloatArray(cells)
        val crustAge = FloatArray(cells)
        val reworkedShare = FloatArray(cells)
        val reworkedMoment = FloatArray(cells)
        val riftAge = FloatArray(cells)
        val backArcAge = FloatArray(cells)
        val kind = IntArray(cells)
        val terrane = IntArray(cells)
        val plate = IntArray(cells)
        val windowTectonic = FloatArray(cells)
        val windowWear = FloatArray(cells)
        val windowOnset = FloatArray(cells)
        val presentRate = FloatArray(cells)
        val strikeEastEast = FloatArray(cells)
        val strikeEastNorth = FloatArray(cells)
        val strikeNorthNorth = FloatArray(cells)
        val noises = Array(NOISES) { SphereNoise.fromTable(inputs.permutations, it * SphereNoise.PERMUTATION_ENTRIES) }
        val spread = inputs.kernelSpreadRadians
        val reach = inputs.kernelReachRadians
        val warpRadians = inputs.warpRadians
        val radiusKm = inputs.radiusKm
        val warpWavelengthKm = inputs.warpWavelengthKm
        val warpOctaves = inputs.warpOctaves
        val marginRoughness = inputs.marginRoughness
        val maxPlatesNear = inputs.maxPlatesNear
        parallelChunks(0, rows) { fromRow, toRow ->
            val votePlate = IntArray(maxPlatesNear)
            val voteWeight = DoubleArray(maxPlatesNear)
            for (row in fromRow until toRow) {
                val latitude = PI / 2 - (row + 0.5) / rows * PI
                for (column in 0 until columns) {
                    val cell = row * columns + column
                    val longitude = (column + 0.5) / columns * 2.0 * PI
                    val px = cos(latitude) * cos(longitude)
                    val py = cos(latitude) * sin(longitude)
                    val pz = sin(latitude)
                    // Where the cell reads: moved a few tenths of the history's spacing by a noise
                    // on the sphere, so a boundary between two of its points is not a straight cut.
                    var qx = px + warpRadians * noises[WARP_X].fbmOnSphere(px, py, pz, radiusKm, warpWavelengthKm, warpOctaves)
                    var qy = py + warpRadians * noises[WARP_Y].fbmOnSphere(px, py, pz, radiusKm, warpWavelengthKm, warpOctaves)
                    var qz = pz + warpRadians * noises[WARP_Z].fbmOnSphere(px, py, pz, radiusKm, warpWavelengthKm, warpOctaves)
                    val length = sqrt(qx * qx + qy * qy + qz * qz)
                    qx /= length; qy /= length; qz /= length

                    var weightSum = 0.0
                    var continentWeight = 0.0
                    var thicknessSum = 0.0
                    var excessSum = 0.0
                    var oceanWeight = 0.0
                    var floorAgeSum = 0.0
                    var crustAgeSum = 0.0
                    var reworkedShareSum = 0.0
                    var reworkedMomentSum = 0.0
                    var riftWeight = 0.0
                    var riftSum = 0.0
                    var backArcWeight = 0.0
                    var backArcSum = 0.0
                    var windowTectonicSum = 0.0
                    var windowWearSum = 0.0
                    var presentRateSum = 0.0
                    var onsetWeight = 0.0
                    var onsetSum = 0.0
                    var txx = 0.0; var txy = 0.0; var txz = 0.0; var tyy = 0.0; var tyz = 0.0; var tzz = 0.0
                    var heaviest = -1
                    var heaviestWeight = -1.0
                    var votes = 0
                    forEachPointWithin(inputs, qx, qy, qz, reach) { point, angle ->
                        val weight = exp(-(angle / spread) * (angle / spread))
                        weightSum += weight
                        crustAgeSum += weight * inputs.pointCrustAgeMyr[point]
                        reworkedShareSum += weight * inputs.pointReworkedShare[point]
                        reworkedMomentSum += weight * inputs.pointReworkedMomentMyr[point]
                        val tensor = STRIKE_COMPONENTS * point
                        txx += weight * inputs.pointStrikeTensor[tensor]
                        txy += weight * inputs.pointStrikeTensor[tensor + 1]
                        txz += weight * inputs.pointStrikeTensor[tensor + 2]
                        tyy += weight * inputs.pointStrikeTensor[tensor + 3]
                        tyz += weight * inputs.pointStrikeTensor[tensor + 4]
                        tzz += weight * inputs.pointStrikeTensor[tensor + 5]
                        if (inputs.pointContinental[point] == 1) {
                            continentWeight += weight
                            thicknessSum += weight * inputs.pointThicknessKm[point]
                            excessSum += weight * inputs.pointExcessKm[point]
                            windowTectonicSum += weight * inputs.pointWindowTectonicKm[point]
                            windowWearSum += weight * inputs.pointWindowWearKm[point]
                            presentRateSum += weight * inputs.pointPresentThickeningKmPerMyr[point]
                            if (inputs.pointWindowOnsetMyrAgo[point] >= 0f) {
                                onsetWeight += weight
                                onsetSum += weight * inputs.pointWindowOnsetMyrAgo[point]
                            }
                        } else {
                            oceanWeight += weight
                            floorAgeSum += weight * inputs.pointFormedMyrAgo[point]
                        }
                        if (inputs.pointRiftMyrAgo[point] >= 0f) {
                            riftWeight += weight
                            riftSum += weight * inputs.pointRiftMyrAgo[point]
                        }
                        if (inputs.pointBackArcMyrAgo[point] >= 0f) {
                            backArcWeight += weight
                            backArcSum += weight * inputs.pointBackArcMyrAgo[point]
                        }
                        if (weight > heaviestWeight) {
                            heaviestWeight = weight
                            heaviest = point
                        }
                        val pointPlate = inputs.pointPlate[point]
                        var slot = -1
                        for (index in 0 until votes) if (votePlate[index] == pointPlate) slot = index
                        if (slot < 0 && votes < maxPlatesNear) {
                            slot = votes++
                            votePlate[slot] = pointPlate
                            voteWeight[slot] = 0.0
                        }
                        if (slot >= 0) voteWeight[slot] += weight
                    }
                    if (heaviest < 0) {
                        // Only where the lattice is sparser than its covering radius, which it never is.
                        heaviest = nearestPoint(inputs, qx, qy, qz)
                        weightSum = 1.0
                        if (inputs.pointContinental[heaviest] == 1) continentWeight = 1.0 else oceanWeight = 1.0
                        thicknessSum = inputs.pointThicknessKm[heaviest].toDouble()
                        excessSum = inputs.pointExcessKm[heaviest].toDouble()
                        windowTectonicSum = inputs.pointWindowTectonicKm[heaviest].toDouble()
                        windowWearSum = inputs.pointWindowWearKm[heaviest].toDouble()
                        presentRateSum = inputs.pointPresentThickeningKmPerMyr[heaviest].toDouble()
                        if (inputs.pointWindowOnsetMyrAgo[heaviest] >= 0f) {
                            onsetWeight = continentWeight
                            onsetSum = continentWeight * inputs.pointWindowOnsetMyrAgo[heaviest]
                        }
                        val tensor = STRIKE_COMPONENTS * heaviest
                        txx = inputs.pointStrikeTensor[tensor].toDouble(); txy = inputs.pointStrikeTensor[tensor + 1].toDouble()
                        txz = inputs.pointStrikeTensor[tensor + 2].toDouble(); tyy = inputs.pointStrikeTensor[tensor + 3].toDouble()
                        tyz = inputs.pointStrikeTensor[tensor + 4].toDouble(); tzz = inputs.pointStrikeTensor[tensor + 5].toDouble()
                        floorAgeSum = inputs.pointFormedMyrAgo[heaviest].toDouble()
                        crustAgeSum = inputs.pointCrustAgeMyr[heaviest].toDouble()
                        reworkedShareSum = inputs.pointReworkedShare[heaviest].toDouble()
                        reworkedMomentSum = inputs.pointReworkedMomentMyr[heaviest].toDouble()
                        votes = 1
                        votePlate[0] = inputs.pointPlate[heaviest]
                        voteWeight[0] = 1.0
                    }
                    var mixture = continentWeight / weightSum
                    // Roughened inside the margin and nowhere else: `4 s (1 - s)` is nothing where
                    // the crust is one thing or the other.
                    val band = 4.0 * mixture * (1.0 - mixture)
                    if (band > 0.0) {
                        mixture += marginRoughness * band *
                            noises[MARGIN].fbmOnSphere(
                                px, py, pz, radiusKm, inputs.marginWavelengthKm, inputs.marginOctaves, inputs.marginPersistence
                            )
                    }
                    share[cell] = mixture.coerceIn(0.0, 1.0).toFloat()
                    thickness[cell] = if (continentWeight > 0.0) (thicknessSum / continentWeight).toFloat() else inputs.standardThicknessKm
                    excess[cell] = if (continentWeight > 0.0) (excessSum / continentWeight).toFloat() else 0f
                    floorAge[cell] = if (oceanWeight > 0.0) (floorAgeSum / oceanWeight).toFloat()
                    else inputs.pointFormedMyrAgo[heaviest]
                    crustAge[cell] = (crustAgeSum / weightSum).toFloat()
                    reworkedShare[cell] = (reworkedShareSum / weightSum).toFloat()
                    reworkedMoment[cell] = (reworkedMomentSum / weightSum).toFloat()
                    riftAge[cell] = if (riftWeight * 2 >= weightSum) (riftSum / riftWeight).toFloat() else -1f
                    backArcAge[cell] = if (backArcWeight * 2 >= weightSum) (backArcSum / backArcWeight).toFloat() else -1f
                    kind[cell] = inputs.pointOrogenyKind[heaviest]
                    terrane[cell] = inputs.pointTerrane[heaviest]
                    if (continentWeight > 0.0) {
                        windowTectonic[cell] = (windowTectonicSum / continentWeight).toFloat()
                        windowWear[cell] = (windowWearSum / continentWeight).toFloat()
                        presentRate[cell] = (presentRateSum / continentWeight).toFloat()
                    }
                    windowOnset[cell] = if (continentWeight > 0.0 && onsetWeight * 2 >= continentWeight) (onsetSum / onsetWeight).toFloat() else -1f
                    // The tensor in the cell's own east and north, the frame a map direction is read in.
                    val eastX = -sin(longitude)
                    val eastY = cos(longitude)
                    val northX = -sin(latitude) * cos(longitude)
                    val northY = -sin(latitude) * sin(longitude)
                    val northZ = cos(latitude)
                    strikeEastEast[cell] = ((txx * eastX * eastX + 2 * txy * eastX * eastY + tyy * eastY * eastY) / weightSum).toFloat()
                    strikeEastNorth[cell] = ((txx * eastX * northX + txy * (eastX * northY + eastY * northX) + txz * eastX * northZ +
                        tyy * eastY * northY + tyz * eastY * northZ) / weightSum).toFloat()
                    strikeNorthNorth[cell] = ((txx * northX * northX + tyy * northY * northY + tzz * northZ * northZ +
                        2 * (txy * northX * northY + txz * northX * northZ + tyz * northY * northZ)) / weightSum).toFloat()
                    var winner = 0
                    for (index in 1 until votes) {
                        if (voteWeight[index] > voteWeight[winner] ||
                            (voteWeight[index] == voteWeight[winner] && votePlate[index] < votePlate[winner])
                        ) winner = index
                    }
                    plate[cell] = votePlate[winner]
                }
            }
        }
        return CrustMapOutputs(
            share, thickness, excess, floorAge, crustAge, reworkedShare, reworkedMoment, riftAge, backArcAge, kind, terrane, plate,
            windowTectonic, windowWear, windowOnset, presentRate, strikeEastEast, strikeEastNorth, strikeNorthNorth
        )
    }

    /**
     * Calls [visit] with every history point within [reachRadians] of the unit vector and its angle
     * from it, by the lattice's latitude bands and longitude bins: [FibonacciSphere.forEachWithin]'s
     * search, on the flattened arrays a device reads.
     */
    private inline fun forEachPointWithin(
        inputs: CrustMapInputs,
        unitX: Double,
        unitY: Double,
        unitZ: Double,
        reachRadians: Double,
        visit: (point: Int, angle: Double) -> Unit
    ) {
        val bandHeight = PI / inputs.bandCount
        val colatitude = kotlin.math.acos(unitZ.coerceIn(-1.0, 1.0))
        val firstBand = ((colatitude - reachRadians) / bandHeight).toInt().coerceIn(0, inputs.bandCount - 1)
        val lastBand = ((colatitude + reachRadians) / bandHeight).toInt().coerceIn(0, inputs.bandCount - 1)
        var longitude = kotlin.math.atan2(unitY, unitX)
        if (longitude < 0.0) longitude += 2.0 * PI
        val centerSine = sin(colatitude)
        val reachSine = sin(reachRadians)
        val wholeRing = colatitude - reachRadians <= 0.0 || colatitude + reachRadians >= PI || centerSine <= reachSine
        val halfWidth = if (wholeRing) PI else kotlin.math.asin(reachSine / centerSine)
        val minimumCosine = cos(reachRadians)
        for (band in firstBand..lastBand) {
            val bins = inputs.binsInBand[band]
            val first = inputs.firstBinOfBand[band]
            val binWidth = 2.0 * PI / bins
            val lowBin = kotlin.math.floor((longitude - halfWidth) / binWidth).toInt()
            val highBin = kotlin.math.floor((longitude + halfWidth) / binWidth).toInt()
            val span = if (wholeRing || bins <= 3 || highBin - lowBin + 1 >= bins) bins else highBin - lowBin + 1
            val start = if (span == bins) 0 else lowBin
            for (step in 0 until span) {
                val bin = first + (start + step).mod(bins)
                for (index in inputs.binStart[bin] until inputs.binStart[bin + 1]) {
                    val point = inputs.binPoints[index]
                    val cosine = inputs.pointXyz[3 * point] * unitX + inputs.pointXyz[3 * point + 1] * unitY +
                        inputs.pointXyz[3 * point + 2] * unitZ
                    if (cosine < minimumCosine) continue
                    visit(point, kotlin.math.acos(cosine.coerceIn(-1.0, 1.0)))
                }
            }
        }
    }

    private fun nearestPoint(inputs: CrustMapInputs, unitX: Double, unitY: Double, unitZ: Double): Int {
        var best = 0
        var bestCosine = -2.0
        for (point in 0 until inputs.pointPlate.size) {
            val cosine = inputs.pointXyz[3 * point] * unitX + inputs.pointXyz[3 * point + 1] * unitY + inputs.pointXyz[3 * point + 2] * unitZ
            if (cosine > bestCosine) {
                bestCosine = cosine
                best = point
            }
        }
        return best
    }

    /**
     * The Gaussian's spread and how far it is read, in the history's spacings: the spread a little
     * over half a spacing, so a map cell between two points weighs both and one beside a point
     * still hears its neighbors; read to two and a half spreads, past which the weight is under
     * 0.2%.
     */
    const val KERNEL_SPREAD_SPACINGS = 0.6
    const val KERNEL_REACH_SPACINGS = 1.5

    /**
     * How far the reading place is moved, in the history's spacings, and the warp noise's longest
     * wavelength, in spacings: a third of a spacing over two, enough to break the line between two
     * points without moving a coast by more than the lattice resolves.
     */
    const val WARP_SPACINGS = 0.35
    const val WARP_WAVELENGTH_SPACINGS = 2.0
    const val WARP_OCTAVES = 3

    /**
     * The margin noise's longest wavelength on the ground, km, and its octaves: 500 km, the scale of
     * a coastal embayment, down six octaves to 15.6 km, as the stage's margin noise was before the
     * history (the coastline's box count over tens to hundreds of kilometers sits inside it), each
     * octave's amplitude [SphereNoise.EARTH_OUTLINE_PERSISTENCE] of the last, so the margin is as
     * rough at every scale as Earth's.
     */
    const val MARGIN_WAVELENGTH_KM = 500.0
    const val MARGIN_OCTAVES = 6

    /** More plates than ever lie within a kernel's reach of one map cell. */
    const val MAX_PLATES_NEAR = 8

    /** The strike tensor's components at a point: xx, xy, xz, yy, yz, zz. */
    const val STRIKE_COMPONENTS = 6

    /** The noises the pass reads: the warp's three axes and the margin. */
    const val NOISES = 4
    const val WARP_X = 0
    const val WARP_Y = 1
    const val WARP_Z = 2
    const val MARGIN = 3
    private const val NOISE_STREAM = 7_727L
}
