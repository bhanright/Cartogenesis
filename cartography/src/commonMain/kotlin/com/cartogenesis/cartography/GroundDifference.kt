package com.cartogenesis.cartography

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldScale

/**
 * The two corrections every central difference the drawing takes of the height field needs, so
 * that the relief, the hachures and the isobaths read a slope where the field changes ruler and
 * where the grid ends.
 *
 * **Across the shore.** `relativeElevation` is two rulers meeting at the waterline: a unit is
 * [WorldScale.highestLandMetres] above it and [WorldScale.deepestOceanMetres] below it. A
 * difference between a cell on land and one at sea, read off the raw field, is on neither, so each
 * half reads the other at the waterline, 0: the water's surface is what the land meets and what
 * the floor rises to. Which half a cell is on is the land mask's answer and not the sign's, since a
 * basin below the shoreline that holds no sea is land. Such a basin's floor still carries the sea's
 * ruler by its sign, so a difference between it and the land above the shoreline round it is read
 * off both (docs/TODO.md).
 *
 * **At the poles.** [FloatField.sample] clamps a row past the grid onto its first or last row, so a
 * difference there spans fewer rows than its stencil does; it is carried to the stencil's span, so
 * the edge rows are read at their own slope rather than at a fraction of it.
 *
 * The compute shader carries a copy of both (`GpuRaster.SOURCE`'s `groundAt` and `acrossTheRows`).
 */
internal object GroundDifference {

    /**
     * [elevation] at [x], [y] as a cell on land ([fromLand]) or at sea reads it: as it stands where
     * [isLand] puts the two on the same side of the shore, and at the waterline, 0, where it does
     * not. A null [isLand] is a field with no shore, read as it stands everywhere.
     */
    fun groundAt(elevation: FloatField, isLand: BooleanArray?, x: Int, y: Int, fromLand: Boolean): Float {
        val index = elevation.clampY(y) * elevation.width + elevation.wrapX(x)
        val value = elevation.data[index]
        return if (isLand == null || isLand[index] == fromLand) value else 0f
    }

    /**
     * [difference], taken down a column [reach] rows either way of [row] on a grid [rowsDown] rows
     * tall, carried to the `2 * reach` rows its scale assumes: unchanged inside the grid, larger
     * where the clamp at a pole shortened the span.
     */
    fun acrossTheRows(difference: Float, row: Int, reach: Int, rowsDown: Int): Float {
        val spanned = minOf(row + reach, rowsDown - 1) - maxOf(row - reach, 0)
        return if (spanned <= 0 || spanned == 2 * reach) difference
        else difference * (2 * reach).toFloat() / spanned.toFloat()
    }
}
