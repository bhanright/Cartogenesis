package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.RowSteps
import com.cartogenesis.worldgen.model.FloatField
import kotlin.concurrent.Volatile
import kotlin.math.sqrt

/**
 * The surface water follows across ground the depression fill raised.
 *
 * [FlowRouting.fillDepressions] lifts every cell of a hollow to its spill and then one
 * [FlowRouting.FLAT_GRADIENT_STEP] higher per cell of flood, so that a filled flat still slopes
 * back toward the cell the flood entered it from. That staircase is the flood's own expansion
 * order: its level sets are the shells of the grid's chessboard distance from the entry, so a cell
 * on the entry's diagonal has exactly one lower neighbour and a course crossing the flat is drawn
 * with a ruler at one of eight bearings, and neither the facet rule nor the sub-grid draw in
 * [FlowRouting.flowDirections] has a slope to work against. See `docs/DESIGN_LEDGER.md`, F30b, and
 * `GEOGRAPHY.md`, "A river crossing smooth ground does not run in a ruled line".
 *
 * A filled flat is, physically, a sheet of water or a floodplain, and water spread over a flat
 * sheet draining to one outlet follows a potential that satisfies Poisson's equation: rain falling
 * evenly on the flat is the source, the entry the flood came through is the sink, and the rim the
 * flat cannot cross lets nothing through. Its level sets are smooth curves closing on the entry, so
 * the facet rule sees a bearing that turns as the course goes and the draw has a share to spend.
 * Solved here per flat, in double precision, on the ground: each row's own step east, so a flat
 * near a pole is as round on the ground as one at the equator and its level sets are not the
 * sheet's ([RowStencil]). Laid into the band between the entry's own height and the flat's lowest
 * raised level, so every rim cell that drained into the flat still stands above all of it and the
 * entry still stands below: the network stays a forest and nothing downstream has to know.
 *
 * The staircase itself is kept on the filled field for everything that reads it as a level — the
 * outlet walk in [HydraulicErosion] tells a real gradient from the fill's by that step, and the
 * lakes read their depth off it. Only the routing sees the potential.
 */
internal object FlatRouting {

    /**
     * The routing surface for [FlowRouting.flowDirections]: the filled field, except across raised
     * flats, where it is the potential above.
     *
     * Land cells the fill left alone keep their filled value, and ocean cells their true elevation,
     * which is what the routing has always read for them. A flat whose potential cannot be laid
     * without leaving one of its cells with no lower neighbour — which a converged solve cannot do,
     * and a solve cut short by [MOST_ITERATIONS_FLOOR] might — keeps the staircase, and
     * [Surface.flatsKept] counts how many did.
     */
    class Surface(
        /** The routing surface, one entry per cell. */
        val heights: DoubleArray,
        /** The flats the fill raised, each one connected set of raised cells. */
        val flats: Int,
        /** How many of [flats] kept the fill's staircase. */
        val flatsKept: Int,
        /** The raised cells over every flat. */
        val raisedCells: Int,
        /**
         * How many of [flats] the solve left with its residual above [RESIDUAL_TOLERANCE], stopped
         * by its step cap or by the recurrence breaking down. Such a potential is still laid where it
         * can be, as a converged one is, and is counted here because the laying cannot tell it apart.
         */
        val flatsCapped: Int,
        /** The worst of the flats' residuals at the solve's exit, relative to the rain put in: 0 with no flat. */
        val worstRelativeResidual: Double,
        /**
         * The worst of those among the flats whose potential was laid: what reaches the routing. A
         * solve that stops far short tends to leave a member at or below nothing, and its flat then
         * keeps the staircase, so the worst of all is usually a kept flat's.
         */
        val worstLaidRelativeResidual: Double
    )

    /**
     * One flat's solve, handed to [flatWatch]: the row its members' median lies on, how many members
     * it has, the conjugate-gradient steps taken, whether it stopped short of [RESIDUAL_TOLERANCE],
     * its residual at exit relative to the rain put in, and whether its potential was laid.
     */
    class SolvedFlat(
        val medianRow: Int,
        val members: Int,
        val iterations: Int,
        val capped: Boolean,
        val relativeResidual: Double,
        val laid: Boolean
    )

    /**
     * Handed every flat [surfaceOf] solves, while a probe or a guard is listening: the per-flat twin
     * of [surfaceWatch], for reading the flats by latitude. Diagnostics only, and it changes nothing.
     */
    @Volatile
    internal var flatWatch: ((SolvedFlat) -> Unit)? = null

    /**
     * Handed every [Surface] [surfaceOf] lays, while a guard is listening.
     *
     * Every routing pass in the pipeline lays one and throws it away, so without this a flat that
     * fell back to the staircase inside a hydraulic round or the river stage is invisible to
     * everything but the routing itself. Diagnostics only: set by a test around a generation and
     * cleared after it, and it changes nothing about the surface.
     */
    @Volatile
    internal var surfaceWatch: ((Surface) -> Unit)? = null

    fun surfaceOf(
        width: Int,
        height: Int,
        isLand: BooleanArray,
        elevation: FloatField,
        filled: FloatField,
        seed: Long,
        steps: RowSteps,
        smoothFieldLatticeColumns: Int
    ): Surface {
        require(steps.cellsDown == height) { "steps for ${steps.cellsDown} rows on a grid of $height" }
        val cellCount = width * height
        val stencil = RowStencil.of(steps)
        val ground = elevation.data
        val lifted = filled.data
        val surface = DoubleArray(cellCount) {
            (if (isLand[it]) lifted[it] else ground[it]).toDouble()
        }
        val raised = BooleanArray(cellCount) { isLand[it] && lifted[it] > ground[it] }

        val localIndex = IntArray(cellCount) { -1 }
        var stack = IntArray(1024)
        var members = IntArray(1024)
        var flats = 0
        var flatsKept = 0
        var raisedCells = 0
        var flatsCapped = 0
        var worstRelativeResidual = 0.0
        var worstLaidRelativeResidual = 0.0

        for (start in 0 until cellCount) {
            if (!raised[start] || localIndex[start] >= 0) continue

            // One flat: every raised cell reachable from this one through raised cells.
            var memberCount = 0
            var stackTop = 0
            stack[stackTop++] = start
            localIndex[start] = 0
            members[0] = start
            memberCount = 1
            var lowestLevel = lifted[start]
            while (stackTop > 0) {
                val cell = stack[--stackTop]
                if (lifted[cell] < lowestLevel) lowestLevel = lifted[cell]
                FlowRouting.forEachNeighbour(width, height, cell % width, cell / width) { neighbour ->
                    if (raised[neighbour] && localIndex[neighbour] < 0) {
                        if (memberCount == members.size) members = members.copyOf(memberCount * 2)
                        if (stackTop == stack.size) stack = stack.copyOf(stack.size * 2)
                        localIndex[neighbour] = memberCount
                        members[memberCount++] = neighbour
                        stack[stackTop++] = neighbour
                    }
                }
            }
            flats++
            raisedCells += memberCount

            // The entry: the cell the flood raised this flat's lowest cell from, one step below it,
            // and every other unraised neighbour standing that low. Such a cell always exists,
            // because the lowest cell of a flat was raised from something lower that was not raised
            // itself — had it been, it would be in this flat and lower still.
            val entryLevel = lowestLevel.toDouble()
            val entryHeight = highestEntryOf(width, height, members, memberCount, localIndex, surface, entryLevel)
            val rows = IntArray(memberCount) { members[it] / width }
            rows.sort()
            val medianRow = rows[memberCount / 2]
            val solved = solvePotential(
                width, height, members, memberCount, localIndex, surface, entryLevel, seed, stencil,
                stencil.runsAlongRows(medianRow), smoothFieldLatticeColumns
            )
            val potential = solved.potential
            if (solved.capped) flatsCapped++
            if (solved.relativeResidual > worstRelativeResidual) worstRelativeResidual = solved.relativeResidual

            val laid = potential != null &&
                layInBand(width, height, members, memberCount, surface, potential, entryHeight, entryLevel)
            if (!laid) flatsKept++
            else if (solved.relativeResidual > worstLaidRelativeResidual) worstLaidRelativeResidual = solved.relativeResidual
            flatWatch?.invoke(SolvedFlat(medianRow, memberCount, solved.iterations, solved.capped, solved.relativeResidual, laid))
            // The local index is per flat; clear it so the next flat's neighbours are not mistaken
            // for this one's. Raised cells of this flat stay marked as visited through `raised`.
            for (member in 0 until memberCount) {
                raised[members[member]] = false
                localIndex[members[member]] = LAID
            }
        }
        val laidSurface = Surface(surface, flats, flatsKept, raisedCells, flatsCapped, worstRelativeResidual, worstLaidRelativeResidual)
        surfaceWatch?.invoke(laidSurface)
        return laidSurface
    }

    /**
     * What [solvePotential] returns: the potential, or null where the solve left a member at or
     * below nothing; the steps it took; whether it stopped with its residual above
     * [RESIDUAL_TOLERANCE]; and that residual relative to the rain put in.
     */
    private class Solved(val potential: DoubleArray?, val iterations: Int, val capped: Boolean, val relativeResidual: Double)

    /** Marks a raised cell whose flat has been handled, so the component walk does not revisit it. */
    private const val LAID = Int.MAX_VALUE

    /**
     * The weight on a neighbour along the cell's longer side: the unit the other two are set
     * against. East-west on cells no taller than they are wide, north-south on taller ones.
     */
    private const val LONG_SIDE_WEIGHT = 1.0

    /** The Laplacian's three weights on one shape of cell: a neighbour east or west, north or south, and diagonal. */
    internal class Stencil(val eastWest: Double, val northSouth: Double, val diagonal: Double)

    /**
     * The weights of [solvePotential]'s Laplacian on a grid whose rows have their own steps, per
     * edge so the matrix stays symmetric: [eastWest] on a row's edges east and west, and
     * [northSouthToSouth] and [diagonalToSouth] on the edges from a row to the row south of it; with
     * [rainShare], the share of the equator's cell each row's cell is on the ground, which is the
     * share of the flat's rain it gathers.
     *
     * Each weight is [stencil]'s for the cell its edge crosses, the shape the edge's legs give it: a
     * row's own step east and a row's height for an edge along the row, and for an edge between two
     * rows the step east at the geometric mean of their cosines, the haversine's own term, the one
     * the diagonal's length is read by ([RowSteps]). Then each is scaled so that its stencil's
     * second derivative on the ground carries the coefficient its cell's ground does: the
     * equator's, times the cosine of the latitude, the cell's area against the equator's. That is the
     * finite-volume form of the sphere's own Laplacian, whose row-to-row term `(1/cos) d/dphi (cos
     * d/dphi)` the cosine's change between the two edges of a row carries. With one coefficient on
     * every row instead the operator is the tangent plane's at each row: on a flat three degrees
     * across at 80 degrees the potential then stood 3.9% higher on its poleward side than on its
     * equatorward one at the same distance on the ground, against 0.6% this way
     * (docs/DESIGN_LEDGER.md, R1 row steps). Isotropy at a cell holds to the cosine's change over
     * one row; every weight is positive, as [stencil]'s are, so the maximum principle holds.
     *
     * Read on a flat sheet ([RowSteps.sheet]) every cosine is one, every scale is one to the bit,
     * and the weights are [stencil]'s for the sheet's cells, the stencil the flats were solved on
     * before each row had its own steps.
     */
    internal class RowStencil(
        val eastWest: DoubleArray,
        val northSouthToSouth: DoubleArray,
        val diagonalToSouth: DoubleArray,
        val rainShare: DoubleArray,
        /** A row's height in the equator's cell widths, which [runsAlongRows] sets each row's step east against. */
        private val northSouthInCellWidths: Double,
        private val eastWestInCellWidths: DoubleArray
    ) {
        /**
         * Whether a flat whose members' median lies on [row] is preconditioned along its rows rather
         * than its columns: where the row's step east is shorter than its step north, the east-west
         * weight is the larger and the rows are the stiff direction ([LineRuns]).
         */
        fun runsAlongRows(row: Int): Boolean = eastWestInCellWidths[row] < northSouthInCellWidths

        companion object {
            fun of(steps: RowSteps): RowStencil {
                val rows = steps.cellsDown
                val northSouth = steps.cellHeightInCellWidths
                val cosine = DoubleArray(rows) { steps.eastWestInCellWidthsAt(it) }
                // The equator's coefficient, on the sheet's cell a cell width wide.
                val equator = stencil(northSouth)
                val equatorCoefficient = equator.eastWest + 2.0 * equator.diagonal
                // [stencil]'s weights for a cell [across] wide, scaled to carry [across] times the
                // equator's coefficient: its own coefficient is (e + 2d) across^2 on the ground.
                fun scaled(across: Double): Pair<Stencil, Double> {
                    val shape = stencil(northSouth / across)
                    return shape to equatorCoefficient / ((shape.eastWest + 2.0 * shape.diagonal) * across)
                }
                val eastWest = DoubleArray(rows)
                for (row in 0 until rows) {
                    val (shape, scale) = scaled(cosine[row])
                    eastWest[row] = shape.eastWest * scale
                }
                val between = (rows - 1).coerceAtLeast(0)
                val northSouthToSouth = DoubleArray(between)
                val diagonalToSouth = DoubleArray(between)
                for (row in 0 until between) {
                    val (shape, scale) = scaled(kotlin.math.sqrt(cosine[row] * cosine[row + 1]))
                    northSouthToSouth[row] = shape.northSouth * scale
                    diagonalToSouth[row] = shape.diagonal * scale
                }
                return RowStencil(eastWest, northSouthToSouth, diagonalToSouth, cosine, northSouth, cosine)
            }
        }
    }

    /**
     * The weights of [solvePotential]'s Laplacian on cells [cellHeightInCellWidths] as tall as they
     * are wide: isotropic on the ground, and every one of them positive whatever shape the cells are.
     *
     * The derivation. Measure the ground in cell widths, so a neighbour east or west is one away,
     * one north or south `r` away and a diagonal one `(±1, ±r)`. The second-order Taylor expansion
     * of `sum w (u_neighbour - u)` over the eight is `(e + 2d) u_xx + r^2 (n + 2d) u_yy`, the cross
     * terms cancelling between the diagonals, for weights `e` east-west, `n` north-south and `d`
     * on each diagonal. The operator is isotropic on the ground when the two coefficients agree,
     * `e + 2d = r^2 (n + 2d)`, which leaves one weight free once the scale is fixed.
     *
     * On cells no taller than they are wide (`r <= 1`, this map's) the east-west weight is the unit
     * and the diagonal `2 / (1 + r^2)`, one on square cells and less as the cells flatten, in step
     * with the diagonal's length on the ground; the north-south weight follows, `(1 + 2d) / r^2 - 2d`,
     * which is positive because `1 + 2d > 2d >= 2d r^2`. On taller cells the same rule is read with
     * the axes exchanged, the grid seen on its side: the north-south weight is the unit, the
     * diagonal `2 / (1 + 1/r^2)`, and the east-west weight `r^2 (1 + 2d) - 2d`, positive because
     * `r^2 > 1`. The two agree on square cells, where all three weights are one, the unit stencil
     * this replaced. The overall scale does not matter to the answer: the potential is laid into
     * its band by its own highest value.
     *
     * Read with the axes as they are for every shape, the north-south weight goes negative once a
     * cell is more than `sqrt(5/3)` as tall as it is wide: -0.35 on the cells of a grid 512 by 128.
     * A negative weight voids the discrete maximum principle the solve's guarantee rests on.
     */
    internal fun stencil(cellHeightInCellWidths: Double): Stencil {
        val r = cellHeightInCellWidths
        return if (r <= 1.0) {
            val diagonal = 2.0 / (1.0 + r * r)
            Stencil(LONG_SIDE_WEIGHT, (1.0 + 2.0 * diagonal) / (r * r) - 2.0 * diagonal, diagonal)
        } else {
            val diagonal = 2.0 / (1.0 + 1.0 / (r * r))
            Stencil(r * r * (1.0 + 2.0 * diagonal) - 2.0 * diagonal, LONG_SIDE_WEIGHT, diagonal)
        }
    }

    /**
     * Poisson's equation over one flat: every member gathers a unit of rain, the entry holds it
     * at nothing, the rim lets nothing through. Conjugate gradients on the eight-neighbour
     * Laplacian, which is symmetric and positive definite as soon as one entry cell exists.
     *
     * The Laplacian is the ground's. On cells `h` as tall as they are `w` wide, an eight-neighbour
     * stencil with every weight one is the operator `3 (w^2 d2/dx2 + h^2 d2/dy2)` on the ground,
     * four times as conductive east-west as north-south on the 512 grid's cells, and the level lines
     * it draws round an outlet are ellipses twice as long east-west. The weights of [stencil], per
     * edge from each row's own steps ([RowStencil]), make it isotropic and keep every weight
     * positive, which keeps the discrete maximum principle the guarantee below rests on.
     *
     * The price of an isotropic ground is an anisotropic matrix: on this map's cells a member is
     * held to the members above and below it 13.6 times as hard as to the ones beside it, and plain
     * conjugate gradients pay for that in steps: seed 7's largest flat at 512, 1,283 cells, took
     * 350 of them against the square stencil's 270. So the steps are preconditioned by solving each
     * column's run of members exactly, its own tridiagonal share of the matrix, which takes the
     * stiff direction out whole and leaves the solve converging at the pace of the soft one: the
     * same flat takes 148. The block is symmetric and positive definite, being a principal part of
     * a matrix that is, so the steps are still conjugate gradients and the answer is the same one
     * to the tolerance. Where a row's step east is shorter than its step north the stiff direction is
     * along the row instead, and the runs are taken along the rows ([LineRuns], chosen by [alongRows]
     * at the flat's median row).
     *
     * The potential is null where the solve produced a non-positive value, which a converged solve
     * cannot (the discrete maximum principle puts every member strictly above the average of its
     * neighbours and so strictly above the entry) and which therefore means it was cut short.
     */
    private fun solvePotential(
        width: Int,
        height: Int,
        members: IntArray,
        memberCount: Int,
        localIndex: IntArray,
        surface: DoubleArray,
        entryLevel: Double,
        seed: Long,
        stencil: RowStencil,
        alongRows: Boolean,
        smoothFieldLatticeColumns: Int
    ): Solved {
        // The stencil per member: its weighted degree over members and entries, and its member
        // neighbours with their weights.
        val degree = DoubleArray(memberCount)
        val neighbourStart = IntArray(memberCount + 1)
        val neighbours = IntArray(memberCount * 8)
        val weights = DoubleArray(memberCount * 8)
        var written = 0
        for (member in 0 until memberCount) {
            val cell = members[member]
            val column = cell % width
            val row = cell / width
            neighbourStart[member] = written
            var total = 0.0
            for (rowStep in -1..1) {
                val neighbourRow = row + rowStep
                if (neighbourRow < 0 || neighbourRow >= height) continue
                for (columnStep in -1..1) {
                    if (columnStep == 0 && rowStep == 0) continue
                    var neighbourColumn = (column + columnStep) % width
                    if (neighbourColumn < 0) neighbourColumn += width
                    val neighbour = neighbourRow * width + neighbourColumn
                    // The edge's own weight, read on the row it runs from toward the south.
                    val northernRow = if (rowStep > 0) row else neighbourRow
                    val weight = when {
                        columnStep != 0 && rowStep != 0 -> stencil.diagonalToSouth[northernRow]
                        rowStep != 0 -> stencil.northSouthToSouth[northernRow]
                        else -> stencil.eastWest[row]
                    }
                    val local = localIndex[neighbour]
                    if (local in 0 until memberCount && local != LAID) {
                        neighbours[written] = local
                        weights[written] = weight
                        written++
                        total += weight
                    } else if (local < 0 && surface[neighbour] < entryLevel) {
                        // An entry: it takes water and holds the potential at nothing.
                        total += weight
                    }
                }
            }
            degree[member] = total
        }
        neighbourStart[memberCount] = written

        fun applyLaplacian(x: DoubleArray, into: DoubleArray) {
            for (member in 0 until memberCount) {
                var sum = degree[member] * x[member]
                for (slot in neighbourStart[member] until neighbourStart[member + 1]) {
                    sum -= weights[slot] * x[neighbours[slot]]
                }
                into[member] = sum
            }
        }

        // The rain: a unit on every cell's share of the equator's ground, varied by the relief a grid
        // this coarse cannot hold. A sheet fed evenly and draining to a straight edge flows in
        // straight parallel lines, which is a ruler again; fed unevenly on the scale of a few cells
        // its flow lines bend around the wetter patches. The variation stays inside the unit, so the
        // source is positive everywhere and the potential keeps its guarantee of a lower neighbour
        // at every cell.
        val x = DoubleArray(memberCount)
        val residual = DoubleArray(memberCount) {
            val cell = members[it]
            stencil.rainShare[cell / width] * (1.0 + RAIN_RELIEF * FlowRouting.smoothSeededField(
                width, smoothFieldLatticeColumns, cell % width, cell / width, seed xor RAIN_RELIEF_SALT
            ))
        }
        val runs = LineRuns(width, members, memberCount, localIndex, degree, stencil, alongRows)
        val preconditioned = DoubleArray(memberCount)
        runs.solve(residual, preconditioned)
        val direction = preconditioned.copyOf()
        val product = DoubleArray(memberCount)
        var residualNorm = 0.0
        var residualAgainstPreconditioned = 0.0
        for (member in 0 until memberCount) {
            residualNorm += residual[member] * residual[member]
            residualAgainstPreconditioned += residual[member] * preconditioned[member]
        }
        val rainNorm = residualNorm
        val stopAt = residualNorm * RESIDUAL_TOLERANCE * RESIDUAL_TOLERANCE
        val mostIterations = MOST_ITERATIONS_FLOOR + (MOST_ITERATIONS_PER_ROOT_CELL * sqrt(memberCount.toDouble())).toInt()

        var iteration = 0
        while (residualNorm > stopAt && iteration < mostIterations) {
            applyLaplacian(direction, product)
            var directionEnergy = 0.0
            for (member in 0 until memberCount) directionEnergy += direction[member] * product[member]
            if (directionEnergy <= 0.0 || residualAgainstPreconditioned <= 0.0) break
            val stepLength = residualAgainstPreconditioned / directionEnergy
            var nextNorm = 0.0
            for (member in 0 until memberCount) {
                x[member] += stepLength * direction[member]
                residual[member] -= stepLength * product[member]
                nextNorm += residual[member] * residual[member]
            }
            runs.solve(residual, preconditioned)
            var nextAgainstPreconditioned = 0.0
            for (member in 0 until memberCount) nextAgainstPreconditioned += residual[member] * preconditioned[member]
            val improvement = nextAgainstPreconditioned / residualAgainstPreconditioned
            for (member in 0 until memberCount) {
                direction[member] = preconditioned[member] + improvement * direction[member]
            }
            residualNorm = nextNorm
            residualAgainstPreconditioned = nextAgainstPreconditioned
            iteration++
        }

        val capped = residualNorm > stopAt
        val relativeResidual = if (rainNorm > 0.0) sqrt(residualNorm / rainNorm) else 0.0
        for (member in 0 until memberCount) if (!(x[member] > 0.0)) return Solved(null, iteration, capped, relativeResidual)
        return Solved(x, iteration, capped, relativeResidual)
    }

    /**
     * The preconditioner of [solvePotential]: the flat's matrix with only the couplings along one
     * axis kept, each run of members along it solved exactly.
     *
     * Along the columns where a row's step east is longer than its step north, as on
     * the 512 grid's half-height cells within 60 degrees of the equator: there the north-south weight
     * is the larger, the stiff direction, and a run is a column's members one under the next,
     * unbroken, from its northernmost down. Along the rows where the step east is the shorter:
     * poleward of 60 degrees on those cells, and off the equator everywhere on the application's
     * square ones, because there the east-west weight is the larger. At 80 degrees on square cells
     * it is 158 times the north-south one, which column runs would leave whole for the steps to pay
     * for. A run is then a row's members side by
     * side, eastward from one with no member west of it, round the seam; a row whose members close
     * round the whole parallel is opened at its first member, which drops one coupling from the
     * preconditioner and none from the matrix. Which axis is chosen moves the steps the solve takes
     * and not the answer it converges to.
     *
     * Each run is a tridiagonal system whose diagonal is the members' own weighted degrees and whose
     * off-diagonal is the weight of the edge between neighbours along it, factorised once here by
     * Thomas's elimination and solved once a step. The pivots are positive because the block is a
     * principal part of a positive definite matrix, and the elimination is stable on it because every
     * row of it is diagonally dominant: a member's degree is the sum of all its weights, of which the
     * block holds at most two.
     */
    private class LineRuns(
        width: Int,
        members: IntArray,
        memberCount: Int,
        localIndex: IntArray,
        degree: DoubleArray,
        stencil: RowStencil,
        alongRows: Boolean
    ) {
        /** The members in run order, each run from its first member along the axis. */
        private val order = IntArray(memberCount)

        /** Where each run starts in [order], and one past the last. */
        private val runStart: IntArray

        /** The weight of the edge from each position's member back to the one before it in its run; 0 at a run's start. */
        private val coupling = DoubleArray(memberCount)

        /** Thomas's modified diagonal, per position in [order]. */
        private val pivot = DoubleArray(memberCount)

        init {
            fun memberAt(cell: Int): Int {
                if (cell < 0 || cell >= localIndex.size) return -1
                val local = localIndex[cell]
                return if (local in 0 until memberCount) local else -1
            }
            // The cell before and after [cell] along the axis: north and south down a column, which
            // does not wrap past a pole; west and east along a row, which wraps at the seam.
            fun before(cell: Int): Int =
                if (!alongRows) cell - width
                else if (cell % width == 0) cell + width - 1 else cell - 1
            fun after(cell: Int): Int =
                if (!alongRows) cell + width
                else if (cell % width == width - 1) cell - width + 1 else cell + 1
            fun weightBetween(earlier: Int, later: Int): Double =
                if (alongRows) stencil.eastWest[earlier / width] else stencil.northSouthToSouth[earlier / width]

            val placed = BooleanArray(memberCount)
            val starts = ArrayList<Int>()
            var count = 0
            fun walkFrom(first: Int) {
                starts.add(count)
                var here = first
                var previous = -1
                while (here >= 0 && !placed[here]) {
                    placed[here] = true
                    coupling[count] = if (previous < 0) 0.0 else weightBetween(members[previous], members[here])
                    order[count++] = here
                    previous = here
                    here = memberAt(after(members[here]))
                }
            }
            // A run starts at a member with nothing before it along the axis.
            for (member in 0 until memberCount) {
                if (memberAt(before(members[member])) >= 0) continue
                walkFrom(member)
            }
            // What is left closes round a whole parallel, and is opened at its first member.
            for (member in 0 until memberCount) if (!placed[member]) walkFrom(member)
            starts.add(count)
            runStart = starts.toIntArray()
            for (run in 0 until runStart.size - 1) {
                for (position in runStart[run] until runStart[run + 1]) {
                    val diagonal = degree[order[position]]
                    pivot[position] =
                        if (position == runStart[run]) diagonal
                        else diagonal - coupling[position] * coupling[position] / pivot[position - 1]
                }
            }
        }

        /** Writes the block's answer to [right] into [into]. */
        fun solve(right: DoubleArray, into: DoubleArray) {
            for (run in 0 until runStart.size - 1) {
                val first = runStart[run]
                val last = runStart[run + 1] - 1
                // Along the run: each member's equation with the one before it eliminated.
                for (position in first..last) {
                    val carried = if (position == first) 0.0 else coupling[position] * into[order[position - 1]]
                    into[order[position]] = (right[order[position]] + carried) / pivot[position]
                }
                // Back along it: each member's answer with the one after it put back.
                for (position in last - 1 downTo first) {
                    into[order[position]] += coupling[position + 1] / pivot[position] * into[order[position + 1]]
                }
            }
        }
    }

    /**
     * The height of the highest of a flat's entries: the cells outside it, and not raised, that
     * stand below its lowest raised level [entryLevel] and so take its water.
     *
     * Read off the ground rather than worked out from [entryLevel]. The flood raised the flat's
     * first cell to its entry's height plus one [FlowRouting.FLAT_GRADIENT_STEP] in float, so that
     * level less the nominal step is the entry's height only to the flood's rounding, and where the
     * rounding went down the band laid on it stood below the entry and the member beside the entry
     * with it: a converged potential refused, and the flat back on its staircase. See
     * docs/DESIGN_LEDGER.md, Fix 3.
     */
    private fun highestEntryOf(
        width: Int,
        height: Int,
        members: IntArray,
        memberCount: Int,
        localIndex: IntArray,
        surface: DoubleArray,
        entryLevel: Double
    ): Double {
        var highest = Double.NEGATIVE_INFINITY
        for (member in 0 until memberCount) {
            val cell = members[member]
            FlowRouting.forEachNeighbour(width, height, cell % width, cell / width) { neighbour ->
                val there = surface[neighbour]
                if (localIndex[neighbour] < 0 && there < entryLevel && there > highest) highest = there
            }
        }
        return highest
    }

    /**
     * Lays the potential into the band between the highest entry, [entryHeight], and the flat's
     * lowest raised level, [entryLevel], highest potential highest, and confirms every member still
     * has a strictly lower neighbour. Returns false, leaving the staircase in place, where one does
     * not, which on a converged potential it cannot: a member beside an entry stands above the
     * highest entry by its own positive share of the band, every other member has a neighbour of
     * lower potential, and the band's top is under every cell outside the flat that is not an entry.
     */
    private fun layInBand(
        width: Int,
        height: Int,
        members: IntArray,
        memberCount: Int,
        surface: DoubleArray,
        potential: DoubleArray,
        entryHeight: Double,
        entryLevel: Double
    ): Boolean {
        var highest = 0.0
        for (member in 0 until memberCount) if (potential[member] > highest) highest = potential[member]
        if (highest <= 0.0 || entryHeight >= entryLevel) return false

        val staircase = DoubleArray(memberCount) { surface[members[it]] }
        val bandFloor = entryHeight
        val bandHeight = (entryLevel - entryHeight) * BAND_SHARE_OF_THE_GAP
        for (member in 0 until memberCount) {
            surface[members[member]] = bandFloor + bandHeight * (potential[member] / highest)
        }

        for (member in 0 until memberCount) {
            val cell = members[member]
            val here = surface[cell]
            var hasLower = false
            FlowRouting.forEachNeighbour(width, height, cell % width, cell / width) { neighbour ->
                if (!hasLower && surface[neighbour] < here) hasLower = true
            }
            if (!hasLower) {
                for (undo in 0 until memberCount) surface[members[undo]] = staircase[undo]
                return false
            }
        }
        return true
    }

    /**
     * How far the solve is taken: to a residual this small relative to the rain put in, or to a
     * number of steps that grows with the flat's width. Conjugate gradients on a flat this shape
     * converge in about as many steps as the flat is cells across, and the square root of the
     * member count is that width for a round flat and an underestimate for a long one; the
     * multiplier covers the long ones and the floor the small ones.
     */
    private const val RESIDUAL_TOLERANCE = 1e-7

    /**
     * How far the rain over a flat departs from even, as a share of the unit: half, so the driest
     * patch takes half the wettest's and the source never reaches zero. The field is
     * [FlowRouting.smoothSeededField], [FlowRouting.SMOOTH_FIELD_PERIOD_KM] to a period, salted so
     * the flats' rain and the routing's sub-grid draw are independent of each other.
     */
    private const val RAIN_RELIEF = 0.5
    private const val RAIN_RELIEF_SALT = 0x3c6ef372_fe94f82bL
    private const val MOST_ITERATIONS_FLOOR = 64
    private const val MOST_ITERATIONS_PER_ROOT_CELL = 8.0

    /**
     * How much of the gap between the highest entry and the flat's lowest raised level the band
     * takes: about one flat-gradient step's worth, the flood's rounding either way. Less than the
     * whole of it, so the highest cell of the flat stands strictly below any rim cell that was
     * raised from it, which the staircase put at least one step higher.
     */
    private const val BAND_SHARE_OF_THE_GAP = 0.9
}
