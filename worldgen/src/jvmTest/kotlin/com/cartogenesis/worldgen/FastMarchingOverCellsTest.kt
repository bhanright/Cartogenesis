package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The march over a list of cells ([FastMarchingDistance.OverCells]), which grades the filled plains
 * (docs/DESIGN_LEDGER.md, TH1-3e4): the grid's march over the same cells, its scratch clean from
 * one march to the next, and round on the ground from a point.
 *
 * The roundness fixture is a control of the march as the plains use it, not a guard of a world: a
 * plain graded from one point on a flat floor would draw circles, which on a world would itself
 * break rule 13. What a world is held to is that its plains step no more than their gradient
 * (`FilledPlainGradingTest`).
 */
class FastMarchingOverCellsTest {

    /** On the same cells from the same sources, the arrivals are the grid's march's, to its float. */
    @Test
    fun `the march over a list of cells arrives where the grid's march does`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, GRID_ROWS))
        val random = Random(SEED)
        // A ragged region: cells kept at random by row band, the gaps a march must go round.
        val permitted = BooleanArray(frame.cellCount) { random.nextDouble() < KEPT_SHARE }
        val cells = (0 until frame.cellCount).filter { permitted[it] }.toIntArray()
        val sources = cells.filter { random.nextDouble() < SOURCE_SHARE }.toSet()
        val distance = FloatArray(frame.cellCount) { FastMarchingDistance.UNREACHED }
        for (cell in sources) distance[cell] = 0f
        FastMarchingDistance.run(frame, distance, permitted)
        val headStart = DoubleArray(cells.size) { if (cells[it] in sources) 0.0 else Double.POSITIVE_INFINITY }
        val arrival = DoubleArray(cells.size)
        FastMarchingDistance.OverCells(frame).run(cells, cells.size, headStart, 1.0, arrival)
        var worst = 0.0
        var reached = 0
        for ((index, cell) in cells.withIndex()) {
            if (distance[cell] == FastMarchingDistance.UNREACHED) {
                assertEquals(Double.POSITIVE_INFINITY, arrival[index], "a cell the grid's march never reaches is reached")
                continue
            }
            reached++
            worst = maxOf(worst, abs(arrival[index] - distance[cell]) / maxOf(distance[cell].toDouble(), frame.cellHeightKm))
        }
        println("FMM OVER CELLS: %d cells, %d reached, the largest difference from the grid's march %.2e of the arrival".format(Locale.ROOT, cells.size, reached, worst))
        assertTrue(worst <= FLOAT_AGREEMENT, "the march over the cells parts from the grid's by $worst of the arrival")
    }

    /**
     * With a cost per cell, the march over a list arrives where the grid's weighted march does
     * ([FastMarchingDistance.runWeighted], the eikonal equation with the cost as its speed field),
     * and with every cell's cost the same it is the march at that one cost to the last bit: the
     * filled plains, graded by each cell's own grade (docs/DESIGN_LEDGER.md, TH1-3e4b), take the
     * first, and every other caller keeps the second.
     */
    @Test
    fun `a cost per cell is the grid's weighted march, and one cost everywhere is the plain march`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, GRID_ROWS))
        val random = Random(SEED + 1)
        val permitted = BooleanArray(frame.cellCount) { random.nextDouble() < KEPT_SHARE }
        val cells = (0 until frame.cellCount).filter { permitted[it] }.toIntArray()
        val sources = cells.filter { random.nextDouble() < SOURCE_SHARE }.toSet()
        // Costs over two decades, as the plains' grades run from a trunk's to one cell's own.
        val slowness = FloatArray(frame.cellCount) { (LEAST_COST * Math.pow(COST_SPAN, random.nextDouble())).toFloat() }
        val distance = FloatArray(frame.cellCount) { FastMarchingDistance.UNREACHED }
        for (cell in sources) distance[cell] = 0f
        FastMarchingDistance.runWeighted(frame, distance, permitted, slowness, IntArray(frame.cellCount))
        val headStart = DoubleArray(cells.size) { if (cells[it] in sources) 0.0 else Double.POSITIVE_INFINITY }
        val arrival = DoubleArray(cells.size)
        val march = FastMarchingDistance.OverCells(frame)
        march.run(cells, cells.size, headStart, DoubleArray(frame.cellCount) { slowness[it].toDouble() }, arrival)
        var worst = 0.0
        for ((index, cell) in cells.withIndex()) {
            if (distance[cell] == FastMarchingDistance.UNREACHED) {
                assertEquals(Double.POSITIVE_INFINITY, arrival[index], "a cell the grid's march never reaches is reached")
                continue
            }
            worst = maxOf(worst, abs(arrival[index] - distance[cell]) / maxOf(distance[cell].toDouble(), LEAST_COST * frame.cellHeightKm))
        }
        println("FMM OVER CELLS WEIGHTED: %d cells, the largest difference from the grid's weighted march %.2e of the arrival".format(Locale.ROOT, cells.size, worst))
        assertTrue(worst <= FLOAT_AGREEMENT, "the march with a cost per cell parts from the grid's by $worst of the arrival")

        val oneCost = DoubleArray(cells.size)
        march.run(cells, cells.size, headStart, ONE_COST, oneCost)
        val oneCostEverywhere = DoubleArray(cells.size)
        march.run(cells, cells.size, headStart, DoubleArray(frame.cellCount) { ONE_COST }, oneCostEverywhere)
        for (index in cells.indices) {
            assertEquals(oneCost[index].toRawBits(), oneCostEverywhere[index].toRawBits(), "cell ${cells[index]}: one cost as an array is not the one cost")
        }
    }

    /** One march leaves nothing behind for the next: two marches on one instance give what two fresh ones do. */
    @Test
    fun `a march leaves its scratch clean for the next`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, GRID_ROWS))
        val first = (0 until frame.cellCount).filter { frame.rowOf(it) in 10..40 && frame.columnOf(it) in 10..60 }.toIntArray()
        val second = (0 until frame.cellCount).filter { frame.rowOf(it) in 30..70 && frame.columnOf(it) in 40..100 }.toIntArray()
        fun headStarts(cells: IntArray) = DoubleArray(cells.size) { if (it == 0) 0.0 else Double.POSITIVE_INFINITY }
        val shared = FastMarchingDistance.OverCells(frame)
        val sharedFirst = DoubleArray(first.size)
        val sharedSecond = DoubleArray(second.size)
        shared.run(first, first.size, headStarts(first), 1.0, sharedFirst)
        shared.run(second, second.size, headStarts(second), 1.0, sharedSecond)
        val fresh = DoubleArray(second.size)
        FastMarchingDistance.OverCells(frame).run(second, second.size, headStarts(second), 1.0, fresh)
        for (index in second.indices) assertEquals(fresh[index], sharedSecond[index], "cell ${second[index]} remembers the march before")
    }

    /**
     * From a point in a flat disc, at the equator and at 60 degrees, the arrival less each cell's
     * great-circle distance spreads by no more than the scheme's own first-order error: the update
     * is exact for a plane front, and a circle of radius `r` falls `h^2 / 2r` behind it over a step
     * `h`, `(h / 2) ln N` summed over `N` steps, with a step more for the source's own corner
     * (`FastMarchingDistanceTest`), `h` the larger of the two spacings. At 60 degrees a step east
     * is half a step north, so a march that took the equator's step east everywhere would run a
     * front half again as far east as north, far past that bound.
     */
    @Test
    fun `a point's level lines are round on the ground at the equator and at 60 degrees`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, GRID_ROWS))
        for (latitudeDegrees in listOf(0.0, 60.0)) {
            val row = ((90.0 - latitudeDegrees) / 180.0 * frame.cellsDown - 0.5).roundToInt()
            val center = row * frame.cellsAcross + frame.cellsAcross / 2
            val stepKm = maxOf(frame.cellHeightKm, frame.eastWestStepKm[row])
            val radiusKm = DISC_STEPS * stepKm
            val cells = (0 until frame.cellCount).filter { frame.distanceKm(it, center) <= radiusKm }.toIntArray()
            val headStart = DoubleArray(cells.size) { if (cells[it] == center) 0.0 else Double.POSITIVE_INFINITY }
            val arrival = DoubleArray(cells.size)
            FastMarchingDistance.OverCells(frame).run(cells, cells.size, headStart, 1.0, arrival)
            val toleranceKm = stepKm / 2.0 * (1.0 + ln(RING_STEPS.toDouble())) + stepKm
            val ringKm = RING_STEPS * stepKm
            var least = Double.MAX_VALUE
            var most = -Double.MAX_VALUE
            var ring = 0
            for ((index, cell) in cells.withIndex()) {
                val trueKm = frame.distanceKm(cell, center)
                if (abs(trueKm - ringKm) > stepKm / 2.0) continue
                ring++
                val error = arrival[index] - trueKm
                least = minOf(least, error)
                most = maxOf(most, error)
            }
            println("FMM OVER CELLS ROUND at %.0f degrees: a ring %.0f km out, %d cells, arrival less the true distance %.2f to %.2f km, a spread of %.2f against %.2f"
                .format(Locale.ROOT, latitudeDegrees, ringKm, ring, least, most, most - least, toleranceKm))
            assertTrue(ring >= LEAST_RING_SHARE_OF_A_CIRCLE * 2 * PI * RING_STEPS, "the ring at $latitudeDegrees degrees holds $ring cells")
            assertTrue(most - least <= toleranceKm, "the ring at $latitudeDegrees degrees spreads by ${most - least} km against $toleranceKm")
        }
    }

    private companion object {
        const val GRID_ROWS = 256
        const val SEED = 20261030L
        const val KEPT_SHARE = 0.85
        const val SOURCE_SHARE = 0.001

        /**
         * How near the list's march must come to the grid's: the grid's march keeps its arrivals
         * in float, a part in ten million at each step, a few hundred steps across this grid.
         */
        const val FLOAT_AGREEMENT = 1e-5

        /** The weighted fixture's costs: from this, over this span, log-uniform; and the one cost of its uniform half. */
        const val LEAST_COST = 0.02
        const val COST_SPAN = 100.0
        const val ONE_COST = 0.7

        /** The disc's radius and the ring read inside it, in steps of the larger spacing. */
        const val DISC_STEPS = 30
        const val RING_STEPS = 20

        /** A ring a cell wide holds about its circumference in cells; at least a half of that, or it is not a ring. */
        const val LEAST_RING_SHARE_OF_A_CIRCLE = 0.5
    }
}
