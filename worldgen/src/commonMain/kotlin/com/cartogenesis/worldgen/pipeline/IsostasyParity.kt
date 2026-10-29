package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.abs

/**
 * The fixture the plate's per-cell passes on the card are measured against the processor's on
 * ([IsostasyAccelerator]): a world's grid of [PARITY_ROWS] rows carrying discs of load beside both
 * poles, astride a pole, in the caps' hand-over and the bands', with a ground-scale ripple over all
 * of it, so the gather walks every kind of node, those that see every column of a polar row among
 * them, and the assembly every kind of row.
 *
 * Built from the processor's own passes: the bands' values and the caps' bends the assembly is handed
 * are what [Isostasy.Flexure] makes of the fixture's load, so the card assembles what a world would
 * hand it. Lives here, beside the passes, so that a device on any host can be measured on it.
 */
object IsostasyParity {

    /** How far the device's answers stand from the processor's, each as a share of the processor's largest. */
    class Gap(
        val worstCapLoadShare: Double,
        val worstBendShare: Double,
        /** The processor's largest cap load, pascals, and largest bend, meters, the shares' denominators. */
        val largestCapLoadPascals: Double,
        val largestBendMeters: Double
    )

    /** The fixture: its load centered on the ground, the pieces the processor made of it, and the processor's answers. */
    class Fixture internal constructor(
        private val sphere: PlateOnTheSphere,
        private val centeredLoad: FloatArray,
        private val bandValues: FloatArray,
        private val bentCaps: FloatArray
    ) {
        val cellsAcross: Int get() = sphere.cellsAcross
        val cellsDown: Int get() = sphere.cellsDown
        val capSide: Int get() = sphere.capSide

        /** What the device answers, the gathered caps and the assembled bend, or null if it declines either. */
        suspend fun askDevice(device: IsostasyAccelerator): Pair<FloatArray, FloatArray>? {
            val gathered = device.gatherCaps(sphere.capGatherInputs(centeredLoad)) ?: return null
            val assembled = device.assemble(sphere.assemblyInputs(bandValues, bentCaps)) ?: return null
            return gathered to assembled
        }

        /** The device's answers against the processor's on the same inputs. */
        fun compare(onDevice: Pair<FloatArray, FloatArray>): Gap {
            val capCells = sphere.capSide * sphere.capSide
            val gathered = FloatArray(2 * capCells)
            sphere.gatherCap(centeredLoad, northern = true, out = gathered, offset = 0)
            sphere.gatherCap(centeredLoad, northern = false, out = gathered, offset = capCells)
            val assembled = FloatArray(sphere.cellsAcross * sphere.cellsDown)
            sphere.assemble(bandValues, bentCaps, assembled)
            val largestLoad = gathered.maxOf { abs(it) }.toDouble()
            val largestBend = assembled.maxOf { abs(it) }.toDouble()
            var worstLoad = 0.0
            for (node in gathered.indices) worstLoad = maxOf(worstLoad, abs(gathered[node] - onDevice.first[node]).toDouble())
            var worstBend = 0.0
            for (cell in assembled.indices) worstBend = maxOf(worstBend, abs(assembled[cell] - onDevice.second[cell]).toDouble())
            return Gap(worstLoad / largestLoad, worstBend / largestBend, largestLoad, largestBend)
        }
    }

    fun fixture(): Fixture {
        val config = WorldGenConfig.forRows(PARITY_SEED, PARITY_ROWS)
        val flexure = Isostasy.Flexure(config)
        val sphere = flexure.sphere
        val frame = sphere.frame
        val cellsAcross = config.width
        val cellsDown = config.height
        val pascals = Isostasy.loadPascals(DISC_ROCK_METERS, config.isostasy.continentalCrustDensity, config.isostasy.gravity)
        val radiusKm = DISC_RADIUS_FLEXURAL_PARAMETERS * flexure.flexuralParameterMetres / 1_000.0
        // Discs centered on cells: beside the north pole, astride the south, in the caps' hand-over
        // north and south, in a band's hand-over, and on the equator.
        val centers = listOf(
            frame.cellAt(cellsAcross / 7, 3, 0, 0),
            frame.cellAt(cellsAcross / 3, cellsDown - 1, 0, 0),
            frame.cellAt(cellsAcross / 2, rowAt(sphere, sphere.capBlendFromLatitude + sphere.blendAngle / 2), 0, 0),
            frame.cellAt(cellsAcross * 5 / 6, rowAt(sphere, -(sphere.capBlendFromLatitude + sphere.blendAngle / 2)), 0, 0),
            frame.cellAt(cellsAcross / 5, rowAt(sphere, sphere.bands[1].riseFromLatitude + sphere.blendAngle / 2), 0, 0),
            frame.cellAt(cellsAcross * 3 / 5, cellsDown / 2, 0, 0)
        )
        val load = FloatArray(cellsAcross * cellsDown)
        for (cell in load.indices) {
            var here = 0f
            for (center in centers) if (frame.distanceKm(cell, center) <= radiusKm) here += pascals
            // A ripple at the ground's own scale, a tenth of the discs' load, so every node's tent
            // sees cells that differ.
            here += pascals * RIPPLE_SHARE * (((cell * RIPPLE_MULTIPLIER) ushr RIPPLE_SHIFT and RIPPLE_MASK) / RIPPLE_MASK.toFloat() - 0.5f)
            load[cell] = here
        }
        val (centered, bands, caps) = flexure.piecesOf(load)
        return Fixture(sphere, centered, bands, caps)
    }

    /** The row whose center latitude is nearest [latitude], radians. */
    private fun rowAt(sphere: PlateOnTheSphere, latitude: Double): Int =
        ((kotlin.math.PI / 2 - latitude) / sphere.rowAngle - 0.5).let { kotlin.math.round(it).toInt() }.coerceIn(0, sphere.cellsDown - 1)

    /** The fixture's grid: 512 rows, where a polar node of a cap spans every one of a polar row's 1,024 columns. */
    private const val PARITY_ROWS = 512
    private const val PARITY_SEED = 9L

    /** A kilometer of rock over discs two flexural parameters in radius. */
    private const val DISC_ROCK_METERS = 1_000f
    private const val DISC_RADIUS_FLEXURAL_PARAMETERS = 2.0

    /** The ripple: a tenth of the discs' load, from a multiplicative hash of the cell's index. */
    private const val RIPPLE_SHARE = 0.1f
    private const val RIPPLE_MULTIPLIER = -1640531535
    private const val RIPPLE_SHIFT = 16
    private const val RIPPLE_MASK = 0xFFFF
}
