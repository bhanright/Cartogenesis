package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.GroundSteps
import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.math.LongMinHeap
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.nextUp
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
 * its sediment a plain graded on the ground from its outlet ([Plains]), and passes what is left
 * downstream, Bohacs's overfilled lake basin (AAPG Bulletin 84, 1999), as Michigan's cratonic
 * basin is filled. A sag it cannot fill is built out from its shores toward its deep water
 * ([buildOutFromTheLand]), and a lake it cannot fill fills its deep water first.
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
     * Handed, for the books' guard, how far each solve of the grain that puts a cell's channel at a
     * plain's level ends from that level, meters ([ChannelLevels.grainFor]); null in the pipeline.
     */
    internal var channelSolved: ((Double) -> Unit)? = null

    /**
     * Whether the plains are graded and laid on their means, the relief over each cell's channel
     * taken as none in [ChannelLevels], while the rivers' routing surface still buries it under the
     * fill ([ChannelFrame.routingSea]): the burial alone, which drains a plain's rim below its trunk
     * (docs/DESIGN_LEDGER.md, TH1-3e4d). Only the inversion guard's control sets it
     * (`FilledPlainInversionTest`); false in the pipeline.
     */
    internal var plainsOnTheirMeans = false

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
        /**
         * The graded surface over each, in the height field's units: its channels' level, which the
         * mean ground stands over by the relief the fill leaves uncovered ([ChannelLevels]).
         */
        val surface: FloatArray,
        /** Whether each cell is the basin's own, rather than a valley the plain backfills. */
        val isOwn: BooleanArray,
        /** Whether each cell is one the grading starts from: a closed basin's exit, or a sag's cell beside the open sea. */
        val isSource: BooleanArray,
        /** Whether each cell's surface was carried to it across a corner, where the grading's march, which steps across sides, cannot reach. */
        val reachedAtACornerOnly: BooleanArray,
        /**
         * How many marches settled each grading's main body, one entry per grading: one each, since
         * cover and surface are decided in the same march, and a figure only a loop could raise.
         */
        val bodyMarches: IntArray,
        /** How many marches each grading took for the pieces joined to its body only at corners, one entry per grading. */
        val pieceMarches: IntArray,
        /**
         * The cost each cell's surface was marched at across its sides in the grading that stands,
         * meters a kilometer of ground: the steeper of the overbank's grade and the cell's belt grade
         * ([PlainApron], [ChannelBelt]). A channel's own grade along its course is
         * [channelGradeMetresPerKm].
         */
        val gradeMetresPerKm: FloatArray,
        /** Each cell's receiver on the floor ([FloorCatchments]), a cell of the grid or -1. */
        val floorReceiver: IntArray,
        /** Each cell's catchment on the floor, km². */
        val floorCatchmentKm2: FloatArray,
        /** Whether the floor's flood took each cell at an exact tie of both its keys, broken by the index. */
        val tiedOnTheFloor: BooleanArray,
        /** The cell each cell's water ran to before the fill, the fill's own flood's, which the plain's candidates were found up: a cell of the grid or -1. */
        val drainsTo: IntArray,
        /** How many of the plain's cells another basin's plain, drawn before it, had taken: what it buried. */
        val buried: Int,
        /**
         * How each cell's surface came to it in the grading that stands: [SOURCE], a side's update
         * ([SIDE]), an offer along its channel ([TREE]) or across a corner ([CORNER]).
         */
        val arrivedBy: ByteArray,
        /**
         * How each cell's surface came to it in the first grading, as [arrivedBy] says it for the
         * grading that stands, or [NOT_IN_THE_FIRST] where the first grading's plain did not take the
         * cell: what says how many cells the second grading moved onto or off a channel.
         */
        val firstArrivedBy: ByteArray,
        /** The cell of the plain whose settling set each cell's surface, -1 for a source's own. */
        val offeredBy: IntArray,
        /** The grade each cell's channel was offered at along the tree where its surface came that way, meters a kilometer; NaN elsewhere. */
        val channelGradeMetresPerKm: FloatArray,
        /** How many of the plain's cells, one entry per grading, had no receiver on the plain to offer them their channel's level. */
        val cellsWithoutATreeOffer: IntArray,
        /**
         * The courses over each grading's surface, the floor's catchments' first and the plain's own
         * courses' second: what set the second grading's grades, and what the rivers on the plain
         * that stands follow. The first is routed over that grading's surface as the march left it,
         * which is what set the second's grades; the second over [surface], the surface as laid, in
         * the height field's float and with the stranded cells' last place, which is what the rivers
         * are routed over.
         */
        val passes: List<PlainPass>
    ) {
        companion object {
            /** [arrivedBy]'s values. */
            const val SOURCE: Byte = 0
            const val SIDE: Byte = 1
            const val TREE: Byte = 2
            const val CORNER: Byte = 3

            /** [firstArrivedBy]'s value for a cell the first grading's plain did not take. */
            const val NOT_IN_THE_FIRST: Byte = -1
        }
    }

    /**
     * The courses over one grading of a plain's surface, as the river stage routes them
     * ([FlowRouting.facetReceiver]) across the plain alone, with the ground each drains, and the
     * grading's own decisions: arrays one entry per cell of [cells] or of [walls].
     */
    internal class PlainPass(
        /** The plain's cells in that grading, ascending. */
        val cells: IntArray,
        /** Each cell's receiver on the plain, a cell of the grid, or -1 where the water leaves it (a source). */
        val receiver: IntArray,
        /** Each cell's catchment along those courses, km²: its own ground, what enters it from off the plain, and every cell upstream. */
        val catchmentKm2: FloatArray,
        /** The ground draining onto each cell from off the plain, km², along the floor's receivers. */
        val inflowKm2: FloatArray,
        /** The cost each cell was marched at across its sides in that grading, meters a kilometer of ground ([DrawnPlain.gradeMetresPerKm]). */
        val gradeMetresPerKm: FloatArray,
        /** The catchment its belt grade was set by, km² ([ChannelBelt]). */
        val beltCatchmentKm2: FloatArray,
        /** The candidates the grading's march reached and left out, each a wall its surface stopped against, ascending. */
        val walls: IntArray,
        /** The surface each wall would have taken, and the ground it stands at, in the height field's units. */
        val wallSurface: FloatArray,
        val wallStanding: FloatArray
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
        val shelfOwner: IntArray = IntArray(0),
        /**
         * The ground with the basins' sediment on it and not yet the margins', in the height
         * field's units: what the basins' guards read, since the margins' fronts build into a
         * cratonic sea's deep water too. Empty where nothing was laid.
         */
        val heightAfterBasins: FloatArray = FloatArray(0)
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
        // The plains are graded on their channels and laid in that frame: each land cell's relief
        // over its channel, the rivers' own (ChannelFrame), no lower than the sea it is laid against.
        val reliefMetres = UnresolvedRelief.meters(config, plates.orogenicExcessKm.data, plates.rockErodibility.data)
        val levels = ChannelLevels(
            ground,
            FloatArray(cellCount) { cell ->
                if (isOcean[cell] || plainsOnTheirMeans) 0f
                else minOf(reliefMetres[cell], ((ground[cell] - shorelineHeight) * metresPerField).toFloat()).coerceAtLeast(0f)
            },
            metresPerField, table
        )

        // Each plain backfills the valleys that drain onto it, the basins above it already laid
        // among them, so it reads what each cell holds so far.
        val laidBasin = BooleanArray(basinCount)
        // The rivers' catchments over the floor the plains are laid on, once for every plain of
        // this laying: what each plain's grade is set by ([FloorCatchments], [FlintsLaw]).
        val floorCatchments = FloorCatchments.over(GroundFrame.of(config), ground, isOcean, basinOf, closedBasinCount, shorelineHeight)
        val plains = Plains(config, ground, isOcean, basinOf, closedBasinCount, parent, level, metresPerField, depositGrain, table, laidBasin, floorCatchments, levels)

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
            val roomToSpill = plain.grainBelow(0f, levels, depositGrain)
            trace?.invoke("basin $basin ${if (basin < closedBasinCount) "closed" else "cratonic sea"}: ${cells.size} cells, owed $owed, room $roomToSpill, plain ${plain.cells.size} cells")
            if (owed >= roomToSpill) {
                plain.lay(0f, levels, depositGrain)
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
            } else if (owed > 0.0 && basin < closedBasinCount && owed < grainToLevel(cells, levels, spillChannel(cells, level, basinOf, parent, levels))) {
                // A lake it has not filled: what the rivers bring settles out over the lake's floor
                // and is swept into its deep water, so the floor fills deepest first and flat, and
                // the lake keeps its own shore, standing shallower. Laid as a plain from the outlet
                // instead, the water it left was a disc around the outlet, a round lake in every
                // basin the sediment half filled.
                var low = cells.minOf { levels.channelAt(it, 0.0).toFloat() }
                var high = spillChannel(cells, level, basinOf, parent, levels)
                repeat(BASIN_LEVEL_BISECTIONS) {
                    val middle = (low + high) / 2f
                    if (grainToLevel(cells, levels, middle) < owed) low = middle else high = middle
                }
                for (cell in cells) depositGrain[cell] += levels.grainFor(cell, low.toDouble(), 0.0)
                basinsKept += grainToLevel(cells, levels, low)
            } else if (owed > 0.0 && basin >= closedBasinCount) {
                basinsKept += buildOutFromTheLand(basin, plain, plains, owed, levels, depositGrain, metresPerField)
            } else if (owed > 0.0) {
                // A closed basin owed more than its lake holds is full to its spill and its plain
                // built partly above it: the plain lowered by as much as leaves room for what it was
                // owed, its own cells floored at the spill, which fills the lake to its spill rather
                // than by depth.
                val floor = spillChannel(cells, level, basinOf, parent, levels)
                var low = 0f
                var high = plain.deepestFill(levels)
                repeat(BASIN_LEVEL_BISECTIONS) {
                    val middle = (low + high) / 2f
                    if (plain.grainBelow(middle, levels, depositGrain, floor) > owed) low = middle else high = middle
                }
                basinsKept += plain.grainBelow(high, levels, depositGrain, floor)
                plain.lay(high, levels, depositGrain, floor)
            }
            laidBasin[basin] = true
        }

        // What the basins laid is ground for the margins' sediment to lie on.
        for (cell in 0 until cellCount) if (depositGrain[cell] > 0.0) groundMetres[cell] += table.riseForGrain(depositGrain[cell])
        val heightAfterBasins = FloatArray(cellCount) {
            if (depositGrain[it] <= 0.0) ground[it] else ground[it] + (table.riseForGrain(depositGrain[it]) / metresPerField).toFloat()
        }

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
            isOcean, trench, shelfSource, shelfTakenByPool, owner, heightAfterBasins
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

    /** The grain it takes to raise every one of [cells] whose channel stands below [level] to it, meters on a cell, under water. */
    private fun grainToLevel(cells: IntArray, levels: ChannelLevels, level: Float): Double {
        var grain = 0.0
        for (cell in cells) grain += levels.grainFor(cell, level.toDouble(), 0.0)
        return grain
    }

    /** The channel of a closed basin's spillway, the basin of [cells], at the basin's spill [level]: its spill, less its own relief. */
    private fun spillChannel(cells: IntArray, level: FloatArray, basinOf: IntArray, parent: IntArray, levels: ChannelLevels): Float =
        (level[cells[0]] - levels.reliefField(spillwayOf(cells[0], basinOf, parent))).toFloat()

    /**
     * Lays a cratonic sea its catchment cannot fill, [owed] meters of grain on a cell less than its
     * [plain] holds, as Earth's underfilled epicontinental seas fill: from their shores, where the
     * rivers bring the grain in, their deltas and clinoforms building out over the sag while its
     * deep water far from the land starves (Hudson Bay, the Black Sea, the Gulf of Mexico). Returns
     * the grain laid.
     *
     * The plain is built out to a front a distance on the ground from the sag's land, walked
     * through the plain ([Plains.distanceFromLandKm]): within the front every cell stands at the
     * plain's surface, and beyond it each cell stands under a delta's foreset falling
     * [DELTA_FORESET_METRES_PER_KM] from its own surface for as far as it lies past the front, or on
     * its own floor where that is higher. Hung from each cell's own surface, the top rises with the
     * front at every cell and never jumps, so the grain laid rises with the front without a step
     * and the front is found by halving. The surface it hangs from rises at its rivers' grades
     * ([FlintsLaw]), a few hundredths of a meter a kilometer on a trunk to a meter and a half on one
     * cell's own catchment, against the foreset's 17.5, so a foreset hung from the front's own
     * surface would differ from this one by no more than the plain's rise along the foreset's run,
     * tens of meters where the foreset falls kilometers (docs/DESIGN_LEDGER.md, TH1-3e4). With the front as far
     * inside the land as the deepest fill takes to fall away down the foreset nothing is laid; with
     * the front at the farthest cell's distance the plain is full, which is what it holds; and the
     * front can stand inside the land, where a sag owed little against a deep shore builds no
     * topset at all and its foreset falls from below the plain at the shore.
     *
     * Two controlled approximations. The shore is a source along its whole length, where the grain
     * reaches it at the rivers' mouths and builds lobes there (docs/TODO.md); and nothing passes the
     * foreset's toe into the deep water as a bottomset or a turbidite.
     */
    private fun buildOutFromTheLand(
        basin: Int,
        plain: Plain,
        plains: Plains,
        owed: Double,
        levels: ChannelLevels,
        depositGrain: DoubleArray,
        metresPerField: Double
    ): Double {
        val fromLandKm = plains.distanceFromLandKm(plain)
        val foresetPerKm = DELTA_FORESET_METRES_PER_KM / metresPerField
        var nearKm = -plain.deepestFill(levels) / foresetPerKm
        var farKm = fromLandKm.maxOrNull() ?: 0.0
        fun grainTo(frontKm: Double) = plain.grainBuiltOutTo(frontKm, fromLandKm, foresetPerKm, levels, depositGrain)
        var frontKm = (nearKm + farKm) / 2
        var laid = grainTo(frontKm)
        var halvings = 1
        while (abs(laid - owed) > FRONT_RESIDUAL_SHARE * owed && halvings < MOST_FRONT_HALVINGS) {
            if (laid > owed) farKm = frontKm else nearKm = frontKm
            frontKm = (nearKm + farKm) / 2
            laid = grainTo(frontKm)
            halvings++
        }
        plain.layBuiltOutTo(frontKm, fromLandKm, foresetPerKm, levels, depositGrain)
        trace?.invoke("sag $basin built out: front $frontKm km of ${fromLandKm.maxOrNull()} km, laid $laid of $owed, residual ${abs(laid - owed) / owed} after $halvings halvings")
        return laid
    }

    /**
     * The plains' channel frame (docs/DESIGN_LEDGER.md, TH1-3e4d). A plain is graded on its
     * channels, so its surface is a channel level, and laid in that frame: a cell is filled until
     * its channel stands at the plain's level, its mean ground then over the channel by the relief
     * finer than a cell that the fill leaves uncovered ([UnresolvedRelief.buriedRelief]). At a
     * plain's thin edge the fill meets the hills' channels, as an alluvial plain onlaps its
     * valleys' floors and not their slopes, and the mean ground goes to the bedrock's; under a fill
     * that covers the crests the channel is the mean. Laid on the means instead with the relief
     * buried only on the rivers' routing surface, the buried interior was routed at the plain's
     * level and its thin rim the relief lower, and a plain's water ran out to its rim and round it.
     *
     * The relief is each land cell's [ChannelFrame.reliefAt], meters, none at sea; a cell with none
     * is laid on its mean as before, to the bit. The books are kept in grain as before: the grain
     * that puts a channel at a level is found by bisection between the grain whose rise alone would
     * reach it and the grain whose rise reaches it with the whole relief over it, the channel rising
     * with the grain between, in the grain table's own steps.
     */
    private class ChannelLevels(
        val ground: FloatArray,
        /** Each cell's relief over its channel on the bare bedrock, meters, row-major. */
        private val reliefMetres: FloatArray,
        private val metresPerField: Double,
        private val table: GrainRise
    ) {
        /** [cell]'s relief over its channel on the bare bedrock, in the height field's units. */
        fun reliefField(cell: Int): Double = reliefMetres[cell] / metresPerField

        /** [cell]'s channel holding [grain] meters of grain, in the height field's units. */
        fun channelAt(cell: Int, grain: Double): Double {
            val relief = reliefMetres[cell]
            if (grain <= 0.0) return ground[cell] - relief / metresPerField
            val standing = UnresolvedRelief.buriedRelief(relief, table.thicknessForGrain(grain).toFloat())
            return ground[cell] + (table.riseForGrain(grain) - standing) / metresPerField
        }

        /**
         * The grain [cell] holds with its channel at [top], no less than [laid], meters on a cell. A
         * cell with no relief reads its rise alone, as before; a cell the bare rise would bury past
         * its crests takes that; any other is bisected to the grain table's step.
         */
        fun grainFor(cell: Int, top: Double, laid: Double): Double {
            val relief = reliefMetres[cell]
            if (relief <= 0f) {
                if (ground[cell] >= top) return laid
                return maxOf(laid, table.grainForRise((top - ground[cell]) * metresPerField))
            }
            if (channelAt(cell, laid) >= top) return laid
            val bare = table.grainForRise(((top - ground[cell]) * metresPerField).coerceAtLeast(0.0))
            if (table.thicknessForGrain(bare) >= UnresolvedRelief.CRESTS_COVERED_PER_RELIEF * relief) return maxOf(laid, bare)
            var low = maxOf(laid, bare)
            var high = table.grainForRise((top - ground[cell]) * metresPerField + relief)
            repeat(CHANNEL_LEVEL_BISECTIONS) {
                val middle = (low + high) / 2
                if (channelAt(cell, middle) < top) low = middle else high = middle
            }
            channelSolved?.invoke(abs(channelAt(cell, high) - top) * metresPerField)
            return high
        }
    }

    /**
     * A basin's filled plain: the cells its sediment covers, ascending, and the level of its
     * channels over each, in the height field's units ([ChannelLevels]).
     */
    private class Plain(val cells: IntArray, val surface: FloatArray, val own: BooleanArray) {

        /**
         * The grain it takes to raise every cell whose channel stands below the surface less [drop]
         * to it, meters on a cell, under water: what the cell needs over the ground, less what
         * [depositGrain] already holds there from a basin laid before.
         */
        fun grainBelow(drop: Float, levels: ChannelLevels, depositGrain: DoubleArray, floor: Float = Float.NEGATIVE_INFINITY): Double {
            var grain = 0.0
            for ((index, cell) in cells.withIndex()) grain += grainAt(index, cell, drop, floor, levels, depositGrain)
            return grain
        }

        /** Lays the surface less [drop], the basin's own cells no lower than [floor], into [depositGrain]. */
        fun lay(drop: Float, levels: ChannelLevels, depositGrain: DoubleArray, floor: Float = Float.NEGATIVE_INFINITY) {
            for ((index, cell) in cells.withIndex()) depositGrain[cell] += grainAt(index, cell, drop, floor, levels, depositGrain)
        }

        private fun grainAt(index: Int, cell: Int, drop: Float, floor: Float, levels: ChannelLevels, depositGrain: DoubleArray): Double {
            val top = if (own[index]) maxOf(surface[index] - drop, floor) else surface[index] - drop
            return levels.grainFor(cell, top.toDouble(), depositGrain[cell]) - depositGrain[cell]
        }

        /**
         * The grain the plain takes built out to a front [frontKm] from its land: every cell within
         * the front at the surface, every cell beyond it under a foreset falling [foresetPerKm]
         * (height-field units a kilometer of ground) from its own surface for as far as it lies past
         * the front, [fromLandKm] each cell's distance, and none where that stands below its
         * channel; less what [depositGrain] already holds, as [grainBelow].
         */
        fun grainBuiltOutTo(frontKm: Double, fromLandKm: DoubleArray, foresetPerKm: Double, levels: ChannelLevels, depositGrain: DoubleArray): Double {
            var grain = 0.0
            for ((index, cell) in cells.withIndex()) grain += grainBuiltOutAt(index, cell, frontKm, fromLandKm, foresetPerKm, levels, depositGrain)
            return grain
        }

        /** Lays the plain built out to [frontKm] into [depositGrain]: see [grainBuiltOutTo]. */
        fun layBuiltOutTo(frontKm: Double, fromLandKm: DoubleArray, foresetPerKm: Double, levels: ChannelLevels, depositGrain: DoubleArray) {
            for ((index, cell) in cells.withIndex()) {
                depositGrain[cell] += grainBuiltOutAt(index, cell, frontKm, fromLandKm, foresetPerKm, levels, depositGrain)
            }
        }

        private fun grainBuiltOutAt(
            index: Int, cell: Int, frontKm: Double, fromLandKm: DoubleArray, foresetPerKm: Double, levels: ChannelLevels, depositGrain: DoubleArray
        ): Double {
            val top = surface[index] - foresetPerKm * maxOf(0.0, fromLandKm[index] - frontKm)
            return levels.grainFor(cell, top, depositGrain[cell]) - depositGrain[cell]
        }

        /** How far the surface stands above the bare bedrock's channel at its deepest, in the height field's units. */
        fun deepestFill(levels: ChannelLevels): Float {
            var deepest = 0f
            for ((index, cell) in cells.withIndex()) deepest = maxOf(deepest, (surface[index] - levels.channelAt(cell, 0.0)).toFloat())
            return deepest
        }
    }

    /**
     * The surfaces of the basins' filled plains, each the outcome of the rivers that fill it.
     *
     * **What it covers.** A basin is filled by the rivers that cross it, and they cross it where
     * its floor leads them, down the sag's flanks to its axis and along the axis to the outlet, as
     * Earth's filled plains carry their trunk rivers along the axis of the sag that subsides most
     * under them (the Ob across West Siberia, the Amazon along its lowland, the Ganges along its
     * foredeep, the Mississippi down its embayment). An aggrading plain backfills the mouths of the
     * valleys that drain into it as its surface rises past their floors, as an alluvial plain onlaps
     * its tributaries, so a plain runs on up a valley outside the basin for as long as its floor
     * stands below the surface and stops where the floor rises above it; a plain laid over its
     * basin's own cells alone dams every tributary whose floor its rising edge overtops, and leaves
     * a lake in each. The valleys a plain may backfill are the ground whose water reached the basin
     * down the fill's own flood before the basin filled ([parent]), land in no basin or in a basin
     * already laid, found once a plain by flooding up those paths from the basin's own cells and
     * stopping at the sea and at a basin not yet laid. A plain drawn before it, higher in the order
     * the basins are filled, is buried where the plain below rises over what it laid, and the plain
     * below laps against it elsewhere. The ground beyond a closed basin's spillway drains away from the
     * basin, so it is never a candidate, and no plain pours over its spillway to bury the country
     * downstream to the spill's height. A closed basin's outlet is its spillway and a cratonic sea's
     * the open sea beside it.
     *
     * **Its surface.** A plain is built by its channels and their overbank. Each channel grades its
     * bed along its own course at the slope its catchment along that course sets, the trunk
     * flattest ([FlintsLaw]); the ground beside a channel rises away from it at the overbank's grade
     * ([PlainApron]), and in a valley far from a trunk at the valley's own river's grade, the
     * nearest trunk's discounted ([ChannelBelt]); where two channels' aprons meet the ground stands
     * at the lower. So every cell is decided in one march over the plain on the sphere from its
     * outlet's cells at their own levels ([FastMarchingDistance.OverCells]): across its sides at the
     * steeper of the overbank's grade and its belt's, the eikonal equation with that as its speed
     * field, and along its channel from the channel's receiver as the receiver settled, at the
     * channel's own grade ([ChannelTree]), whichever stands lower. A channel gentler than the ground
     * beside it keeps its course, so the courses over the surface are the channels' and a bend in
     * one is not cut short by the apron unless the bend is a loop it repays to cut. Graded at one
     * gradient everywhere the plain was a cone whose every fall ran straight back to the outlet;
     * graded by every cell's own catchment its interfluves stood as steep as a single cell's
     * trickle grades, hill country; and graded as the least path from the outlet at its trunks'
     * grade, the least path cut across every bend of the floor's trunk the cone's rise off it did
     * not repay, and its rivers ran the chords (docs/DESIGN_LEDGER.md, TH1-3e4, TH1-3e4b, TH1-3e4c
     * and TH1-3e4d).
     *
     * The channels are a tree: in the first grading the floor's, the water's paths down the old
     * floor before the basin filled ([FloorCatchments]); in the second, the courses the first surface
     * draws, with what drains onto them from off the plain, and the floor's where the first surface
     * did not reach. A channel steeper than the apron, one draining less than about 22,000 km², grades
     * at the apron of its receiver: a tributary on the trunk's floodplain. The surface is the graded
     * top of the compacted column, and the books hold that column's solids ([GrainRise]).
     *
     * The grade is set twice. First by the floor's catchments ([FloorCatchments]), the water's paths
     * down the old floor to its deep axis before the basin filled, each cell's belt read over the
     * whole floor so a trunk entering from off the plain grades the plain beside its entry; then by
     * the catchments of the courses that first surface draws, the routing the river stage uses over
     * the plain alone with what drains onto it from off the plain, the belt read over the plain, and
     * the plain graded again. A catchment is ground and not discharge: the plain is laid before any
     * climate exists.
     *
     * **Cover and surface together.** Each grading decides the plain's cover and its surface in one
     * march from the outlet over the candidates ([FastMarchingDistance.OverCells.grow]): as each
     * candidate settles, at the least surface any path through the plain gives it, it joins if its
     * channel ([ChannelLevels]) stands below that surface and is a wall the plain stops against if
     * not, and the basin's own cells always join. So every cell is judged against the very surface it
     * gets. A valley cell joins on its ancestry, its water reaching the basin, and not on whether the
     * cell its water runs to joined, since that cell may not have settled when it does; a valley cell
     * can so join beside a wall, and the cells that do are counted (docs/DESIGN_LEDGER.md, TH1-3e4c).
     * A candidate joined to the plain only at a corner, which the march cannot cross, takes its
     * surface from the lowest of its neighbors on the plain with one plus its own side cost over the
     * ground between them, and its piece is grown on by the same rule, so every cell has a way down.
     *
     * The marches are the processor's: each settles one cell at a time in the order of its arrival,
     * serial by construction, the belts' over the floor once a laying and over each plain once, and
     * the plain's own once a grading over the cells it reaches. So is the floor's flood, a priority
     * flood once a laying over the whole grid (docs/TODO.md).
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
        private val laidBasin: BooleanArray,
        /** The rivers' catchments over the floor, which set each cell's grade in a plain's first grading. */
        private val floor: FloorCatchments,
        /** The channel frame the plains are graded and laid in. */
        private val levels: ChannelLevels
    ) {
        private val frame = GroundFrame.of(config)
        private val cellsAcross = config.width
        private val cellsDown = config.height
        private val seed = config.seed

        /** The steps the river stage's routing reads ([FlowRouting.flowDirections]), so a plain's courses are the rivers'. */
        private val routingSteps = GroundSteps(config.cellHeightInCellWidths)

        /** A diagonal step's ground from each row to the row south of it, km: the great circle between two neighbors' centers. */
        private val diagonalSouthKm = DoubleArray(cellsDown - 1) { row -> frame.distanceKm(row * cellsAcross, (row + 1) * cellsAcross + 1) }

        private val march = FastMarchingDistance.OverCells(frame)

        /** The catchment each cell is graded by, the largest discounted catchment that reaches it ([ChannelBelt]). */
        private val belt = ChannelBelt(march)

        /** The cells the floor's flood reaches and catchments are kept on: every cell but the open sea's. */
        private val onTheFloor = BooleanArray(ground.size) { !floor.openSea[it] }

        /**
         * Each cell's belt catchment over the floor, km²: the floor's catchments' belt read over every
         * cell the floor's flood reaches, one cell's own ground on the open sea, which no plain covers.
         * Worked out when the first plain asks, so a laying with no basin pays nothing for it.
         */
        private val floorBeltKm2: DoubleArray by lazy {
            var count = 0
            for (cell in ground.indices) if (onTheFloor[cell]) count++
            val floorCells = IntArray(count)
            count = 0
            for (cell in ground.indices) if (onTheFloor[cell]) floorCells[count++] = cell
            val ownKm2 = DoubleArray(count) { floor.catchmentKm2[floorCells[it]] }
            val beltKm2 = DoubleArray(count)
            belt.catchmentsKm2(floorCells, count, ownKm2, beltKm2)
            val field = DoubleArray(ground.size) { oneCellKm2(it) }
            for (index in 0 until count) field[floorCells[index]] = beltKm2[index]
            field
        }

        /** Each cell's grade in a plain's first grading, in the height field's units a kilometer of ground: its floor belt's, through [FlintsLaw]. */
        private val floorGrade: DoubleArray by lazy { DoubleArray(ground.size) { cell -> gradeOf(floorBeltKm2[cell]) } }

        /** The overbank's grade across the ground beside the channels, in the height field's units a kilometer ([PlainApron]). */
        private val overbankGrade = PlainApron.OVERBANK_GRADE_METRES_PER_KM / metresPerField

        /**
         * Each cell's cost across its sides in a plain's first grading: the steeper of the overbank's
         * grade and its floor belt's. The overbank's beside a channel, where the apron rises off it;
         * the belt's in a valley far enough from a trunk that the valley's own river grades steeper.
         */
        private val floorSideCost: DoubleArray by lazy { DoubleArray(ground.size) { cell -> maxOf(overbankGrade, floorGrade[cell]) } }

        /**
         * Each cell's grade as the plain being drawn reads it, in the height field's units a kilometer
         * of ground, and the belt catchment it was set by, km²: the floor's, but over the plain's own
         * cells in its second grading those its own courses set ([gradeByTheCourses]), put back when
         * the plain is drawn.
         */
        private val cellGrade: DoubleArray by lazy { floorGrade.copyOf() }
        private val cellBeltKm2: DoubleArray by lazy { floorBeltKm2.copyOf() }

        /** Each cell's cost across its sides as the plain being drawn reads it: [floorSideCost], over its own cells in its second grading from [cellGrade]. */
        private val cellSideCost: DoubleArray by lazy { floorSideCost.copyOf() }

        /** The plain's channels, the tree the grading offers their levels along ([ChannelTree]): the floor's, then the plain's own courses'. */
        private val channels = ChannelTree(frame)

        /** How each cell of the plain being drawn took its surface, the cell that set it, and its channel's grade where its channel did ([DrawnPlain.arrivedBy]). */
        private val arrivedAt = ByteArray(ground.size)
        private val offeredAt = IntArray(ground.size) { -1 }
        private val channelGradeAt = DoubleArray(ground.size)

        /** The surface the plain's courses are routed over, one entry per cell: the plain's own, and [OFF_THE_PLAIN] everywhere else. */
        private val routingSurface = DoubleArray(ground.size) { OFF_THE_PLAIN }

        /** Which plain last took each cell, -1 where none has. */
        private val takenBy = IntArray(ground.size) { -1 }

        /** Each cell's surface as the plain being drawn last settled it, in the height field's units. */
        private val surfaceAt = DoubleArray(ground.size)

        /** Where the plain being drawn stands in its grading: what each cell's march decided. */
        private val decision = ByteArray(ground.size)

        /** Whether each cell of the plain being drawn took its surface across a corner. */
        private val acrossACorner = BooleanArray(ground.size)

        /** Scratch for one plain: each cell's place in its list, a mark per cell, and its candidates. */
        private val indexOf = IntArray(ground.size) { -1 }
        private val marked = BooleanArray(ground.size)
        private val isCandidate = BooleanArray(ground.size)

        /**
         * The cells whose water ran to each cell before the fill, down [parent]: those of cell `c`
         * are [upstreamCells] from `upstreamStart[c]` to `upstreamStart[c + 1]`. Built once a laying,
         * so a plain's candidates are found by a flood up it and never by walking each cell's way down.
         */
        private val upstreamStart: IntArray by lazy {
            val start = IntArray(ground.size + 1)
            for (cell in ground.indices) if (parent[cell] >= 0) start[parent[cell] + 1]++
            for (cell in ground.indices) start[cell + 1] += start[cell]
            start
        }
        private val upstreamCells: IntArray by lazy {
            val cells = IntArray(upstreamStart[ground.size])
            val placed = IntArray(ground.size)
            for (cell in ground.indices) {
                val down = parent[cell]
                if (down >= 0) cells[upstreamStart[down] + placed[down]++] = cell
            }
            cells
        }

        /** The marches of one grading of a plain: its main body's, and its pieces' joined at corners. */
        private class Marches(val body: Int, val pieces: Int)

        /**
         * The plain over [basin], whose own cells are [cells]: its cover and its surface decided from
         * its outlet, twice. First at the grades the floor's catchments set, the water's paths before
         * the basin filled; then at the grades set by the catchments of the courses that first surface
         * draws, the plain's own rivers. Two gradings and no more: the second's courses are the rivers
         * that built the surface, and the share of cells whose course the second moved is reported
         * (docs/DESIGN_LEDGER.md, TH1-3e4c), not driven to nothing.
         */
        fun of(basin: Int, cells: IntArray): Plain {
            val sources = sourcesOf(basin, cells)
            val candidates = candidatesOf(basin, cells)
            try {
                // The first grading's channels are the floor's: the water's paths before the basin filled.
                channels.set(candidates.cells, candidates.count, { floor.receiver[it] }, { floor.catchmentKm2[it] }, metresPerField)
                val firstMarches = settle(basin, candidates, sources)
                val firstCells = plainCells(candidates)
                val firstWithout = withoutATreeOffer(firstCells)
                val firstCourses = coursesOver(firstCells, wallsOf(candidates))
                // Kept for the guards only: the second grading writes over the first's arrivals.
                val firstArrivals = if (plainDrawn != null) ByteArray(firstCells.size) { arrivedAt[firstCells[it]] } else null
                gradeByTheCourses(firstCells, firstCourses)
                // The second's are the plain's own courses over the first surface, and the floor's
                // where the first surface did not reach.
                channels.set(candidates.cells, candidates.count, { cell ->
                    val at = firstCourses.cells.binarySearch(cell)
                    if (at >= 0) firstCourses.receiver[at] else floor.receiver[cell]
                }, { cell ->
                    val at = firstCourses.cells.binarySearch(cell)
                    if (at >= 0) firstCourses.catchmentKm2[at] else floor.catchmentKm2[cell]
                }, metresPerField)
                val secondMarches = settle(basin, candidates, sources)
                val plainCells = plainCells(candidates)
                val secondWithout = withoutATreeOffer(plainCells)

                val plain = Plain(plainCells, laidSurface(plainCells, sources), BooleanArray(plainCells.size) { basinOf[plainCells[it]] == basin })
                plainDrawn?.let { observe ->
                    for (cell in sources) marked[cell] = true
                    val isSource = BooleanArray(plainCells.size) { marked[plainCells[it]] }
                    for (cell in sources) marked[cell] = false
                    val secondCourses = coursesOver(plainCells, wallsOf(candidates), plain.surface)
                    observe(
                        DrawnPlain(
                            basin, basin >= firstCratonicSea, plainCells, plain.surface, plain.own, isSource,
                            BooleanArray(plainCells.size) { acrossACorner[plainCells[it]] },
                            intArrayOf(firstMarches.body, secondMarches.body), intArrayOf(firstMarches.pieces, secondMarches.pieces),
                            FloatArray(plainCells.size) { (cellSideCost[plainCells[it]] * metresPerField).toFloat() },
                            IntArray(plainCells.size) { floor.receiver[plainCells[it]] },
                            FloatArray(plainCells.size) { floor.catchmentKm2[plainCells[it]].toFloat() },
                            BooleanArray(plainCells.size) { floor.tiedAtIndex[plainCells[it]] },
                            IntArray(plainCells.size) { parent[plainCells[it]] },
                            plainCells.count { takenBy[it] >= 0 && takenBy[it] != basin },
                            ByteArray(plainCells.size) { arrivedAt[plainCells[it]] },
                            ByteArray(plainCells.size) {
                                val at = firstCells.binarySearch(plainCells[it])
                                if (at >= 0 && firstArrivals != null) firstArrivals[at] else DrawnPlain.NOT_IN_THE_FIRST
                            },
                            IntArray(plainCells.size) { offeredAt[plainCells[it]] },
                            FloatArray(plainCells.size) {
                                if (arrivedAt[plainCells[it]] == DrawnPlain.TREE) (channelGradeAt[plainCells[it]] * metresPerField).toFloat() else Float.NaN
                            },
                            intArrayOf(firstWithout, secondWithout),
                            listOf(firstCourses.observed(), secondCourses.observed())
                        )
                    )
                }
                for (cell in plainCells) takenBy[cell] = basin
                for (cell in firstCells) {
                    cellGrade[cell] = floorGrade[cell]
                    cellBeltKm2[cell] = floorBeltKm2[cell]
                    cellSideCost[cell] = floorSideCost[cell]
                }
                return plain
            } finally {
                channels.clear()
                for (index in 0 until candidates.count) {
                    val cell = candidates.cells[index]
                    isCandidate[cell] = false
                    decision[cell] = UNDECIDED
                    acrossACorner[cell] = false
                    arrivedAt[cell] = DrawnPlain.SOURCE
                    offeredAt[cell] = -1
                }
            }
        }

        /**
         * The surface over [plainCells] in the height field's float: the grading's, rounded, and a
         * last place above its lowest neighbor where the rounding left a cell other than a [sources]'
         * with no neighbor lower. The march leaves every such cell a neighbor strictly lower, but
         * along a polar row a step is tens of meters of ground and the rise over it a millimeter or
         * less, under the float's last place at a plain's height (a part in 2^24 of the field's
         * 16,000 m), and rounded as it stands the cell would lose its way down.
         */
        private fun laidSurface(plainCells: IntArray, sources: IntArray): FloatArray {
            for ((index, cell) in plainCells.withIndex()) indexOf[cell] = index
            for (cell in sources) marked[cell] = true
            val laid = FloatArray(plainCells.size)
            val done = BooleanArray(plainCells.size)
            // Lowest first, so every neighbor that can stand lower is laid before the cell.
            val order = plainCells.indices.sortedWith(compareBy<Int>({ surfaceAt[plainCells[it]] }, { plainCells[it] }))
            for (index in order) {
                val cell = plainCells[index]
                var level = surfaceAt[cell].toFloat()
                if (!marked[cell]) {
                    var lowest = Float.POSITIVE_INFINITY
                    val column = cell % cellsAcross
                    val row = cell / cellsAcross
                    for (rowStep in -1..1) for (columnStep in -1..1) {
                        if (rowStep == 0 && columnStep == 0) continue
                        val near = frame.cellAt(column, row, columnStep, rowStep)
                        val at = if (near >= 0) indexOf[near] else -1
                        if (at >= 0 && done[at]) lowest = minOf(lowest, laid[at])
                    }
                    if (lowest < Float.POSITIVE_INFINITY && lowest >= level) level = lowest.nextUp()
                }
                laid[index] = level
                done[index] = true
            }
            for (cell in sources) marked[cell] = false
            for (cell in plainCells) indexOf[cell] = -1
            return laid
        }

        /** How many of [plainCells] have no receiver on the plain on the grading's tree, so took no offer along it. */
        private fun withoutATreeOffer(plainCells: IntArray): Int = plainCells.count { cell ->
            val receiver = channels.receiverOf(cell)
            receiver < 0 || decision[receiver] != ADMITTED
        }

        /** A closed basin's exit, a step above its spillway; or every cell of a sag beside the open sea. */
        private fun sourcesOf(basin: Int, cells: IntArray): IntArray {
            if (basin < firstCratonicSea) {
                // The last of the basin's cells on its water's way out, a step above its spillway.
                var exit = cells[0]
                while (parent[exit] >= 0 && basinOf[parent[exit]] == basin) exit = parent[exit]
                return intArrayOf(exit)
            }
            return cells.filter { besideTheOpenSea(it) }.toIntArray()
        }

        /** A plain's candidates, the first [count] of [cells]: see [candidatesOf]. */
        private class Candidates(val cells: IntArray, val count: Int)

        /**
         * [basin]'s candidates, marked in [isCandidate]: its own cells, then every cell whose water
         * reached them down [parent] that is land and in no basin or in one laid, found by flooding
         * up [upstreamCells] and stopping at the sea and at a basin not yet laid, each cell after the
         * one its water ran to. A cell another basin's plain has taken is a candidate like any other:
         * the plain buries it only where its surface stands over what that plain laid there
         * ([channelStandingAt]), and laps against it elsewhere (docs/DESIGN_LEDGER.md, TH1-3e4d).
         */
        private fun candidatesOf(basin: Int, own: IntArray): Candidates {
            var found = IntArray(maxOf(own.size * 2, cellsAcross))
            var count = 0
            fun add(cell: Int) {
                if (count == found.size) found = found.copyOf(count * 2)
                found[count++] = cell
                isCandidate[cell] = true
            }
            for (cell in own) add(cell)
            var next = 0
            while (next < count) {
                val cell = found[next++]
                for (at in upstreamStart[cell] until upstreamStart[cell + 1]) {
                    val up = upstreamCells[at]
                    if (isCandidate[up] || isOcean[up]) continue
                    val upBasin = basinOf[up]
                    if (upBasin >= 0 && upBasin != basin && !laidBasin[upBasin]) continue
                    add(up)
                }
            }
            return Candidates(found, count)
        }


        /**
         * One grading of [basin]'s plain: its cover and surface decided from [sources] in one march
         * over [candidates], each cell's sides at its [cellSideCost] and each channel offered its
         * level along [channels], and then across each corner the march could not cross, from the
         * lowest neighbor on the plain, each piece grown on by the same rule, until no candidate
         * beside the plain at a corner is left. Every cell a march settles has its [decision] and its
         * [surfaceAt], and every cell it admits how its surface came to it.
         */
        private fun settle(basin: Int, candidates: Candidates, sources: IntArray): Marches {
            for (index in 0 until candidates.count) {
                decision[candidates.cells[index]] = UNDECIDED
                acrossACorner[candidates.cells[index]] = false
            }
            val sourceSurfaces = DoubleArray(sources.size) { sourceSurface(basin, sources[it]) }
            // Arrivals count up from the lowest source, so the march's doubles keep their digits.
            val base = sourceSurfaces.minOrNull() ?: 0.0
            var admitted = IntArray(cellsAcross)
            var admittedCount = 0
            val admission = FastMarchingDistance.OverCells.Admission { cell, arrival ->
                val joins = basinOf[cell] == basin || channelStandingAt(cell) < base + arrival
                decision[cell] = if (joins) ADMITTED else WALL
                surfaceAt[cell] = base + arrival
                if (joins) {
                    if (admittedCount == admitted.size) admitted = admitted.copyOf(admittedCount * 2)
                    admitted[admittedCount++] = cell
                    arrivedAt[cell] = when (march.arrivedBy(cell)) {
                        FastMarchingDistance.OverCells.ArrivedBy.SOURCE -> if (acrossACorner[cell]) DrawnPlain.CORNER else DrawnPlain.SOURCE
                        FastMarchingDistance.OverCells.ArrivedBy.SIDE -> DrawnPlain.SIDE
                        FastMarchingDistance.OverCells.ArrivedBy.TREE -> DrawnPlain.TREE
                    }
                    offeredAt[cell] = march.offeredBy(cell)
                    channelGradeAt[cell] = channels.gradeOf(cell)
                }
                joins
            }
            val undecided = FastMarchingDistance.OverCells.Candidate { cell -> isCandidate[cell] && decision[cell] == UNDECIDED }
            march.grow(sources, sources.size, DoubleArray(sources.size) { sourceSurfaces[it] - base }, cellSideCost, undecided, STEP_COST, channels, admission)
            // The candidates the march left, beside the plain only at corners: each takes its
            // surface across the corner from the plain, and the rest of its piece is grown from it.
            var pieces = 0
            var frontierStart = 0
            while (true) {
                val frontierEnd = admittedCount
                val seeds = ArrayList<Int>()
                for (at in frontierStart until frontierEnd) {
                    val cell = admitted[at]
                    val column = cell % cellsAcross
                    val row = cell / cellsAcross
                    for (rowStep in -1..1 step 2) for (columnStep in -1..1 step 2) {
                        val corner = frame.cellAt(column, row, columnStep, rowStep)
                        if (corner < 0 || !isCandidate[corner] || decision[corner] != UNDECIDED || marked[corner]) continue
                        marked[corner] = true
                        seeds.add(corner)
                    }
                }
                for (cell in seeds) marked[cell] = false
                if (seeds.isEmpty()) break
                val seedCells = seeds.toIntArray()
                val headStart = DoubleArray(seedCells.size) { lowestAcrossACorner(seedCells[it]) - base }
                for (cell in seedCells) acrossACorner[cell] = true
                frontierStart = frontierEnd
                march.grow(seedCells, seedCells.size, headStart, cellSideCost, undecided, STEP_COST, channels, admission)
                pieces++
                for (cell in seedCells) if (decision[cell] != ADMITTED) acrossACorner[cell] = false
            }
            return Marches(1, pieces)
        }

        /** The least surface [cell] takes from a neighbor on the plain across their corner or side: its surface and [cell]'s side cost over the ground between. */
        private fun lowestAcrossACorner(cell: Int): Double {
            val column = cell % cellsAcross
            val row = cell / cellsAcross
            var lowest = Double.POSITIVE_INFINITY
            for (rowStep in -1..1) for (columnStep in -1..1) {
                if (rowStep == 0 && columnStep == 0) continue
                val neighbour = frame.cellAt(column, row, columnStep, rowStep)
                if (neighbour >= 0 && decision[neighbour] == ADMITTED) lowest = minOf(lowest, surfaceAt[neighbour] + riseOnto(neighbour, cell))
            }
            return lowest
        }

        /** The plain's cells as the grading last settled them, ascending. */
        private fun plainCells(candidates: Candidates): IntArray {
            var count = 0
            for (index in 0 until candidates.count) if (decision[candidates.cells[index]] == ADMITTED) count++
            val cells = IntArray(count)
            count = 0
            for (index in 0 until candidates.count) if (decision[candidates.cells[index]] == ADMITTED) cells[count++] = candidates.cells[index]
            cells.sort()
            return cells
        }

        /** The walls the grading last settled, ascending. */
        private fun wallsOf(candidates: Candidates): IntArray {
            val walls = ArrayList<Int>()
            for (index in 0 until candidates.count) if (decision[candidates.cells[index]] == WALL) walls.add(candidates.cells[index])
            return walls.toIntArray().also { it.sort() }
        }

        /**
         * The courses over the plain as it stands on [plainCells], ascending: each cell's receiver by
         * the river stage's routing over the plain's surface alone, and the catchment along them,
         * each cell's own ground with what drains onto it from off the plain along the floor's
         * receivers. The surface has a lower neighbor at every cell but a source, so the routing
         * finds no flat and lays no potential over one. With the grading's [walls], for the record.
         * The surface is [laid], one entry per cell of [plainCells], where it is given: the plain as
         * laid in the field's float, for the guards, which read the courses the rivers run. Else it
         * is the march's own, in double, which is what the next grading's grades are set by.
         */
        private fun coursesOver(plainCells: IntArray, walls: IntArray, laid: FloatArray? = null): Courses {
            val count = plainCells.size
            for ((index, cell) in plainCells.withIndex()) {
                routingSurface[cell] = laid?.get(index)?.toDouble() ?: surfaceAt[cell]
                indexOf[cell] = index
            }
            val receiver = IntArray(count) { index ->
                val cell = plainCells[index]
                FlowRouting.facetReceiver(cellsAcross, cellsDown, routingSurface, cell % cellsAcross, cell / cellsAcross, routingSteps, seed)
            }
            val inflowKm2 = DoubleArray(count)
            val catchmentKm2 = DoubleArray(count)
            for ((index, cell) in plainCells.withIndex()) {
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                    if (decision[next] != ADMITTED && floor.receiver[next] == cell) inflowKm2[index] += floor.catchmentKm2[next]
                }
                catchmentKm2[index] = oneCellKm2(cell) + inflowKm2[index]
            }
            // Highest first: every receiver stands lower than the cells draining to it.
            val highestFirst = (0 until count).sortedByDescending { routingSurface[plainCells[it]] }
            for (index in highestFirst) {
                val down = receiver[index]
                if (down >= 0) catchmentKm2[indexOf[down]] += catchmentKm2[index]
            }
            for (cell in plainCells) {
                routingSurface[cell] = OFF_THE_PLAIN
                indexOf[cell] = -1
            }
            return Courses(
                plainCells, receiver, catchmentKm2, inflowKm2,
                FloatArray(count) { (cellSideCost[plainCells[it]] * metresPerField).toFloat() },
                FloatArray(count) { cellBeltKm2[plainCells[it]].toFloat() },
                walls, FloatArray(walls.size) { surfaceAt[walls[it]].toFloat() }, FloatArray(walls.size) { channelStandingAt(walls[it]).toFloat() }
            )
        }

        /** [coursesOver]'s answer, in [PlainPass]'s terms with its catchments kept in double for the grading that reads them. */
        private class Courses(
            val cells: IntArray,
            val receiver: IntArray,
            val catchmentKm2: DoubleArray,
            val inflowKm2: DoubleArray,
            val gradeMetresPerKm: FloatArray,
            val beltCatchmentKm2: FloatArray,
            val walls: IntArray,
            val wallSurface: FloatArray,
            val wallStanding: FloatArray
        ) {
            fun observed() = PlainPass(
                cells, receiver,
                FloatArray(cells.size) { catchmentKm2[it].toFloat() },
                FloatArray(cells.size) { inflowKm2[it].toFloat() },
                gradeMetresPerKm, beltCatchmentKm2, walls, wallSurface, wallStanding
            )
        }

        /**
         * Sets the grade over [plainCells] from the catchments of [courses], the plain's own rivers
         * over its first surface, read through the belt over the plain's cells; the cells off the
         * plain keep the floor's.
         */
        private fun gradeByTheCourses(plainCells: IntArray, courses: Courses) {
            val beltKm2 = DoubleArray(plainCells.size)
            belt.catchmentsKm2(plainCells, plainCells.size, courses.catchmentKm2, beltKm2)
            for ((index, cell) in plainCells.withIndex()) {
                cellBeltKm2[cell] = beltKm2[index]
                cellGrade[cell] = gradeOf(beltKm2[index])
                cellSideCost[cell] = maxOf(overbankGrade, cellGrade[cell])
            }
        }

        /** The grade a river draining [catchmentKm2] builds at, in the height field's units a kilometer of ground. */
        private fun gradeOf(catchmentKm2: Double): Double = FlintsLaw.gradeMetresPerKm(catchmentKm2) / metresPerField

        /** One cell's ground, km². */
        private fun oneCellKm2(cell: Int): Double = frame.eastWestStepKm[cell / cellsAcross] * frame.cellHeightKm

        /** Whether [cell] is beside the open sea, among its eight neighbors as the fill's flood reads them. */
        private fun besideTheOpenSea(cell: Int): Boolean {
            var beside = false
            FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                if (isOcean[next] && basinOf[next] < firstCratonicSea) beside = true
            }
            return beside
        }

        /**
         * The surface a source of [basin]'s plain is graded from, at the grade it reads now: a closed
         * basin's exit a step above its spillway's level, a sag's cell beside the open sea a step
         * above the sea's own surface, the lowest such step.
         */
        private fun sourceSurface(basin: Int, cell: Int): Double {
            if (basin < firstCratonicSea) {
                // The exit's channel: the spill less its own relief, as a cell of a plain stands.
                val spillway = parent[cell]
                return level[cell] - levels.reliefField(cell) + if (spillway >= 0) beltRiseOnto(spillway, cell) else 0.0
            }
            var lowest = Double.POSITIVE_INFINITY
            FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                if (isOcean[next] && basinOf[next] < firstCratonicSea) lowest = minOf(lowest, level[next] + beltRiseOnto(next, cell))
            }
            return lowest
        }

        /**
         * Each of [plain]'s cells' distance on the ground from its land, km, through the plain: from
         * its cells on land, the valleys it backfills, and its own cells of sea beside land, where a
         * sag's grain comes in. A cell no path through the plain's sides reaches is put at the
         * largest distance any reached cell has, so it is filled last.
         */
        fun distanceFromLandKm(plain: Plain): DoubleArray {
            val count = plain.cells.size
            val headStart = DoubleArray(count) { index ->
                val cell = plain.cells[index]
                if (!isOcean[cell] || (plain.own[index] && touchesLand(cell))) 0.0 else Double.POSITIVE_INFINITY
            }
            val distanceKm = DoubleArray(count)
            march.run(plain.cells, count, headStart, 1.0, distanceKm)
            var farthest = 0.0
            for (distance in distanceKm) if (distance < Double.POSITIVE_INFINITY) farthest = maxOf(farthest, distance)
            for (index in 0 until count) if (distanceKm[index] == Double.POSITIVE_INFINITY) distanceKm[index] = farthest
            return distanceKm
        }

        private fun touchesLand(cell: Int): Boolean {
            val column = cell % cellsAcross
            val row = cell / cellsAcross
            for (rowStep in -1..1) for (columnStep in -1..1) {
                if (rowStep == 0 && columnStep == 0) continue
                val neighbour = frame.cellAt(column, row, columnStep, rowStep)
                if (neighbour >= 0 && !isOcean[neighbour]) return true
            }
            return false
        }

        /** The cell's channel with what the basins laid before have put on it, in the height field's units ([ChannelLevels]). */
        private fun channelStandingAt(cell: Int): Double = levels.channelAt(cell, depositGrain[cell])

        /** The plain's rise over the ground from [from] onto its neighbor [to], at [to]'s side cost, in the height field's units. */
        private fun riseOnto(from: Int, to: Int): Double = cellSideCost[to] * stepKm(from, to)

        /** A source's rise over the ground from its outlet [from] onto it, [to], at [to]'s belt grade, as the plains' sources have risen since TH1-3e4c. */
        private fun beltRiseOnto(from: Int, to: Int): Double = cellGrade[to] * stepKm(from, to)

        /**
         * The ground between [from] and [to], neighbors among each other's eight on the sphere, km:
         * a row's own step east or west, the step along a meridian, the great circle between
         * diagonal neighbors, and the great circle for a step across a pole.
         */
        private fun stepKm(from: Int, to: Int): Double {
            val rowFrom = from / cellsAcross
            val rowTo = to / cellsAcross
            val columnGap = frame.columnGap(from % cellsAcross, to % cellsAcross)
            return when {
                rowFrom == rowTo && columnGap == 1 -> frame.eastWestStepKm[rowFrom]
                columnGap == 0 && abs(rowFrom - rowTo) == 1 -> frame.cellHeightKm
                columnGap == 1 && abs(rowFrom - rowTo) == 1 -> diagonalSouthKm[minOf(rowFrom, rowTo)]
                else -> frame.distanceKm(from, to)
            }
        }

        private companion object {
            /** What a plain's grading has decided about a cell: not yet reached, joined, or a wall the plain stops against. */
            const val UNDECIDED: Byte = 0
            const val ADMITTED: Byte = 1
            const val WALL: Byte = 2

            /**
             * How a step of the plain's march costs: at the lesser of the grades of the two cells it
             * joins. At the grade of the cell it reaches, a trunk on a diagonal of the grid passes
             * through cells one step off its axis, a third steeper, and on the standard four, the
             * site's world and seed 1066 the trunks within 15 degrees of a diagonal graded a fifth
             * steeper on the median than those along a row or a meridian, at the lesser 8% steeper
             * (docs/DESIGN_LEDGER.md, TH1-3e4c).
             */
            val STEP_COST = FastMarchingDistance.OverCells.StepCost.LESSER_OF_THE_TWO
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
     * The bisections that put a cell's channel at a plain's level ([ChannelLevels.grainFor]): 24,
     * which halve a bracket of the grain for a cell's whole relief to 6e-8 of it, under a millimeter
     * for any relief under 16 km and far inside the grain table's own decimeter step.
     */
    private const val CHANNEL_LEVEL_BISECTIONS = 24

    /**
     * What the routing surface reads everywhere off the plain being routed, in the height field's
     * units: higher than any ground, so no course over a plain leaves it but at a source.
     */
    private const val OFF_THE_PLAIN = 1e9

    /**
     * How steeply a delta's front falls into a sag its rivers cannot fill, meters a kilometer of
     * ground ([buildOutFromTheLand]): a degree, 17.5 m/km. Earth's delta fronts stand at a fraction
     * of a degree to a few: Patruno, Hampson and Jackson's compilation of modern and ancient
     * deltaic clinoforms (*Quantitative characterisation of deltaic and subaqueous clinoforms*,
     * Earth-Science Reviews 142, 2015) puts the foresets of sand-prone deltas building at the
     * shoreline at 0.1 to 2.7 degrees and those of mud-prone deltas at 0.03 to 1.5, while the
     * subaqueous sand fronts of steep, narrow shelves reach 23. A degree is a round figure inside
     * both shoreline ranges, not a fit, and gentler than a margin's continental slope
     * ([com.cartogenesis.worldgen.model.SeaConfig.continentalSlopeDegrees]). What it decides is how
     * far past its front a sag's fill tapers, a deep floor's depth over the slope.
     */
    internal val DELTA_FORESET_METRES_PER_KM = tan(DELTA_FORESET_DEGREES * PI / DEGREES_PER_HALF_TURN) * METRES_PER_KILOMETRE
    private const val DELTA_FORESET_DEGREES = 1.0

    /**
     * How near a sag's front must come to laying what the sag is owed, as a share of it: a
     * thousandth of the part in a million the books close to (`SedimentBooksTest`), so the residuals
     * of every sag on a world together stay far inside it.
     */
    private const val FRONT_RESIDUAL_SHARE = 1e-9

    /** The most halvings of a sag's front: a double's mantissa and more, past which a halving moves nothing. */
    private const val MOST_FRONT_HALVINGS = 64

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

    /** How near a solve must put a channel to its level, meters: the grain table's own step ([TABLE_STEP_METRES]). */
    internal const val CHANNEL_SOLVE_RESIDUAL_METRES = TABLE_STEP_METRES
    private const val TABLE_THICKNESS_METRES = 15_000.0
}
