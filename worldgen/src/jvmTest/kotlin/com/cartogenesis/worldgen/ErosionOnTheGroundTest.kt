package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundSteps
import com.cartogenesis.worldgen.math.RowSteps
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The erosion's magnitudes are read on the ground each row stands for, not on the sheet's cells
 * (docs/DESIGN_LEDGER.md, R2 ground magnitudes).
 *
 * A row of the map is a parallel, so a step east or west on it is `cos(latitude)` of the
 * equator's cell width and a cell on it is `cos(latitude)` of the equator's cell's ground. Read as
 * the equator's, a polar east-west reach was cut and carried at `cos` of its pace, and a polar
 * catchment was counted `1 / cos` too large.
 */
class ErosionOnTheGroundTest {

    /**
     * [RowSteps.between] reads one length for one edge from either end, the row's own step east or
     * west, a row's height north or south, and the pair of rows' diagonal; on the sheet's steps it
     * is [GroundSteps.between] to the bit.
     */
    @Test
    fun `a step between two cells reads the same from either end, and the sheet's is the equator's`() {
        val failures = ArrayList<String>()
        for (config in listOf(WorldGenConfig.forRows(1L, BETWEEN_ROWS), WorldGenConfig(seed = 1L, width = BETWEEN_ROWS, height = BETWEEN_ROWS))) {
            val width = config.width
            val height = config.height
            val rows = config.routingSteps
            val sheet = RowSteps.sheet(config.cellHeightInCellWidths, height)
            val equator = GroundSteps(config.cellHeightInCellWidths)
            for (row in 0 until height) {
                for (column in listOf(0, 1, width / 2, width - 1)) {
                    val cell = row * width + column
                    for (rowStep in -1..1) {
                        val otherRow = row + rowStep
                        if (otherRow < 0 || otherRow >= height) continue
                        for (columnStep in -1..1) {
                            if (rowStep == 0 && columnStep == 0) continue
                            val other = otherRow * width + (column + columnStep + width) % width
                            val forth = rows.between(cell, other, width)
                            val back = rows.between(other, cell, width)
                            val expected = rows.of(row, columnStep, rowStep)
                            if (forth.toRawBits() != back.toRawBits()) failures.add("$width x $height: $cell to $other reads $forth, back $back")
                            if (forth.toRawBits() != expected.toRawBits()) failures.add("$width x $height: $cell to $other reads $forth, the row's step $expected")
                            val onSheet = sheet.between(cell, other, width)
                            val equatorStep = equator.between(cell, other, width)
                            if (onSheet.toRawBits() != equatorStep.toRawBits()) failures.add("$width x $height: the sheet's $cell to $other reads $onSheet, the equator's $equatorStep")
                        }
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), "${failures.size} steps read amiss: ${failures.take(6)}")
    }

    private companion object {
        /** Rows of the two grids the steps are read on: square cells, 1,024 by 512, and half-height cells, 512 by 512. */
        const val BETWEEN_ROWS = 512
    }
}
