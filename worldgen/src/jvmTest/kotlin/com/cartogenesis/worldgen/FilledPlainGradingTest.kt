package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.SedimentFill
import java.util.Locale
import kotlin.math.abs
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The filled plains are graded on the ground, smooth from their outlets (docs/DESIGN_LEDGER.md,
 * TH1-3e4, TH1-3e4b and TH1-3e4c; docs/CONVENTIONS.md, rule 13).
 *
 * Earth's aggrading plains are smooth to a few meters across their interfluves: each channel graded
 * at the slope its catchment sets (`FlintsLaw`) and the ground beside it rising at the overbank's
 * grade (`PlainApron`). So no two cells side by side on a plain may differ by more than the dearer
 * of the two cells' side costs over the ground between them, the steeper of the overbank's grade and
 * the cell's belt grade ([SedimentFill.DrawnPlain.gradeMetresPerKm]); a channel's own grade along its
 * course is gentler, and a channel cell is held to its side cost like any other
 * (docs/DESIGN_LEDGER.md, TH1-3e4d). Until TH1-3e4 the
 * surface was graded along each cell's eight-neighbor path from its outlet, divided by the plain's
 * sinuosity: on a flat floor those paths are the priority flood's straight chains, two neighbors on
 * different chains stood a hundred meters apart, and on the site's world the step was a trench
 * five cells wide down the grid's diagonal that the rivers filled as a straight lake.
 *
 * Read at 1,024 rows, the grid the application draws, on the census's four worlds and the site's,
 * over every plain's cells that are land and filled ([FilledPlains.of]).
 */
class FilledPlainGradingTest {

    @Test
    fun `no two neighbors on a filled plain differ by more than the steeper one's grade over the ground between them`() {
        val complaints = ArrayList<String>()
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val drawn = FilledPlains.drawn(world)
            val steps = PlainSteps.read(config, drawn)
            println(
                "PLAIN STEPS %s at %d rows: %d side pairs on %d plains; the largest rise %.3f of what the gradient allows (%.2f m at (%d, %d)), the 99th percentile %.3f; %d past the bound; %d cells reached at a corner only, left out"
                    .format(Locale.ROOT, name, ROWS, steps.pairs, drawn.plains.size, steps.largestShare, steps.largestRiseMetres,
                        steps.largestColumn, steps.largestRow, steps.percentileShare(PERCENTILE), steps.pastTheBound.size, steps.cornerCells)
            )
            steps.pastTheBound.take(REPORTED_PLACES).forEach { complaints.add("$name: $it") }
            if (steps.pastTheBound.size > REPORTED_PLACES) complaints.add("$name: and ${steps.pastTheBound.size - REPORTED_PLACES} more")
        }
        assertTrue("the plains step past their gradient: " + complaints.joinToString("; "), complaints.isEmpty())
    }

    /**
     * Every cell of a plain has a way down: following each cell's lowest neighbor on the plain
     * reaches a cell the plain is graded from, with no cycle, because every other cell has a
     * neighbor strictly lower. An invariant of the grading, which held of the paths too, so it is a
     * guard against a regrading that strands a cell and not a regression this part removes.
     */
    @Test
    fun `every cell of a filled plain has a way down to where the plain is graded from`() {
        val complaints = ArrayList<String>()
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val drawn = FilledPlains.drawn(world)
            val stranded = PlainSteps.stranded(config, drawn)
            println("PLAIN WAY DOWN %s at %d rows: %d cells on %d plains, %d with no neighbor lower that is not a source".format(
                Locale.ROOT, name, ROWS, drawn.plains.sumOf { it.cells.size }, drawn.plains.size, stranded.size))
            stranded.take(REPORTED_PLACES).forEach { complaints.add("$name: $it") }
        }
        assertTrue("cells on the plains have no way down: " + complaints.joinToString("; "), complaints.isEmpty())
    }

    /**
     * Each grading settles a plain's cover and its surface in one march: every candidate is decided
     * as it settles, against the surface it gets, so the main body of every plain is one march a
     * grading, with the pieces joined to it only at corners grown after it. A record of the design
     * rather than a regression guard: it can fail only if a loop that grades and regrades a plain
     * until its cover stops moving is brought back, as the pass cap it replaces had to bound
     * (docs/DESIGN_LEDGER.md, TH1-3e4b and TH1-3e4c).
     */
    @Test
    fun `every plain's grading settles its cover and its surface in one march`() {
        val complaints = ArrayList<String>()
        val worlds = FilledPlains.worlds(ROWS) + ("seed $EXTRA_SEED" to WorldGenConfig.forRows(EXTRA_SEED, ROWS))
        for ((name, config) in worlds) {
            val world = SharedWorlds.world(config)
            val drawn = FilledPlains.drawn(world)
            val mostBody = drawn.plains.maxOfOrNull { it.bodyMarches.maxOrNull() ?: 0 } ?: 0
            val mostPieces = drawn.plains.maxOfOrNull { it.pieceMarches.maxOrNull() ?: 0 } ?: 0
            println("PLAIN MARCHES %s at %d rows: %d plains, the most marches a grading's body took %d, the most for its corner pieces %d; plains by their gradings' piece marches %s".format(
                Locale.ROOT, name, ROWS, drawn.plains.size, mostBody, mostPieces,
                drawn.plains.groupingBy { it.pieceMarches.sum() }.eachCount().toSortedMap()))
            drawn.plains.filter { plain -> plain.bodyMarches.any { it != 1 } }.forEach {
                complaints.add("$name: basin ${it.basin}'s plain of ${it.cells.size} cells took ${it.bodyMarches.joinToString()} marches for its gradings' bodies")
            }
        }
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())
    }

    private companion object {
        /** The application's grid, where the site's straight lake was seen. */
        const val ROWS = 1_024

        /** The sixth of the measures' worlds, beside [FilledPlains.worlds]. */
        const val EXTRA_SEED = 1066L

        const val PERCENTILE = 0.99
        const val REPORTED_PLACES = 12
    }
}

/**
 * The rise between side neighbors on the filled plains, against the dearer of the two cells' side
 * costs over the ground between them, read off the plains [SedimentFill] drew ([FilledPlains.Drawn]).
 */
internal class PlainSteps private constructor(
    val pairs: Int,
    /** Each pair's rise over what the gradient allows, ascending. */
    private val shares: DoubleArray,
    val largestShare: Double,
    val largestRiseMetres: Double,
    val largestColumn: Int,
    val largestRow: Int,
    val pastTheBound: List<String>,
    val cornerCells: Int
) {
    fun percentileShare(fraction: Double): Double = if (shares.isEmpty()) 0.0 else shares[((shares.size - 1) * fraction).toInt()]

    companion object {
        /**
         * The bound's margin over the dearer side cost times the ground between two cells: none. Each
         * cell's surface is fast marching's update from its settled neighbors across and along,
         * which is no higher than the one-sided solution from any one of them, that neighbor's
         * surface plus the lesser of the two cells' costs over the step between them
         * (`FastMarchingDistance.upwindSolution`), or an offer along its channel, which only lowers
         * it; and a cell settled before its neighbor stands no higher than the neighbor. So of two
         * neighbors the later stands no more than the dearer cost over the step above the earlier,
         * and the bound holds in exact arithmetic; what is allowed past it is the float the surface
         * is kept in, half its last place on each side.
         */
        const val DISCRETIZATION_MARGIN = 0.0

        fun read(config: WorldGenConfig, drawn: FilledPlains.Drawn): PlainSteps {
            val frame = GroundFrame.of(config)
            val metresPerField = config.scale.reliefSpanMetres.toDouble()
            val indexOf = IntArray(frame.cellCount) { -1 }
            val shares = ArrayList<Double>()
            val past = ArrayList<String>()
            var largest = 0.0
            var largestRise = 0.0
            var largestCell = -1
            var corner = 0
            for (plain in drawn.plains) {
                plain.cells.forEachIndexed { index, cell -> indexOf[cell] = index }
                fun compare(index: Int, cell: Int, partner: Int, runKm: Double) {
                    val other = indexOf[partner]
                    if (other < 0 || plain.reachedAtACornerOnly[other] || !drawn.plain[partner]) return
                    val here = plain.surface[index]
                    val there = plain.surface[other]
                    val riseMetres = abs(here.toDouble() - there.toDouble()) * metresPerField
                    val allowedMetres = maxOf(plain.gradeMetresPerKm[index], plain.gradeMetresPerKm[other]).toDouble() * runKm
                    val roundingMetres = Math.ulp(maxOf(abs(here), abs(there))).toDouble() * metresPerField
                    val share = riseMetres / allowedMetres
                    shares.add(share)
                    if (share > largest) {
                        largest = share
                        largestRise = riseMetres
                        largestCell = cell
                    }
                    if (riseMetres > allowedMetres * (1 + DISCRETIZATION_MARGIN) + roundingMetres) {
                        past.add(
                            "basin %d at (%d, %d): %.2f m beside (%d, %d) over %.2f km, where %.3f m is allowed".format(
                                Locale.ROOT, plain.basin, frame.columnOf(cell), frame.rowOf(cell), riseMetres,
                                frame.columnOf(partner), frame.rowOf(partner), runKm, allowedMetres + roundingMetres
                            )
                        )
                    }
                }
                for ((index, cell) in plain.cells.withIndex()) {
                    if (plain.reachedAtACornerOnly[index]) {
                        corner++
                        continue
                    }
                    if (!drawn.plain[cell]) continue
                    val row = frame.rowOf(cell)
                    val column = frame.columnOf(cell)
                    val east = row * frame.cellsAcross + (column + 1) % frame.cellsAcross
                    compare(index, cell, east, frame.eastWestStepKm[row])
                    compare(index, cell, frame.southOf(cell), frame.cellHeightKm)
                    // The pair across the north pole, once: the south pole's is the last row's south.
                    if (row == 0 && column < frame.halfTurnColumns) compare(index, cell, frame.northOf(cell), frame.cellHeightKm)
                }
                plain.cells.forEach { indexOf[it] = -1 }
            }
            val sorted = shares.toDoubleArray().also { it.sort() }
            return PlainSteps(
                sorted.size, sorted, largest, largestRise,
                if (largestCell >= 0) frame.columnOf(largestCell) else -1, if (largestCell >= 0) frame.rowOf(largestCell) else -1,
                past, corner
            )
        }

        /**
         * The cells of [drawn]'s plains, sources aside, with no neighbor on the same plain standing
         * strictly lower: the eight neighbors on the sphere, across a pole as the ground continues.
         */
        fun stranded(config: WorldGenConfig, drawn: FilledPlains.Drawn): List<String> {
            val frame = GroundFrame.of(config)
            val indexOf = IntArray(frame.cellCount) { -1 }
            val found = ArrayList<String>()
            for (plain in drawn.plains) {
                plain.cells.forEachIndexed { index, cell -> indexOf[cell] = index }
                for ((index, cell) in plain.cells.withIndex()) {
                    if (plain.isSource[index]) continue
                    val column = frame.columnOf(cell)
                    val row = frame.rowOf(cell)
                    var lower = false
                    for (rowStep in -1..1) for (columnStep in -1..1) {
                        if (rowStep == 0 && columnStep == 0) continue
                        val neighbor = frame.cellAt(column, row, columnStep, rowStep)
                        if (neighbor < 0) continue
                        val other = indexOf[neighbor]
                        if (other >= 0 && plain.surface[other] < plain.surface[index]) lower = true
                    }
                    if (!lower) found.add("basin ${plain.basin} at ($column, $row)")
                }
                plain.cells.forEach { indexOf[it] = -1 }
            }
            return found
        }
    }
}
