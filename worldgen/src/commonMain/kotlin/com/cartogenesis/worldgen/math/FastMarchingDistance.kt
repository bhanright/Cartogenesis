package com.cartogenesis.worldgen.math

import kotlin.math.sqrt

/**
 * The distance from source cells to every cell reachable from them through permitted cells, on
 * the ground: the eikonal equation `|∇d| = 1` solved by fast marching (Sethian 1996, *PNAS* 93,
 * 1591-1595), on the sphere the map is drawn from.
 *
 * Fast marching and not a walk over the grid's neighbors, which would measure an octagonal metric
 * and draw its facets into whatever reads the distance (see [DistanceTransform]). Each cell's
 * distance is the upwind solution of `((d - a)/Δx)² + ((d - b)/Δy)² = 1` from its settled
 * neighbors across and along, so a front from a straight source line at any bearing is carried
 * exactly, the errors being first order and confined to where a front turns a corner or spreads
 * from a point. A path steps only between cells sharing a side, so two permitted cells touching at
 * a corner alone are not joined: a strip of forbidden cells a single cell wide, even on a diagonal,
 * keeps its two sides apart.
 *
 * The grid is the sphere's ([GroundFrame]): `Δx` is the row's own step east, the equator's cell
 * width times the cosine of its latitude, and `Δy` the row's height, the same on every row; the
 * equation in longitude and latitude on a sphere is this one with those spacings, since the two
 * directions are orthogonal everywhere. Columns wrap, and the neighbor along the meridian past a
 * pole is the cell half a turn round on the same row ([GroundFrame.northOf]), so a march crosses a
 * pole as the ground does. On the sheet a step east was the equator's at every row, a polar front
 * ran `1 / cos(latitude)` too slowly east to west, and a passage across a pole was no passage.
 *
 * It stays on the processor. A heap march settles one cell at a time in the order of its distance,
 * which is sequential by construction; what is per-cell about it is the update, a few products and
 * a square root, which a card would wait on the heap for (docs/DESIGN_LEDGER.md, TH1-3e1).
 */
object FastMarchingDistance {

    /** The distance of a cell no path reaches. */
    const val UNREACHED = Float.POSITIVE_INFINITY

    /**
     * Fills [distance] with each permitted cell's distance on the ground from the nearest source,
     * in kilometers times [unitsPerKm] (1, kilometers, by default), [UNREACHED] where no path
     * through permitted cells reaches it. [distance] comes in holding zero at the sources, a
     * cell's own head start where a source stands off by one, and [UNREACHED] elsewhere;
     * [permitted] says which cells a path may cross, and a source's own entry is not read.
     */
    fun run(frame: GroundFrame, distance: FloatArray, permitted: BooleanArray, unitsPerKm: Double = 1.0) =
        march(frame, distance, permitted, unitsPerKm, slowness = null, label = null)

    /**
     * [run] with a cost per unit of ground that varies from cell to cell: the eikonal equation
     * `|∇d| = slowness` (Sethian 1996), so [distance] comes out as the least integral of [slowness]
     * along any path, in [slowness]'s unit times kilometers times [unitsPerKm]. A front whose height
     * falls by a gradient that depends on the ground it crosses is this with the gradient as the
     * slowness and [unitsPerKm] a thousand, the gradient's run being in meters.
     *
     * [label] comes in holding each source's own label and anything at all elsewhere, and goes out
     * holding, at every cell reached, the label of the source its value came from: that of the
     * settled neighbor, across or along, its upwind solution leaned on more.
     */
    fun runWeighted(
        frame: GroundFrame,
        distance: FloatArray,
        permitted: BooleanArray,
        slowness: FloatArray,
        label: IntArray,
        unitsPerKm: Double = 1.0
    ) = march(frame, distance, permitted, unitsPerKm, slowness, label)

    /**
     * The arrival at [cell] that one eikonal update gives from its [settled] neighbors across and
     * along, a step costing [costPerKm] per kilometer of the ground there ([runWeighted]'s slowness
     * times its unit), across at the row's own spacing: for a caller that runs a march of its own and
     * settles its cells by rules of its own, so its fronts keep this march's freedom from the grid's
     * bearings. [leanedOn] is scratch, one entry, as [upwind] uses it.
     */
    fun arrivalFrom(
        cell: Int,
        frame: GroundFrame,
        arrival: FloatArray,
        settled: BooleanArray,
        costPerKm: Double,
        leanedOn: IntArray
    ): Float {
        val row = frame.rowOf(cell)
        return upwind(cell, frame, arrival, settled, frame.eastWestStepKm[row] * costPerKm, frame.cellHeightKm * costPerKm, leanedOn)
    }

    /**
     * [arrivalFrom] with each neighbor's arrival read through [arrivalOf], which gives a neighbor's
     * arrival where the caller's front stands on it and [Double.POSITIVE_INFINITY] where it does not:
     * for a march whose fronts each lean only on cells of their own, on a clock of their own. The
     * neighbors read are the four across and along, the one along past a pole included, as
     * [arrivalFrom] reads them. Returns [Double.POSITIVE_INFINITY] where no neighbor is the front's.
     */
    inline fun arrivalFromNeighbours(
        cell: Int,
        frame: GroundFrame,
        costPerKm: Double,
        arrivalOf: (Int) -> Double
    ): Double {
        val cellsAcross = frame.cellsAcross
        val row = cell / cellsAcross
        val column = cell - row * cellsAcross
        val east = row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1
        val west = row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1
        val across = minOf(arrivalOf(east), arrivalOf(west))
        val along = minOf(arrivalOf(frame.northOf(cell)), arrivalOf(frame.southOf(cell)))
        return upwindSolution(across, along, frame.eastWestStepKm[row] * costPerKm, frame.cellHeightKm * costPerKm)
    }

    /**
     * [arrivalFromNeighbours] where the cost per kilometer is the ground's own, [costPerKm] holding
     * each cell's at its index on the grid: the update at [cell] steps at [cell]'s cost, which is the
     * eikonal equation `|∇d| = cost` with the cost as a speed field (Sethian 1996). Every cell a
     * march may reach must hold a positive cost.
     */
    inline fun arrivalFromNeighbours(
        cell: Int,
        frame: GroundFrame,
        costPerKm: DoubleArray,
        arrivalOf: (Int) -> Double
    ): Double = arrivalFromNeighbours(cell, frame, costPerKm[cell], arrivalOf)

    /**
     * The eikonal update from the nearer settled neighbor across, at [across], and the nearer
     * along, at [along], either infinite where none is settled: the two-sided solution of
     * `((d - a)/Δx)² + ((d - b)/Δy)² = 1` where both are settled and it comes out no nearer than
     * either, the one-sided one otherwise. [cellWidth] and [cellHeight] are the steps across and
     * along at the cell, in the unit the arrivals are in.
     */
    fun upwindSolution(across: Double, along: Double, cellWidth: Double, cellHeight: Double): Double {
        val oneSided = minOf(across + cellWidth, along + cellHeight)
        if (across == Double.POSITIVE_INFINITY || along == Double.POSITIVE_INFINITY) return oneSided
        val widthSquared = cellWidth * cellWidth
        val heightSquared = cellHeight * cellHeight
        val discriminant = widthSquared + heightSquared - (across - along) * (across - along)
        if (discriminant < 0.0) return oneSided
        val twoSided = (across * heightSquared + along * widthSquared + cellWidth * cellHeight * sqrt(discriminant)) /
            (widthSquared + heightSquared)
        return if (twoSided >= maxOf(across, along)) twoSided else oneSided
    }

    /**
     * [run]'s march over a list of cells, for a caller that runs many small marches on one world:
     * the plains of one laying of the sediment, each over its own cells. A march over the whole
     * grid allocates and scans every cell of it, which repeated per plain is the grid's cell count
     * times the plains'; this keeps its scratch between calls and resets after each only the cells
     * that call was handed, so a march costs its own cells.
     *
     * The update is [arrivalFromNeighbours]'s, the same eikonal solution from the settled
     * neighbors across and along, a pole crossed as the ground crosses it. Arrivals are doubles
     * throughout and the heap orders them as doubles, so a cell is settled after every cell that
     * arrived before it however little earlier, and none stands higher than a settled side
     * neighbor's arrival plus the cost of the step between them. Two cells arriving at one double
     * are settled in the order of their indices, so the order never rests on the heap's history;
     * neither's arrival can lean on the other's, an update standing no lower than the neighbors it
     * reads, so the arrivals are what they would be in either order. Not thread-safe: one per caller.
     */
    class OverCells(private val frame: GroundFrame) {
        private val arrival = DoubleArray(frame.cellCount) { Double.POSITIVE_INFINITY }
        private val listed = BooleanArray(frame.cellCount)
        private val settled = BooleanArray(frame.cellCount)
        private val excluded = BooleanArray(frame.cellCount)
        private var heapArrivals = DoubleArray(INITIAL_HEAP_ENTRIES)
        private var heapCells = IntArray(INITIAL_HEAP_ENTRIES)
        private var heapSize = 0

        /** The cells a [grow] has given an arrival, to be reset after it: the first [reachedCount]. */
        private var reachedCells = IntArray(INITIAL_HEAP_ENTRIES)
        private var reachedCount = 0

        /** How each cell a [grow] reached took its arrival as it stands, and the region's cell that offered it: see [arrivedBy]. */
        private val arrivedHow = ByteArray(frame.cellCount)
        private val arrivedFrom = IntArray(frame.cellCount) { NO_CELL }

        /** The [grow] under way's candidates and the cell whose admission is making its offers, for [offerAlongTheTree]. */
        private var growing: Candidate? = null
        private var offering = NO_CELL
        private val alongTheTree = ChildOffer { child, at -> offerAlongTheTree(child, at) }

        private fun noteReached(cell: Int) {
            if (reachedCount == reachedCells.size) reachedCells = reachedCells.copyOf(reachedCount * 2)
            reachedCells[reachedCount++] = cell
        }

        /**
         * What a step of a march that [grow]s a region costs, a kilometer of ground. At the cell the
         * step reaches, the eikonal equation with the cost as its speed field (Sethian 1996). Or at
         * the lesser of that cell's cost and the neighbor's it steps from, each axis apart: where the
         * cost rises steeply off a low line, a line on a diagonal of the grid passes through cells
         * one step off it, and stepping at their cost it rose by as much more than the same line
         * along a row or a column; at the lesser of the two it rises at the line's own cost on any
         * bearing (docs/DESIGN_LEDGER.md, TH1-3e4c). Either way a cell stands no higher than a
         * settled neighbor's arrival plus the steeper of their two costs times the step between.
         */
        enum class StepCost { AT_THE_CELL, LESSER_OF_THE_TWO }

        /** Whether a cell may be reached by a march that [grow]s a region: the region's candidates. */
        fun interface Candidate {
            fun mayJoin(cell: Int): Boolean
        }

        /**
         * Whether a cell a march that [grow]s a region has just settled, at its final and least
         * arrival, joins the region; told every cell the march settles, once.
         */
        fun interface Admission {
            fun admits(cell: Int, arrival: Double): Boolean
        }

        /**
         * The arrivals a region that [grow]s offers along a tree of its own besides its sides' updates:
         * told each cell the moment it is admitted, at its [arrival], it hands [offer] each child of
         * that cell on the tree with the arrival the child takes from it, which must exceed [arrival].
         * The filled plains' channels (docs/DESIGN_LEDGER.md, TH1-3e4d): a channel's bed stands at
         * its receiver's as it settled plus its own grade over the step between them, whatever the
         * ground beside it does.
         */
        fun interface TreeOffers {
            fun offersFrom(cell: Int, arrival: Double, offer: ChildOffer)
        }

        /** Where a [TreeOffers] hands one child its arrival. */
        fun interface ChildOffer {
            fun offer(child: Int, at: Double)
        }

        /** How a cell's arrival in a [grow] came to it: a seed's head start, an update from its settled sides, or an offer along the tree. */
        enum class ArrivedBy { SOURCE, SIDE, TREE }

        /**
         * How [cell]'s arrival in the [grow] under way came to it, read while its [Admission] is
         * told: a seed's head start, the update from its settled sides, or an offer along the tree.
         */
        fun arrivedBy(cell: Int): ArrivedBy = ARRIVALS[arrivedHow[cell].toInt()]

        /**
         * The region's cell whose admission set [cell]'s arrival in the [grow] under way, read while
         * its [Admission] is told: the cell that offered it along the tree, or the settled side whose
         * admission made the update; -1 for a seed's head start.
         */
        fun offeredBy(cell: Int): Int = arrivedFrom[cell]

        /**
         * The arrival at each of the first [count] of [cells], written to [arrivalOut] at the same
         * index: the least over the sources of a source's head start plus [costPerKm] times the
         * ground walked from it, through the listed cells alone and across their sides.
         * [headStart] holds each source's own arrival at its index, finite, and
         * [Double.POSITIVE_INFINITY] at every other cell's; a cell no path reaches comes out
         * infinite. [costPerKm] is positive, in the arrivals' unit per kilometer of ground.
         */
        fun run(cells: IntArray, count: Int, headStart: DoubleArray, costPerKm: Double, arrivalOut: DoubleArray) =
            march(cells, count, headStart, costPerKm, null, arrivalOut)

        /**
         * [run] with a cost per kilometer that is each cell's own, [costPerKm] holding it at the
         * cell's index on the grid (not at its place in [cells]): the least over the sources of a
         * source's head start plus the integral of the cost along the ground walked, each update
         * stepping at the cost of the cell it settles ([arrivalFromNeighbours]). Every listed cell's
         * cost is positive. A cell settled after a side neighbor stands no higher than that
         * neighbor's arrival plus its own cost times the step between them, and no lower than the
         * neighbor it leaned on.
         */
        fun run(cells: IntArray, count: Int, headStart: DoubleArray, costPerKm: DoubleArray, arrivalOut: DoubleArray) =
            march(cells, count, headStart, 0.0, costPerKm, arrivalOut)

        /**
         * A march with each cell's own cost that grows a region as it settles, from the first
         * [count] of [seeds] at their [headStart]s (at the same index, finite) over the cells
         * [candidate] allows, the seeds among them: [admission] decides each cell at the moment it
         * settles, when its arrival is final and the least that any path through the region gives
         * it. An admitted cell joins the region and offers its neighbors their updates; a cell not
         * admitted is a wall, settled and excluded for good, whose arrival no neighbor reads and
         * past which the march does not go. So the region is decided against the very surface it
         * gets, in one march. The caller keeps what [admission] is told; the march keeps nothing.
         *
         * The candidates are found as the march reaches them, so a march costs the cells it reaches
         * and the walls round them, however many more [candidate] would allow. Each step costs as
         * [stepCost] says. With every cell admitted, the seeds the [run] sources in their order,
         * [candidate] its listed cells and the step at the cell's own cost, it is that [run] to the
         * last bit.
         *
         * With [treeOffers], each admitted cell also offers its children on a tree their arrivals,
         * one-sided along the tree's edge, after its sides' updates. An offer lowers a candidate's
         * arrival or replaces an equal one, so a channel's level wins a tie with the ground beside
         * it; a side's update replaces only a higher arrival. Every offer stands above the cell that
         * makes it, so the cells still settle in the order of their arrivals, the index first at a
         * tie, and an offer only ever lowers an arrival: a cell stands no higher than a settled side
         * neighbor's arrival plus the lesser of their costs times the step, whatever the tree does.
         */
        fun grow(
            seeds: IntArray,
            count: Int,
            headStart: DoubleArray,
            costPerKm: DoubleArray,
            candidate: Candidate,
            stepCost: StepCost = StepCost.AT_THE_CELL,
            treeOffers: TreeOffers? = null,
            admission: Admission
        ) {
            reachedCount = 0
            growing = candidate
            try {
                for (index in 0 until count) {
                    val cell = seeds[index]
                    if (headStart[index] < arrival[cell]) {
                        if (arrival[cell] == Double.POSITIVE_INFINITY) noteReached(cell)
                        arrival[cell] = headStart[index]
                        arrivedHow[cell] = SOURCE_ARRIVAL
                        arrivedFrom[cell] = NO_CELL
                        push(headStart[index], cell)
                    }
                }
                while (heapSize > 0) {
                    val cell = pop()
                    if (settled[cell]) continue
                    settled[cell] = true
                    if (!admission.admits(cell, arrival[cell])) {
                        excluded[cell] = true
                        continue
                    }
                    offering = cell
                    val row = cell / frame.cellsAcross
                    val column = cell - row * frame.cellsAcross
                    reach(row * frame.cellsAcross + if (column + 1 == frame.cellsAcross) 0 else column + 1, costPerKm, candidate, stepCost)
                    reach(row * frame.cellsAcross + if (column == 0) frame.cellsAcross - 1 else column - 1, costPerKm, candidate, stepCost)
                    reach(frame.northOf(cell), costPerKm, candidate, stepCost)
                    reach(frame.southOf(cell), costPerKm, candidate, stepCost)
                    treeOffers?.offersFrom(cell, arrival[cell], alongTheTree)
                }
            } finally {
                for (index in 0 until reachedCount) {
                    val cell = reachedCells[index]
                    arrival[cell] = Double.POSITIVE_INFINITY
                    settled[cell] = false
                    excluded[cell] = false
                    arrivedHow[cell] = SOURCE_ARRIVAL
                    arrivedFrom[cell] = NO_CELL
                }
                heapSize = 0
                growing = null
                offering = NO_CELL
            }
        }

        /** [offer] for [grow]: the candidates are [candidate]'s, and every cell first given an arrival is noted, to be reset. */
        private fun reach(cell: Int, costPerKm: DoubleArray, candidate: Candidate, stepCost: StepCost) {
            if (settled[cell] || !candidate.mayJoin(cell)) return
            val at = when (stepCost) {
                StepCost.AT_THE_CELL -> arrivalFromNeighbours(cell, frame, costPerKm[cell]) { near ->
                    if (settled[near] && !excluded[near]) arrival[near] else Double.POSITIVE_INFINITY
                }
                StepCost.LESSER_OF_THE_TWO -> lesserCostArrival(cell, costPerKm)
            }
            if (at < arrival[cell]) {
                if (arrival[cell] == Double.POSITIVE_INFINITY) noteReached(cell)
                arrival[cell] = at
                arrivedHow[cell] = SIDE_ARRIVAL
                arrivedFrom[cell] = offering
                push(at, cell)
            }
        }

        /** An offer along the tree from the cell being admitted to its [child], at [at]: it lowers the child's arrival, or replaces an equal one. */
        private fun offerAlongTheTree(child: Int, at: Double) {
            if (settled[child] || growing?.mayJoin(child) != true) return
            val standing = arrival[child]
            if (at > standing) return
            if (standing == Double.POSITIVE_INFINITY) noteReached(child)
            arrival[child] = at
            arrivedHow[child] = TREE_ARRIVAL
            arrivedFrom[child] = offering
            if (at < standing) push(at, child)
        }

        /**
         * The update at [cell] from its nearer region neighbor across and its nearer along, each step
         * at the lesser of [cell]'s cost and that neighbor's: [StepCost.LESSER_OF_THE_TWO].
         */
        private fun lesserCostArrival(cell: Int, costPerKm: DoubleArray): Double {
            val cellsAcross = frame.cellsAcross
            val row = cell / cellsAcross
            val column = cell - row * cellsAcross
            val own = costPerKm[cell]
            val east = row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1
            val west = row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1
            val north = frame.northOf(cell)
            val south = frame.southOf(cell)
            val eastAt = if (settled[east] && !excluded[east]) arrival[east] else Double.POSITIVE_INFINITY
            val westAt = if (settled[west] && !excluded[west]) arrival[west] else Double.POSITIVE_INFINITY
            val northAt = if (settled[north] && !excluded[north]) arrival[north] else Double.POSITIVE_INFINITY
            val southAt = if (settled[south] && !excluded[south]) arrival[south] else Double.POSITIVE_INFINITY
            val across = minOf(eastAt, westAt)
            val acrossCost = minOf(own, costPerKm[if (eastAt <= westAt) east else west])
            val along = minOf(northAt, southAt)
            val alongCost = minOf(own, costPerKm[if (northAt <= southAt) north else south])
            return upwindSolution(across, along, frame.eastWestStepKm[row] * acrossCost, frame.cellHeightKm * alongCost)
        }

        /** The march of both [run]s: each cell's cost is [costOf]'s entry where it is given, [uniformCostPerKm] where not. */
        private fun march(
            cells: IntArray,
            count: Int,
            headStart: DoubleArray,
            uniformCostPerKm: Double,
            costOf: DoubleArray?,
            arrivalOut: DoubleArray
        ) {
            try {
                for (index in 0 until count) {
                    val cell = cells[index]
                    listed[cell] = true
                    if (headStart[index] < arrival[cell]) {
                        arrival[cell] = headStart[index]
                        push(headStart[index], cell)
                    }
                }
                while (heapSize > 0) {
                    val cell = pop()
                    if (settled[cell]) continue
                    settled[cell] = true
                    val row = cell / frame.cellsAcross
                    val column = cell - row * frame.cellsAcross
                    offer(row * frame.cellsAcross + if (column + 1 == frame.cellsAcross) 0 else column + 1, uniformCostPerKm, costOf)
                    offer(row * frame.cellsAcross + if (column == 0) frame.cellsAcross - 1 else column - 1, uniformCostPerKm, costOf)
                    offer(frame.northOf(cell), uniformCostPerKm, costOf)
                    offer(frame.southOf(cell), uniformCostPerKm, costOf)
                }
                for (index in 0 until count) arrivalOut[index] = arrival[cells[index]]
            } finally {
                for (index in 0 until count) {
                    val cell = cells[index]
                    arrival[cell] = Double.POSITIVE_INFINITY
                    listed[cell] = false
                    settled[cell] = false
                }
                heapSize = 0
            }
        }

        private fun offer(cell: Int, uniformCostPerKm: Double, costOf: DoubleArray?) {
            if (!listed[cell] || settled[cell]) return
            val costPerKm = costOf?.get(cell) ?: uniformCostPerKm
            val at = arrivalFromNeighbours(cell, frame, costPerKm) { near ->
                if (settled[near]) arrival[near] else Double.POSITIVE_INFINITY
            }
            if (at < arrival[cell]) {
                arrival[cell] = at
                push(at, cell)
            }
        }

        /** Whether the entry ([at], [cell]) comes before ([otherAt], [otherCell]): the earlier arrival, and at one arrival the lower index. */
        private fun before(at: Double, cell: Int, otherAt: Double, otherCell: Int): Boolean =
            at < otherAt || (at == otherAt && cell < otherCell)

        private fun push(at: Double, cell: Int) {
            if (heapSize == heapArrivals.size) {
                heapArrivals = heapArrivals.copyOf(heapSize * 2)
                heapCells = heapCells.copyOf(heapSize * 2)
            }
            var slot = heapSize++
            while (slot > 0) {
                val parentSlot = (slot - 1) / 2
                if (!before(at, cell, heapArrivals[parentSlot], heapCells[parentSlot])) break
                heapArrivals[slot] = heapArrivals[parentSlot]
                heapCells[slot] = heapCells[parentSlot]
                slot = parentSlot
            }
            heapArrivals[slot] = at
            heapCells[slot] = cell
        }

        /** The cell of the earliest entry, removed; a cell lowered since it was pushed has a stale entry the march skips. */
        private fun pop(): Int {
            val earliest = heapCells[0]
            val lastArrival = heapArrivals[--heapSize]
            val lastCell = heapCells[heapSize]
            var slot = 0
            while (true) {
                val left = 2 * slot + 1
                if (left >= heapSize) break
                val right = left + 1
                val child = if (right < heapSize && before(heapArrivals[right], heapCells[right], heapArrivals[left], heapCells[left])) right else left
                if (!before(heapArrivals[child], heapCells[child], lastArrival, lastCell)) break
                heapArrivals[slot] = heapArrivals[child]
                heapCells[slot] = heapCells[child]
                slot = child
            }
            heapArrivals[slot] = lastArrival
            heapCells[slot] = lastCell
            return earliest
        }

        private companion object {
            /** Entries the heap starts with room for; it doubles as a march needs. */
            const val INITIAL_HEAP_ENTRIES = 1_024

            /** No cell: a seed's offerer. */
            const val NO_CELL = -1

            /** [ArrivedBy]'s ordinals, as [arrivedHow] keeps them. */
            const val SOURCE_ARRIVAL: Byte = 0
            const val SIDE_ARRIVAL: Byte = 1
            const val TREE_ARRIVAL: Byte = 2
            val ARRIVALS = ArrivedBy.entries.toTypedArray()
        }
    }

    private fun march(
        frame: GroundFrame,
        distance: FloatArray,
        permitted: BooleanArray,
        unitsPerKm: Double,
        slowness: FloatArray?,
        label: IntArray?
    ) {
        val cellsAcross = frame.cellsAcross
        val cells = frame.cellCount
        require(distance.size == cells && permitted.size == cells) { "the arrays must be the frame's" }
        val settled = BooleanArray(cells) { distance[it] == 0f }
        val heap = LongMinHeap()
        val leanedOn = IntArray(1)
        val stepAlong = frame.cellHeightKm * unitsPerKm
        // A non-negative float's bits order as the float does, so the distance leads the key.
        fun key(value: Float, cell: Int) = (value.toRawBits().toLong() shl 32) or cell.toLong()
        fun offer(cell: Int) {
            val scale = slowness?.get(cell)?.toDouble() ?: 1.0
            val stepAcross = frame.eastWestStepKm[cell / cellsAcross] * unitsPerKm
            val tentative = upwind(cell, frame, distance, settled, stepAcross * scale, stepAlong * scale, leanedOn)
            if (tentative < distance[cell]) {
                distance[cell] = tentative
                if (label != null && leanedOn[0] >= 0) label[cell] = label[leanedOn[0]]
                heap.push(key(tentative, cell))
            }
        }
        fun open(to: Int) = permitted[to] && !settled[to]
        fun offerNeighbors(cell: Int) {
            val row = cell / cellsAcross
            val column = cell - row * cellsAcross
            val east = row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1
            val west = row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1
            val north = frame.northOf(cell)
            val south = frame.southOf(cell)
            if (open(east)) offer(east)
            if (open(west)) offer(west)
            if (open(north)) offer(north)
            if (open(south)) offer(south)
        }
        for (cell in 0 until cells) {
            if (settled[cell]) offerNeighbors(cell)
            // A source standing off by a distance of its own waits its turn as any reached cell does.
            else if (distance[cell] < UNREACHED) heap.push(key(distance[cell], cell))
        }
        while (!heap.isEmpty()) {
            val entry = heap.pop()
            val cell = (entry and CELL_MASK).toInt()
            if (settled[cell]) continue
            settled[cell] = true
            offerNeighbors(cell)
        }
    }

    /**
     * The upwind solution at [cell] from its settled neighbors: `a` the nearer across, `b` the
     * nearer along the meridian, past a pole included; the two-sided solution where both are
     * settled and it comes out no nearer than either, the one-sided one otherwise. [leanedOn] gets
     * whichever of the two the solution leans on more, the nearer.
     */
    private fun upwind(
        cell: Int,
        frame: GroundFrame,
        distance: FloatArray,
        settled: BooleanArray,
        cellWidth: Double,
        cellHeight: Double,
        leanedOn: IntArray
    ): Float {
        val cellsAcross = frame.cellsAcross
        val row = cell / cellsAcross
        val column = cell - row * cellsAcross
        val east = row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1
        val west = row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1
        val north = frame.northOf(cell)
        val south = frame.southOf(cell)
        var across = Double.POSITIVE_INFINITY
        var acrossCell = -1
        if (settled[east]) {
            across = distance[east].toDouble()
            acrossCell = east
        }
        if (settled[west] && distance[west] < across) {
            across = distance[west].toDouble()
            acrossCell = west
        }
        var along = Double.POSITIVE_INFINITY
        var alongCell = -1
        if (settled[north]) {
            along = distance[north].toDouble()
            alongCell = north
        }
        if (settled[south] && distance[south] < along) {
            along = distance[south].toDouble()
            alongCell = south
        }
        leanedOn[0] = if (across + cellWidth <= along + cellHeight) acrossCell else alongCell
        return upwindSolution(across, along, cellWidth, cellHeight).toFloat()
    }

    /** The low half of a heap entry, where the cell's index is kept. */
    private const val CELL_MASK = 0xFFFF_FFFFL
}
