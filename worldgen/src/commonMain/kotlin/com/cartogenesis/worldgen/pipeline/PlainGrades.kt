package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.GroundFrame
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow

/**
 * The grade a filled plain is built at, cell by cell, from the catchment of the rivers that build
 * it (docs/DESIGN_LEDGER.md, TH1-3e4b).
 *
 * A plain is built by its rivers, and a river grades its bed to carry what reaches it: the larger
 * its catchment the gentler its grade, Flint's law, `S = k A^-θ` (Flint 1974, *Water Resources
 * Research* 10(5), 969-973; Whipple and Tucker 1999, *JGR* 104(B8), 17661-17674). So a plain's
 * trunk grades flattest and is its low line, the tributaries and fans beside it grade steeper,
 * the surface falls across the valley toward the trunk, and the drainage converges on it. Graded at
 * one gradient everywhere instead, a plain was a cone whose every fall pointed straight back to the
 * outlet, and the rivers on it ran parallel or radial in ruled lines.
 *
 * The plain is graded before any climate exists ([SedimentFill] runs inside the sea stage, before the
 * provisional and the finished climates), so there is no runoff to weigh a catchment by: the
 * catchment's ground is the law's own input, as it was published. A controlled approximation: a
 * wet catchment and a dry one of the same ground grade alike.
 */
internal object FlintsLaw {

    /**
     * The exponent θ of Flint's law: 0.45, the value the slope-area literature takes as typical,
     * inside the range observed across Earth's channels, about 0.35 to 0.6 (Whipple and Tucker
     * 1999), and near the median of 0.425 over 5,033 basins (Gailleton and others, *JGR Earth
     * Surface* 126(10), 2021). Both as read in abstracts and reviews, not the full texts.
     */
    const val CONCAVITY = 0.45

    /**
     * One reach of an Earth river on its plain: its grade, meters a kilometer, and the ground it
     * drains, km², with whether both figures were confirmed in a source or are approximate.
     */
    class EarthReach(val name: String, val gradeMetresPerKm: Double, val catchmentKm2: Double, val confirmed: Boolean)

    /**
     * The reaches [STEEPNESS] is fitted to: Earth's alluvial trunks on their plains and a megafan's
     * apex and toe.
     *
     * - The Amazon at Manacapuru, above the Negro: 0.0192 m/km from SRTM water surfaces (LeFavour and
     *   Alsdorf, *GRL* 32, 2005), at 2.2 million km² (ANA's gauge 14100000). Confirmed.
     * - The lower Mississippi at Vicksburg: 0.061 m/km, the lower river's 0.32 feet a mile (as quoted
     *   from older surveys, approximate), at 2.954 million km² (USGS gauge 07289000, confirmed).
     * - The Ganges at Patna: 0.05 m/km (one in twenty thousand, quoted downstream at Kahalgaon) at
     *   about 725,000 km² (an estimate: the Ganges's 935,000 at Farakka less the Kosi's and the
     *   northern tributaries' that join below Patna). Neither confirmed in a source.
     * - The Ob at Novosibirsk: 0.03 m/km, the middle river's figure (the Great Russian Encyclopedia;
     *   its upper course stands near 0.09 and the whole river at 0.046), at 252,000 km². Approximate.
     * - The Kosi megafan's apex at Chatra: 0.8 m/km at 59,540 km² (Gaurav and others, *Earth Surface
     *   Dynamics Discussions* 2, 2014, from Gole and Chitale 1966 and Wells and Dorr 1987). Confirmed
     *   as published.
     * - The Kosi megafan's toe: 0.06 m/km (Gaurav and others 2014) at the whole Kosi's 74,030 km².
     *   Approximate; others put the toe at up to 0.17.
     *
     * The fan's two points fall a decade in grade at nearly one catchment, the gravel giving way to
     * sand down the fan, which the law does not hold; they sit either side of the trunks' line, and
     * are kept because a plain is built by its fans as well as its trunks.
     */
    val EARTH_REACHES = listOf(
        EarthReach("the Amazon at Manacapuru", 0.0192, 2.2e6, confirmed = true),
        EarthReach("the lower Mississippi at Vicksburg", 0.061, 2.954e6, confirmed = false),
        EarthReach("the Ganges at Patna", 0.05, 7.25e5, confirmed = false),
        EarthReach("the Ob at Novosibirsk", 0.03, 2.52e5, confirmed = false),
        EarthReach("the Kosi megafan's apex", 0.8, 5.954e4, confirmed = true),
        EarthReach("the Kosi megafan's toe", 0.06, 7.403e4, confirmed = false)
    )

    /**
     * The law's steepness `k`, meters a kilometer times km^(2θ): the least-squares fit in log space of
     * `ln S = ln k - θ ln A` to [EARTH_REACHES] with θ held at [CONCAVITY], which is the geometric mean
     * of their `S A^θ`. About 22, so one 400 km² cell's own catchment grades at 1.5 m/km, a trunk of
     * 10⁵ km² at 0.13 and one of 10⁶ at 0.045.
     */
    val STEEPNESS: Double = exp(EARTH_REACHES.sumOf { ln(it.gradeMetresPerKm) + CONCAVITY * ln(it.catchmentKm2) } / EARTH_REACHES.size)

    /** The grade a river draining [catchmentKm2] builds its plain at, meters a kilometer of ground. */
    fun gradeMetresPerKm(catchmentKm2: Double): Double = STEEPNESS * catchmentKm2.pow(-CONCAVITY)
}

/**
 * Each cell's catchment on the floor the basins are filled over: where its water ran before the
 * sediment filled the basins, and how much ground drains through it.
 *
 * A priority flood (Barnes, Lehman and Mulla 2014) from the open sea's edge over every other cell,
 * the land and the cratonic sags' own sea alike, which takes the cells in the order of the level
 * the water from them leaves at and, at one level, the lowest original floor first: the eroded
 * ground, which at a sea cell is the sea floor. Above any flood that is the ground's own descent.
 * Inside a basin the sediment fills, where every cell shares the spill's level, it is the old
 * floor's deep axis, the sag's or the pit's tectonic and eroded low line, which the rivers ran
 * down to the outlet while the basin was a basin, and which is why Earth's trunks lie over their
 * sags' axes (the Ob over the West Siberian sag, the Ganges along its foredeep). The fill's own
 * flood ([SedimentFill]) orders a filled region by level alone, so inside one its order falls to the
 * cells' indices, chains along the grid; this one breaks a tie of level by the floor, and only a tie
 * of both falls to the index.
 *
 * Seeded from the open sea, the flood enters each closed basin at its exit and each sag at its
 * cells beside the open sea, where the plains are graded from. Each cell's receiver is the cell the
 * flood reached it from, so the receivers are a forest rooted on the open sea, and each cell's
 * catchment is its own ground and that of every cell upstream: never less than one cell's.
 */
internal class FloorCatchments(
    /** Each cell's receiver on the floor, -1 on the open sea and where no flood came. One entry per cell. */
    val receiver: IntArray,
    /** Each cell's catchment, km² on the ground: its own and every cell's draining through it. Zero on the open sea. */
    val catchmentKm2: DoubleArray,
    /** Whether the flood took each cell at an exact tie of both its keys with a cell on its front, broken by the index. */
    val tiedAtIndex: BooleanArray,
    /** Whether each cell is the open sea, which the flood starts from and never enters. */
    val openSea: BooleanArray
) {
    companion object {
        /**
         * The catchments over [ground], the eroded ground in the height field's units, with [isOcean]
         * the sea it is laid against and [basinOf] each cell's basin, the cratonic seas numbered from
         * [firstCratonicSea]: the open sea is the sea in no cratonic basin, standing at
         * [shorelineHeight]. Neighbors are [FlowRouting.forEachNeighbour]'s, the fill's own.
         */
        fun over(
            frame: GroundFrame,
            ground: FloatArray,
            isOcean: BooleanArray,
            basinOf: IntArray,
            firstCratonicSea: Int,
            shorelineHeight: Float
        ): FloorCatchments {
            val cellsAcross = frame.cellsAcross
            val cellsDown = frame.cellsDown
            val cellCount = frame.cellCount
            val openSea = BooleanArray(cellCount) { isOcean[it] && basinOf[it] < firstCratonicSea }
            val reached = BooleanArray(cellCount)
            val level = FloatArray(cellCount)
            val receiver = IntArray(cellCount) { -1 }
            val tied = BooleanArray(cellCount)
            val heap = LevelAndFloorHeap(cellsAcross * 4)
            for (cell in 0 until cellCount) {
                if (!openSea[cell]) continue
                reached[cell] = true
                level[cell] = shorelineHeight
                var touches = false
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { if (!openSea[it]) touches = true }
                if (touches) heap.push(LevelAndFloorHeap.keyOf(shorelineHeight, ground[cell]), cell)
            }
            val popOrder = IntArray(cellCount)
            var popped = 0
            while (heap.size > 0) {
                val key = heap.topKey()
                val cell = heap.pop()
                if (heap.size > 0 && heap.topKey() == key) tied[cell] = true
                if (!openSea[cell]) popOrder[popped++] = cell
                val here = level[cell]
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                    if (!reached[next]) {
                        reached[next] = true
                        level[next] = if (ground[next] > here) ground[next] else here
                        receiver[next] = cell
                        heap.push(LevelAndFloorHeap.keyOf(level[next], ground[next]), next)
                    }
                }
            }
            // Each cell's ground, then every cell's handed to its receiver after all of its own
            // upstream: the flood reached a cell from its receiver, so in the reverse of the order it
            // took them every cell comes before its receiver.
            val catchmentKm2 = DoubleArray(cellCount) { if (openSea[it]) 0.0 else frame.eastWestStepKm[it / cellsAcross] * frame.cellHeightKm }
            for (rank in popped - 1 downTo 0) {
                val cell = popOrder[rank]
                val down = receiver[cell]
                if (down >= 0 && !openSea[down]) catchmentKm2[down] += catchmentKm2[cell]
            }
            return FloorCatchments(receiver, catchmentKm2, tied, openSea)
        }
    }
}

/**
 * A binary heap of cells keyed by two floats, a level and then a floor, ties of both broken by the
 * cell's index: [FloorCatchments]' flood order.
 */
internal class LevelAndFloorHeap(initialEntries: Int) {
    private var keys = LongArray(initialEntries.coerceAtLeast(1))
    private var cells = IntArray(initialEntries.coerceAtLeast(1))
    var size = 0
        private set

    fun push(key: Long, cell: Int) {
        if (size == keys.size) {
            keys = keys.copyOf(size * 2)
            cells = cells.copyOf(size * 2)
        }
        var slot = size++
        while (slot > 0) {
            val parentSlot = (slot - 1) / 2
            if (!before(key, cell, keys[parentSlot], cells[parentSlot])) break
            keys[slot] = keys[parentSlot]
            cells[slot] = cells[parentSlot]
            slot = parentSlot
        }
        keys[slot] = key
        cells[slot] = cell
    }

    fun topKey(): Long = keys[0]

    /** The first cell, removed. */
    fun pop(): Int {
        val first = cells[0]
        val lastKey = keys[--size]
        val lastCell = cells[size]
        var slot = 0
        while (true) {
            val left = 2 * slot + 1
            if (left >= size) break
            val right = left + 1
            val child = if (right < size && before(keys[right], cells[right], keys[left], cells[left])) right else left
            if (!before(keys[child], cells[child], lastKey, lastCell)) break
            keys[slot] = keys[child]
            cells[slot] = cells[child]
            slot = child
        }
        keys[slot] = lastKey
        cells[slot] = lastCell
        return first
    }

    private fun before(key: Long, cell: Int, otherKey: Long, otherCell: Int): Boolean =
        key < otherKey || (key == otherKey && cell < otherCell)

    companion object {
        /** The two floats in one long that orders as the pair does: the level's order first, then the floor's. */
        fun keyOf(level: Float, floor: Float): Long = ((ordered(level) shl 32) or ordered(floor)) xor Long.MIN_VALUE

        /** A float's bits as an unsigned 32-bit number in the float's own order, negatives included. */
        private fun ordered(value: Float): Long {
            val bits = value.toRawBits()
            return (if (bits < 0) bits.inv() else bits or Int.MIN_VALUE).toLong() and LOW_32_BITS
        }

        private const val LOW_32_BITS = 0xFFFF_FFFFL
    }
}

/**
 * A Gaussian of one width on the ground, [sigmaKm], over the cells a mask allows: each cell's value
 * replaced by the mean of the allowed cells near it, weighted by the kernel and normalized by the
 * kernel's own weight over those cells, so a value is never spread onto ground the mask forbids and
 * a constant stays constant up to a mask's edge.
 *
 * Distance on the ground, not in cells: along a row the taps are spaced at that row's own step
 * east and normalized within the row, so every row's strip of the kernel weighs what its band of
 * latitude does on the sphere whatever its cells' width; across rows they are spaced at the row's
 * height and carried past a pole as the ground is ([GroundFrame.cellAt]). The kernel is cut where
 * it falls below `exp(-CUT_SIGMAS² / 2)` along either axis, a square whose corners weigh `exp(-9)`
 * of the center's, a ten-thousandth; inside that the Gaussian has no preferred bearing
 * (docs/CONVENTIONS.md, rule 13). A row is never read further than half a turn either side, which
 * binds only within a quarter of a degree of a pole.
 *
 * Separable, so the whole grid is two passes ([everywhere]); a few cells are the same sum taken
 * directly ([atEach]), for cells whose values a caller has changed since.
 */
internal class GroundGaussian(private val frame: GroundFrame, sigmaKm: Double) {
    private val rowReach = floor(CUT_SIGMAS * sigmaKm / frame.cellHeightKm).toInt()
    private val rowWeights = DoubleArray(rowReach + 1) { rows -> gaussian(rows * frame.cellHeightKm, sigmaKm) }
    private val columnReach = IntArray(frame.cellsDown) { row ->
        minOf(floor(CUT_SIGMAS * sigmaKm / frame.eastWestStepKm[row]).toInt(), frame.halfTurnColumns - 1)
    }
    private val columnWeights = Array(frame.cellsDown) { row ->
        val taps = DoubleArray(columnReach[row] + 1) { columns -> gaussian(columns * frame.eastWestStepKm[row], sigmaKm) }
        var total = taps[0]
        for (columns in 1 until taps.size) total += 2 * taps[columns]
        for (columns in taps.indices) taps[columns] /= total
        taps
    }

    /** [values] smoothed at every cell [allowed] allows, and left as it is at every other. One entry per cell. */
    fun everywhere(values: DoubleArray, allowed: BooleanArray): DoubleArray {
        val cellsAcross = frame.cellsAcross
        val weighed = DoubleArray(frame.cellCount)
        val weight = DoubleArray(frame.cellCount)
        parallelChunks(0, frame.cellsDown) { firstRow, endRow ->
            for (row in firstRow until endRow) {
                val start = row * cellsAcross
                val taps = columnWeights[row]
                for (column in 0 until cellsAcross) {
                    var sum = 0.0
                    var total = 0.0
                    for (columns in -columnReach[row]..columnReach[row]) {
                        var at = column + columns
                        if (at < 0) at += cellsAcross else if (at >= cellsAcross) at -= cellsAcross
                        if (!allowed[start + at]) continue
                        val tap = taps[if (columns < 0) -columns else columns]
                        sum += tap * values[start + at]
                        total += tap
                    }
                    weighed[start + column] = sum
                    weight[start + column] = total
                }
            }
        }
        val smoothed = values.copyOf()
        parallelChunks(0, frame.cellsDown) { firstRow, endRow ->
            for (row in firstRow until endRow) {
                for (column in 0 until cellsAcross) {
                    val cell = row * cellsAcross + column
                    if (!allowed[cell]) continue
                    var sum = 0.0
                    var total = 0.0
                    for (rows in -rowReach..rowReach) {
                        val at = frame.cellAt(column, row, 0, rows)
                        if (at < 0) continue
                        val tap = rowWeights[if (rows < 0) -rows else rows]
                        sum += tap * weighed[at]
                        total += tap * weight[at]
                    }
                    if (total > 0.0) smoothed[cell] = sum / total
                }
            }
        }
        return smoothed
    }

    /** Each row's sum about a column and the weight it read, kept while [atEach] runs: one entry per cell, the strip's centre. */
    private val stripSum: DoubleArray by lazy { DoubleArray(frame.cellCount) }
    private val stripWeight: DoubleArray by lazy { DoubleArray(frame.cellCount) }
    private val stripTaken: BooleanArray by lazy { BooleanArray(frame.cellCount) }

    /**
     * [everywhere]'s value at each of [cells], which [allowed] allows, for a few cells whose values a
     * caller has changed since: the same sum taken directly, each row's strip about a column taken
     * once for every cell that reads it, in the order [everywhere] adds it.
     */
    fun atEach(cells: IntArray, values: DoubleArray, allowed: BooleanArray): DoubleArray {
        val taken = ArrayList<Int>()
        try {
            return DoubleArray(cells.size) { index ->
                val cell = cells[index]
                val column = frame.columnOf(cell)
                val row = frame.rowOf(cell)
                var sum = 0.0
                var total = 0.0
                for (rows in -rowReach..rowReach) {
                    val centre = frame.cellAt(column, row, 0, rows)
                    if (centre < 0) continue
                    if (!stripTaken[centre]) {
                        takeStrip(centre, values, allowed)
                        stripTaken[centre] = true
                        taken.add(centre)
                    }
                    val rowTap = rowWeights[if (rows < 0) -rows else rows]
                    sum += rowTap * stripSum[centre]
                    total += rowTap * stripWeight[centre]
                }
                if (total > 0.0) sum / total else values[cell]
            }
        } finally {
            for (centre in taken) stripTaken[centre] = false
        }
    }

    /** The row's taps about [centre] over the cells [allowed] allows, into [stripSum] and [stripWeight] at [centre]. */
    private fun takeStrip(centre: Int, values: DoubleArray, allowed: BooleanArray) {
        val cellsAcross = frame.cellsAcross
        val alongRow = frame.rowOf(centre)
        val start = alongRow * cellsAcross
        val centreColumn = frame.columnOf(centre)
        val taps = columnWeights[alongRow]
        var rowSum = 0.0
        var rowTotal = 0.0
        for (columns in -columnReach[alongRow]..columnReach[alongRow]) {
            var at = centreColumn + columns
            if (at < 0) at += cellsAcross else if (at >= cellsAcross) at -= cellsAcross
            if (!allowed[start + at]) continue
            val tap = taps[if (columns < 0) -columns else columns]
            rowSum += tap * values[start + at]
            rowTotal += tap
        }
        stripSum[centre] = rowSum
        stripWeight[centre] = rowTotal
    }

    private companion object {
        /** Where the kernel is cut along each axis, in standard deviations. */
        const val CUT_SIGMAS = 3.0

        fun gaussian(km: Double, sigmaKm: Double): Double = exp(-km * km / (2 * sigmaKm * sigmaKm))
    }
}
