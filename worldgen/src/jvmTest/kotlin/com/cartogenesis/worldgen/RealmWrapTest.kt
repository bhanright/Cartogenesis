package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.BasinRealms
import com.cartogenesis.worldgen.pipeline.BasinUnits
import com.cartogenesis.worldgen.pipeline.NationResult
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An island no realm reached is handed to the nearest realm, and the map wraps east to west, so
 * "nearest" is measured the shorter way round and a catchment either side of the antimeridian is
 * placed at the seam, not in the middle of the map.
 *
 * Catchments drawn by hand on one row of a grid [CELLS_ACROSS] wide: nothing here is a generated
 * world, so the question is the hand-off's alone.
 */
class RealmWrapTest {

    /** One unit per list of columns, every cell on [ROW]; a unit per landmass, joined to nothing. */
    private fun units(vararg columnsOfUnit: IntRange): BasinUnits {
        val unitOf = IntArray(CELLS_ACROSS * CELLS_DOWN) { BasinUnits.NONE }
        val area = IntArray(columnsOfUnit.size)
        columnsOfUnit.forEachIndexed { unit, columns ->
            for (column in columns) {
                unitOf[ROW * CELLS_ACROSS + Math.floorMod(column, CELLS_ACROSS)] = unit
                area[unit]++
            }
        }
        val unitCount = columnsOfUnit.size
        return BasinUnits(
            unitOf = unitOf,
            unitCount = unitCount,
            area = area,
            neighbours = Array(unitCount) { IntArray(0) },
            landNeighbours = Array(unitCount) { IntArray(0) },
            landmass = IntArray(unitCount) { it },
            landmassCount = unitCount
        )
    }

    @Test
    fun `an island just across the antimeridian goes to the realm beside it`() {
        // Realm 0 at the western edge, realm 1 in mid-map; the island five columns short of the
        // eastern edge is 7.5 columns from realm 0 across the seam and 37.5 from realm 1.
        val units = units(0..5, 55..60, 95..95)
        val owner = intArrayOf(0, 1, NationResult.UNCLAIMED)
        val host = BasinRealms.nearestRealm(
            units, owner, BasinRealms.centroids(CELLS_ACROSS, units), listOf(2), CELLS_ACROSS
        )
        assertEquals(0, host, "the island went the long way round, to realm $host")
    }

    @Test
    fun `a catchment either side of the antimeridian is centered on the seam`() {
        // Realm 0's catchment runs from column 97 across the seam to column 2: its arithmetic mean
        // column is 49.5, mid-map, right on top of the island at column 50.
        val units = units(-3..2, 20..22, 50..50)
        val centroids = BasinRealms.centroids(CELLS_ACROSS, units)
        val seamColumn = CELLS_ACROSS - 0.5f
        val column = centroids[0][BasinRealms.CENTROID_COLUMN]
        val offSeam = minOf(abs(column - seamColumn), CELLS_ACROSS - abs(column - seamColumn))
        assertTrue(offSeam < 1e-3f, "the straddling catchment's centroid is at column $column, not at the seam")

        val owner = intArrayOf(0, 1, NationResult.UNCLAIMED)
        val host = BasinRealms.nearestRealm(units, owner, centroids, listOf(2), CELLS_ACROSS)
        assertEquals(1, host, "the mid-ocean island went to the realm whose land is all at the seam")
    }

    private companion object {
        const val CELLS_ACROSS = 100
        const val CELLS_DOWN = 10
        const val ROW = 5
    }
}
