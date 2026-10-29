package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.IceSheet
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A dome near a pole is round on the ground (docs/DESIGN_LEDGER.md, TH1-3e1).
 *
 * A disc of ice is stamped round on the ground at 75 degrees north, a great circle's radius from
 * its center, and the ice sheet's distance from its margin ([IceSheet.nearestMarginKm], the field
 * every sheet's dome and divide are drawn from) is read on the ground: its inner half, the cells
 * at least half as far from the margin as the farthest, laid on the plane tangent at the disc's
 * center (azimuthal equidistant, which keeps each cell's distance and bearing from it) and weighed
 * by each cell's own ground, cos(latitude) of a cell. Its east-west half-width over its
 * north-south one, read from the two second moments as a disc's radius is (twice the root of the
 * mean square along each axis), is 1 for a round field.
 *
 * Measured on the sheet a cell east was the equator's width at every row, so the field rose
 * `1 / cos(latitude)` too fast east to west and its inner half was a band squeezed across the
 * meridians: 3.9 times as tall as wide at 75 degrees by the cosine alone.
 *
 * The bar, 1.00 +- 0.02, is the raster's: the disc's margin is cells, a row of 39 km and a column
 * of 10 at this latitude on this grid, and its inner half spans some 25 rows, so a margin
 * displaced by a fraction of a row along the meridian moves the north-south moment by about a
 * percent.
 */
class IceDomeOnTheGroundTest {

    @Test
    fun `a disc of ice at 75 degrees is round on the ground`() {
        val config = WorldGenConfig.forRows(0L, GRID_ROWS)
        val frame = GroundFrame.of(config)
        val across = frame.cellsAcross
        // The row nearest 75 N and a column clear of the seam.
        val centerRow = ((90.0 - DOME_LATITUDE_DEGREES) / 180.0 * frame.cellsDown).toInt()
        val center = centerRow * across + across / 3
        val frozen = BooleanArray(frame.cellCount) { frame.distanceKm(center, it) <= DISC_RADIUS_KM }
        val margin = IceSheet.marginCells(config, frozen)
        val field = IceSheet.nearestMarginKm(config, frozen, margin)
        val farthestKm = field.max()

        val centerRowOf = frame.rowOf(center)
        val centerColumn = frame.columnOf(center)
        var weight = 0.0
        var eastSquares = 0.0
        var northSquares = 0.0
        var innerCells = 0
        for (cell in 0 until frame.cellCount) {
            if (field[cell] < farthestKm / 2f) continue
            innerCells++
            val row = frame.rowOf(cell)
            val distanceKm = frame.distanceKm(center, cell)
            var columns = frame.columnOf(cell) - centerColumn
            if (columns > frame.halfTurnColumns) columns -= across
            if (columns < -frame.halfTurnColumns) columns += across
            val eastward = 2.0 * PI * columns / across
            val bearing = atan2(
                sin(eastward) * frame.cosLatitude[row],
                frame.cosLatitude[centerRowOf] * frame.sinLatitude[row] -
                    frame.sinLatitude[centerRowOf] * frame.cosLatitude[row] * cos(eastward)
            )
            val eastKm = distanceKm * sin(bearing)
            val northKm = distanceKm * cos(bearing)
            val ground = frame.cosLatitude[row]
            weight += ground
            eastSquares += ground * eastKm * eastKm
            northSquares += ground * northKm * northKm
        }
        val eastHalfWidthKm = 2.0 * sqrt(eastSquares / weight)
        val northHalfWidthKm = 2.0 * sqrt(northSquares / weight)
        val ratio = eastHalfWidthKm / northHalfWidthKm
        println(
            ("DOME on the ground at %.0f N, a disc of %.0f km on %d rows: the margin field's farthest %.0f km;" +
                " its inner half (%d cells) %.0f km east-west over %.0f km north-south, %.3f").format(
                Locale.ROOT, DOME_LATITUDE_DEGREES, DISC_RADIUS_KM, GRID_ROWS, farthestKm, innerCells,
                eastHalfWidthKm, northHalfWidthKm, ratio
            )
        )
        assertTrue(abs(ratio - 1.0) <= ROUND_TOLERANCE, "the dome is %.3f as wide as it is tall on the ground".format(Locale.ROOT, ratio))
    }

    private companion object {
        /** The application's grid's half, 1,024 by 512 cells: a dome's inner half spans some 25 rows. */
        const val GRID_ROWS = 512

        /** Where the disc stands, and its radius on the ground: a sheet the size of Greenland's. */
        const val DOME_LATITUDE_DEGREES = 75.0
        const val DISC_RADIUS_KM = 1_000.0

        /** The bar on the axis ratio, from the raster's own resolution (see the class). */
        const val ROUND_TOLERANCE = 0.02
    }
}
