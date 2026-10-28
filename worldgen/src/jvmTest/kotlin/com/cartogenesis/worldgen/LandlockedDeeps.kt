package com.cartogenesis.worldgen

import kotlin.math.PI
import kotlin.math.cos

/**
 * Deep water the land closes round, read the same way off a world and off Earth (`DrownedPitTest`):
 * sea deeper than [DEEP_METERS] with land on at least [LAND_SHARE] of the disc of [RADIUS_KM] round
 * it, as a share of the land's area. Earth's deep water lies off its margins, open to the ocean; a
 * pit below the stand joined to the sea through a valley is water the land surrounds.
 */
internal object LandlockedDeeps {

    /**
     * The share of the land's area of a map [cellsAcross] by [cellsDown], cells [cellWidthKm] wide at
     * the equator and [cellHeightKm] tall, that is landlocked deep water: [elevationMeters] below the
     * shoreline at sea, [land] true on land, one entry per cell, row-major. The disc is read on the
     * ground, a row's cells narrowing with its latitude.
     */
    fun shareOfLand(
        cellsAcross: Int,
        cellsDown: Int,
        cellWidthKm: Double,
        cellHeightKm: Double,
        elevationMeters: DoubleArray,
        land: BooleanArray
    ): Double {
        fun areaOfRow(row: Int) = cos(PI / 2 - (row + 0.5) / cellsDown * PI)
        var landArea = 0.0
        for (cell in land.indices) if (land[cell]) landArea += areaOfRow(cell / cellsAcross)
        val reachRows = (RADIUS_KM / cellHeightKm).toInt()
        var deep = 0.0
        for (cell in land.indices) {
            if (land[cell] || elevationMeters[cell] > -DEEP_METERS) continue
            val row = cell / cellsAcross
            val column = cell % cellsAcross
            var inside = 0.0
            var dry = 0.0
            for (rowStep in -reachRows..reachRows) {
                val near = row + rowStep
                if (near < 0 || near >= cellsDown) continue
                val across = cellWidthKm * areaOfRow(near).coerceAtLeast(MIN_COLUMN_SHRINK)
                val reachColumns = minOf(cellsAcross / 2, (RADIUS_KM / across).toInt())
                val alongKm = rowStep * cellHeightKm
                for (columnStep in -reachColumns..reachColumns) {
                    val acrossKm = columnStep * across
                    if (acrossKm * acrossKm + alongKm * alongKm > RADIUS_KM * RADIUS_KM) continue
                    val next = near * cellsAcross + (column + columnStep + cellsAcross) % cellsAcross
                    val area = areaOfRow(near)
                    inside += area
                    if (land[next]) dry += area
                }
            }
            if (dry >= LAND_SHARE * inside) deep += areaOfRow(row)
        }
        return if (landArea > 0.0) deep / landArea else 0.0
    }

    /** Water deeper than a shelf's, meters: the shelf's isobath, as [MarginInstrument] reads its break. */
    const val DEEP_METERS = MarginInstrument.SHELF_BREAK_ISOBATH_METRES

    /**
     * The disc's radius, km: the shelf and the slope a coast stands on, Earth's median shelf at this
     * grid (88 km, `ContinentalMarginTest`) and the slope's mean width (45.7 km, Harris,
     * Macmillan-Lawler, Rupp and Baker 2014). Deep water nearer a coast than that is its margin's.
     */
    const val RADIUS_KM = 134.0

    /**
     * The least share of the disc that is land: three quarters, where water off a straight coast has
     * half its disc land: water the land closes round on three sides of four.
     */
    const val LAND_SHARE = 0.75

    /** The narrowest a row's cells are taken to be, against the equator's, so a disc near a pole stays bounded. */
    private const val MIN_COLUMN_SHRINK = 0.05
}
