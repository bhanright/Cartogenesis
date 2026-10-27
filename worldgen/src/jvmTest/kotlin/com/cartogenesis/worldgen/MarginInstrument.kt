package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.JumpFloodDistance
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.sqrt

/**
 * The continental margin read the same way off a world and off Earth: at every coast cell within
 * [MAX_LATITUDE_DEGREES] of the equator, the distance on the map to the 200, 3,000 and 4,000 m
 * isobaths, and from them the shelf's width, the slope's gradient from 200 to 3,000 m and the
 * rise's from 3,000 to 4,000 m (the design's instruments, notes on the TH1 design, section 7).
 *
 * A coast cell is a land cell with a sea cell beside it along a row or a column. The distances are
 * Euclidean on the map, by jump flood, in kilometres of the map's own cells, as Earth's figures were
 * measured on ETOPO5 averaged to the same grid; at 39 km cells a slope of a few degrees is a cell or
 * two, so the gradients are this grid's and are held to Earth's at this grid, never to a sounding.
 */
internal object MarginInstrument {

    class Shelves(
        /** Coast cells read. */
        val coastCells: Int,
        val medianWidthKm: Double,
        val meanWidthKm: Double,
        /** The share of the coast whose shelf is narrower than [NARROW_SHELF_KM]. */
        val narrowShare: Double,
        /** The shelf width's standard deviation over its mean, along the coast. */
        val widthSpread: Double,
        /** The slope from 200 to 3,000 m, degrees, at the median distance between the two isobaths. */
        val slopeDegrees: Double,
        /** The rise from 3,000 to 4,000 m, a drop over a run, at the median distance between them. */
        val riseGradient: Double,
        /** The mean shelf width within [ACTIVE_REACH_KM] of a plate boundary and beyond it; NaN where no boundaries were given. */
        val activeMeanKm: Double,
        val passiveMeanKm: Double
    )

    /**
     * The margin of a map [cellsAcross] by [cellsDown] whose cells are [cellWidthKm] wide and
     * [cellHeightKm] tall: [elevationMetres] above the shoreline on land and below it at sea,
     * [land] true on land; [boundaryKm] the distance to the nearest plate boundary, or null.
     */
    fun shelves(
        cellsAcross: Int,
        cellsDown: Int,
        cellWidthKm: Double,
        cellHeightKm: Double,
        elevationMetres: DoubleArray,
        land: BooleanArray,
        boundaryKm: DoubleArray? = null,
        /** Which coast cells are read; all of them where null. */
        coastRead: ((Int) -> Boolean)? = null
    ): Shelves {
        val cellCount = cellsAcross * cellsDown
        fun distanceToDepthKm(depthMetres: Double): DoubleArray {
            val distance = FloatArray(cellCount) { JumpFloodDistance.INFINITE }
            val nearest = IntArray(cellCount) { -1 }
            for (cell in 0 until cellCount) {
                if (!land[cell] && elevationMetres[cell] <= -depthMetres) {
                    distance[cell] = 0f
                    nearest[cell] = cell
                }
            }
            JumpFloodDistance.run(cellsAcross, cellsDown, distance, nearest, cellHeightKm / cellWidthKm)
            return DoubleArray(cellCount) {
                if (distance[it] >= JumpFloodDistance.INFINITE) Double.POSITIVE_INFINITY else distance[it] * cellWidthKm
            }
        }
        val toShelfBreak = distanceToDepthKm(SHELF_BREAK_ISOBATH_METRES)
        val toSlopeFoot = distanceToDepthKm(SLOPE_FOOT_ISOBATH_METRES)
        val toRiseFoot = distanceToDepthKm(RISE_FOOT_ISOBATH_METRES)
        val widths = ArrayList<Double>()
        val slopes = ArrayList<Double>()
        val rises = ArrayList<Double>()
        var activeSum = 0.0
        var activeCount = 0
        var passiveSum = 0.0
        var passiveCount = 0
        for (cell in 0 until cellCount) {
            if (!land[cell]) continue
            val row = cell / cellsAcross
            val latitude = 90.0 - (row + 0.5) * 180.0 / cellsDown
            if (abs(latitude) >= MAX_LATITUDE_DEGREES) continue
            val column = cell % cellsAcross
            val east = row * cellsAcross + (column + 1) % cellsAcross
            val west = row * cellsAcross + (column - 1 + cellsAcross) % cellsAcross
            val coast = !land[east] || !land[west] ||
                (row > 0 && !land[cell - cellsAcross]) || (row < cellsDown - 1 && !land[cell + cellsAcross])
            if (!coast || (coastRead != null && !coastRead(cell))) continue
            val width = toShelfBreak[cell]
            if (!width.isFinite()) continue
            widths.add(width)
            val slope = toSlopeFoot[cell] - width
            if (slope > 0.0 && slope.isFinite()) slopes.add(slope)
            val rise = toRiseFoot[cell] - toSlopeFoot[cell]
            if (rise > 0.0 && rise.isFinite()) rises.add(rise)
            if (boundaryKm != null) {
                if (boundaryKm[cell] < ACTIVE_REACH_KM) {
                    activeSum += width
                    activeCount++
                } else {
                    passiveSum += width
                    passiveCount++
                }
            }
        }
        val sorted = widths.sorted()
        val mean = widths.average()
        var squares = 0.0
        for (width in widths) squares += (width - mean) * (width - mean)
        val slopeRunKm = median(slopes)
        val riseRunKm = median(rises)
        return Shelves(
            coastCells = widths.size,
            medianWidthKm = median(sorted),
            meanWidthKm = mean,
            narrowShare = widths.count { it < NARROW_SHELF_KM }.toDouble() / widths.size,
            widthSpread = sqrt(squares / widths.size) / mean,
            slopeDegrees = atan((SLOPE_FOOT_ISOBATH_METRES - SHELF_BREAK_ISOBATH_METRES) / METRES_PER_KM / slopeRunKm) * 180.0 / PI,
            riseGradient = (RISE_FOOT_ISOBATH_METRES - SLOPE_FOOT_ISOBATH_METRES) / METRES_PER_KM / riseRunKm,
            activeMeanKm = if (activeCount > 0) activeSum / activeCount else Double.NaN,
            passiveMeanKm = if (passiveCount > 0) passiveSum / passiveCount else Double.NaN
        )
    }

    /**
     * The margin's profile by kind: the sea's mean depth, metres, in bands of [PROFILE_BAND_KM] out
     * to [PROFILE_REACH_KM] from the nearest coast, over the sea within [MAX_LATITUDE_DEGREES] of the
     * equator, first where the coast is an active margin's (within [ACTIVE_REACH_KM] of a boundary
     * [boundaryKm] gives) and then a passive margin's. A band with no sea reads NaN.
     */
    fun profiles(
        cellsAcross: Int,
        cellsDown: Int,
        cellWidthKm: Double,
        cellHeightKm: Double,
        elevationMetres: DoubleArray,
        land: BooleanArray,
        boundaryKm: DoubleArray
    ): Pair<DoubleArray, DoubleArray> {
        val cellCount = cellsAcross * cellsDown
        val distance = FloatArray(cellCount) { JumpFloodDistance.INFINITE }
        val nearest = IntArray(cellCount) { -1 }
        for (cell in 0 until cellCount) if (land[cell]) { distance[cell] = 0f; nearest[cell] = cell }
        JumpFloodDistance.run(cellsAcross, cellsDown, distance, nearest, cellHeightKm / cellWidthKm)
        val bands = (PROFILE_REACH_KM / PROFILE_BAND_KM).toInt()
        val sums = Array(2) { DoubleArray(bands) }
        val counts = Array(2) { IntArray(bands) }
        for (cell in 0 until cellCount) {
            if (land[cell] || nearest[cell] < 0) continue
            val latitude = 90.0 - (cell / cellsAcross + 0.5) * 180.0 / cellsDown
            if (abs(latitude) >= MAX_LATITUDE_DEGREES) continue
            val band = (distance[cell] * cellWidthKm / PROFILE_BAND_KM).toInt()
            if (band >= bands) continue
            val kind = if (boundaryKm[nearest[cell]] < ACTIVE_REACH_KM) 0 else 1
            sums[kind][band] += -elevationMetres[cell]
            counts[kind][band]++
        }
        fun mean(kind: Int) = DoubleArray(bands) { if (counts[kind][it] > 0) sums[kind][it] / counts[kind][it] else Double.NaN }
        return mean(0) to mean(1)
    }

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return Double.NaN
        val sorted = values.sorted()
        return sorted[sorted.size / 2]
    }

    /** Where the measures read a coast: equatorward of sixty degrees, where the ice does not stand on the shelf. */
    const val MAX_LATITUDE_DEGREES = 60.0

    /** The isobaths the shelf, the slope and the rise are read between, metres. */
    const val SHELF_BREAK_ISOBATH_METRES = 200.0
    const val SLOPE_FOOT_ISOBATH_METRES = 3_000.0
    const val RISE_FOOT_ISOBATH_METRES = 4_000.0

    /** A shelf narrower than this, km, is the narrow kind the design counts: Earth's 0.219 of the coast at this grid. */
    const val NARROW_SHELF_KM = 40.0

    /** A coast within this of a plate boundary, km, is read as an active margin's (the design's 400 km). */
    const val ACTIVE_REACH_KM = 400.0

    /** The profile's bands from the coast, km: a cell and a third at 512 rows, out to the abyss of most margins. */
    const val PROFILE_BAND_KM = 50.0
    const val PROFILE_REACH_KM = 500.0

    private const val METRES_PER_KM = 1_000.0
}
