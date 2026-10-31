package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import kotlin.math.exp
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
 * The ground beside a filled plain's channels, between them: the overbank's apron
 * (docs/DESIGN_LEDGER.md, TH1-3e4d).
 *
 * A plain is built by its channels and their overbank. Each channel grades its own bed along its
 * own course at the grade its catchment sets ([FlintsLaw]); a flood that tops its banks drops its
 * load beside it, thickest at the bank, so the ground beside a channel rises away from it to the
 * divide between two channels' floodplains. At a cell of 10 to 20 km that apron is all the grid
 * can hold of a floodplain: its levee falls off in tens to hundreds of meters (Pizzuto 1987,
 * *Sedimentology* 34, 301-317; Walling and He 1998, *Geomorphology* 24, 209-223; both from memory),
 * well inside one cell, and the cell's mean slope across the valley is the levee-to-backswamp
 * relief over the floodplain's half-width.
 */
internal object PlainApron {

    /**
     * The overbank's grade across the ground beside a plain's channels, meters a kilometer: 0.25.
     * It is levee-to-backswamp relief over floodplain half-width, set from Earth before any world
     * was graded and never moved on what a world shows (docs/DESIGN_LEDGER.md, TH1-3e4d, the
     * sensitivity at 0.1, 0.25 and 0.5). Earth's figures, all from memory and none confirmed in a
     * source:
     * - the lower Mississippi's natural levees stand 3 to 5 m over a backswamp 10 to 20 km wide,
     *   0.2 to 0.4 m/km (Saucier 1994, *Geomorphology and Quaternary Geologic History of the Lower
     *   Mississippi Valley*);
     * - the Amazon's várzea levees stand 2 to 5 m over 10 to 50 km, 0.1 to 0.3 (Mertes and others
     *   1996, *GSA Bulletin* 108);
     * - the Ganga's doabs stand 10 to 25 m over their rivers across 30 to 60 km, 0.3 to 0.5. That is
     *   an upper bound: much of it is Holocene incision into an older surface (Gibling and others
     *   2005), not an aggradational grade.
     *
     * So Earth's range is about 0.1 to 0.5, and 0.25 lies inside it.
     *
     * A controlled approximation: on Earth an aggrading trunk stands on its own ridge, a meter or
     * two over the backswamp beside it, and the backswamp is the floodplain's low line. Here the
     * channel is the low line, since a trunk standing over its neighbor at a cell would not be the
     * river the router draws. So this grade folds the backswamp's step into the slope from the
     * divide down to the channel, and a tributary is taken by a trunk beside it sooner than Earth's
     * yazoos are (docs/TODO.md).
     *
     * It decides which channels grade at their own law: a channel steeper than the apron is beaten
     * by the apron of its own receiver. At 0.25 that is every channel draining less than about
     * 22,000 km², `(k / 0.25)^(1 / θ)` with [FlintsLaw]'s k and θ; those are tributaries on a trunk's
     * floodplain, and their water still runs down the apron to the trunk.
     *
     * **The plains' guards depend on it.** On seed 42 and the site's world the courses-follow-the-tree
     * guard and the channel-low-line guard (`FilledPlainRiversTest`) pass at 0.25 and at 0.5 m/km and
     * fail at 0.1, the low end of Earth's range: the tree ratio 2.12 against its 1.5, the low line
     * 0.62 against its 0.8, and the relief over the trunks 7 m against its 10 to 30. Below about 0.2,
     * between the samples at 0.1 and 0.25 and not measured finer, the apron is too flat to hold a
     * tributary on its own branch against capture by the apron of its receiver, and the plain's
     * courses leave the floor's tree. So the grade decides whether the plains pass, close to a
     * limiter, on the upper half of Earth's range only. It stays at 0.25, Earth's figure, and is not
     * moved on what the guards show.
     */
    const val OVERBANK_GRADE_METRES_PER_KM = 0.25
}

/**
 * The channels of a filled plain as a tree over its cells, offering each cell's channel level to
 * the march that grades the plain ([FastMarchingDistance.OverCells.TreeOffers]): when a cell is
 * admitted at its level, each child it has on the tree is offered that level plus the child's own
 * channel grade over the step between them, the grade [FlintsLaw] gives the child's catchment along
 * the tree (docs/DESIGN_LEDGER.md, TH1-3e4d). So a channel's bed rises along its own course from its
 * receiver as the receiver settled, and the march decides whether the channel or the ground beside
 * it stands lower.
 *
 * A step is the ground's: a row's own step east or west, the step along a meridian, and the great
 * circle between diagonal neighbors or across a pole, as the plains step it. Set over a plain's
 * candidates once a grading; a child whose receiver is not among them is never offered.
 */
internal class ChannelTree(private val frame: GroundFrame) : FastMarchingDistance.OverCells.TreeOffers {
    private val positionOf = IntArray(frame.cellCount) { -1 }
    private var cells = IntArray(0)
    private var count = 0
    private var receiverAt = IntArray(0)
    private var gradeAt = DoubleArray(0)
    private var childStart = IntArray(1)
    private var children = IntArray(0)

    /** A diagonal step's ground from each row to the row south of it, km: the great circle between two neighbors' centers. */
    private val diagonalSouthKm = DoubleArray(frame.cellsDown - 1) { row ->
        frame.distanceKm(row * frame.cellsAcross, (row + 1) * frame.cellsAcross + 1)
    }

    /**
     * The tree over the first [count] of [cells]: [receiverOf] each cell's receiver on it, a cell of
     * the grid or -1, and [catchmentKm2Of] the ground draining through it along the tree, km², which
     * sets its channel's grade, in the height field's units a kilometer at [metresPerField].
     */
    fun set(cells: IntArray, count: Int, receiverOf: (Int) -> Int, catchmentKm2Of: (Int) -> Double, metresPerField: Double) {
        clear()
        this.cells = cells
        this.count = count
        for (index in 0 until count) positionOf[cells[index]] = index
        receiverAt = IntArray(count) { receiverOf(cells[it]) }
        gradeAt = DoubleArray(count) { FlintsLaw.gradeMetresPerKm(catchmentKm2Of(cells[it])) / metresPerField }
        childStart = IntArray(count + 1)
        for (index in 0 until count) {
            val receiver = receiverAt[index]
            if (receiver >= 0 && positionOf[receiver] >= 0) childStart[positionOf[receiver] + 1]++
        }
        for (index in 0 until count) childStart[index + 1] += childStart[index]
        children = IntArray(childStart[count])
        val placed = IntArray(count)
        for (index in 0 until count) {
            val receiver = receiverAt[index]
            if (receiver < 0) continue
            val at = positionOf[receiver]
            if (at >= 0) children[childStart[at] + placed[at]++] = cells[index]
        }
    }

    /** Forgets the tree. */
    fun clear() {
        for (index in 0 until count) positionOf[cells[index]] = -1
        count = 0
    }

    /** [cell]'s receiver on the tree, -1 where it has none or is not on it. */
    fun receiverOf(cell: Int): Int = positionOf[cell].let { if (it < 0) -1 else receiverAt[it] }

    /** The grade [cell]'s channel builds at, in the height field's units a kilometer, NaN off the tree. */
    fun gradeOf(cell: Int): Double = positionOf[cell].let { if (it < 0) Double.NaN else gradeAt[it] }

    override fun offersFrom(cell: Int, arrival: Double, offer: FastMarchingDistance.OverCells.ChildOffer) {
        val at = positionOf[cell]
        if (at < 0) return
        for (slot in childStart[at] until childStart[at + 1]) {
            val child = children[slot]
            offer.offer(child, arrival + gradeAt[positionOf[child]] * stepKm(cell, child))
        }
    }

    /** The ground between neighbors [from] and [to], km, as the plains step it. */
    fun stepKm(from: Int, to: Int): Double {
        val rowFrom = from / frame.cellsAcross
        val rowTo = to / frame.cellsAcross
        val columnGap = frame.columnGap(from % frame.cellsAcross, to % frame.cellsAcross)
        return when {
            rowFrom == rowTo && columnGap == 1 -> frame.eastWestStepKm[rowFrom]
            columnGap == 0 && kotlin.math.abs(rowFrom - rowTo) == 1 -> frame.cellHeightKm
            columnGap == 1 && kotlin.math.abs(rowFrom - rowTo) == 1 -> diagonalSouthKm[minOf(rowFrom, rowTo)]
            else -> frame.distanceKm(from, to)
        }
    }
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
 * The catchment each cell of a plain is graded by: the largest of the catchments around it, each
 * discounted by a factor of e for every [CATCHMENT_FALLOFF_KM] of ground between, its own among
 * them. In logarithms, `ln A_belt(x) = max over y of [ln A(y) - d(x, y) / λ]`, so through
 * [FlintsLaw] a cell `d` from the trunk it takes grades at `S_trunk exp(θ d / λ)`: the ground between
 * a plain's trunks stands at the nearest trunk's grade and rises smoothly away from it, a doab, as
 * Earth's plains are built by their trunks' overbank flooding and avulsions and not by every cell's
 * own trickle. A cell that no trunk's discounted catchment reaches past its own keeps its own.
 *
 * The maximum over the ground is a fast march ([FastMarchingDistance.OverCells]) at a uniform cost
 * of `1 / λ` a kilometer, every cell a source at a head start of `-ln A`: a cell's arrival is the
 * least head start plus the ground walked, through the listed cells alone. The march solves the
 * discrete upwind equation and not the exact maximum of ground cones: where two cells' fronts
 * combine it reads the distance a little short, so a cell can take a little more than the exact
 * maximum, and the winner at a cell is the strongest discounted catchment, not always the nearest
 * trunk. A trunk one cell wide keeps its own catchment whole at its axis on any grid, wherever no
 * larger catchment's discounted share outweighs it there, since its own head start is then the
 * least; a Gaussian mean of the catchment handed it a cell's width over the belt's of it, a quarter
 * at 1,024 rows, and graded it steeper the finer the grid (docs/DESIGN_LEDGER.md, TH1-3e4c).
 *
 * It stays on the processor: the march settles one cell at a time in the order of its arrival,
 * serial by construction (docs/TODO.md).
 */
internal class ChannelBelt(private val march: FastMarchingDistance.OverCells) {
    private var headStart = DoubleArray(0)
    private var arrival = DoubleArray(0)

    /**
     * Each of the first [count] of [cells]' belt catchment, km², into [beltKm2] at the same index,
     * from [ownKm2], each cell's own catchment at the same index, positive. A cell whose own
     * catchment is the largest that reaches it keeps it to the bit.
     */
    fun catchmentsKm2(cells: IntArray, count: Int, ownKm2: DoubleArray, beltKm2: DoubleArray) {
        if (headStart.size < count) {
            headStart = DoubleArray(count)
            arrival = DoubleArray(count)
        }
        for (index in 0 until count) headStart[index] = -ln(ownKm2[index])
        march.run(cells, count, headStart, 1.0 / CATCHMENT_FALLOFF_KM, arrival)
        for (index in 0 until count) beltKm2[index] = if (arrival[index] == headStart[index]) ownKm2[index] else exp(-arrival[index])
    }

    companion object {
        /**
         * The ground over which a trunk's catchment, as it grades the plain beside it, falls by a
         * factor of e, km: 30. Through [FlintsLaw] a cell `d` from its trunk grades at
         * `exp(θ d / λ)` of the trunk's grade, twice it at `λ ln 2 / θ`, 46 km, which is about where
         * the Ganga's doabs tilt at twice their rivers' grade (an approximate Earth figure, from the
         * design reads and not confirmed in a source; not a fit). Fixed, not scaled with the trunk: a trunk's reach over the plain already grows as
         * `λ ln(A_trunk / A_cell)`, about 235 km for 10⁶ km², 165 for 10⁵ and 97 for 10⁴, against one
         * 400 km² cell's own.
         */
        const val CATCHMENT_FALLOFF_KM = 30.0
    }
}
