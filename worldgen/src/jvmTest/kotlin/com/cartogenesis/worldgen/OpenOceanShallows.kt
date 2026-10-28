package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.JumpFloodDistance
import kotlin.math.PI
import kotlin.math.cos

/**
 * Water shallower than a shelf's on ocean crust beyond a continental margin's reach, read the same
 * way off a world and off Earth (`OpenOceanShelfTest`): every sea cell under [SHALLOW_METERS] of
 * water farther than [MARGIN_REACH_KM] on the map from the continental crust, as a share of the
 * sphere. Distances are the map's, by jump flood, in kilometers of its own cells, as
 * [MarginInstrument] reads the shelves.
 */
internal object OpenOceanShallows {

    /**
     * The share of the sphere of a map [cellsAcross] by [cellsDown], cells [cellWidthKm] wide and
     * [cellHeightKm] tall, that is sea shallower than [SHALLOW_METERS] ([elevationMeters] below the
     * shoreline at sea, [land] true on land) farther than [MARGIN_REACH_KM] from every cell of
     * [continental], one entry per cell, row-major.
     */
    fun shareOfSphere(
        cellsAcross: Int,
        cellsDown: Int,
        cellWidthKm: Double,
        cellHeightKm: Double,
        elevationMeters: DoubleArray,
        land: BooleanArray,
        continental: BooleanArray
    ): Double {
        val cellCount = cellsAcross * cellsDown
        val distance = FloatArray(cellCount) { if (continental[it]) 0f else JumpFloodDistance.INFINITE }
        val nearest = IntArray(cellCount) { if (continental[it]) it else -1 }
        JumpFloodDistance.run(cellsAcross, cellsDown, distance, nearest, cellHeightKm / cellWidthKm)
        var shallow = 0.0
        var sphere = 0.0
        for (cell in 0 until cellCount) {
            val area = cos(PI / 2 - (cell / cellsAcross + 0.5) / cellsDown * PI)
            sphere += area
            if (land[cell] || continental[cell] || elevationMeters[cell] <= -SHALLOW_METERS) continue
            if (distance[cell] < JumpFloodDistance.INFINITE && distance[cell] * cellWidthKm <= MARGIN_REACH_KM) continue
            shallow += area
        }
        return shallow / sphere
    }

    /**
     * Earth's continental crust off ETOPO5, which carries no crust map: the ground above the 2,000 m
     * isobath, as `InlandSeaTest` and `DrownedCrustTest` read Earth's crust, in every connected piece
     * holding at least [CONTINENT_LAND_KM2] of land, so the continents and their fragments (New
     * Zealand's, Madagascar's) are crust and an ocean's islands on their own platforms are not.
     * [cellAreaKm2] is a cell's area by row.
     */
    fun earthContinents(cellsAcross: Int, cellsDown: Int, elevationMeters: DoubleArray, cellAreaKm2: (Int) -> Double): BooleanArray {
        val cellCount = cellsAcross * cellsDown
        val platform = BooleanArray(cellCount) { elevationMeters[it] > -PLATFORM_ISOBATH_METERS }
        val piece = IntArray(cellCount) { -1 }
        val landOfPiece = ArrayList<Double>()
        val stack = IntArray(cellCount)
        for (start in 0 until cellCount) {
            if (!platform[start] || piece[start] >= 0) continue
            val label = landOfPiece.size
            var top = 0
            var landKm2 = 0.0
            piece[start] = label
            stack[top++] = start
            while (top > 0) {
                val cell = stack[--top]
                if (elevationMeters[cell] >= 0.0) landKm2 += cellAreaKm2(cell / cellsAcross)
                val row = cell / cellsAcross
                val column = cell % cellsAcross
                for (rowStep in -1..1) for (columnStep in -1..1) {
                    val near = row + rowStep
                    if (near < 0 || near >= cellsDown || (rowStep == 0 && columnStep == 0)) continue
                    val next = near * cellsAcross + (column + columnStep + cellsAcross) % cellsAcross
                    if (platform[next] && piece[next] < 0) {
                        piece[next] = label
                        stack[top++] = next
                    }
                }
            }
            landOfPiece.add(landKm2)
        }
        return BooleanArray(cellCount) { piece[it] >= 0 && landOfPiece[piece[it]] >= CONTINENT_LAND_KM2 }
    }

    /** The shelf's isobath, meters: the water a shelf stands in, as [MarginInstrument] reads its break. */
    const val SHALLOW_METERS = MarginInstrument.SHELF_BREAK_ISOBATH_METRES

    /**
     * A continental margin's width from its crust, km: Earth's median shelf at this grid (88 km on
     * ETOPO5 at 512 rows, `ContinentalMarginTest`), the slope's mean width beyond it (45.7 km,
     * Harris, Macmillan-Lawler, Rupp and Baker 2014) and the rise's run from 3,000 to 4,000 m at
     * Earth's 1 in 125 (125 km, `SeaConfig.continentalRiseGradient`): 259 km. Shallow water beyond it
     * is no continent's margin.
     */
    const val MARGIN_REACH_KM = 259.0

    /** The isobath Earth's continental crust is read to, meters. */
    const val PLATFORM_ISOBATH_METERS = 2_000.0

    /**
     * The least land, km², a piece of Earth's platform holds to be a continent's: a hundred thousand,
     * the size of the largest of the ocean's own islands (Iceland's 103,000 km², which the 2,000 m
     * isobath joins to Greenland's in any case).
     */
    const val CONTINENT_LAND_KM2 = 100_000.0
}
