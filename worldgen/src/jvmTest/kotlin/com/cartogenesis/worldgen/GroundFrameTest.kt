package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.GroundSteps
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The ground frame: each row's latitude at its center, a step's length on the ground, the great
 * circle between any two cells, and the step past a pole landing where the sphere puts it.
 *
 * Every figure is checked against an independent reading: the latitudes against a row's own
 * geometry, the distances against the angle between two unit vectors taken by `atan2` of their
 * cross and dot products (exact at every angle in a double, unlike either alone), and the polar
 * continuation against a walk that runs straight down a meridian across the pole.
 */
class GroundFrameTest {

    private val config = WorldGenConfig.forRows(seed = 42L, rows = 128)
    private val frame = GroundFrame.of(config)

    @Test
    fun `each row's latitude is its center's, symmetric about the equator and never a pole`() {
        val rows = frame.cellsDown
        assertEquals(sin(PI / (2.0 * rows)), frame.cosLatitude[0], 1e-15, "row 0 is half a row from the pole")
        for (row in 0 until rows) {
            val mirror = rows - 1 - row
            assertTrue(frame.cosLatitude[row] > 0.0, "row $row's cosine is zero")
            assertEquals(frame.cosLatitude[row], frame.cosLatitude[mirror], 1e-15, "rows $row and $mirror")
            assertEquals(frame.sinLatitude[row], -frame.sinLatitude[mirror], 1e-15, "rows $row and $mirror")
            val latitude = PI / 2.0 - PI * (row + 0.5) / rows
            assertEquals(cos(latitude), frame.cosLatitude[row], 1e-15, "row $row's cosine")
            assertEquals(sin(latitude), frame.sinLatitude[row], 1e-15, "row $row's sine")
            assertEquals(config.cellWidthKm * cos(latitude), frame.eastWestStepKm[row], 1e-12, "row $row's step east")
        }
        assertTrue(frame.sinLatitude[0] > 0.0, "row 0 is in the north")
    }

    @Test
    fun `a world's frame is its grid on its own planet`() {
        assertEquals(config.cellWidthKm, frame.cellWidthKm, 0.0)
        assertEquals(config.cellHeightKm, frame.cellHeightKm, 0.0)
        assertEquals(config.scale.radiusMeters / 1000.0, frame.radiusKm, 1e-9)
        // A meridian is pi radii long, and the grid's rows divide it.
        assertEquals(PI * frame.radiusKm / frame.cellsDown, frame.cellHeightKm, 1e-9)
    }

    @Test
    fun `the great circle between two cells is the angle between their unit vectors`() {
        val random = Random(20261029)
        var worstRelative = 0.0
        repeat(20_000) {
            val a = random.nextInt(frame.cellCount)
            val b = random.nextInt(frame.cellCount)
            val referenceKm = angleBetweenCenters(a, b) * frame.radiusKm
            val km = frame.distanceKm(a, b)
            val relative = if (referenceKm == 0.0) abs(km) else abs(km - referenceKm) / referenceKm
            if (relative > worstRelative) worstRelative = relative
        }
        println("ground frame: worst relative gap between the haversine and the vectors' angle %.2e".format(worstRelative))
        assertTrue(worstRelative < 1e-7, "the haversine sits $worstRelative from the vectors' angle")
    }

    @Test
    fun `a step north or south is a row's height and a step east is its row's parallel`() {
        for (row in 0 until frame.cellsDown) {
            val cell = row * frame.cellsAcross + 5
            if (row + 1 < frame.cellsDown) {
                assertEquals(frame.cellHeightKm, frame.distanceKm(cell, cell + frame.cellsAcross), 1e-9 * frame.cellHeightKm)
            }
            // A great circle between two points of a parallel is a little shorter than the parallel,
            // by `sin^2(phi) dLambda^2 / 24` of it: under a part in ten thousand at this grid.
            val eastKm = frame.distanceKm(cell, cell + 1)
            val parallelKm = frame.eastWestStepKm[row]
            assertTrue(eastKm <= parallelKm * (1 + 1e-12), "row $row: the great circle is longer than the parallel")
            assertEquals(parallelKm, eastKm, 1e-4 * parallelKm, "row $row's step east")
        }
    }

    @Test
    fun `a step past a pole lands half a turn round, as far as the walk across the pole`() {
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val column = 37
        // One row north of row 0 is row 0 again, half a turn round, one row's height away.
        val acrossTheNorthPole = frame.northOf(column)
        assertEquals(column + across / 2, acrossTheNorthPole, "one step north of row 0")
        assertEquals(frame.cellHeightKm, frame.distanceKm(column, acrossTheNorthPole), 1e-9 * frame.cellHeightKm)
        val southRow = (down - 1) * across
        assertEquals(southRow + column + across / 2, frame.southOf(southRow + column), "one step south of the last row")
        assertEquals(column, frame.northOf(column + across / 2), "and back")
        // Any step down a meridian across a pole is as long as the rows it walks, and lands where the
        // walk would: k rows north of row r lands on row k - r - 1.
        for (row in 0 until 6) {
            for (steps in row + 1..down + row + 2) {
                val landing = frame.cellAt(column, row, 0, -steps)
                if (steps - row - 1 >= down) {
                    assertEquals(-1, landing, "$steps rows north of row $row passes both poles")
                    continue
                }
                assertEquals((steps - row - 1) * across + (column + across / 2) % across, landing, "$steps north of row $row")
                // Past half a meridian the shorter way round is back the other side.
                if (steps <= down) {
                    assertEquals(steps * frame.cellHeightKm, frame.distanceKm(row * across + column, landing), 1e-6 * steps * frame.cellHeightKm)
                }
            }
        }
        // A step across a pole that also steps east lands east of the far meridian.
        assertEquals(2 * across + (column + 3 + across / 2) % across, frame.cellAt(column, 1, 3, -4))
        // The east-west seam wraps.
        assertEquals(across - 1, frame.cellAt(0, 0, -1, 0))
        assertEquals(0, frame.cellAt(across - 1, 0, 1, 0))
    }

    @Test
    fun `the frame scales with the planet and its angles do not`() {
        val small = GroundFrame(config.width, config.height, config.cellWidthKm / 2.0, config.cellHeightKm / 2.0)
        assertEquals(frame.radiusKm / 2.0, small.radiusKm, 1e-9)
        val random = Random(7)
        repeat(1_000) {
            val a = random.nextInt(frame.cellCount)
            val b = random.nextInt(frame.cellCount)
            assertEquals(frame.distanceKm(a, b) / 2.0, small.distanceKm(a, b), 1e-9)
        }
        for (row in 0 until frame.cellsDown) assertEquals(frame.cosLatitude[row], small.cosLatitude[row], 0.0)
    }

    @Test
    fun `a row's steps are its parallel's, and the equator's steps are what they always were`() {
        val steps = config.groundSteps
        val ratio = config.cellHeightInCellWidths
        // The steps every stage reads today, to the bit.
        assertEquals(1f, steps.eastWest)
        assertEquals(ratio.toFloat(), steps.northSouth)
        assertEquals(sqrt(1.0 + ratio * ratio).toFloat(), steps.diagonal)
        assertEquals(sqrt(9.0 + 16.0 * ratio * ratio), steps.lengthOf(3.0, 4.0), 0.0)
        for (row in 0 until frame.cellsDown) {
            val atRow = steps.atRow(row)
            val cosine = frame.cosLatitude[row]
            assertEquals(cosine.toFloat(), atRow.eastWest, "row $row's step east")
            assertEquals(steps.northSouth, atRow.northSouth, "row $row's step north")
            assertEquals(sqrt(cosine * cosine + ratio * ratio).toFloat(), atRow.diagonal, "row $row's diagonal")
            assertEquals(cosine * frame.cellWidthKm, atRow.eastWestInCellWidths * config.cellWidthKm, 1e-12)
        }
        assertFailsWith<IllegalArgumentException> { GroundSteps(ratio).atRow(0) }
    }

    /** The angle between two cells' centers on the unit sphere, by `atan2(|a x b|, a . b)`. */
    private fun angleBetweenCenters(a: Int, b: Int): Double {
        val va = unitVector(a)
        val vb = unitVector(b)
        val crossX = va[1] * vb[2] - va[2] * vb[1]
        val crossY = va[2] * vb[0] - va[0] * vb[2]
        val crossZ = va[0] * vb[1] - va[1] * vb[0]
        val dot = va[0] * vb[0] + va[1] * vb[1] + va[2] * vb[2]
        return atan2(sqrt(crossX * crossX + crossY * crossY + crossZ * crossZ), dot)
    }

    private fun unitVector(cell: Int): DoubleArray {
        val longitude = 2.0 * PI * (frame.columnOf(cell) + 0.5) / frame.cellsAcross
        val colatitude = PI * (frame.rowOf(cell) + 0.5) / frame.cellsDown
        return doubleArrayOf(sin(colatitude) * cos(longitude), sin(colatitude) * sin(longitude), cos(colatitude))
    }
}
