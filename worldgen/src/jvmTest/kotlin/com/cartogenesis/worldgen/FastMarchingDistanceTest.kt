package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.LongMinHeap
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.SedimentFill
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Fast marching on the ground: a front from a source by the pole reaches every bearing at its
 * distance on the sphere, and a passage whose only way through is across a pole is passed, by the
 * plain march and by the stepping the shelves' march walks (docs/DESIGN_LEDGER.md, TH1-3e1).
 */
class FastMarchingDistanceTest {

    /**
     * A front from a cell on row 0 reaches a ring of cells at one distance on the ground with one
     * arrival all round, within the scheme's own error.
     *
     * The tolerance is stated from the scheme before the run. The update is exact for a plane
     * front, so the error is the front's curvature's: over a step `h` a circle of radius `r` falls
     * `h^2 / 2r` behind the plane the update assumes, and summed over the steps out to a ring `N`
     * steps away that is `(h / 2) ln N`, with half a step more for the source standing off the
     * pole by half a row. So the ring's arrivals, each less its own cell's true distance, may spread
     * by `(h / 2)(1 + ln N)`, `h` the larger spacing, a row's height, near a pole. On the sheet the
     * cells across the pole were reached only round the row, at the equator's width a step.
     */
    @Test
    fun `a march from by the pole reaches a ring at one arrival all round`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, RING_GRID_ROWS))
        val source = SOURCE_COLUMN
        val distance = FloatArray(frame.cellCount) { FastMarchingDistance.UNREACHED }
        distance[source] = 0f
        FastMarchingDistance.run(frame, distance, BooleanArray(frame.cellCount) { true })
        val stepKm = frame.cellHeightKm
        val ringKm = RING_ROWS * stepKm
        val toleranceKm = stepKm / 2.0 * (1.0 + ln(RING_ROWS.toDouble()))
        var least = Double.MAX_VALUE
        var most = -Double.MAX_VALUE
        var ringCells = 0
        var leastAt = -1
        var mostAt = -1
        for (cell in 0 until frame.cellCount) {
            val trueKm = frame.distanceKm(source, cell)
            if (abs(trueKm - ringKm) > stepKm / 2.0) continue
            ringCells++
            val error = distance[cell] - trueKm
            if (error < least) { least = error; leastAt = cell }
            if (error > most) { most = error; mostAt = cell }
        }
        println(
            ("FMM ring %.0f km from a source on row 0, %d cells: arrival less the true distance %.2f to %.2f km (at (%d,%d) and (%d,%d))," +
                " a spread of %.2f km against the scheme's %.2f").format(
                Locale.ROOT, ringKm, ringCells, least, most, frame.columnOf(leastAt), frame.rowOf(leastAt),
                frame.columnOf(mostAt), frame.rowOf(mostAt), most - least, toleranceKm
            )
        )
        assertTrue(ringCells > 0, "no ring")
        assertTrue(most - least <= toleranceKm, "the ring's arrivals spread by ${most - least} km against the scheme's $toleranceKm")
    }

    /**
     * Two strips of sea down the meridians half a turn apart, joined only across the north pole: a
     * march from the foot of one reaches the foot of the other, as far as the walk up one, across
     * the pole and down the other. Each strip is one column wide, so the march steps along the
     * meridian only, and the arrival is that walk exactly.
     */
    @Test
    fun `a passage whose only way through is across a pole is passed by the plain march`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, PASSAGE_GRID_ROWS))
        val (permitted, from, to) = meridianStrips(frame, besideColumns = 0)
        val distance = FloatArray(frame.cellCount) { FastMarchingDistance.UNREACHED }
        distance[from] = 0f
        FastMarchingDistance.run(frame, distance, permitted)
        val walkKm = (2 * STRIP_ROWS + 1) * frame.cellHeightKm
        println("FMM across the pole: the far strip's foot reached at %.2f km, the walk is %.2f km".format(Locale.ROOT, distance[to], walkKm))
        assertEquals(walkKm, distance[to].toDouble(), walkKm * 1e-5, "the far strip's foot")
    }

    /**
     * The same passage, and one joined only at a corner across the pole, walked as the shelves'
     * fronts walk them: each front's arrival from the cells of its own that stand beside a cell
     * ([FastMarchingDistance.arrivalFromNeighbours]), or across a corner by the corner's own step
     * where the sea joins two cells only there, over the neighbors the shelves' march reads
     * ([SedimentFill.forEachNeighbourOnTheSphere]) and closed where the trench closes a corner
     * ([SedimentFill.crossesTrenchAtCorner]), whose two side cells past a pole are the one along
     * the row and the one across the pole.
     */
    @Test
    fun `a passage across a pole is passed by the shelves' stepping, and a trench there closes it`() {
        val frame = GroundFrame.of(WorldGenConfig.forRows(0L, PASSAGE_GRID_ROWS))
        for (besideColumns in listOf(0, 1)) {
            val (sea, from, to) = meridianStrips(frame, besideColumns)
            val reached = shelfStyleMarch(frame, sea, BooleanArray(frame.cellCount), from)
            println(
                "FMM shelves' stepping across the pole, strips %d column%s apart past the half turn: the far foot at %.1f km".format(
                    Locale.ROOT, besideColumns, if (besideColumns == 1) "" else "s", reached[to]
                )
            )
            assertTrue(reached[to] < FastMarchingDistance.UNREACHED, "the shelves' stepping did not cross the pole ($besideColumns columns past the half turn)")
        }
        // A trench on the corner's side cells shuts the corner passage, as it does anywhere.
        val (sea, from, to) = meridianStrips(frame, besideColumns = 1)
        val across = frame.cellsAcross
        val blocked = BooleanArray(frame.cellCount)
        // The two cells beside the step from (column, 0) to (column + 1 + half, 0): (column + 1, 0)
        // along the row, which is dry, and (column + half, 0) across the pole, made the trench's.
        blocked[(SOURCE_COLUMN + across / 2) % across] = true
        val stepped = frame.cellAt(SOURCE_COLUMN, 0, 1, -1)
        assertTrue(SedimentFill.crossesTrenchAtCorner(frame, SOURCE_COLUMN, 1, -1, sea, blocked), "the trench does not close the corner across the pole")
        assertEquals((SOURCE_COLUMN + 1 + across / 2) % across, stepped)
        val shut = shelfStyleMarch(frame, sea, blocked, from)
        assertFalse(shut[to] < FastMarchingDistance.UNREACHED, "the corner passage stayed open past a trench")
    }

    /**
     * A sea of two one-column strips, [STRIP_ROWS] rows down from the north pole: one at
     * [SOURCE_COLUMN] and one half a turn round and [besideColumns] further east, the second
     * joined to the first only across the pole, by a side at 0 and a corner at 1. Gives the sea,
     * the first strip's foot and the second's.
     */
    private fun meridianStrips(frame: GroundFrame, besideColumns: Int): Triple<BooleanArray, Int, Int> {
        val across = frame.cellsAcross
        val farColumn = (SOURCE_COLUMN + across / 2 + besideColumns) % across
        val sea = BooleanArray(frame.cellCount) { cell ->
            val row = cell / across
            val column = cell % across
            row <= STRIP_ROWS && (column == SOURCE_COLUMN || column == farColumn)
        }
        return Triple(sea, STRIP_ROWS * across + SOURCE_COLUMN, STRIP_ROWS * across + farColumn)
    }

    /**
     * Arrival over [sea] from [from] as the shelves' fronts take cells: settled in the order of
     * arrival, each offered from its settled neighbors by the eikonal update over those beside it,
     * or by the corner's own step on the ground where none beside it is settled and the trench
     * does not close the corner.
     */
    private fun shelfStyleMarch(frame: GroundFrame, sea: BooleanArray, blocked: BooleanArray, from: Int): FloatArray {
        val arrival = FloatArray(frame.cellCount) { FastMarchingDistance.UNREACHED }
        val settled = BooleanArray(frame.cellCount)
        val heap = LongMinHeap()
        fun key(at: Float, cell: Int): Long = (at.toRawBits().toLong() shl 32) or cell.toLong()
        arrival[from] = 0f
        heap.push(key(0f, from))
        while (!heap.isEmpty()) {
            val cell = (heap.pop() and 0xFFFF_FFFFL).toInt()
            if (settled[cell]) continue
            settled[cell] = true
            SedimentFill.forEachNeighbourOnTheSphere(frame, cell) { next, columnStep, rowStep ->
                if (!sea[next] || blocked[next] || settled[next]) return@forEachNeighbourOnTheSphere
                var at = FastMarchingDistance.arrivalFromNeighbours(next, frame, 1.0) { near ->
                    if (settled[near]) arrival[near].toDouble() else Double.POSITIVE_INFINITY
                }
                if (at == Double.POSITIVE_INFINITY) {
                    if (SedimentFill.crossesTrenchAtCorner(frame, cell, columnStep, rowStep, sea, blocked)) return@forEachNeighbourOnTheSphere
                    at = arrival[cell] + frame.distanceKm(cell, next)
                }
                if (at.toFloat() < arrival[next]) {
                    arrival[next] = at.toFloat()
                    heap.push(key(arrival[next], next))
                }
            }
        }
        return arrival
    }

    private companion object {
        /** 512 by 256 cells of 78 km for the ring, 64 by 32 of 625 km for the passages. */
        const val RING_GRID_ROWS = 256
        const val PASSAGE_GRID_ROWS = 32

        /** The ring's distance from the source, in rows of ground. */
        const val RING_ROWS = 20

        /** The source's column on row 0, and the near strip's. */
        const val SOURCE_COLUMN = 11

        /** How far the strips run down from the pole, in rows. */
        const val STRIP_ROWS = 6
    }
}
