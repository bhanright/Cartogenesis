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

    /**
     * A march that grows a region as it settles ([FastMarchingDistance.OverCells.grow]), which
     * decides the filled plains' cover and surface together (docs/DESIGN_LEDGER.md, TH1-3e4c): with
     * every candidate admitted it is the march with a cost per cell to the last bit, and the march at
     * one cost and with a cost per cell are untouched by it; a region admitted below an arrival is
     * the march's own arrivals there, ringed by its walls and reaching nothing past them; and a wall
     * is never read, so the ground behind one is reached round it and stands higher than it would
     * through it.
     */
    @Test
    fun `a march that grows a region is the plain march when it admits everything, and goes round its walls`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, GRID_ROWS))
        val random = Random(SEED + 2)
        val permitted = BooleanArray(frame.cellCount) { random.nextDouble() < KEPT_SHARE }
        val cells = (0 until frame.cellCount).filter { permitted[it] }.toIntArray()
        val sourceSet = cells.filter { random.nextDouble() < SOURCE_SHARE }.toSet()
        val costs = DoubleArray(frame.cellCount) { LEAST_COST * Math.pow(COST_SPAN, random.nextDouble()) }
        val headStart = DoubleArray(cells.size) { if (cells[it] in sourceSet) 0.0 else Double.POSITIVE_INFINITY }
        val march = FastMarchingDistance.OverCells(frame)
        val plain = DoubleArray(cells.size)
        march.run(cells, cells.size, headStart, costs, plain)
        val sources = cells.filter { it in sourceSet }.toIntArray()
        val grown = DoubleArray(frame.cellCount) { Double.POSITIVE_INFINITY }
        march.grow(sources, sources.size, DoubleArray(sources.size), costs, { permitted[it] }) { cell, arrival ->
            grown[cell] = arrival
            true
        }
        for ((index, cell) in cells.withIndex()) {
            assertEquals(plain[index].toRawBits(), grown[cell].toRawBits(), "cell $cell: the march that admits everything is not the plain march")
        }

        // Admitted below an arrival: the plain march's arrivals there, and walls only beside them.
        val belowKm = plain.filter { it < Double.POSITIVE_INFINITY }.sorted().let { it[it.size / 2] }
        val decided = DoubleArray(frame.cellCount) { Double.POSITIVE_INFINITY }
        val admitted = BooleanArray(frame.cellCount)
        march.grow(sources, sources.size, DoubleArray(sources.size), costs, { permitted[it] }) { cell, arrival ->
            decided[cell] = arrival
            admitted[cell] = arrival < belowKm
            admitted[cell]
        }
        var walls = 0
        for ((index, cell) in cells.withIndex()) {
            if (admitted[cell]) {
                assertEquals(plain[index].toRawBits(), decided[cell].toRawBits(), "cell $cell: an admitted cell's arrival is not the march's")
                continue
            }
            assertTrue(plain[index] >= belowKm, "cell $cell arrives below the bar but was not admitted")
            if (decided[cell] == Double.POSITIVE_INFINITY) continue
            walls++
            val row = frame.rowOf(cell)
            val column = frame.columnOf(cell)
            val sides = intArrayOf(
                row * frame.cellsAcross + (column + 1) % frame.cellsAcross,
                row * frame.cellsAcross + (column + frame.cellsAcross - 1) % frame.cellsAcross,
                frame.northOf(cell), frame.southOf(cell)
            )
            assertTrue(sides.any { admitted[it] }, "cell $cell was reached as a wall with no admitted neighbor")
        }
        assertTrue(walls > 0, "the region admitted below $belowKm has no walls")

        // A wall across a source's front: the ground straight behind it is reached round it.
        val square = (0 until frame.cellCount).filter { frame.rowOf(it) in WALL_ROWS && frame.columnOf(it) in WALL_COLUMNS }.toIntArray()
        val center = (WALL_ROWS.first + WALL_ROWS.last) / 2
        val source = center * frame.cellsAcross + WALL_COLUMNS.first
        val wallColumn = WALL_COLUMNS.first + WALL_OFFSET_COLUMNS
        fun isWall(cell: Int) = frame.columnOf(cell) == wallColumn && abs(frame.rowOf(cell) - center) <= WALL_HALF_ROWS
        val open = DoubleArray(square.size)
        march.run(square, square.size, DoubleArray(square.size) { if (square[it] == source) 0.0 else Double.POSITIVE_INFINITY }, 1.0, open)
        val inSquare = BooleanArray(frame.cellCount).also { mark -> square.forEach { mark[it] = true } }
        val walled = DoubleArray(frame.cellCount) { Double.POSITIVE_INFINITY }
        march.grow(intArrayOf(source), 1, doubleArrayOf(0.0), DoubleArray(frame.cellCount) { 1.0 }, { inSquare[it] }) { cell, arrival ->
            walled[cell] = arrival
            !isWall(cell)
        }
        val behind = center * frame.cellsAcross + wallColumn + 1
        val openBehind = open[square.indexOf(behind)]
        println("FMM GROW: %d cells admitted below %.1f with %d walls; behind a wall %.1f km against %.1f through it".format(
            Locale.ROOT, admitted.count { it }, belowKm, walls, walled[behind], openBehind))
        assertTrue(walled[behind] > openBehind + frame.cellHeightKm, "the cell behind the wall leaned on it: ${walled[behind]} against $openBehind")
        for ((index, cell) in square.withIndex()) {
            if (isWall(cell)) continue
            assertTrue(walled[cell] >= open[index], "cell $cell stands lower behind a wall than without it")
        }
    }

    /**
     * A region that grows with offers along a tree ([FastMarchingDistance.OverCells.TreeOffers]),
     * which carries the filled plains' channels (docs/DESIGN_LEDGER.md, TH1-3e4d): each cell that
     * takes its arrival along the tree stands at its offerer's arrival plus its own grade over the
     * step to the last bit, a straight channel and a diagonal one alike, so a channel's bed follows
     * its own course whatever the cost beside it; an offer equal to a side's update wins it, and
     * one dearer than the side loses; the cells settle in the order of their arrivals; every side
     * pair stands within the dearer cost times the step; and every cell but a seed stands above the
     * cell whose admission set it.
     */
    @Test
    fun `a region's offers along a tree grade each channel along itself, win ties and keep the side bound`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, GRID_ROWS))
        val march = FastMarchingDistance.OverCells(frame)
        val center = (WALL_ROWS.first + WALL_ROWS.last) / 2
        val inSquare = BooleanArray(frame.cellCount) { frame.rowOf(it) in WALL_ROWS && frame.columnOf(it) in WALL_COLUMNS }
        val source = center * frame.cellsAcross + WALL_COLUMNS.first
        // The tree: a channel east along the source's row, and from its middle a branch north-east
        // on the diagonal; each cell's receiver is the cell before it.
        val receiver = IntArray(frame.cellCount) { -1 }
        for (column in WALL_COLUMNS.first + 1..WALL_COLUMNS.last) receiver[center * frame.cellsAcross + column] = center * frame.cellsAcross + column - 1
        val branchFrom = WALL_COLUMNS.first + BRANCH_OFFSET_COLUMNS
        for (step in 1..BRANCH_STEPS) {
            receiver[(center - step) * frame.cellsAcross + branchFrom + step] = (center - step + 1) * frame.cellsAcross + branchFrom + step - 1
        }
        val children = HashMap<Int, MutableList<Int>>()
        for (cell in 0 until frame.cellCount) if (receiver[cell] >= 0) children.getOrPut(receiver[cell]) { ArrayList() }.add(cell)
        val cost = DoubleArray(frame.cellCount) { SIDE_COST }
        fun offers(grade: Double) = FastMarchingDistance.OverCells.TreeOffers { cell, arrival, offer ->
            children[cell]?.forEach { child -> offer.offer(child, arrival + grade * stepKm(frame, cell, child)) }
        }
        class Settled(val arrival: Double, val by: FastMarchingDistance.OverCells.ArrivedBy, val from: Int)
        fun grow(treeOffers: FastMarchingDistance.OverCells.TreeOffers?, region: (Int) -> Boolean): Map<Int, Settled> {
            val settled = LinkedHashMap<Int, Settled>()
            march.grow(intArrayOf(source), 1, doubleArrayOf(0.0), cost, { region(it) }, FastMarchingDistance.OverCells.StepCost.LESSER_OF_THE_TWO, treeOffers) { cell, arrival ->
                settled[cell] = Settled(arrival, march.arrivedBy(cell), march.offeredBy(cell))
                true
            }
            return settled
        }

        // A gentler channel: every tree cell along it at its receiver's arrival plus the grade times the step, to the bit.
        val channel = grow(offers(CHANNEL_GRADE)) { inSquare[it] }
        var treeCells = 0
        for ((cell, at) in channel) {
            if (receiver[cell] < 0 || !inSquare[receiver[cell]]) continue
            treeCells++
            assertEquals(FastMarchingDistance.OverCells.ArrivedBy.TREE, at.by, "channel cell $cell took its arrival from its side")
            assertEquals(receiver[cell], at.from, "channel cell $cell was offered its arrival by ${at.from}, not its receiver")
            val expected = channel.getValue(receiver[cell]).arrival + CHANNEL_GRADE * stepKm(frame, receiver[cell], cell)
            assertEquals(expected.toRawBits(), at.arrival.toRawBits(), "channel cell $cell does not stand at its receiver's level plus its grade")
        }
        // The order of settling, the side bound at the dearer cost, and the way down.
        val order = channel.values.toList()
        for (index in 1 until order.size) assertTrue(order[index].arrival >= order[index - 1].arrival, "the cells settled out of the order of their arrivals")
        var worstShare = 0.0
        for ((cell, at) in channel) {
            if (at.by != FastMarchingDistance.OverCells.ArrivedBy.SOURCE) {
                assertTrue(at.arrival > channel.getValue(at.from).arrival, "cell $cell stands no higher than the cell that set it")
            }
            val row = frame.rowOf(cell)
            val column = frame.columnOf(cell)
            for (side in intArrayOf(row * frame.cellsAcross + column + 1, frame.northOf(cell))) {
                val other = channel[side] ?: continue
                val stepKm = if (side == frame.northOf(cell)) frame.cellHeightKm else frame.eastWestStepKm[row]
                val allowed = maxOf(cost[cell], cost[side]) * stepKm
                worstShare = maxOf(worstShare, abs(at.arrival - other.arrival) / allowed)
            }
        }
        println("FMM TREE: %d channel cells along the tree to the bit; side pairs within %.4f of the dearer cost's step".format(Locale.ROOT, treeCells, worstShare))
        assertTrue(treeCells >= WALL_COLUMNS.last - WALL_COLUMNS.first + BRANCH_STEPS - 1, "the channel holds $treeCells cells")
        assertTrue(worstShare <= 1.0 + SIDE_BOUND_ULPS, "a side pair stands $worstShare of the dearer cost's step apart")

        // A one-cell corridor along the channel, the offer at the side's own cost: equal arrivals,
        // and the tree's wins; a dearer channel loses to the side everywhere.
        val corridor = { cell: Int -> inSquare[cell] && frame.rowOf(cell) == center }
        val sideOnly = grow(null, corridor)
        val tied = grow(offers(SIDE_COST), corridor)
        val dearer = grow(offers(DEARER_GRADE), corridor)
        for ((cell, at) in sideOnly) {
            if (cell == source) continue
            assertEquals(at.arrival.toRawBits(), tied.getValue(cell).arrival.toRawBits(), "corridor cell $cell: the tied offer moved the arrival")
            assertEquals(FastMarchingDistance.OverCells.ArrivedBy.TREE, tied.getValue(cell).by, "corridor cell $cell: an equal offer lost to the side")
            assertEquals(at.arrival.toRawBits(), dearer.getValue(cell).arrival.toRawBits(), "corridor cell $cell: the dearer offer moved the arrival")
            assertEquals(FastMarchingDistance.OverCells.ArrivedBy.SIDE, dearer.getValue(cell).by, "corridor cell $cell: a dearer offer beat the side")
        }
    }

    /** The ground between two neighbors, km, as the plains step it: a row's step east, a row's height, the great circle on a diagonal. */
    private fun stepKm(frame: GroundFrame, from: Int, to: Int): Double = when {
        frame.rowOf(from) == frame.rowOf(to) -> frame.eastWestStepKm[frame.rowOf(from)]
        frame.columnOf(from) == frame.columnOf(to) -> frame.cellHeightKm
        else -> frame.distanceKm(from, to)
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

        /** The walled square: its rows and columns near the equator, the wall's column past the source and its half-length in rows. */
        val WALL_ROWS = 108..148
        val WALL_COLUMNS = 200..260
        const val WALL_OFFSET_COLUMNS = 10
        const val WALL_HALF_ROWS = 8

        /**
         * The tree fixture, in the walled square: the side's cost a km, a channel's gentler grade (a
         * fifth of it, as a trunk's to the overbank's), and a dearer one; where the diagonal branch
         * leaves the channel, and its steps.
         */
        const val SIDE_COST = 1.0
        const val CHANNEL_GRADE = 0.2
        const val DEARER_GRADE = 2.0
        const val BRANCH_OFFSET_COLUMNS = 20
        const val BRANCH_STEPS = 15

        /** The side bound's rounding: the arrivals are doubles summed over a few hundred steps. */
        const val SIDE_BOUND_ULPS = 1e-9
    }
}
