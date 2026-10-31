package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.BeltSlopes
import com.cartogenesis.worldgen.pipeline.ErosionStage
import java.util.Locale
import kotlin.math.abs
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The slopes' sweeps of the belts' replay (`BeltSlopes`, docs/DESIGN_LEDGER.md, BR1): an exchange
 * between two rows moves a volume on the ground, so a sweep keeps the ground's volume however the
 * rows' ground differs.
 */
class BeltSlopesTest {

    /**
     * A step [STEP_IN_LIMITS] of the north-south critical drops high, running along a parallel, its
     * edge a row further south on every third column so the sweep also exchanges along the rows and
     * across the diagonals, laid across each row pair of [STEP_ROWS]: by the pole, where the second
     * row has five thirds of the first's ground, and poleward and equatorward of 60 degrees. One sweep
     * over a belt of [BELT_ROWS_EACH_SIDE] rows either side of it, and the ground's volume over every
     * cell the sweep may touch is what it was, within [ROUNDING_SHARE] of the volume the sweep moved.
     * The same sweep moving the law's height as it stands on both sides, as the replay did before,
     * makes or loses rock at every crossing by the two rows' difference of ground, and must fail.
     */
    @Test
    fun `an exchange between rows keeps the ground's volume`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val frame = GroundFrame.of(config)
        val limits = ErosionStage.thermalLimits(config)
        val metersPerFieldUnit = config.scale.reliefSpanMetres
        val rowAreaM2 = DoubleArray(config.height) { config.squareKilometresPerCell * SQUARE_METERS_PER_KM2 * frame.cosLatitude[it] }
        val failures = ArrayList<String>()
        for (stepRow in STEP_ROWS) {
            val fixture = StepFixture(config, stepRow, limits.northSouth * STEP_IN_LIMITS)
            val shares = listOf(true, false).map { volumeOnTheGround ->
                val surface = fixture.surface.copyOf()
                val slopes = BeltSlopes(
                    config.width, config.height, fixture.belt, fixture.localOf, fixture.swept, limits, config.erosion.rate,
                    metersPerFieldUnit, rowAreaM2, volumeOnTheGround
                )
                slopes.sweep(surface)
                var made = 0.0
                var moved = 0.0
                var largestChange = 0f
                for (cell in fixture.swept) {
                    val change = surface[cell] - fixture.surface[cell]
                    val ground = rowAreaM2[cell / config.width]
                    made += change.toDouble() * ground
                    moved += abs(change.toDouble()) * ground / 2
                    largestChange = maxOf(largestChange, abs(change))
                }
                check(moved > 0.0) { "the sweep moved nothing across row $stepRow" }
                check(fixture.highest <= HEIGHT_OVER_CHANGE * largestChange) { "the fixture's heights outrun the rounding bar's premise" }
                abs(made) / moved
            }
            val (onTheGround, asItStands) = shares
            println(
                "SLOPES step from row %d to %d (%.1f degrees, the second row's ground %.4f of the first's): the ground's volume moves by %.2e of the volume moved; with the height moved as it stands, %.2e"
                    .format(Locale.ROOT, stepRow, stepRow + 1, fixture.latitudeDegrees, rowAreaM2[stepRow + 1] / rowAreaM2[stepRow], onTheGround, asItStands)
            )
            if (onTheGround > ROUNDING_SHARE) failures += "across row $stepRow the sweep made or lost %.2e of the volume it moved".format(Locale.ROOT, onTheGround)
            if (asItStands <= ROUNDING_SHARE) failures += "across row $stepRow the height moved as it stands keeps the volume within %.0e, so the clause no longer reads the ground".format(Locale.ROOT, ROUNDING_SHARE)
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }

    /**
     * The step on the map's grid: its high side north of [stepRow] (and of the row after on every
     * [EVERY_THIRD] column), [stepFieldUnits] above the low side, over [BELT_COLUMNS] columns, the belt
     * [BELT_ROWS_EACH_SIDE] rows either side of the step's edge, and the ground just beyond it swept
     * with it, as the replay sweeps its belts.
     */
    private class StepFixture(config: WorldGenConfig, stepRow: Int, stepFieldUnits: Float) {
        val surface = FloatArray(config.width * config.height)
        val belt: IntArray
        val localOf = IntArray(config.width * config.height) { -1 }
        val swept: IntArray
        val highest: Float
        val latitudeDegrees = Math.toDegrees(kotlin.math.asin(GroundFrame.sinLatitudeOfRow(stepRow, config.height)))

        init {
            val firstColumn = config.width / 2 - BELT_COLUMNS / 2
            val beltCells = ArrayList<Int>()
            for (row in (stepRow - BELT_ROWS_EACH_SIDE + 1).coerceAtLeast(0)..stepRow + BELT_ROWS_EACH_SIDE) {
                for (column in firstColumn until firstColumn + BELT_COLUMNS) beltCells += row * config.width + column
            }
            // Centered on zero, so a height is no more than half the step and its rounding is the step's.
            for (row in 0 until config.height) {
                for (column in 0 until config.width) {
                    val edge = if (column % EVERY_THIRD == 0) stepRow + 1 else stepRow
                    surface[row * config.width + column] = if (row <= edge) stepFieldUnits / 2 else -stepFieldUnits / 2
                }
            }
            belt = beltCells.toIntArray()
            belt.forEachIndexed { local, cell -> localOf[cell] = local }
            val beyond = sortedSetOf<Int>()
            for (cell in belt) {
                val row = cell / config.width
                val column = cell % config.width
                for (rowStep in -1..1) for (columnStep in -1..1) {
                    val neighborRow = row + rowStep
                    if (neighborRow < 0 || neighborRow >= config.height) continue
                    val neighbor = neighborRow * config.width + (column + columnStep + config.width) % config.width
                    if (localOf[neighbor] < 0) beyond += neighbor
                }
            }
            swept = (belt.toList() + beyond).toIntArray()
            highest = stepFieldUnits / 2
        }
    }

    private companion object {
        const val SEED = 42L
        const val ROWS = 256

        /**
         * The rows the step's edge runs south of: by the pole, where the next row has five thirds of
         * its ground; at 75.6 degrees; and at 44.6 degrees, where the next row's ground is 1.2% more.
         */
        val STEP_ROWS = listOf(1, 20, 64)

        /** The step's height in north-south critical drops: steep enough that every cell along it sheds. */
        const val STEP_IN_LIMITS = 20f

        const val BELT_COLUMNS = 24
        const val BELT_ROWS_EACH_SIDE = 3
        const val EVERY_THIRD = 3

        /**
         * The volume a sweep may make or lose, as a share of the volume it moved, from the floats'
         * rounding alone: a cell's change is the sum of at most eight products of three floats given
         * and as many received, each good to about ten roundings of 2^-24 of its size, then added to a
         * height no more than [HEIGHT_OVER_CHANGE] times the largest change and rounded to the
         * height's last bit, so a cell's error is under (2 x 10 + 2 x 10) x 2^-24, 2.4e-6, of the
         * change, and the sum's under 4.8e-6 of the volume moved, counted once for each side.
         */
        const val ROUNDING_SHARE = 1e-5

        /** How many times the largest change in one sweep the fixture's heights may be, for [ROUNDING_SHARE]'s bound. */
        const val HEIGHT_OVER_CHANGE = 10f

        const val SQUARE_METERS_PER_KM2 = 1e6
    }
}
