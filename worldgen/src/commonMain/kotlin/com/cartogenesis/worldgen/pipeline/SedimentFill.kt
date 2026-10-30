package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.math.LongMinHeap
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.tan

/**
 * The sediment the land has shed, laid where it came to rest over the ages of the basins and the
 * margins that received it: closed basins filled toward their spill, and the continental margins
 * built out as a wedge of shelf, slope and rise. In the design review's order
 * (docs/DESIGN_LEDGER.md, TH1-3): the hydraulic rounds deliver it against a provisional coast,
 * this lays it, and the sea stage then finds the level the planet's water stands at over the
 * finished ground.
 *
 * **The supply.** The rounds record where their sediment left the land ([SedimentDelivery]): what
 * each river carried into the sea past its delta, and what each lake's fans kept. That says where the
 * sediment goes and in what proportions, but not how much a margin receives over a hundred million
 * years: the rounds cut a landscape that starts undissected, so they shed its relief at many times
 * the rate any landscape sustains (on seed 7 thirty times the rock its belts raise in the same four
 * million years; docs/DESIGN_LEDGER.md, TH1-3). Over a margin's age a landscape sheds what its
 * tectonics raise and no more, its erosion balancing its uplift (Ahnert 1970; Montgomery and
 * Brandon 2002), so the rounds' delivery is scaled to the uplift the belts give the land
 * ([PlateResult.upliftRateMmPerYear] summed over the land) and each basin and margin gets that rate
 * times its own age. That uplift is the crust's freeboard and not the whole of the rock the belts
 * thicken (docs/TODO.md), and every cell of land sheds bare rock's own rate besides, so a craton
 * with no belt on it still feeds its basins and its margins. The drainage is today's held steady
 * over that age; the history does not keep the drainage of its past.
 *
 * **The routing.** Every cell's rate goes where the sea's priority flood says the water from that
 * cell goes: into the closed basin it lies in, or along the flood's path to the next basin
 * downstream or to the sea. The sea's own sags on cratons are basins too, sea standing on
 * wholly continental crust that was never stretched. A basin is as old as most of the crust under
 * it and fills from its floor; one that its catchment can fill in its age is filled to its outlet,
 * its sediment a plain graded along the rivers that filled it ([Plains]), and passes what is left
 * downstream, Bohacs's overfilled lake basin (AAPG Bulletin 84, 1999), as Michigan's cratonic
 * basin is filled.
 *
 * **The margin.** Each river mouth's sediment raises the sea floor round it to the shelf's level,
 * its front advancing as a delta's does, at the flux it is given over the whole foreset it must
 * build, on its flanks as well as ahead, so it runs along a shallow coast before it builds out into
 * deep water and goes no further than its supply carries it ([fillTheShelf]); the shelf's width is
 * wherever the supply runs out against the depth of the basement the history left. Where it would
 * cross a trench it cannot: the trench's line closes the sea floor to it ([trenchBarrier]) and the
 * trench takes what reaches it down with the slab. Each shelf's front is the slope and rise its
 * sediment stands at seaward of the break: the continental slope its march casts down to the floor
 * as it advances ([Foreset]), and that slope's foot slid out to the rise's gentler gradient as the
 * shelf's own sediment slides down it ([slumpTheFronts]), so the shelf's width is what is left once
 * its front stands, and nothing is made or lost but what the trench takes.
 *
 * Every column of sediment floats on the mantle as it is laid: a meter of rise under water takes
 * more than a meter of sediment, as much more as the column's own compacted density says
 * ([MarineSediment]). The books are kept in meters of grain on a cell, the unit the rounds deliver
 * in, so they close to the last part in a million (`SedimentBooksTest`).
 */
internal object SedimentFill {

    /** Handed a line about each laying's stages, for the probes; null in the pipeline. */
    internal var trace: ((String) -> Unit)? = null

    /** Handed every basin's graded plain as it is drawn, for the guards; null in the pipeline. */
    internal var plainDrawn: ((DrawnPlain) -> Unit)? = null

    /**
     * One basin's graded plain as [Plains] drew it, before any of it is laid: what the guards on the
     * plains' surface read. Every array is one entry per cell of [cells].
     */
    internal class DrawnPlain(
        val basin: Int,
        /** Whether the basin is a sea's cratonic sag, its outlet the open sea beside it, rather than a closed basin. */
        val isCratonicSea: Boolean,
        /** The plain's cells, ascending: the basin's own and the valleys it backfills. */
        val cells: IntArray,
        /** The graded surface over each, in the height field's units. */
        val surface: FloatArray,
        /** Whether each cell is the basin's own, rather than a valley the plain backfills. */
        val isOwn: BooleanArray,
        /** Whether each cell is one the grading starts from: a closed basin's exit, or a sag's cell beside the open sea. */
        val isSource: BooleanArray,
        /** Whether each cell's surface was carried to it across a corner, where the grading's march, which steps across sides, cannot reach. */
        val reachedAtACornerOnly: BooleanArray,
        /** How many times the surface was graded before the cells it covers stood still, or the most it may be. */
        val gradings: Int,
        /** Whether the cells it covers stood still within those gradings. */
        val cameToRest: Boolean,
        /** The most cells one regrading added to the plain or took from it. */
        val mostCellsMovedInAPass: Int
    )

    /**
     * Where the land's sediment went, in meters of grain on a cell summed over the map (a cell's
     * area times this is the volume, on the map's own equal-cell reckoning as the rounds keep it).
     */
    class Books(
        /**
         * The rounds' own delivery as a rate, meters of grain on a cell a million years, summed over
         * every cell; the land's uplift in the same units; and what the basins and margins are
         * supplied with, the first scaled to the second with the quiet land's own denudation added;
         * and what of that the water's paths took to a basin or the sea, which is all of it.
         */
        val deliveredPerMyr: Double,
        val upliftPerMyr: Double,
        val suppliedPerMyr: Double,
        val routedPerMyr: Double,
        /** What the basins received over their ages, what they kept, and what the full ones passed on. */
        val basinsReceived: Double,
        val basinsKept: Double,
        val basinsPassedOn: Double,
        /** What the margins received over their ages, what the wedges kept, and what the trenches took. */
        val marginsReceived: Double,
        val marginsKept: Double,
        val subducted: Double,
        /** How many basins were filled to their spill, and how many held. */
        val basinsFilled: Int,
        val basinsCount: Int
    )

    class Result(
        /** The ground with the sediment on it, in the height field's own units, one entry per cell. */
        val height: FloatField,
        /** The sediment's thickness on each cell, meters, compacted. */
        val depositMetres: FloatArray,
        val books: Books,
        /** The sea the sediment was laid against, one entry per cell, row-major: true where it is sea. */
        val seaLaidAgainst: BooleanArray = BooleanArray(0),
        /** The cells a trench takes sediment from, one entry per cell, row-major ([trenchCells]). */
        val trench: BooleanArray = BooleanArray(0),
        /**
         * Which shelf took each cell the margins' fill raised to the shelf's level, as the fill took
         * it: the river mouth whose front reached it, or, where shelves had pooled what they had, the
         * mouth that names the pool at that moment ([fillTheShelf]); -1 on every cell no front took.
         * One entry per cell, row-major. The instruments read a shelf's provenance here, since the
         * shelves' final owners collapse every pool into one.
         */
        val shelfSource: IntArray = IntArray(0),
        /**
         * Whether the shelf that took each cell was a pool at that moment, the sediment of shelves shut
         * in and passed on to it as well as its own mouth's; false where no front took the cell. One
         * entry per cell, row-major.
         */
        val shelfTakenByPool: BooleanArray = BooleanArray(0),
        /**
         * The shelf each cell the margins' fill raised belongs to once every pool is counted, named by
         * its lowest mouth; -1 on every cell no front took. One entry per cell, row-major.
         */
        val shelfOwner: IntArray = IntArray(0)
    )

    /**
     * The eroded ground [erosion] left with the sediment its rounds delivered laid on it, over the
     * ages [plates] gives each margin and basin. Nothing is laid where [erosion] carries no
     * delivery (a world with no rounds), and the ground comes back as it was.
     *
     * [shorelineHeight] and [isOcean] are the sea the sediment is laid against: the provisional
     * one the planet's water holds on the eroded ground, or the stand a previous laying arrived at.
     */
    fun apply(
        config: WorldGenConfig,
        erosion: ErosionResult,
        plates: PlateResult,
        shorelineHeight: Float,
        isOcean: BooleanArray,
        /**
         * Whether each shelf's front is relaxed to its continental slope and rise; false leaves all of
         * a margin's sediment where the shelf laid it, which stands the sea at the same level, for a
         * first laying whose only use is to find that level ([SeaLevelStage.layAndCut]).
         */
        withFront: Boolean = true
    ): Result {
        val cellsAcross = config.width
        val cellsDown = config.height
        val cellCount = cellsAcross * cellsDown
        val scale = config.scale
        val isostasy = config.isostasy
        val ground = erosion.height.data
        val seaDelivery = erosion.seaDeliveryMetres?.data
        val lakeDelivery = erosion.lakeDeliveryMetres?.data
        val roundsMyr = config.erosion.hydraulicRounds * scale.yearsPerHydraulicRound / YEARS_PER_MYR
        if (seaDelivery == null || lakeDelivery == null || roundsMyr <= 0.0) {
            return Result(erosion.height.copy(), FloatArray(cellCount), Books(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0, 0))
        }
        val metresPerField = scale.reliefSpanMetres.toDouble()
        val shorelineMetres = scale.altitudeAtField(shorelineHeight).toDouble()
        val groundMetres = DoubleArray(cellCount) { scale.altitudeAtField(ground[it]).toDouble() }

        // The water's paths: a priority flood over the land seeded from the sea at its surface. Each
        // land cell's level is the lowest the water from it can leave at, and its parent the cell
        // the flood reached it from, which is the first step of the way its water takes out.
        val level = FloatArray(cellCount)
        val parent = IntArray(cellCount) { -1 }
        floodFromTheSea(cellsAcross, cellsDown, ground, isOcean, shorelineHeight, level, parent)

        // The closed basins: land cells the flood raised by more than standing water's own depth.
        // Then the sea's own cratonic basins: sea standing on wholly continental crust that was
        // never stretched, an intracratonic sag the sea has reached, which its catchment fills to a
        // plain at the sea's level as Michigan's basin is filled.
        val pondDepthField = scale.fieldShareOfMetres(HydraulicErosion.POND_DEPTH_METRES)
        val basinOf = IntArray(cellCount) { -1 }
        val basinCells = ArrayList(labelBasins(cellsAcross, cellsDown, ground, level, isOcean, pondDepthField, basinOf))
        val closedBasinCount = basinCells.size
        basinCells.addAll(labelCratonicSeas(cellsAcross, cellsDown, isOcean, plates, basinOf, closedBasinCount))
        val basinCount = basinCells.size

        // The rounds' delivery, and the rock the land's tectonics raise, as rates: what the
        // landscape sheds over a margin's age is the second, in the first's pattern.
        var deliveredPerMyr = 0.0
        for (cell in 0 until cellCount) deliveredPerMyr += (seaDelivery[cell].toDouble() + lakeDelivery[cell].toDouble()) / roundsMyr
        val upliftRate = plates.upliftRateMmPerYear.data
        var upliftPerMyr = 0.0
        for (cell in 0 until cellCount) if (!isOcean[cell] && upliftRate[cell] > 0f) upliftPerMyr += upliftRate[cell] * METRES_PER_MYR_PER_MM_A_YEAR
        val steadyShare = if (deliveredPerMyr > 0.0) upliftPerMyr / deliveredPerMyr else 0.0

        // Every cell's share of that, gone to the first sink along its water's path.
        val rateIntoBasin = DoubleArray(basinCount)
        val laidInBasin = DoubleArray(basinCount)
        val rateIntoSea = DoubleArray(cellCount)
        for (cell in 0 until cellCount) {
            val metres = seaDelivery[cell].toDouble() + lakeDelivery[cell].toDouble()
            if (metres <= 0.0) continue
            val ratePerMyr = metres / roundsMyr * steadyShare
            val sink = sinkOf(cell, basinOf, isOcean, parent)
            if (sink >= 0) rateIntoSea[sink] += ratePerMyr
            else rateIntoBasin[-sink - 1] += ratePerMyr
            // A lake's fans are already in the ground the rounds left; its basin counts them
            // against what it is owed rather than laying them twice.
            if (basinOf[cell] >= 0) laidInBasin[basinOf[cell]] += lakeDelivery[cell].toDouble()
        }

        // A quiet craton still wears down. The rounds' delivery scaled to the belts' uplift is a
        // belt's steady state, and leaves land no belt raises shedding nothing; Earth's barest rock
        // wears at [QUIET_LAND_DENUDATION_METRES_PER_MYR], so every cell of land outside a basin
        // sheds that much more, along its water's path. On a belt it is a few percent of what the
        // uplift sheds.
        var quietPerMyr = 0.0
        for (cell in 0 until cellCount) {
            if (isOcean[cell] || basinOf[cell] >= 0) continue
            quietPerMyr += QUIET_LAND_DENUDATION_METRES_PER_MYR
            val sink = sinkOf(cell, basinOf, isOcean, parent)
            if (sink >= 0) rateIntoSea[sink] += QUIET_LAND_DENUDATION_METRES_PER_MYR
            else rateIntoBasin[-sink - 1] += QUIET_LAND_DENUDATION_METRES_PER_MYR
        }

        val routedPerMyr = rateIntoSea.sum() + rateIntoBasin.sum()
        val depositGrain = DoubleArray(cellCount)
        val crustAge = plates.crustAgeMyr.data
        val table = GrainRise(isostasy)

        // Each plain backfills the valleys that drain onto it, the basins above it already laid
        // among them, so it reads what each cell holds so far.
        val laidBasin = BooleanArray(basinCount)
        val plains = Plains(config, ground, isOcean, basinOf, closedBasinCount, parent, level, metresPerField, depositGrain, table, laidBasin)

        // The basins, highest spill first, so a full basin's overflow reaches the one below it
        // before that one is filled.
        val order = (0 until basinCount).sortedWith(compareByDescending<Int> { level[basinCells[it][0]] }.thenBy { basinCells[it][0] })
        var basinsReceived = 0.0
        var basinsKept = 0.0
        var basinsPassedOn = 0.0
        var basinsFilled = 0
        for (basin in order) {
            val cells = basinCells[basin]
            // A basin is as old as most of the crust it lies on, which made it: a sag in a craton
            // as old as the craton, a rift's basin as young as the rift. A belt or a terrane
            // crossing a corner of it did not make it.
            val ages = FloatArray(cells.size) { crustAge[cells[it]] }
            ages.sort()
            val ageMyr = ages[ages.size / 2].toDouble().coerceAtLeast(roundsMyr)
            val owed = (rateIntoBasin[basin] * ageMyr - laidInBasin[basin]).coerceAtLeast(0.0)
            basinsReceived += owed
            val plain = plains.of(basin, cells)
            val roomToSpill = plain.grainBelow(0f, ground, depositGrain, metresPerField, table)
            trace?.invoke("basin $basin ${if (basin < closedBasinCount) "closed" else "cratonic sea"}: ${cells.size} cells, owed $owed, room $roomToSpill, plain ${plain.cells.size} cells")
            if (owed >= roomToSpill) {
                plain.lay(0f, ground, depositGrain, metresPerField, table)
                basinsKept += roomToSpill
                basinsFilled++
                // What a full basin passes on, as the rate that carries it over the basin's age.
                val passedOn = owed - roomToSpill
                basinsPassedOn += passedOn
                val ratePassed = passedOn / ageMyr
                if (basin >= closedBasinCount) {
                    // A full cratonic sea passes its overflow out along the whole of its join with
                    // the margins' sea, not at one cell of it.
                    val beside = seaBeside(cellsAcross, cellsDown, cells, basinOf, isOcean)
                    for (cell in beside) rateIntoSea[cell] += ratePassed / beside.size
                } else {
                    val downstream = sinkOf(spillwayOf(cells[0], basinOf, parent), basinOf, isOcean, parent, avoid = basin)
                    if (downstream >= 0) rateIntoSea[downstream] += ratePassed
                    else if (downstream != -basin - 1) rateIntoBasin[-downstream - 1] += ratePassed
                }
            } else if (owed > 0.0 && basin < closedBasinCount && owed < grainToLevel(cells, ground, level[cells[0]], metresPerField, table)) {
                // A lake it has not filled: what the rivers bring settles out over the lake's floor
                // and is swept into its deep water, so the floor fills deepest first and flat, and
                // the lake keeps its own shore, standing shallower. Laid as a plain from the outlet
                // instead, the water it left was a disc around the outlet, a round lake in every
                // basin the sediment half filled.
                var low = cells.minOf { ground[it] }
                var high = level[cells[0]]
                repeat(BASIN_LEVEL_BISECTIONS) {
                    val middle = (low + high) / 2f
                    if (grainToLevel(cells, ground, middle, metresPerField, table) < owed) low = middle else high = middle
                }
                for (cell in cells) {
                    if (ground[cell] < low) depositGrain[cell] += table.grainForRise((low - ground[cell]) * metresPerField)
                }
                basinsKept += grainToLevel(cells, ground, low, metresPerField, table)
            } else if (owed > 0.0) {
                // A cratonic sea it has not filled: the plain built out from the land lowered by as
                // much as leaves room for what it was owed, so the sea it keeps is the part nearest
                // the open sea, as a coastal plain progrades over a sag. A closed basin owed more
                // than its lake holds is full to its spill and its plain built partly above it: the
                // plain lowered the same way, its own cells floored at the spill.
                val floor = if (basin < closedBasinCount) level[cells[0]] else Float.NEGATIVE_INFINITY
                var low = 0f
                var high = plain.deepestFill(ground)
                repeat(BASIN_LEVEL_BISECTIONS) {
                    val middle = (low + high) / 2f
                    if (plain.grainBelow(middle, ground, depositGrain, metresPerField, table, floor) > owed) low = middle else high = middle
                }
                basinsKept += plain.grainBelow(high, ground, depositGrain, metresPerField, table, floor)
                plain.lay(high, ground, depositGrain, metresPerField, table, floor)
            }
            laidBasin[basin] = true
        }

        // What the basins laid is ground for the margins' sediment to lie on.
        for (cell in 0 until cellCount) if (depositGrain[cell] > 0.0) groundMetres[cell] += table.riseForGrain(depositGrain[cell])

        // The margins: each mouth's rate over its margin's age.
        val marginAgeMyr = marginAges(config, plates, isOcean)
        val budget = DoubleArray(cellCount)
        var marginsReceived = 0.0
        for (cell in 0 until cellCount) {
            if (rateIntoSea[cell] <= 0.0) continue
            budget[cell] = rateIntoSea[cell] * marginAgeMyr[cell].coerceAtLeast(roundsMyr)
            marginsReceived += budget[cell]
        }
        val trench = trenchCells(config, plates, isOcean)
        val barrier = trenchBarrier(plates)
        val blocked = BooleanArray(cellCount) { trench[it] || barrier[it] }
        // A river that reaches the sea in a trench gives its sediment to the slab there and then.
        var subductedAtMouths = 0.0
        for (cell in 0 until cellCount) {
            if (blocked[cell] && budget[cell] > 0.0) {
                subductedAtMouths += budget[cell]
                budget[cell] = 0.0
            }
        }
        val shelfMetres = shelfLevelMetres(config, shorelineMetres)
        val cellWidthMetres = config.cellWidthKm * METRES_PER_KILOMETRE
        val cellHeightMetres = config.cellHeightKm * METRES_PER_KILOMETRE
        val slopeGradient = tan(config.sea.continentalSlopeDegrees * PI / DEGREES_PER_HALF_TURN)
        // The farthest a foreset reaches: from the shelf down to the deepest floor a front can face.
        var deepestOpenFloorMetres = shelfMetres
        for (cell in 0 until cellCount) if (isOcean[cell] && !blocked[cell]) deepestOpenFloorMetres = minOf(deepestOpenFloorMetres, groundMetres[cell])
        val reach = ForesetReach(cellWidthMetres, cellHeightMetres, (shelfMetres - deepestOpenFloorMetres) / slopeGradient)
        trace?.invoke("foreset reach ${(shelfMetres - deepestOpenFloorMetres) / slopeGradient} m, ${reach.count} cells")
        val foreset = Foreset(cellsAcross, cellsDown, groundMetres, isOcean, blocked, shelfMetres, slopeGradient, reach, table)
        val marginGrain = DoubleArray(cellCount)
        val owner = IntArray(cellCount) { -1 }
        val shelfSource = IntArray(cellCount) { -1 }
        val shelfTakenByPool = BooleanArray(cellCount)
        val leftOver = fillTheShelf(
            GroundFrame.of(config), isOcean, blocked, foreset,
            budget, budget, marginGrain, owner, IntArray(cellCount), shelfSource, shelfTakenByPool
        )
        subductedAtMouths += spillOverTheEdge(cellsAcross, cellsDown, isOcean, blocked, owner, leftOver, marginGrain)
        if (withFront) slumpTheFronts(config, groundMetres, isOcean, blocked, shelfMetres, owner, marginGrain, table)
        val subducted = subductedAtMouths
        var marginsKept = 0.0
        for (cell in 0 until cellCount) {
            marginsKept += marginGrain[cell]
            depositGrain[cell] += marginGrain[cell]
        }

        trace?.invoke("laid: margins received $marginsReceived kept $marginsKept subducted $subducted; basins received $basinsReceived kept $basinsKept passed $basinsPassedOn, $basinsFilled of $basinCount full")
        val height = FloatField(cellsAcross, cellsDown)
        val depositMetres = FloatArray(cellCount)
        for (cell in 0 until cellCount) {
            val grain = depositGrain[cell]
            if (grain <= 0.0) {
                height.data[cell] = ground[cell]
                continue
            }
            depositMetres[cell] = table.thicknessForGrain(grain).toFloat()
            height.data[cell] = ground[cell] + (table.riseForGrain(grain) / metresPerField).toFloat()
        }
        return Result(
            height, depositMetres,
            Books(
                deliveredPerMyr, upliftPerMyr, deliveredPerMyr * steadyShare + quietPerMyr, routedPerMyr, basinsReceived, basinsKept, basinsPassedOn,
                marginsReceived, marginsKept, subducted, basinsFilled, basinCount
            ),
            isOcean, trench, shelfSource, shelfTakenByPool, owner
        )
    }

    /**
     * The water's paths over the land: a priority flood (Barnes, Lehman and Mulla 2014) seeded from
     * every sea cell at the sea's surface. [level] is each land cell's spill level, the lowest at
     * which water there can reach the sea, and [parent] the neighbor the flood reached it from,
     * which is downstream; the sea's own cells keep [shorelineHeight] and no parent.
     */
    private fun floodFromTheSea(
        cellsAcross: Int,
        cellsDown: Int,
        ground: FloatArray,
        isOcean: BooleanArray,
        shorelineHeight: Float,
        level: FloatArray,
        parent: IntArray
    ) {
        val reached = BooleanArray(ground.size)
        val heap = LongMinHeap(cellsAcross * 4)
        for (cell in ground.indices) {
            if (!isOcean[cell]) continue
            reached[cell] = true
            level[cell] = shorelineHeight
            var touchesLand = false
            FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) {
                if (!isOcean[it]) touchesLand = true
            }
            if (touchesLand) heap.push(FlowRouting.encode(shorelineHeight, cell))
        }
        while (!heap.isEmpty()) {
            val cell = FlowRouting.decodeIndex(heap.pop())
            val here = level[cell]
            FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                if (!reached[next]) {
                    reached[next] = true
                    level[next] = if (ground[next] > here) ground[next] else here
                    parent[next] = cell
                    heap.push(FlowRouting.encode(level[next], next))
                }
            }
        }
    }

    /** The closed basins' cells, one list per basin, each in ascending order; [basinOf] gets each cell's basin, -1 where none. */
    private fun labelBasins(
        cellsAcross: Int,
        cellsDown: Int,
        ground: FloatArray,
        level: FloatArray,
        isOcean: BooleanArray,
        pondDepthField: Float,
        basinOf: IntArray
    ): List<IntArray> {
        val basins = ArrayList<IntArray>()
        val stack = IntArray(ground.size)
        val found = ArrayList<Int>()
        for (start in ground.indices) {
            if (isOcean[start] || basinOf[start] >= 0 || level[start] - ground[start] <= pondDepthField) continue
            val basin = basins.size
            found.clear()
            var top = 0
            basinOf[start] = basin
            stack[top++] = start
            while (top > 0) {
                val cell = stack[--top]
                found.add(cell)
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                    if (!isOcean[next] && basinOf[next] < 0 && level[next] == level[cell] && level[next] - ground[next] > 0f) {
                        basinOf[next] = basin
                        stack[top++] = next
                    }
                }
            }
            basins.add(found.toIntArray().also { it.sort() })
        }
        return basins
    }

    /**
     * The sea's cratonic basins, numbered from [firstBasin]: each connected run of sea standing on
     * crust that is wholly continental and was never stretched, with every other piece of sea it
     * shuts in, its cells in ascending order; [basinOf] gets each cell's basin. A sea on stretched
     * crust is a margin's, which the shelf grades, and so is the sea over the crust's edge, where
     * the continent gives way to the ocean floor and the ground stands as deep as the mixture makes
     * it; a sea on a craton is a sag the sea has reached, and fills as a basin does.
     */
    private fun labelCratonicSeas(
        cellsAcross: Int,
        cellsDown: Int,
        isOcean: BooleanArray,
        plates: PlateResult,
        basinOf: IntArray,
        firstBasin: Int
    ): List<IntArray> {
        val share = plates.continentalShare.data
        val riftAge = plates.riftAgeMyr.data
        // The margins' sea: the sea that is not a craton's, all of it joined, round the world ocean's
        // floor. The history leaves stray points of ocean floor along old sutures, each a round dip
        // of the crust map under wholly continental and a hole in the ground as deep as an ocean's,
        // and where a sag's sea floods one it lies inside the sag's sea, joined to the ocean's only
        // across it: it has no margin of its own, and fills with the sag rather than standing as a
        // pit in its plain. So every piece of the sea that is not a craton's, but the largest, is the
        // sag's it lies in.
        val notCratonic = BooleanArray(isOcean.size) { isOcean[it] && (share[it] < WHOLLY_CONTINENTAL || riftAge[it] >= 0f) }
        val piece = IntArray(isOcean.size) { -1 }
        val pieceSizes = ArrayList<Int>()
        val queue = IntArray(isOcean.size)
        for (start in isOcean.indices) {
            if (!notCratonic[start] || piece[start] >= 0) continue
            val label = pieceSizes.size
            var head = 0
            var tail = 0
            piece[start] = label
            queue[tail++] = start
            while (head < tail) {
                val cell = queue[head++]
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                    if (notCratonic[next] && piece[next] < 0) {
                        piece[next] = label
                        queue[tail++] = next
                    }
                }
            }
            pieceSizes.add(tail)
        }
        var largest = -1
        for (label in pieceSizes.indices) if (largest < 0 || pieceSizes[label] > pieceSizes[largest]) largest = label
        val margin = BooleanArray(isOcean.size) { piece[it] == largest && largest >= 0 }
        trace?.invoke("the sea not a craton's in ${pieceSizes.size} pieces, the largest ${if (largest >= 0) pieceSizes[largest] else 0} cells; the others' sizes ${pieceSizes.filterIndexed { label, _ -> label != largest }.sortedDescending().take(8)}")
        fun cratonic(cell: Int) = isOcean[cell] && !margin[cell]
        val seas = ArrayList<IntArray>()
        val stack = IntArray(isOcean.size)
        val found = ArrayList<Int>()
        for (start in isOcean.indices) {
            if (!cratonic(start) || basinOf[start] >= 0) continue
            val basin = firstBasin + seas.size
            found.clear()
            var top = 0
            basinOf[start] = basin
            stack[top++] = start
            while (top > 0) {
                val cell = stack[--top]
                found.add(cell)
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                    if (basinOf[next] < 0 && cratonic(next)) {
                        basinOf[next] = basin
                        stack[top++] = next
                    }
                }
            }
            seas.add(found.toIntArray().also { it.sort() })
        }
        return seas
    }

    /** The sea cells beside a cratonic sea that are not in it, ascending: where a full one passes its overflow. */
    private fun seaBeside(cellsAcross: Int, cellsDown: Int, cells: IntArray, basinOf: IntArray, isOcean: BooleanArray): IntArray {
        val basin = basinOf[cells[0]]
        val beside = HashSet<Int>()
        for (cell in cells) {
            FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                if (isOcean[next] && basinOf[next] != basin) beside.add(next)
            }
        }
        return beside.toIntArray().also { it.sort() }
    }

    /**
     * Where the water from [cell] comes to rest: the sea cell it reaches, as itself, or the closed
     * basin it enters first, as `-basin - 1`; [avoid] a basin whose own cells are passed through.
     */
    private fun sinkOf(cell: Int, basinOf: IntArray, isOcean: BooleanArray, parent: IntArray, avoid: Int = -1): Int {
        var here = cell
        while (true) {
            val basin = basinOf[here]
            if (basin >= 0 && basin != avoid) return -basin - 1
            if (isOcean[here]) return here
            val next = parent[here]
            if (next < 0) return here
            here = next
        }
    }

    /** The first cell outside [cell]'s basin along its water's path: the basin's spillway. */
    private fun spillwayOf(cell: Int, basinOf: IntArray, parent: IntArray): Int {
        val basin = basinOf[cell]
        var here = cell
        while (basinOf[here] == basin) {
            val next = parent[here]
            if (next < 0) return here
            here = next
        }
        return here
    }

    /** The grain it takes to raise every one of [cells] standing below [level] to it, meters on a cell, under water. */
    private fun grainToLevel(cells: IntArray, ground: FloatArray, level: Float, metresPerField: Double, table: GrainRise): Double {
        var grain = 0.0
        for (cell in cells) if (ground[cell] < level) grain += table.grainForRise((level - ground[cell]) * metresPerField)
        return grain
    }

    /**
     * A basin's filled plain: the cells its sediment's surface stands over, ascending, and that
     * surface on each, in the height field's units.
     */
    private class Plain(val cells: IntArray, val surface: FloatArray, val own: BooleanArray) {

        /**
         * The grain it takes to raise every cell below the surface less [drop] to it, meters on a
         * cell, under water: what the cell needs over the ground, less what [depositGrain] already
         * holds there from a basin laid before.
         */
        fun grainBelow(
            drop: Float, ground: FloatArray, depositGrain: DoubleArray, metresPerField: Double, table: GrainRise,
            floor: Float = Float.NEGATIVE_INFINITY
        ): Double {
            var grain = 0.0
            for ((index, cell) in cells.withIndex()) grain += grainAt(index, cell, drop, floor, ground, depositGrain, metresPerField, table)
            return grain
        }

        /** Lays the surface less [drop], the basin's own cells no lower than [floor], into [depositGrain]. */
        fun lay(
            drop: Float, ground: FloatArray, depositGrain: DoubleArray, metresPerField: Double, table: GrainRise,
            floor: Float = Float.NEGATIVE_INFINITY
        ) {
            for ((index, cell) in cells.withIndex()) depositGrain[cell] += grainAt(index, cell, drop, floor, ground, depositGrain, metresPerField, table)
        }

        private fun grainAt(
            index: Int, cell: Int, drop: Float, floor: Float, ground: FloatArray, depositGrain: DoubleArray, metresPerField: Double, table: GrainRise
        ): Double {
            val top = if (own[index]) maxOf(surface[index] - drop, floor) else surface[index] - drop
            if (ground[cell] >= top) return 0.0
            return (table.grainForRise((top - ground[cell]) * metresPerField) - depositGrain[cell]).coerceAtLeast(0.0)
        }

        /** How far the surface stands above the ground at its deepest, in the height field's units. */
        fun deepestFill(ground: FloatArray): Float {
            var deepest = 0f
            for ((index, cell) in cells.withIndex()) deepest = maxOf(deepest, surface[index] - ground[cell])
            return deepest
        }
    }

    /**
     * The surfaces of the basins' filled plains, each the outcome of the rivers that fill it.
     *
     * A basin is filled by the rivers that cross it, and they cross it where its floor leads them:
     * down the sag's flanks to its axis and along the axis to the outlet, as Earth's filled plains
     * carry their trunk rivers along the axis of the sag that subsides most under them (the Ob across
     * West Siberia, the Amazon along its lowland, the Ganges along its foredeep, the Mississippi
     * down its embayment). So each plain's drainage is drawn on its own floor: a priority flood from
     * the outlet that takes the floor's cells lowest first, each joining from the neighbor that
     * reached it, which is the way the water from it ran while the basin was still a basin. The
     * surface is that drainage graded: each cell stands above the one its water flows to by a
     * gradient times the step between them, so it rises from the outlet along the rivers' own
     * paths, every cell has a way down, and the rivers on it run where the rivers that built it ran
     * rather than straight down a gradient laid from the outlet. Earth's plains were read as a rise
     * over the straight distance from the sea
     * ([com.cartogenesis.worldgen.model.SeaConfig.filledPlainMetresPerKm]) and a river's path is
     * longer than that line, so the gradient along the paths is that rise over the plain's own
     * sinuosity, its paths' summed length over the straight distances from their outlets.
     *
     * An aggrading plain backfills the mouths of the valleys that drain into it as its surface
     * rises past their floors, as an alluvial plain onlaps its tributaries, so the drainage runs on
     * up a valley outside the basin for as long as its floor stands below the graded surface and
     * stops where the floor rises above it. A plain laid over its basin's own cells alone dams every
     * tributary whose floor its rising edge overtops, and leaves a lake in each.
     *
     * The valleys a plain backfills include the basins above it, laid before it in the order the
     * basins are filled: a closed basin in a tributary valley that spilled onto the sag holds water
     * to the plain's surface once the plain stands above its old spill, and the plain fills it to
     * that surface, as an aggrading plain buries the lakes in its tributaries' mouths. A closed
     * basin's outlet is its spillway and a cratonic sea's the open sea beside it.
     */
    private class Plains(
        config: WorldGenConfig,
        private val ground: FloatArray,
        private val isOcean: BooleanArray,
        private val basinOf: IntArray,
        private val firstCratonicSea: Int,
        private val parent: IntArray,
        private val level: FloatArray,
        private val metresPerField: Double,
        private val depositGrain: DoubleArray,
        private val table: GrainRise,
        private val laidBasin: BooleanArray
    ) {
        private val cellsAcross = config.width
        private val cellsDown = config.height
        private val widthMetres = config.cellWidthKm * METRES_PER_KILOMETRE
        private val heightMetres = config.cellHeightKm * METRES_PER_KILOMETRE
        private val diagonalMetres = hypot(widthMetres, heightMetres)
        private val risePerMetre = config.sea.filledPlainMetresPerKm / METRES_PER_KILOMETRE / metresPerField
        private val surfaceAt = FloatArray(ground.size)

        /** Which plain last claimed each cell, so a plain claims a cell once. */
        private val claimedBy = IntArray(ground.size) { -1 }

        /** Each claimed cell's outlet, where its path down the plain ends, and that path's length, meters. */
        private val rootOf = IntArray(ground.size)
        private val pathMetres = DoubleArray(ground.size)

        private fun riseOver(from: Int, to: Int): Float = (risePerMetre * stepMetres(from, to)).toFloat()

        /** The plain over [basin], whose own cells are [cells]: its drainage drawn and graded from its outlet. */
        fun of(basin: Int, cells: IntArray): Plain {
            val heap = LongMinHeap(cellsAcross)
            val claimed = ArrayList<Int>()
            fun claim(cell: Int, surface: Float, root: Int, path: Double) {
                claimedBy[cell] = basin
                surfaceAt[cell] = surface
                rootOf[cell] = root
                pathMetres[cell] = path
                claimed.add(cell)
                heap.push(FlowRouting.encode(ground[cell], cell))
            }
            if (basin < firstCratonicSea) {
                // The last of the basin's cells on its water's way out, a step above its spillway.
                var exit = cells[0]
                while (parent[exit] >= 0 && basinOf[parent[exit]] == basin) exit = parent[exit]
                val spillway = parent[exit]
                claim(exit, level[exit] + if (spillway >= 0) riseOver(exit, spillway) else 0f, exit, 0.0)
            } else {
                // Every cell beside the open sea, a step above the sea's own surface.
                for (cell in cells) {
                    var lowest = Float.MAX_VALUE
                    FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                        if (isOcean[next] && basinOf[next] < firstCratonicSea) lowest = minOf(lowest, level[next] + riseOver(cell, next))
                    }
                    if (lowest < Float.MAX_VALUE) claim(cell, lowest, cell, 0.0)
                }
            }
            while (!heap.isEmpty()) {
                val cell = FlowRouting.decodeIndex(heap.pop())
                val here = surfaceAt[cell]
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                    if (claimedBy[next] == basin) return@forEachNeighbour
                    val surface = here + riseOver(cell, next)
                    val inBasin = basinOf[next] == basin
                    val laidOrNoBasin = basinOf[next] < 0 || laidBasin[basinOf[next]]
                    // Only a valley whose water runs onto this cell: the ground beyond a closed
                    // basin's spillway falls away from the plain and drains to the sea, and a plain
                    // that took it would bury the whole country downstream to the spill's height.
                    val drainsHere = parent[next] == cell
                    val backfilled = laidOrNoBasin && drainsHere && !isOcean[next] && standingAt(next) < surface
                    if (inBasin || backfilled) claim(next, surface, rootOf[cell], pathMetres[cell] + stepMetres(cell, next))
                }
            }
            // The rivers' paths are longer than the straight line from their outlet by the network's
            // own sinuosity, and Earth's plains rise at the measured gradient over the straight
            // distance, so the rise along the paths is that gradient over the plain's sinuosity.
            var alongPaths = 0.0
            var straight = 0.0
            for (cell in claimed) {
                alongPaths += pathMetres[cell]
                straight += straightMetres(cell, rootOf[cell])
            }
            val sinuosity = if (straight > 0.0) (alongPaths / straight).coerceAtLeast(1.0) else 1.0
            val plainCells = claimed.toIntArray()
            plainCells.sort()
            val plain = Plain(
                plainCells,
                FloatArray(plainCells.size) {
                    val cell = plainCells[it]
                    val root = rootOf[cell]
                    surfaceAt[root] + ((surfaceAt[cell] - surfaceAt[root]) / sinuosity).toFloat()
                },
                BooleanArray(plainCells.size) { basinOf[plainCells[it]] == basin }
            )
            plainDrawn?.invoke(
                DrawnPlain(
                    basin, basin >= firstCratonicSea, plainCells, plain.surface, plain.own,
                    BooleanArray(plainCells.size) { rootOf[plainCells[it]] == plainCells[it] },
                    BooleanArray(plainCells.size), 1, true, 0
                )
            )
            return plain
        }

        /** The cell's ground with what the basins laid before have put on it, in the height field's units. */
        private fun standingAt(cell: Int): Float =
            if (depositGrain[cell] <= 0.0) ground[cell] else ground[cell] + (table.riseForGrain(depositGrain[cell]) / metresPerField).toFloat()

        private fun stepMetres(from: Int, to: Int): Double = when {
            from / cellsAcross == to / cellsAcross -> widthMetres
            from % cellsAcross == to % cellsAcross -> heightMetres
            else -> diagonalMetres
        }

        /** The straight distance between two cells on the map, meters, the shorter way round in longitude. */
        private fun straightMetres(from: Int, to: Int): Double {
            val across = abs(from % cellsAcross - to % cellsAcross).let { minOf(it, cellsAcross - it) }
            val down = abs(from / cellsAcross - to / cellsAcross)
            return hypot(across * widthMetres, down * heightMetres)
        }
    }

    /**
     * Each sea cell's margin age, Myr: how long its margin has been receiving. Where the crust was
     * stretched, its rift age, the time since the margin opened; elsewhere the age of the ocean
     * floor beside it, which is how long that ocean has lain against the coast — on a margin that
     * never rifted in the history, as old as its ocean's floor and no older, since the floor older
     * than that has been subducted.
     */
    private fun marginAges(config: WorldGenConfig, plates: PlateResult, isOcean: BooleanArray): DoubleArray {
        val cellsAcross = config.width
        val cellsDown = config.height
        val cellCount = cellsAcross * cellsDown
        val share = plates.continentalShare.data
        val riftAge = plates.riftAgeMyr.data
        val floorAge = plates.seafloorAgeMyr.data
        // The nearest ocean floor to every cell, by the same great-circle jump flood the rest of the
        // stage measures with.
        val distance = FloatArray(cellCount) { JumpFloodDistance.INFINITE }
        val nearestFloor = IntArray(cellCount) { -1 }
        for (cell in 0 until cellCount) {
            if (share[cell] < CONTINENTAL_SHARE) {
                distance[cell] = 0f
                nearestFloor[cell] = cell
            }
        }
        JumpFloodDistance.run(GroundFrame.of(config), distance, nearestFloor)
        return DoubleArray(cellCount) { cell ->
            when {
                !isOcean[cell] -> 0.0
                riftAge[cell] >= 0f -> riftAge[cell].toDouble()
                nearestFloor[cell] >= 0 -> floorAge[nearestFloor[cell]].toDouble()
                else -> config.isostasy.oldestSeafloorAgeMyr.toDouble()
            }
        }
    }

    /**
     * The sea cells a trench takes sediment from, its deep cells: sea on ocean crust (the crust map's
     * continental share under a half) whose nearest plate boundary is a subduction boundary, Andean
     * or an island arc's, no farther from it than the subducting plate's bend, as the plate stage
     * stamps the trench, stands at half its depth at the boundary
     * ([PlateStage.trenchAxisReachCellWidths]), on either plate. No cell's own depth is read: the
     * reach is the stamp's, and a cell the crust map counts continental is not one of these whatever
     * its depth, so this mask has gaps along a trench and is not the line no shelf crosses
     * ([trenchBarrier]).
     */
    private fun trenchCells(config: WorldGenConfig, plates: PlateResult, isOcean: BooleanArray): BooleanArray {
        val axisCells = PlateStage.trenchAxisReachCellWidths(config)
        val share = plates.continentalShare.data
        val boundaryClass = plates.nearestBoundaryClass
        val distance = plates.boundaryDistance.data
        val andean = BoundaryClass.ANDEAN_MARGIN.ordinal
        val arc = BoundaryClass.ISLAND_ARC.ordinal
        return BooleanArray(isOcean.size) { cell ->
            isOcean[cell] && share[cell] < CONTINENTAL_SHARE &&
                (boundaryClass[cell] == andean || boundaryClass[cell] == arc) && distance[cell] <= axisCells
        }
    }

    /**
     * The line a trench draws across the sea floor, which no shelf crosses: the cells of a subduction
     * boundary, Andean or an island arc's, on its ocean side, whatever their crust. Earth's outer
     * rises carry no river's shelf; what reaches a trench goes down it, and the trench's deep cells
     * take it ([trenchCells]), but those have gaps where the crust map counts a cell continental.
     *
     * The boundary's cells are those beside another plate across a side, and a boundary cell is on
     * the ocean side where its crust is no more continental than the boundary cell across from it:
     * continental crust stays up where it meets ocean floor, and which of two ocean floors went down
     * is the history's, not the map's, so an island arc's line is both its sides. Of any two cells
     * across the boundary from each other one at least is on the line, so no step across a side
     * crosses it, and every corner a step could slip through has two of its cells on it, which the
     * fill closes ([crossesTrenchAtCorner]). One entry per cell, row-major.
     */
    private fun trenchBarrier(plates: PlateResult): BooleanArray {
        val distance = plates.boundaryDistance.data
        val cellsAcross = plates.boundaryDistance.width
        val cellsDown = plates.boundaryDistance.height
        val boundaryClass = plates.nearestBoundaryClass
        val plateId = plates.plateId
        val share = plates.continentalShare.data
        val andean = BoundaryClass.ANDEAN_MARGIN.ordinal
        val arc = BoundaryClass.ISLAND_ARC.ordinal
        fun subduction(cell: Int) = distance[cell] == 0f && (boundaryClass[cell] == andean || boundaryClass[cell] == arc)
        return BooleanArray(distance.size) { cell ->
            if (!subduction(cell)) return@BooleanArray false
            // The most continental subduction boundary cell across from this one, on another plate.
            val row = cell / cellsAcross
            val column = cell - row * cellsAcross
            var acrossShare = Float.NEGATIVE_INFINITY
            fun read(near: Int) {
                if (plateId[near] != plateId[cell] && subduction(near)) acrossShare = maxOf(acrossShare, share[near])
            }
            read(row * cellsAcross + if (column + 1 == cellsAcross) 0 else column + 1)
            read(row * cellsAcross + if (column == 0) cellsAcross - 1 else column - 1)
            if (row > 0) read(cell - cellsAcross)
            if (row + 1 < cellsDown) read(cell + cellsAcross)
            acrossShare == Float.NEGATIVE_INFINITY || share[cell] <= acrossShare
        }
    }

    /**
     * The shelf's surface over every sea cell, meters absolute: the shelf break's depth below the
     * shoreline, which is the stand the last glacial lowstand cut the shelves to
     * ([com.cartogenesis.worldgen.model.SeaConfig.shelfDepthMetres]).
     */
    private fun shelfLevelMetres(config: WorldGenConfig, shorelineMetres: Double): Double =
        shorelineMetres - config.sea.shelfDepthMetres

    /**
     * Fills the sea floor round the sources to the shelf's level and returns what no room could take,
     * by the shelf that holds it: each entry is a shelf's own (its root source's), zero elsewhere;
     * [owner] is left holding each filled cell's shelf, [shelfOfSource] each source's, the shelf
     * it pooled into whether or not its own cell was filled, [takenBy] the shelf that took each
     * filled cell at the moment it took it, and [takenByPool] whether that shelf was then a pool.
     *
     * Each source builds a shelf of its own out from its mouth with its own [budget]. Its front
     * advances as a delta's does, at the sediment flux it is given over the foreset it must build to
     * move forward (the delta front's shock condition in Parker's DeltaBW model, as its documentation
     * states it: the front moves at the flux over its break over the foreset's height and the
     * deposit's solid share): fast across shallow water and slowly into deep, and faster from a
     * larger river. So each cell's arrival is the column still to build there over the source's
     * supply, integrated along the way out from the mouth, by fast marching's update so the fronts have no
     * preferred bearing (docs/CONVENTIONS.md, rule 13), and the cells fill in the order the fronts
     * arrive. A shelf builds near its own mouth and runs along its coast where the water is
     * shallow; it reaches a ridge's crest or an arc's only by building out across the deep water
     * between, which no supply pays for.
     *
     * **The whole foreset.** Parker's condition holds for the foreset's whole face, and a front on
     * a map has more than one: a lobe's interior builds none, a tongue builds one on each flank as
     * well as at its tip. So taking a cell costs the shelf its column and what its foreset adds to
     * the foreset already standing ([Foreset]): the continental slope's gradient cast down from the
     * cell to the floor round it, the highest any taken cell casts standing on each cell, laid as
     * the front advances. A cell the foreset has already raised costs that much less to take, so on
     * a straight front the two sum to the column; a tongue pays for both its flanks out of the
     * supply it runs on. The front's speed is the supply over the column still to build at a cell,
     * its column less the foreset standing there: what a cell's own foreset would add, read from
     * cones cast from the cells' middles, is larger ahead of a front at a diagonal than ahead of one
     * along a row, and in the speed it drew octagons (docs/DESIGN_LEDGER.md, TH1-3d).
     *
     * **The trench.** No front takes a cell of [blocked], the trench's line ([trenchBarrier]) and the
     * deep water a trench takes sediment from ([trenchCells]), and none steps, meets another shelf or casts its foreset across
     * a corner the trench closes ([crossesTrenchAtCorner]): the line runs from cell to cell across
     * corners as often as across sides, and Earth's outer rises carry no river's shelf.
     *
     * Where two fronts meet they stand side by side, each keeping its own sediment, so a large river
     * builds a wide shelf off its mouth and a coast that only small streams reach keeps a narrow one;
     * a front leans only on its own shelf's cells, so a neighbor's never pulls it on. A shelf shut in
     * by the others, with nowhere left to build, passes what it has left through them: it pools into
     * the shelves it met, which build out with it from their own edges, so nothing is dropped. The
     * pool's front starts again from the whole of its edge at once, on a clock of its own: on the
     * clock its members kept, the pool built round whichever cell of it was reached first, a disc
     * in the open sea (docs/DESIGN_LEDGER.md, TH1-3d). A shelf that has spent what it had keeps the
     * edge it reached, its cells waiting for sediment: its own, if it pools, or any front's that
     * reaches them, since unfilled water at a shelf's edge takes whatever sediment comes; a pool
     * kept off its spent neighbors' edges built out over the deep water beyond them and stood off
     * its own coast across a moat. The sea is one water body, so a shelf is
     * left holding sediment only where nothing but trenches lies beyond it.
     */
    private fun fillTheShelf(
        frame: GroundFrame,
        isOcean: BooleanArray,
        blocked: BooleanArray,
        foreset: Foreset,
        budget: DoubleArray,
        sources: DoubleArray,
        depositGrain: DoubleArray,
        owner: IntArray,
        shelfOfSource: IntArray,
        takenBy: IntArray,
        takenByPool: BooleanArray
    ): DoubleArray {
        val cellsAcross = frame.cellsAcross
        val groundMetres = foreset.groundMetres
        val shelfMetres = foreset.shelfMetres
        val table = foreset.table
        val cellCount = groundMetres.size
        val filled = BooleanArray(cellCount)
        val remaining = budget.copyOf()
        // Each shelf's supply, which sets how fast its front moves: a root's own, or what the shelves
        // pooled into it bring together.
        val supply = budget.copyOf()
        // Each source's shelf, as a union-find over the sources' own cells.
        val shelfOf = IntArray(cellCount) { it }
        fun rootOf(source: Int): Int {
            var root = source
            while (shelfOf[root] != root) root = shelfOf[root]
            var here = source
            while (shelfOf[here] != root) {
                val next = shelfOf[here]
                shelfOf[here] = root
                here = next
            }
            return root
        }
        val heap = LongMinHeap(cellsAcross * 4)
        // By shelf, the cells its front reached when it had nothing left to pay for them: they wait
        // for sediment, pooled into the shelf and taken up again then, or any front's.
        val waiting = HashMap<Int, ArrayList<Int>>()
        val waits = BooleanArray(cellCount)
        // The shelves each shelf's front has met.
        val met = HashMap<Int, HashSet<Int>>()
        var poolingRound = 0
        // Whether each shelf has taken in another's sediment.
        val isPool = BooleanArray(cellCount)
        fun lay(cell: Int, grain: Double) {
            foreset.lay(cell, grain)
            depositGrain[cell] += grain
        }
        fun roomAt(cell: Int): Double {
            val riseMetres = shelfMetres - groundMetres[cell]
            return if (riseMetres <= 0.0) 0.0 else table.grainForRise(riseMetres) - foreset.laid[cell]
        }
        // What taking a cell costs the shelf: its column, and the foreset it casts round it.
        fun costOf(cell: Int): Double = roomAt(cell) + foreset.grainCastBy(cell, filled)
        // Each cell's arrival on its front's clock: the column still to build there over the supply
        // that builds it, integrated along the way, in meters of ground. A pool's clock starts again from
        // nothing at its own cells, every front having stopped by then and every cell beside its
        // old cells being its own or another's already: a pool's supply is the sum of many, so its
        // steps are small, and added to the clock it stopped at they were lost in a float's last
        // place and the cells filled in the order of their index, a rectangle.
        val arrival = FloatArray(cellCount) { FastMarchingDistance.UNREACHED }
        fun key(at: Float, cell: Int): Long = (at.toRawBits().toLong() shl 32) or cell.toLong()
        // The front reaches a neighbor by fast marching's update from the cells of its own shelf
        // beside it, or, where the sea joins the two only at a corner, by the corner's own step, so a
        // shelf crosses every passage the sea does and the grid shuts no source in with its
        // sediment, but no corner the trench closes. The nearer front takes a cell; one a shelf
        // waits on stays that shelf's while the shelf has sediment coming to take it up, and is
        // any front's once the shelf has spent what it had. Every step is the sphere's, a pole
        // crossed as the ground crosses it ([forEachNeighborOnTheSphere]).
        fun offer(next: Int, from: Int, columnStep: Int, rowStep: Int, shelf: Int) {
            if (!isOcean[next] || blocked[next] || filled[next]) return
            if (waits[next] && remaining[rootOf(owner[next])] > 0.0) return
            val root = rootOf(shelf)
            val slowness = if (supply[root] > 0.0) roomAt(next) / supply[root] else Double.POSITIVE_INFINITY
            var at = FastMarchingDistance.arrivalFromNeighbours(next, frame, METRES_PER_KILOMETRE * slowness) { near ->
                if (filled[near] && rootOf(owner[near]) == root) arrival[near].toDouble() else Double.POSITIVE_INFINITY
            }
            if (at == Double.POSITIVE_INFINITY) {
                if (crossesTrenchAtCorner(frame, from, columnStep, rowStep, isOcean, blocked)) return
                at = arrival[from] + frame.distanceKm(from, next) * METRES_PER_KILOMETRE * slowness
            }
            val atFloat = at.toFloat()
            // A spent shelf's waiting cell was reached on that shelf's clock, which says nothing now.
            if (atFloat < if (waits[next]) FastMarchingDistance.UNREACHED else arrival[next]) {
                waits[next] = false
                arrival[next] = atFloat
                owner[next] = root
                heap.push(key(atFloat, next))
            }
        }
        // A shelf meets another wherever a cell it fills or waits on stands beside one the other holds,
        // but not across a corner the trench closes.
        fun meetAround(cell: Int, shelf: Int) {
            forEachNeighborOnTheSphere(frame, cell) { next, columnStep, rowStep ->
                if ((filled[next] || waits[next]) && owner[next] >= 0 && !crossesTrenchAtCorner(frame, cell, columnStep, rowStep, isOcean, blocked)) {
                    val other = rootOf(owner[next])
                    if (other != shelf) {
                        met.getOrPut(shelf) { HashSet() }.add(other)
                        met.getOrPut(other) { HashSet() }.add(shelf)
                    }
                }
            }
        }
        for (cell in 0 until cellCount) {
            if (sources[cell] <= 0.0 || blocked[cell] || !isOcean[cell]) continue
            owner[cell] = cell
            arrival[cell] = 0f
            heap.push(key(0f, cell))
        }
        while (true) {
            while (!heap.isEmpty()) {
                val entry = heap.pop()
                val cell = (entry and CELL_INDEX_MASK).toInt()
                val at = Float.fromBits((entry ushr 32).toInt())
                if (filled[cell] || at > arrival[cell]) continue
                val shelf = rootOf(owner[cell])
                val room = roomAt(cell)
                val cost = costOf(cell)
                if (cost > 0.0 && remaining[shelf] < cost) {
                    // What the shelf has left goes on the cell and its foreset, each the share of it
                    // its part of the cost is, and the cell waits for more. Ground already at the
                    // shelf's level costs nothing and is taken whatever the shelf holds.
                    val share = remaining[shelf] / cost
                    if (room > 0.0) lay(cell, room * share)
                    for (index in 0 until foreset.castCount) lay(foreset.castCells[index], foreset.castGrain[index] * share)
                    remaining[shelf] = 0.0
                    if (!waits[cell]) {
                        waits[cell] = true
                        waiting.getOrPut(shelf) { ArrayList() }.add(cell)
                        meetAround(cell, shelf)
                    }
                    continue
                }
                filled[cell] = true
                waits[cell] = false
                takenBy[cell] = shelf
                takenByPool[cell] = isPool[shelf]
                if (room > 0.0) lay(cell, room)
                for (index in 0 until foreset.castCount) lay(foreset.castCells[index], foreset.castGrain[index])
                if (cost > 0.0) remaining[shelf] -= cost
                meetAround(cell, shelf)
                forEachNeighborOnTheSphere(frame, cell) { next, columnStep, rowStep -> offer(next, cell, columnStep, rowStep, shelf) }
            }
            // The shelves shut in with sediment left pool it into those they met, which build on, and
            // so on until the sediment has somewhere to go or no shelf it met is left to take it.
            var resumed = false
            while (!resumed) {
                poolingRound++
                var pooled = false
                val shutIn = remaining.indices.filter { shelfOf[it] == it && remaining[it] > 0.0 && met[it]?.isNotEmpty() == true }
                for (shelf in shutIn) {
                    for (other in met[shelf].orEmpty().toList()) {
                        val first = rootOf(shelf)
                        val second = rootOf(other)
                        if (first == second) continue
                        // The lower index keeps the shelf, so the pooling is the same on every run.
                        val kept = minOf(first, second)
                        val joined = maxOf(first, second)
                        shelfOf[joined] = kept
                        isPool[kept] = true
                        trace?.invoke("pooled shelf $joined into $kept, pooling round $poolingRound")
                        remaining[kept] += remaining[joined]
                        remaining[joined] = 0.0
                        supply[kept] += supply[joined]
                        waiting.remove(joined)?.let { waiting.getOrPut(kept) { ArrayList() }.addAll(it) }
                        met.remove(joined)?.let { met.getOrPut(kept) { HashSet() }.addAll(it) }
                        pooled = true
                    }
                }
                if (!pooled) break
                // Each pool that has sediment to build with starts again from its whole edge at once:
                // every cell its members waited on, each reached from the pool's own cells, which
                // stand at the new clock's start.
                for ((shelf, cells) in waiting) {
                    if (shelfOf[shelf] != shelf || remaining[shelf] <= 0.0) continue
                    for (cell in cells) {
                        // A cell another front has since reached is that front's.
                        if (filled[cell] || !waits[cell] || rootOf(owner[cell]) != shelf) continue
                        val slowness = roomAt(cell) / supply[shelf]
                        var at = FastMarchingDistance.arrivalFromNeighbours(cell, frame, METRES_PER_KILOMETRE * slowness) { near ->
                            if (filled[near] && rootOf(owner[near]) == shelf) 0.0 else Double.POSITIVE_INFINITY
                        }
                        if (at == Double.POSITIVE_INFINITY) {
                            // Reached at a corner alone: a diagonal step on this cell's row.
                            at = hypot(frame.eastWestStepKm[frame.rowOf(cell)], frame.cellHeightKm) * METRES_PER_KILOMETRE * slowness
                        }
                        arrival[cell] = at.toFloat()
                        heap.push(key(arrival[cell], cell))
                        resumed = true
                    }
                }
            }
            if (!resumed) break
        }
        // Every filled cell to its shelf's final root, every source to the shelf it pooled into, and
        // what each root still holds.
        for (cell in 0 until cellCount) if (owner[cell] >= 0) owner[cell] = if (filled[cell]) rootOf(owner[cell]) else -1
        for (source in 0 until cellCount) shelfOfSource[source] = if (sources[source] > 0.0 && !blocked[source] && isOcean[source]) rootOf(source) else -1
        val leftOver = DoubleArray(cellCount)
        for (source in 0 until cellCount) {
            if (sources[source] > 0.0 && shelfOf[source] == source && remaining[source] > 0.0) leftOver[source] = remaining[source]
        }
        return leftOver
    }

    /**
     * Whether a step between [from] and [to], cells that touch only at a corner, crosses the
     * trench's line there: both cells beside the two are dry ground or [blocked], and at least one
     * is [blocked]. A pair that shares a side, or is not a neighbor at all, crosses nothing here.
     */
    private fun crossesTrenchAtCorner(from: Int, to: Int, cellsAcross: Int, isOcean: BooleanArray, blocked: BooleanArray): Boolean {
        val fromRow = from / cellsAcross
        val toRow = to / cellsAcross
        val fromColumn = from - fromRow * cellsAcross
        val toColumn = to - toRow * cellsAcross
        if (fromRow == toRow || fromColumn == toColumn) return false
        val besideFrom = fromRow * cellsAcross + toColumn
        val besideTo = toRow * cellsAcross + fromColumn
        val shutBesideFrom = blocked[besideFrom] || !isOcean[besideFrom]
        val shutBesideTo = blocked[besideTo] || !isOcean[besideTo]
        return shutBesideFrom && shutBesideTo && (blocked[besideFrom] || blocked[besideTo])
    }

    /**
     * [crossesTrenchAtCorner] for the step of [columnStep] columns and [rowStep] rows from [from], on
     * the sphere: the two cells beside the step are the one along the row and the one along the
     * meridian, which past a pole is across it ([GroundFrame.cellAt]), so a corner step over a
     * pole is closed by the trench as one anywhere else is.
     */
    internal fun crossesTrenchAtCorner(
        frame: GroundFrame,
        from: Int,
        columnStep: Int,
        rowStep: Int,
        isOcean: BooleanArray,
        blocked: BooleanArray
    ): Boolean {
        if (columnStep == 0 || rowStep == 0) return false
        val column = frame.columnOf(from)
        val row = frame.rowOf(from)
        val besideAlongTheRow = frame.cellAt(column, row, columnStep, 0)
        val besideAlongTheMeridian = frame.cellAt(column, row, 0, rowStep)
        val shutAlongTheRow = blocked[besideAlongTheRow] || !isOcean[besideAlongTheRow]
        val shutAlongTheMeridian = blocked[besideAlongTheMeridian] || !isOcean[besideAlongTheMeridian]
        return shutAlongTheRow && shutAlongTheMeridian && (blocked[besideAlongTheRow] || blocked[besideAlongTheMeridian])
    }

    /**
     * The eight cells round [cell] on the sphere, in the order [FlowRouting.forEachNeighbour] walks
     * them, each with the step that reaches it: columns wrap, and past a pole the step lands half a
     * turn round ([GroundFrame.cellAt]), so a cell on row 0 has eight neighbors as every other does.
     * The shelves' march walks this rather than the flow's, which stops at the map's edge; that one
     * stays as it is, since the whole of flow routing reads it.
     */
    internal inline fun forEachNeighborOnTheSphere(
        frame: GroundFrame,
        cell: Int,
        action: (next: Int, columnStep: Int, rowStep: Int) -> Unit
    ) {
        val across = frame.cellsAcross
        val row = cell / across
        val column = cell - row * across
        if (row > 0 && row < frame.cellsDown - 1) {
            // Off the poles' rows the sphere's neighbors are the sheet's, the columns wrapping.
            for (rowStep in -1..1) {
                val rowStart = (row + rowStep) * across
                for (columnStep in -1..1) {
                    if (columnStep == 0 && rowStep == 0) continue
                    var next = column + columnStep
                    if (next < 0) next += across else if (next >= across) next -= across
                    action(rowStart + next, columnStep, rowStep)
                }
            }
        } else {
            for (rowStep in -1..1) {
                for (columnStep in -1..1) {
                    if (columnStep == 0 && rowStep == 0) continue
                    action(frame.cellAt(column, row, columnStep, rowStep), columnStep, rowStep)
                }
            }
        }
    }

    /**
     * The foreset the shelves' fronts build as they take cells, and what the margins' fill has laid
     * on each cell so far.
     *
     * Each taken cell below the shelf's level casts the continental slope round it: the shelf's
     * level less [slopeGradient] times the distance from it on the ground, down to the floor
     * ([SeaConfig.continentalSlopeDegrees]). The foreset standing on a cell is the highest any
     * taken cell casts there, so the union of every cast is one surface and a corner two takes
     * both reach is paid for once. A cast runs out from its cell along straight lines over the sea,
     * each stopping where the slope meets the floor, at dry ground, at the trench's cells
     * ([blocked]) and at a corner the trench closes, as the sediment's own flows down a slope stop
     * at its foot and do not cross a trench or an island.
     *
     * [reach] holds the cells a cast can reach, at most the drop from the shelf to the deepest open
     * floor over the gradient; a cast reads only those its rays still stand above the floor at,
     * so its cost is the foreset's own area round the cell, a local stamp inside the sequential
     * march (docs/DESIGN_LEDGER.md, TH1-3d, for its reach and cost on the standard worlds).
     */
    private class Foreset(
        private val cellsAcross: Int,
        private val cellsDown: Int,
        val groundMetres: DoubleArray,
        private val isOcean: BooleanArray,
        private val blocked: BooleanArray,
        val shelfMetres: Double,
        private val slopeGradient: Double,
        private val reach: ForesetReach,
        val table: GrainRise
    ) {
        /** What the margins' fill has laid on each cell, meters of grain, and the surface it stands at, meters. */
        val laid = DoubleArray(groundMetres.size)
        private val surfaceMetres = groundMetres.copyOf()

        /** The cells the last [grainCastBy] would raise and the grain each would take, its first [castCount] entries. */
        val castCells = IntArray(reach.count)
        val castGrain = DoubleArray(reach.count)
        var castCount = 0
            private set

        /** Which of [reach]'s cells the current cast's rays stand on, by the cast's number. */
        private val standsIn = IntArray(reach.count)
        private var castNumber = 0

        fun lay(cell: Int, grain: Double) {
            laid[cell] += grain
            surfaceMetres[cell] = groundMetres[cell] + table.riseForGrain(laid[cell])
        }

        /**
         * The grain the foreset [caster] casts would add to the foreset standing round it, meters of
         * grain summed over the cells it raises; those cells and their grain are left in
         * [castCells] and [castGrain]. [filled] cells stand at the shelf and take none, and a caster
         * whose ground stands at the shelf's level or above is no sediment's and casts nothing.
         */
        fun grainCastBy(caster: Int, filled: BooleanArray): Double {
            castNumber++
            castCount = 0
            if (groundMetres[caster] >= shelfMetres) return 0.0
            val casterRow = caster / cellsAcross
            val casterColumn = caster - casterRow * cellsAcross
            standsIn[0] = castNumber
            var farthestMetres = 0.0
            var total = 0.0
            for (index in 1 until reach.count) {
                val distanceMetres = reach.distanceMetres[index]
                // A ray reaches a cell only from the one before it on its line, never more than a
                // diagonal step nearer, so once no ray stands that near nothing farther is reached.
                if (distanceMetres > farthestMetres + reach.longestStepMetres) break
                val before = reach.before[index]
                if (standsIn[before] != castNumber) continue
                val row = casterRow + reach.down[index]
                if (row < 0 || row >= cellsDown) continue
                val cell = row * cellsAcross + (casterColumn + reach.across[index]).mod(cellsAcross)
                if (!isOcean[cell] || blocked[cell]) continue
                val castMetres = shelfMetres - slopeGradient * distanceMetres
                if (castMetres <= groundMetres[cell]) continue
                if (reach.diagonalFromBefore[index]) {
                    val beforeRow = casterRow + reach.down[before]
                    val beforeCell = beforeRow * cellsAcross + (casterColumn + reach.across[before]).mod(cellsAcross)
                    if (crossesTrenchAtCorner(beforeCell, cell, cellsAcross, isOcean, blocked)) continue
                }
                standsIn[index] = castNumber
                farthestMetres = distanceMetres
                if (filled[cell] || castMetres <= surfaceMetres[cell]) continue
                val grain = table.grainForRise(castMetres - groundMetres[cell]) - laid[cell]
                if (grain <= 0.0) continue
                castCells[castCount] = cell
                castGrain[castCount] = grain
                castCount++
                total += grain
            }
            return total
        }
    }

    /**
     * The cells round a cell, nearest first, out to [reachMetres] on the ground: each one's step
     * across and down, its distance, and the one before it on the straight line from the middle
     * (the cell a step nearer along the line's dominant axis, the other axis rounded half away from
     * zero so the line runs the same way in every quadrant), whether that step is a diagonal, and
     * the longest step between a cell and the one before it. Entry 0 is the middle.
     */
    private class ForesetReach(cellWidthMetres: Double, cellHeightMetres: Double, reachMetres: Double) {
        val across: IntArray
        val down: IntArray
        val distanceMetres: DoubleArray
        val before: IntArray
        val diagonalFromBefore: BooleanArray
        val count: Int
        val longestStepMetres = hypot(cellWidthMetres, cellHeightMetres)

        init {
            val acrossReach = (reachMetres / cellWidthMetres).toInt()
            val downReach = (reachMetres / cellHeightMetres).toInt()
            val steps = ArrayList<IntArray>()
            for (rowStep in -downReach..downReach) for (columnStep in -acrossReach..acrossReach) {
                if (hypot(columnStep * cellWidthMetres, rowStep * cellHeightMetres) <= reachMetres) steps.add(intArrayOf(columnStep, rowStep))
            }
            fun metres(step: IntArray) = hypot(step[0] * cellWidthMetres, step[1] * cellHeightMetres)
            steps.sortWith(compareBy<IntArray>({ metres(it) }, { it[1] }, { it[0] }))
            count = steps.size
            across = IntArray(count) { steps[it][0] }
            down = IntArray(count) { steps[it][1] }
            distanceMetres = DoubleArray(count) { metres(steps[it]) }
            val indexOf = HashMap<Long, Int>()
            fun keyOf(columnStep: Int, rowStep: Int) = columnStep.toLong() * RAY_KEY_STRIDE + rowStep
            for (index in 0 until count) indexOf[keyOf(across[index], down[index])] = index
            fun roundedHalfAway(value: Double): Int = if (value >= 0.0) floor(value + 0.5).toInt() else -floor(-value + 0.5).toInt()
            before = IntArray(count)
            diagonalFromBefore = BooleanArray(count)
            for (index in 1 until count) {
                val longest = maxOf(abs(across[index]), abs(down[index]))
                val shrink = (longest - 1).toDouble() / longest
                val columnBefore = roundedHalfAway(across[index] * shrink)
                val rowBefore = roundedHalfAway(down[index] * shrink)
                before[index] = indexOf.getValue(keyOf(columnBefore, rowBefore))
                diagonalFromBefore[index] = columnBefore != across[index] && rowBefore != down[index]
            }
        }
    }

    /**
     * What a shelf could not hold, laid along its seaward edge and returned as what the trenches took:
     * the cells it filled that stand beside open sea share it evenly, and a cell's share goes down
     * the trench where the open sea beside it is the trench's ([blocked], its axis line or its deep
     * cells), as a forearc full to its shelf passes what it is still given down the slope to the
     * slab. The rest is left on the edge for the slope to carry down ([slumpTheFronts]). A shelf is
     * left holding sediment only where trenches, dry ground and other shelves shut it in
     * ([fillTheShelf]), a shelf behind the trench's closed line among them; one with no open edge
     * at all keeps it spread over the whole of itself, and one that took no cell keeps it on its
     * mouth, so every grain is laid or subducted.
     */
    private fun spillOverTheEdge(
        cellsAcross: Int,
        cellsDown: Int,
        isOcean: BooleanArray,
        blocked: BooleanArray,
        owner: IntArray,
        leftOver: DoubleArray,
        depositGrain: DoubleArray
    ): Double {
        val edgesOf = HashMap<Int, ArrayList<Int>>()
        val cellsOf = HashMap<Int, ArrayList<Int>>()
        val besideTrench = BooleanArray(owner.size)
        for (cell in owner.indices) {
            val shelf = owner[cell]
            if (shelf < 0 || leftOver[shelf] <= 0.0) continue
            cellsOf.getOrPut(shelf) { ArrayList() }.add(cell)
            var open = false
            FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                if (isOcean[next] && owner[next] < 0) {
                    open = true
                    if (blocked[next]) besideTrench[cell] = true
                }
            }
            if (open) edgesOf.getOrPut(shelf) { ArrayList() }.add(cell)
        }
        var subducted = 0.0
        for (shelf in leftOver.indices) {
            val grain = leftOver[shelf]
            if (grain <= 0.0) continue
            val cells = edgesOf[shelf] ?: cellsOf[shelf] ?: arrayListOf(shelf)
            val each = grain / cells.size
            for (cell in cells) {
                if (besideTrench[cell]) subducted += each else depositGrain[cell] += each
            }
        }
        return subducted
    }

    /**
     * Slides each shelf's front, the foreset its march laid and the shelf's edge above it, to the
     * profile gravity leaves a margin's sediment at: the continental slope's gradient out to the
     * slope's width from the shelf's edge, and the rise's beyond (`SeaConfig.continentalSlopeWidthKm`).
     * The march builds the slope as the fronts advance ([Foreset]), each taken cell casting it down
     * to the floor; this builds none of its own, but moves the foreset's foot, which the march leaves
     * standing at the slope's gradient where the rise's gentler one holds, out onto the rise, the
     * shelf's edge moving with it, so the slope is built once and each shelf's sediment is kept. The
     * fronts stop short of the trench's cells ([blocked]).
     *
     * Each cell on a shelf's open edge carries its own level, half way down from the shelf to the
     * sea floor beside it, the pivot a wall of sediment turns about when it slides conserving its
     * mass; what is left of a wall where a foreset meets the edge is the foreset's first step. The
     * front's surface is that level less the gradient's integral outward, and more of it inward, the
     * shelf's own level being the most it holds; on the open sea the front's surface is the sea
     * floor's wherever it stands above the ground, raising it or lowering what the march laid there.
     * The integrals are fast marching's ([FastMarchingDistance.runWeighted]), each cell taking the
     * level of the edge cell its value came from, so the front has no preferred bearing
     * (docs/CONVENTIONS.md, rule 13). Then, shelf by shelf, all its levels move together until what
     * its edge and its foreset gave up is what its front took, by bisection, so the shelf's sediment
     * is exactly conserved where the geometry of a real edge, bent and uneven, is not a straight
     * wall's.
     */
    private fun slumpTheFronts(
        config: WorldGenConfig,
        groundMetres: DoubleArray,
        isOcean: BooleanArray,
        blocked: BooleanArray,
        shelfMetres: Double,
        owner: IntArray,
        marginGrain: DoubleArray,
        table: GrainRise
    ) {
        val cellsAcross = config.width
        val cellsDown = config.height
        val cellCount = groundMetres.size
        val frame = GroundFrame.of(config)
        val slopeGradient = tan(config.sea.continentalSlopeDegrees * PI / DEGREES_PER_HALF_TURN).toFloat()
        val riseGradient = config.sea.continentalRiseGradient
        val surface = DoubleArray(cellCount) { groundMetres[it] + table.riseForGrain(marginGrain[it]) }
        val onShelf = BooleanArray(cellCount) {
            owner[it] >= 0 && isOcean[it] && !blocked[it] && surface[it] >= shelfMetres - SHELF_LEVEL_TOLERANCE_METRES
        }
        val open = BooleanArray(cellCount) { isOcean[it] && !blocked[it] && !onShelf[it] }
        // The slope's gradient over the shelf and out to the slope's width from its edge, the rise's
        // beyond: the distance from the shelf on the ground, by fast marching.
        val fromShelfMetres = FloatArray(cellCount) { if (onShelf[it]) 0f else FastMarchingDistance.UNREACHED }
        FastMarchingDistance.run(frame, fromShelfMetres, BooleanArray(cellCount) { onShelf[it] || open[it] }, METRES_PER_KILOMETRE)
        val slopeWidthMetres = config.sea.continentalSlopeWidthKm * METRES_PER_KILOMETRE
        val gradient = FloatArray(cellCount) { if (fromShelfMetres[it] <= slopeWidthMetres) slopeGradient else riseGradient }

        // Each open edge cell's half-wall level, the shelf less half the drop to the open sea beside it.
        val halfLevel = DoubleArray(cellCount) { Double.NaN }
        for (cell in 0 until cellCount) {
            if (!onShelf[cell]) continue
            var floorSum = 0.0
            var floorCount = 0
            forEachNeighborOnTheSphere(frame, cell) { next, _, _ ->
                if (open[next]) {
                    floorSum += surface[next]
                    floorCount++
                }
            }
            if (floorCount > 0) halfLevel[cell] = (shelfMetres + floorSum / floorCount) / 2.0
        }

        // Outward over the open sea from the whole shelf, and inward over the shelf from its open edge.
        val outward = FloatArray(cellCount) { if (onShelf[it]) 0f else FastMarchingDistance.UNREACHED }
        val outwardFrom = IntArray(cellCount) { if (onShelf[it]) it else -1 }
        val outwardPermitted = BooleanArray(cellCount) { onShelf[it] || open[it] }
        FastMarchingDistance.runWeighted(frame, outward, outwardPermitted, gradient, outwardFrom, METRES_PER_KILOMETRE)
        val inward = FloatArray(cellCount) { if (onShelf[it] && !halfLevel[it].isNaN()) 0f else FastMarchingDistance.UNREACHED }
        val inwardFrom = IntArray(cellCount) { if (onShelf[it] && !halfLevel[it].isNaN()) it else -1 }
        FastMarchingDistance.runWeighted(frame, inward, onShelf, gradient, inwardFrom, METRES_PER_KILOMETRE)

        // Every cell a front may touch, by shelf: the shelf's own cells and the open sea its edge reaches.
        val cellsOf = HashMap<Int, ArrayList<Int>>()
        for (cell in 0 until cellCount) {
            val edge = if (onShelf[cell]) inwardFrom[cell] else if (open[cell]) outwardFrom[cell] else -1
            if (edge < 0 || halfLevel[edge].isNaN()) continue
            cellsOf.getOrPut(owner[edge]) { ArrayList() }.add(cell)
        }
        // The front's surface on a cell at [shift], which is nowhere above the shelf it slid from.
        fun frontAt(cell: Int, shift: Double): Double {
            val edge = if (onShelf[cell]) inwardFrom[cell] else outwardFrom[cell]
            return minOf(shelfMetres, if (onShelf[cell]) halfLevel[edge] + shift + inward[cell] else halfLevel[edge] + shift - outward[cell])
        }
        // Each cell's grain with the front at [shift]: a shelf cell keeps what stands below the front,
        // and the open sea takes the front's surface wherever it stands above the ground.
        fun grainUnder(cell: Int, shift: Double): Double {
            val front = frontAt(cell, shift)
            return if (onShelf[cell]) {
                val kept = maxOf(front, groundMetres[cell])
                if (kept < surface[cell]) table.grainForRise(kept - groundMetres[cell]) else marginGrain[cell]
            } else {
                table.grainForRise(maxOf(front, groundMetres[cell]) - groundMetres[cell])
            }
        }
        // What the front at [shift] takes from the shelf and its foreset (positive) and gives the sea
        // (negative), in grain.
        fun balance(cells: IntArray, shift: Double): Double {
            var net = 0.0
            for (cell in cells) net += marginGrain[cell] - grainUnder(cell, shift)
            return net
        }
        for (shelf in cellsOf.keys.sorted()) {
            val cells = cellsOf.getValue(shelf).toIntArray()
            // The shift at which the edge gives exactly what the front takes: lower, the edge gives
            // more and the front takes less.
            var low = -SLUMP_SEARCH_METRES
            var high = SLUMP_SEARCH_METRES
            if (balance(cells, low) < 0.0 || balance(cells, high) > 0.0) {
                trace?.invoke("front of shelf $shelf not bracketed: ${cells.size} cells")
                continue
            }
            repeat(SLUMP_BISECTIONS) {
                val middle = (low + high) / 2.0
                if (balance(cells, middle) > 0.0) low = middle else high = middle
            }
            val shift = (low + high) / 2.0
            // Laid at that shift, what the front gains scaled to what the edge and the foreset lose,
            // to the last part.
            var given = 0.0
            var taken = 0.0
            val after = DoubleArray(cells.size) { grainUnder(cells[it], shift) }
            for ((index, cell) in cells.withIndex()) {
                val change = after[index] - marginGrain[cell]
                if (change < 0.0) given -= change else taken += change
            }
            val scale = if (taken > 0.0) given / taken else 0.0
            for ((index, cell) in cells.withIndex()) {
                val change = after[index] - marginGrain[cell]
                marginGrain[cell] = if (change < 0.0) after[index] else marginGrain[cell] + change * scale
            }
        }
    }

    /**
     * Grain, compacted thickness and the rise it gives, for a column of margin sediment laid under
     * water: [MarineSediment] read once into a table, since the fill, the shelf and the fronts
     * convert between the three millions of times. Thickness steps of [TABLE_STEP_METRES] to
     * [TABLE_THICKNESS_METRES], read linearly between them.
     */
    private class GrainRise(isostasy: com.cartogenesis.worldgen.model.IsostasyConfig) {
        /** Grain and rise at even steps of thickness, rising together. */
        private val thicknessSteps = (TABLE_THICKNESS_METRES / TABLE_STEP_METRES).toInt()
        private val thicknessAt = DoubleArray(thicknessSteps + 1) { it * TABLE_STEP_METRES }
        private val grainAtThickness = DoubleArray(thicknessSteps + 1) {
            thicknessAt[it] * MarineSediment.grainShare(thicknessAt[it], MarineSediment.Domain.MARGIN)
        }
        private val riseAtThickness = DoubleArray(thicknessSteps + 1) {
            MarineSediment.surfaceRiseMetres(thicknessAt[it], MarineSediment.Domain.MARGIN, isostasy)
        }

        /** The same read back at even steps of grain and of rise, so a lookup is one index. */
        private val riseByGrain = resample(grainAtThickness, riseAtThickness)
        private val thicknessByGrain = resample(grainAtThickness, thicknessAt)
        private val grainByRise = resample(riseAtThickness, grainAtThickness)

        fun grainForRise(riseMetres: Double): Double = read(grainByRise, riseMetres)
        fun riseForGrain(grainMetres: Double): Double = read(riseByGrain, grainMetres)
        fun thicknessForGrain(grainMetres: Double): Double = read(thicknessByGrain, grainMetres)

        /** [to] as a function of [from], at even steps of [TABLE_STEP_METRES] of [from]; both rise with the index. */
        private fun resample(from: DoubleArray, to: DoubleArray): DoubleArray {
            val count = (from.last() / TABLE_STEP_METRES).toInt() + 1
            val out = DoubleArray(count)
            var index = 0
            for (step in 0 until count) {
                val at = step * TABLE_STEP_METRES
                while (index < from.size - 2 && from[index + 1] < at) index++
                val span = from[index + 1] - from[index]
                val share = if (span > 0.0) ((at - from[index]) / span).coerceIn(0.0, 1.0) else 0.0
                out[step] = to[index] + share * (to[index + 1] - to[index])
            }
            return out
        }

        /** [table] at [at], read linearly between its even steps and along its last step past its end. */
        private fun read(table: DoubleArray, at: Double): Double {
            if (at <= 0.0) return 0.0
            val position = at / TABLE_STEP_METRES
            val low = position.toInt()
            if (low >= table.size - 1) {
                val last = table.size - 1
                return table[last] + (position - last) * (table[last] - table[last - 1])
            }
            val share = position - low
            return table[low] + share * (table[low + 1] - table[low])
        }
    }

    /** The low half of a heap entry, where the cell's index is kept. */
    private const val CELL_INDEX_MASK = 0xFFFF_FFFFL

    /**
     * How a foreset ray's step across and down is folded into one key, the step across times this
     * plus the step down: wider than twice any reach a foreset has in cells, so no two steps share
     * a key (a foreset reaches a few kilometers' drop over the slope's gradient, a few hundred
     * kilometers, tens of cells on any grid the application makes).
     */
    private const val RAY_KEY_STRIDE = 1L shl 16

    /** The continental share at which a cell's crust is the continent's, as the plate stage reads it. */
    private const val CONTINENTAL_SHARE = 0.5f

    /**
     * The continental share of a cell no ocean floor reaches: the crust map's mixture of the
     * history's points near the cell is all continent ([CrustMap]).
     */
    private const val WHOLLY_CONTINENTAL = 1f

    private const val YEARS_PER_MYR = 1e6

    /**
     * How fast land no belt raises wears down, meters of rock a million years: bare rock's mean,
     * 12 m/Myr, over the 450 outcrops Portenga and Bierman compiled from in-situ 10Be (*Understanding
     * Earth's eroding surface with 10Be*, GSA Today 21(8), 2011; their median 5.4, their drainage
     * basins' 218 on the mean and 54 at the median). The rock a landscape exposes is its slowest
     * part, and the mean is what an area sheds in sum, so this is the least a cratonic landscape
     * gives its rivers; the rebound that sustains it is the mantle's answer to what it loses.
     */
    private const val QUIET_LAND_DENUDATION_METRES_PER_MYR = 12.0

    /** A millimeter a year is a thousand meters a million years. */
    private const val METRES_PER_MYR_PER_MM_A_YEAR = 1_000.0
    private const val METRES_PER_KILOMETRE = 1_000.0
    private const val DEGREES_PER_HALF_TURN = 180.0

    /**
     * Halvings of a basin's fill level: the span is the basin's own depth, a few hundred meters to a
     * few kilometers, and thirty take it below a millimeter.
     */
    private const val BASIN_LEVEL_BISECTIONS = 30

    /**
     * How close to the shelf's level a sea cell must stand to be the shelf a front is built from, in
     * meters: the shelf fills to its level to a float's precision, and a centimeter is far inside it.
     */
    private const val SHELF_LEVEL_TOLERANCE_METRES = 0.01

    /**
     * How far a shelf's fronts may move together to balance its edge against its front, meters, and
     * the halvings that find where: deeper and higher than any wall the ruler holds, to a part in a
     * hundred million of it.
     */
    private const val SLUMP_SEARCH_METRES = 12_000.0
    private const val SLUMP_BISECTIONS = 40

    /** The grain table's thickness step and reach, meters: a decimeter, to fifteen kilometers. */
    private const val TABLE_STEP_METRES = 0.1
    private const val TABLE_THICKNESS_METRES = 15_000.0
}
