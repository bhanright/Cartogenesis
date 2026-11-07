package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.FloatField

/**
 * The box on the ground the craton's long band was parted by until the disc took its place
 * (`GroundDiscMean`; docs/DESIGN_LEDGER.md, CP2), kept for the guards as their control and called
 * by nothing a world is made with.
 *
 * One pass of a box [apply]'s half-window each way from the cell: north and south in rows of the
 * cell's height, east and west in the row's own cells, the equator's width times the cosine of the
 * row's latitude, each row's half-window rounded to whole cells, at least one and at most half the
 * row less one; down, one count for the whole map; the map wraps east and west and clamps at the
 * poles. What it gets wrong, and what `GroundDiscMeanTest` shows it getting wrong: its support is a
 * rectangle on the ground, so it reaches 1.41 times its half-window along the diagonals; its rows
 * step their half-width by whole cells; and at a pole it repeats the last row rather than crossing
 * to the meridian half a turn round, so nothing past the pole reaches it. Its sums are the running
 * doubles `BoxBlur`'s are, so its answer is the one the plate stage drew, to the bit.
 */
object GroundBox {

    fun apply(field: FloatField, halfWindowKm: Double, cellWidthKm: Double, cellHeightKm: Double) {
        val cellsAcross = field.width
        val cellsDown = field.height
        val scratch = FloatArray(field.data.size)
        val longestRadius = (cellsAcross / 2 - 1).coerceAtLeast(1)
        for (row in 0 until cellsDown) {
            val rowCellKm = cellWidthKm * GroundFrame.cosLatitudeOfRow(row, cellsDown)
            val radius = kotlin.math.round(halfWindowKm / rowCellKm).coerceIn(1.0, longestRadius.toDouble()).toInt()
            horizontalRow(field, row, radius, scratch)
        }
        scratch.copyInto(field.data, 0, 0, field.data.size)
        val radiusDown = kotlin.math.round(halfWindowKm / cellHeightKm).toInt()
        if (radiusDown > 0) vertical(field, radiusDown, scratch)
    }

    private fun horizontalRow(field: FloatField, row: Int, radius: Int, scratch: FloatArray) {
        val cellsAcross = field.width
        val data = field.data
        val inverseWindowCells = 1.0 / (2 * radius + 1)
        val rowStart = row * cellsAcross
        var sum = 0.0
        for (offset in -radius..radius) {
            sum += data[rowStart + wrap(offset, cellsAcross)]
        }
        for (column in 0 until cellsAcross) {
            scratch[rowStart + column] = (sum * inverseWindowCells).toFloat()
            sum -= data[rowStart + wrap(column - radius, cellsAcross)]
            sum += data[rowStart + wrap(column + radius + 1, cellsAcross)]
        }
    }

    private fun vertical(field: FloatField, radius: Int, scratch: FloatArray) {
        val cellsAcross = field.width
        val cellsDown = field.height
        val data = field.data
        val inverseWindowCells = 1.0 / (2 * radius + 1)
        for (column in 0 until cellsAcross) {
            var sum = 0.0
            for (offset in -radius..radius) {
                sum += data[clampRow(offset, cellsDown) * cellsAcross + column]
            }
            for (row in 0 until cellsDown) {
                scratch[row * cellsAcross + column] = (sum * inverseWindowCells).toFloat()
                sum -= data[clampRow(row - radius, cellsDown) * cellsAcross + column]
                sum += data[clampRow(row + radius + 1, cellsDown) * cellsAcross + column]
            }
        }
        scratch.copyInto(data, 0, 0, data.size)
    }

    private fun wrap(column: Int, cellsAcross: Int): Int {
        val remainder = column % cellsAcross
        return if (remainder < 0) remainder + cellsAcross else remainder
    }

    private fun clampRow(row: Int, cellsDown: Int): Int = row.coerceIn(0, cellsDown - 1)
}
