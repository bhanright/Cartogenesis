package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The fixture every [DistanceAccelerator] is held to the processor on, and the measure of how far
 * a device's answer sits from [JumpFloodDistance]'s own on the ground.
 *
 * A synthetic grid rather than a generated world, because the seam takes arrays, so what is
 * measured is the flood and not the pipeline that feeds it: 256 by 128 square cells, ice over both
 * poles whose edge wanders by row with the column, a body on the middle latitudes, and the ice's
 * margin cells for sources, so sources stand on row 0, across both poles from one another and on
 * the east-west seam. Built from [kotlin.random.Random], the same on every platform.
 *
 * Two measures, one per flood:
 * - **The plain flood.** Where the device and the processor pick different winners for a cell, the
 *   two winners' distances on the ground, each the processor's own arc, may differ by
 *   [PLAIN_PARITY_CELLS] of an equatorial cell and no more: a pick the card's float could not tell
 *   from the processor's.
 * - **The weighted flood.** A weighted flood is not exact, and where a device breaks a near tie
 *   the other way in an early pass, its repair passes carry that winner on as the processor's
 *   carry its own, each holding at every cell the cheapest its neighbors offer. So the bar on two
 *   devices' surfaces at a cell is what the repair rule leaves the processor itself from the true
 *   lowest surface, its worst excess over brute force on this fixture ([processorWorstExcessMetres]),
 *   plus a float's rounding of the surface, [SURFACE_ROUNDING_METRES].
 */
class DistanceParity private constructor() {

    private val config = WorldGenConfig.forRows(seed = FIXTURE_SEED, rows = ROWS)
    val frame: GroundFrame = GroundFrame.of(config)
    private val cellCount = frame.cellCount
    private val random = Random(NOISE_SEED)

    /** The fixture's ice: a cap over each pole with a wandering edge, and a body further south. */
    private val frozen: BooleanArray = run {
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val northEdge = IntArray(across)
        val southEdge = IntArray(across)
        var north = down / 8
        var south = down / 10
        for (column in 0 until across) {
            north = (north + random.nextInt(-1, 2)).coerceIn(down / 16, down / 5)
            south = (south + random.nextInt(-1, 2)).coerceIn(down / 20, down / 6)
            northEdge[column] = north
            southEdge[column] = south
        }
        BooleanArray(cellCount) { cell ->
            val row = cell / across
            val column = cell % across
            row < northEdge[column] || row >= down - southEdge[column] ||
                (row in down / 3 until down / 2 && column in across / 5 until across / 3 && random.nextFloat() > SHARE_LEFT_BARE)
        }
    }

    /** The sources: the ice's margin cells, by both poles and across them. */
    val isSource: BooleanArray = IceSheet.marginCells(config, frozen)

    /** Each margin's datum, dome and divide, which the weighted flood's surfaces are built from. */
    val datumMetres = FloatArray(cellCount) { if (isSource[it]) random.nextFloat() * HIGHEST_DATUM_METRES else 0f }
    val domeMetres = FloatArray(cellCount) {
        if (isSource[it]) LOWEST_DOME_METRES + random.nextFloat() * (HIGHEST_DOME_METRES - LOWEST_DOME_METRES) else 0f
    }
    val divideKm = FloatArray(cellCount) {
        if (isSource[it]) SHORTEST_DIVIDE_KM + random.nextFloat() * (LONGEST_DIVIDE_KM - SHORTEST_DIVIDE_KM) else 0f
    }
    val cellSpanKm = sqrt(config.squareKilometresPerCell).toFloat()

    /** The surface margin [source] puts over a cell [km] away on the ground, meters: the processor's own cost. */
    fun surfaceMetres(source: Int, km: Float): Double =
        (datumMetres[source] + IceSheet.profileMetres(km, domeMetres[source], divideKm[source], cellSpanKm)).toDouble()

    /** The processor's plain flood's winner per cell: the reference. */
    val processorNearest: IntArray = winners(weighted = false)

    /** The processor's weighted flood's winner per cell: the reference. */
    val processorLowest: IntArray = winners(weighted = true)

    private fun winners(weighted: Boolean): IntArray {
        val distance = FloatArray(cellCount) { if (isSource[it]) 0f else JumpFloodDistance.INFINITE }
        val label = IntArray(cellCount) { if (isSource[it]) it else -1 }
        if (weighted) {
            JumpFloodDistance.run(frame, distance, label) { source, squaredKm -> surfaceMetres(source, sqrt(squaredKm).toFloat()) }
        } else {
            JumpFloodDistance.run(frame, distance, label)
        }
        return label
    }

    /**
     * How far the processor's weighted flood leaves a cell's surface above the lowest any margin
     * gives it, at worst, meters: brute force over every margin at every cell.
     */
    val processorWorstExcessMetres: Double by lazy {
        val sources = (0 until cellCount).filter { isSource[it] }
        var worst = 0.0
        for (cell in 0 until cellCount) {
            if (isSource[cell] || processorLowest[cell] < 0) continue
            var lowest = Double.MAX_VALUE
            for (source in sources) lowest = minOf(lowest, surfaceMetres(source, frame.distanceKm(cell, source).toFloat()))
            worst = maxOf(worst, surfaceMetres(processorLowest[cell], frame.distanceKm(cell, processorLowest[cell]).toFloat()) - lowest)
        }
        worst
    }

    /** Hands [device] the plain flood as the stages would. */
    suspend fun askDeviceForNearest(device: DistanceAccelerator): IntArray? = device.nearestSources(frame, isSource)

    /** Hands [device] the ice's weighted flood as the glaciation stage would. */
    suspend fun askDeviceForLowest(device: DistanceAccelerator): IntArray? =
        device.lowestSurfaceSources(frame, isSource, datumMetres, domeMetres, divideKm, cellSpanKm)

    /**
     * How far the device's plain winners [onTheDevice] sit from the processor's: how many cells
     * differ, and at worst how far apart, on the ground, the two winners stand from such a cell,
     * in equatorial cell widths.
     */
    fun plainGap(onTheDevice: IntArray): Gap {
        var differing = 0
        var worst = 0.0
        for (cell in 0 until cellCount) {
            val mine = processorNearest[cell]
            val theirs = onTheDevice[cell]
            if (mine == theirs) continue
            differing++
            if (mine < 0 || theirs < 0) { worst = Double.POSITIVE_INFINITY; continue }
            worst = maxOf(worst, abs(frame.distanceKm(cell, theirs) - frame.distanceKm(cell, mine)) / frame.cellWidthKm)
        }
        return Gap(cellCount, differing, worst, PLAIN_PARITY_CELLS)
    }

    /**
     * How far the device's weighted winners [onTheDevice] sit from the processor's: how many cells
     * differ, and at worst how far apart the two winners' surfaces stand over such a cell, meters,
     * against the bar the repair rule sets (see the class).
     */
    fun weightedGap(onTheDevice: IntArray): Gap {
        var differing = 0
        var worst = 0.0
        for (cell in 0 until cellCount) {
            val mine = processorLowest[cell]
            val theirs = onTheDevice[cell]
            if (mine == theirs) continue
            differing++
            if (mine < 0 || theirs < 0) { worst = Double.POSITIVE_INFINITY; continue }
            val apart = surfaceMetres(theirs, frame.distanceKm(cell, theirs).toFloat()) -
                surfaceMetres(mine, frame.distanceKm(cell, mine).toFloat())
            worst = maxOf(worst, abs(apart))
        }
        return Gap(cellCount, differing, worst, processorWorstExcessMetres + SURFACE_ROUNDING_METRES)
    }

    /**
     * A device's distance from the processor on the fixture: [differing] of the [cells] picked
     * another winner, the two at worst [worst] apart (an equatorial cell's share on the plain
     * flood, meters of surface on the weighted), against [bar].
     */
    class Gap(val cells: Int, val differing: Int, val worst: Double, val bar: Double) {
        val differingShare: Double get() = differing.toDouble() / cells
        val holds: Boolean get() = worst <= bar
    }

    companion object {
        /** The fixture, built afresh, with the processor's answers already worked out on it. */
        fun fixture(): DistanceParity = DistanceParity()

        /**
         * How far apart two winners' distances may be where a device and the processor pick
         * differently, in equatorial cell widths: a hundred-thousandth, which on this fixture's
         * 156 km cells is 1.6 m, a float's rounding of a haversine compared at a few thousand
         * kilometers, and no more.
         */
        const val PLAIN_PARITY_CELLS = 1e-5

        /** A float's rounding of a surface of a few kilometers, meters. */
        const val SURFACE_ROUNDING_METRES = 1e-2

        /** The world whose settings the fixture borrows its scale from; any seed gives the same. */
        private const val FIXTURE_SEED = 718106L

        /** 256 by 128 square cells of 156 km, as the ice's parity fixture has. */
        private const val ROWS = 128

        /** The fixture's noise, a seed of its own. */
        private const val NOISE_SEED = 4243

        /** One cell in four of the middle body left bare, so its margins are ragged. */
        private const val SHARE_LEFT_BARE = 0.25f

        /**
         * The margins' ground, domes and divides: from the waterline to 1,500 m, domes of 1,000
         * to 3,500 m over 500 to 2,000 km, the range of Earth's sheets, so a profile spans several
         * cells and the winner is not merely the nearest.
         */
        private const val HIGHEST_DATUM_METRES = 1_500f
        private const val LOWEST_DOME_METRES = 1_000f
        private const val HIGHEST_DOME_METRES = 3_500f
        private const val SHORTEST_DIVIDE_KM = 500f
        private const val LONGEST_DIVIDE_KM = 2_000f
    }
}
