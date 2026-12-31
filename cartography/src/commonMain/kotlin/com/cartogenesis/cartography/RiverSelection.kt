package com.cartogenesis.cartography

import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.River
import com.cartogenesis.worldgen.pipeline.SeaChannels
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Which of the traced courses a sheet at a given scale actually draws.
 *
 * The generator traces every channel the ground can cut and hands on every course over a hundred
 * kilometres (R1). That is a statement about the world and not about the map: a map draws as much
 * river as its scale has room for, and how much that is is an Earth figure rather than a share of
 * whatever the generator produced. The rule at a sheet whose representative fraction is `1:d`:
 *
 * 1. A budget of [drawnRiverKmPerSquareKm] kilometres of drawn river per square kilometre of this
 *    world's land, which is Natural Earth's measured figure carried by Töpfer's law, times
 *    [inkScaleAt] for the mark the reader has the density scale set to - and never less than the
 *    largest river and the trunks below it, so that river is on every map at every mark. The floor
 *    holds at Earth's mark too: a map without its largest river is worse than one a chain over
 *    Earth's figure, so where that chain is longer than Earth's budget the default is not the
 *    selection Earth's figure alone would make. Where it binds on the audited worlds is printed by
 *    `RiverSelectionAuditTest` and recorded in the ledger row X1c.
 * 2. At the top mark of the density scale only, where the budget is removed, a limit of another
 *    kind: no course below the peak discharge of the [MapSheet.featuresKept]'th largest is drawn
 *    on its own account. That is Töpfer's law on the traced count, as F14 read it, but cutting on
 *    outgoing widths where F14 counted the last vertex too (RR); the trunks below the courses it
 *    keeps are drawn with them. It is not applied below the top, because in a pane smaller than
 *    the whole sheet it would refuse the short courses the second pass fills the last of
 *    Earth's budget with, and Earth's mark would no longer be the selection its guards measure.
 * 3. Courses ranked by discharge, largest first, on the peak width ratio.
 * 4. A first pass taking at most one *candidate* per square of the [crowdingPitchKilometres]
 *    lattice, so a dissected coastal front does not spend the budget on its own gullies before the
 *    rest of the map is served; then a second pass, with no lattice, spending whatever is left.
 * 5. Downstream closure: taking a course takes every trunk below it not already taken, charged to
 *    the budget, and a course is taken only if its whole chain fits.
 *
 * Closure is explicit because nothing else gives it. Ranking by discharge usually reaches a trunk
 * before its tributaries, but the lattice can defer it, and a trunk that has lost water to a lake's
 * evaporation can carry less than a river that joins it.
 *
 * What the lattice is and is not: the first pass tests the *candidate's* own square, so a trunk
 * pulled in by closure may land in a square already taken, and the second pass ignores squares
 * altogether. It spreads the ink rather than bounding it. The fullest square it leaves is a
 * measurement and not a guarantee — 2 drawn courses against the radical law's 49 to 70 on the four
 * standard seeds, and `RiverSelectionTest` shows it against the same selection with the lattice
 * switched off.
 *
 * The density scale is the reader's, and the lattice runs at every mark of it: above Earth's mark
 * the first pass still takes one eligible, affordable candidate per square before the second pass
 * spends the extra ink, so a larger budget goes to the next-largest river elsewhere on the map
 * before it goes to a second gully on one front - though not strictly one per square, since the
 * trunks a candidate brings with it can land in squares already taken. At the top mark nothing above the law's cut is refused, which is what the top is
 * for - every course the scale has room for - and there the lattice decides only the
 * order, so the fullest square is the radical law's own, but for a trunk closure brings in.
 *
 * Ties fall to the course the tracer reached first, which is the head with the longest way down to
 * the water; that is not the same as the longest *drawn* course, because a tributary is cut at the
 * junction it joins. A world saved before rivers were sized by flow has no ratios at all and every
 * peak is zero, which makes that order the whole order.
 *
 * The figures, the reference and what was declined are in docs/GEOGRAPHY.md and in the ledger row
 * X1c; the two densities' derivations are beside the constants below, as rule 8 asks.
 */
object RiverSelection {

    /**
     * Kilometres of drawn river per square kilometre of land on a 1:50 000 000 map.
     *
     * The reference is **Natural Earth**'s `rivers_lake_centerlines`, `featurecla = River` — the
     * public-domain linework built for small-scale mapping at three stated scales, measured from
     * the GeoJSON at `github.com/nvkelso/natural-earth-vector` (the 1:50M and 1:10M files last
     * moved at commit 0e1681f, 2017-10-23; repository version 5.2.0-pre when read) by summing
     * great-circle distances over every vertex. At 1:50M that is **359 courses and 254 284 km**
     * over Earth's 148.94 million km² of land; at 1:10M, 1 202 courses and 599 507 km, which is
     * 0.004025. `Lake Centerline` is excluded because this map draws a lake as a lake.
     *
     * Carried here by [INK_EXPONENT], the 1:10M tier gives 0.001800, **five and a half per cent
     * above this**; the two bracket 0.001754, and the 1:50M tier is taken outright because it is
     * the scale a 2048 world is seen at fitted into its pane, and the export of that world, at
     * about 1:11M on its true-shape sheet, sits beside the 1:10M tier that agrees with it to that
     * five and a half per cent. It is a *chosen
     * benchmark and not a physical constant*: Natural Earth's linework is hand-smoothed and
     * hand-ranked, its own documentation recommends the 1:10M tier around 1:30M and supplements
     * elsewhere, and a different atlas would give a different figure. Earth's land area is quoted
     * with Antarctica in it, which carries no river on either tier; without it both densities rise
     * by a tenth. See docs/GEOGRAPHY.md for the rest, and `RiverSelectionTest` for the check that
     * the two tiers still agree.
     */
    const val DRAWN_RIVER_KM_PER_SQUARE_KM_AT_FIFTY_MILLION: Double = 0.001707

    /**
     * Drawn courses per square kilometre of land on a 1:50 000 000 map: 2.41 per million.
     *
     * The same 359 courses over the same land area. Used only for [crowdingPitchKilometres], and
     * not for the budget, because a count depends on where the reference cuts one course from the
     * next and this map cuts them elsewhere — at a hundred kilometres, against a reference whose
     * mean drawn course is 708 km at this scale and 499 km at 1:10M.
     */
    const val DRAWN_COURSES_PER_SQUARE_KM_AT_FIFTY_MILLION: Double = 2.41e-6

    /** The scale both figures above were measured at. */
    const val REFERENCE_DENOMINATOR: Double = 50_000_000.0

    /**
     * How the ink carries from one scale to another: Töpfer and Pillewizer's square root.
     *
     * *The principles of selection* (The Cartographic Journal 3(1), 1966, 10-16) measured a
     * **count**, so carrying a *length* by it is an assumption and not the law restated. It is a
     * documented one: Wilmer and Brewer (*Application of the radical law in generalization of
     * national hydrography data for multiscale mapping*, ISPRS Archives XXXVIII-4, AutoCarto 2010)
     * apply the law to hydrography measured as flowline length per square kilometre and find it
     * needs a correction of its own. Here the assumption is checked rather than assumed: Natural
     * Earth's two tiers measure **0.533** over a fivefold change of scale, a thirtieth from the
     * law, and 0.5 is taken as the simpler of the two. Between 1:10M and 1:50M that is
     * interpolation; outside them it is extrapolation, and this map's export of a world 512 cells
     * across, a sheet of 1024 pixels, is already at 1:44M.
     */
    private const val INK_EXPONENT: Double = 0.5

    /**
     * How the count carries: the 0.751 measured between Natural Earth's 1:10M and 1:50M tiers.
     *
     * Not Töpfer's square root, and the gap is what small-scale generalisation does — it drops
     * short courses outright rather than drawing half-length rivers. Two points and no published
     * law behind it, which is why nothing is asserted on it and it sets a spacing rather than the
     * budget. Natural Earth's 1:110M tier is not a third point: thirteen rivers is a token
     * selection, not a generalisation of the other two.
     */
    private const val COUNT_EXPONENT: Double = 0.751

    /**
     * The sparsest mark of the density scale, as a multiple of Earth's figure: a quarter.
     *
     * Derived from the reference rather than chosen. Natural Earth's third tier, 1:110 000 000,
     * draws 13 courses and 42,873 km over Earth's land - **0.000288 km/km2** - where
     * [INK_EXPONENT] carried from the 1:50M anchor predicts 0.001151 for that scale. The tier is a
     * token world selection rather than a generalisation of the other two, which is why it is not
     * a third point for the law; but it is a real published sheet, and the ratio of what it draws
     * to what the law asks for, **0.250**, is how far below its own rule the sparsest map in the
     * reference goes. That is the bottom of this scale.
     */
    const val LEAST_INK_SCALE: Double = 0.25

    /**
     * The mark the scale starts at: Earth's figure for this sheet's scale, which only the largest
     * river's floor can raise.
     */
    const val EARTH_DENSITY_STEP: Int = 4

    /**
     * The mark at the top: no ink budget at all, and the radical law's cut in its place.
     *
     * On the whole sheet [MapSheet.featuresKept] keeps everything, so every traced course is drawn.
     * On a smaller sheet it keeps Töpfer's share of the traced count, and any trunk below one of
     * those that carries too little to be kept on its own.
     * [drawnByTheRadicalLaw] is that rule
     * written out on its own, and is what the guards measure this mark against.
     */
    const val EVERY_COURSE_STEP: Int = 9

    /** Every mark of the scale, sparsest first. */
    val INK_STEPS: IntRange = 0..EVERY_COURSE_STEP

    /**
     * How much of Earth's ink the scale asks for at [step], or infinity at [EVERY_COURSE_STEP].
     *
     * Half-octave marks - a factor of √2 apart - which is the step [MapSheet.onScreen] already
     * bands the zoom by and half the doubling a printed map series steps its scales by. The nine
     * finite marks are symmetric about [EARTH_DENSITY_STEP] in that step, two octaves each way, so
     * the highest of them asks for four times Earth's ink exactly as the lowest asks for
     * [LEAST_INK_SCALE]; the tenth is the top, where the budget is gone.
     */
    fun inkScaleAt(step: Int): Double {
        val mark = step.coerceIn(INK_STEPS.first, INK_STEPS.last)
        if (mark == EVERY_COURSE_STEP) return Double.POSITIVE_INFINITY
        return 2.0.pow((mark - EARTH_DENSITY_STEP) / MARKS_PER_OCTAVE)
    }

    /** √2 apart. See [inkScaleAt]. */
    private const val MARKS_PER_OCTAVE: Double = 2.0

    /** No trunk below this course: it reaches the sea, a lake, or a closed basin's floor. */
    const val NO_TRUNK: Int = -1

    /** Kilometres of drawn river per square kilometre of land at a scale of `1:denominator`. */
    fun drawnRiverKmPerSquareKm(denominator: Double): Double =
        DRAWN_RIVER_KM_PER_SQUARE_KM_AT_FIFTY_MILLION *
            (REFERENCE_DENOMINATOR / denominator).pow(INK_EXPONENT)

    /** Drawn courses per square kilometre of land at a scale of `1:denominator`. */
    fun drawnCoursesPerSquareKm(denominator: Double): Double =
        DRAWN_COURSES_PER_SQUARE_KM_AT_FIFTY_MILLION *
            (REFERENCE_DENOMINATOR / denominator).pow(COUNT_EXPONENT)

    /**
     * The side of the crowding lattice, in kilometres on the ground.
     *
     * The mean spacing of the reference's own courses at this scale: one course to every
     * `1 / density` square kilometres is one course to every `√(1 / density)` kilometres of
     * spacing, which is the pitch of a square lattice holding one apiece. 645 km at 1:50 000 000
     * and 366 km at the 1:11 000 000 of a 2048 world's export — about sixty-two cell widths of
     * that grid. The lattice is laid out
     * in ground kilometres rather than cells, because a cell of this world is twice as wide as it
     * is tall; it does not wrap the east-west seam, so two mouths either side of it are never
     * crowded against each other.
     */
    fun crowdingPitchKilometres(denominator: Double): Double =
        sqrt(1.0 / drawnCoursesPerSquareKm(denominator))

    /** Everything one sheet's selection decided, for a guard or a report to read. */
    class Selection(
        /** One flag per course of `world.rivers.rivers`, in that order: drawn or not drawn. */
        val drawn: BooleanArray,
        /** Each course's traced length along the ground, in kilometres. See [courseKilometres]. */
        val courseKilometres: DoubleArray,
        /** Each course's trunk, or [NO_TRUNK] where it reaches water or a closed basin's floor. */
        val trunkOf: IntArray,
        /** The sheet's representative fraction: the `11 000 000` of `1:11 000 000`. */
        val denominator: Double,
        /** This world's land, in square kilometres, which the budget is per. */
        val landAreaSquareKm: Double,
        /**
         * Kilometres of river line this sheet is allowed: Earth's density for its scale times the
         * density scale's mark, or the largest river's chain where that is longer, or infinity at
         * the top of the scale.
         */
        val budgetKilometres: Double,
        /** The side of the crowding lattice, in ground kilometres. */
        val crowdingPitchKm: Double
    ) {
        val drawnCount: Int get() = drawn.count { it }

        /**
         * Kilometres of traced course this sheet draws.
         *
         * The centreline as the tracer laid it, which is what the reference measures too, and a
         * few parts in a thousand above the ink the reader finally sees: the rasterizer cuts the
         * last stroke back at the shore (`MapRasterizer.trimmedAtTheShore`) and skips any segment
         * lying inside open water.
         */
        val drawnKilometres: Double
            get() {
                var total = 0.0
                for (course in drawn.indices) if (drawn[course]) total += courseKilometres[course]
                return total
            }

        /** Kilometres of river line per square kilometre of land: the figure Earth is read for. */
        val drawnKmPerSquareKm: Double
            get() = if (landAreaSquareKm <= 0.0) 0.0 else drawnKilometres / landAreaSquareKm

        /** Every course traced, drawn or not, in the same units — what the budget is a share of. */
        val tracedKilometres: Double get() = courseKilometres.sum()
    }

    /**
     * The courses [sheet] draws, in the order they were traced.
     *
     * [sheet] carries the scale and is the whole of the generalisation; [world] gives the network,
     * the land area the density is per, and the water a course ends in. The same call serves the
     * pane and the export, which differ only in their [MapSheet.pixelsPerSheetPixel].
     */
    fun drawnOn(world: WorldMap, sheet: MapSheet, inkStep: Int): List<River> {
        val rivers = world.rivers.rivers
        if (rivers.isEmpty()) return rivers
        val selection = select(world, sheet, inkStep)
        return rivers.filterIndexed { course, _ -> selection.drawn[course] }
    }

    /**
     * [drawnOn]'s working, kept whole so a guard can read the budget it was spent against.
     *
     * [world] gives the network, the land the density is per and the water a course ends in;
     * [sheet] gives the scale, through [MapSheet.kilometresPerPixel] on the world's own
     * [SheetGeometry] and nothing else; [inkStep] is the
     * mark of the density scale, [EARTH_DENSITY_STEP] being Earth's own figure. Every length in
     * the result is in kilometres on the ground and every area in square kilometres. The invariant
     * is that the drawn kilometres never exceed [Selection.budgetKilometres] and that every drawn
     * course's trunk is drawn.
     *
     * [spreadByCrowdingLattice] is the control, not a setting: with it false the budget is spent
     * on the discharge ranking alone, which is what `RiverSelectionTest` measures the lattice
     * against. Nothing in the drawing ever passes false.
     */
    fun select(
        world: WorldMap,
        sheet: MapSheet,
        inkStep: Int = EARTH_DENSITY_STEP,
        spreadByCrowdingLattice: Boolean = true
    ): Selection {
        val rivers = world.rivers.rivers
        val config = world.config
        val denominator = MapScale.representativeFractionDenominator(
            SheetGeometry.of(world), sheet.pixelsPerSheetPixel
        )
        val landAreaSquareKm = world.sea.landCellCount * config.squareKilometresPerCell
        val pitchKm = crowdingPitchKilometres(denominator)

        val courseKilometres = DoubleArray(rivers.size) { courseKilometres(world, rivers[it]) }
        val trunkOf = trunksOf(world)
        val drawn = BooleanArray(rivers.size)
        val byDischarge = rankedByDischarge(rivers)
        val chain = ArrayList<Int>()

        // The largest river is the first thing the ranking reaches, so a budget that covers it and
        // its trunks is a budget that draws it: the lattice has nothing taken yet, and its peak is
        // the highest there is, so no cut below can refuse it. Nothing bounds the chain against
        // the budget, so this can bind at any mark, Earth's included; the class comment says what
        // that costs the default, and the audit prints where it binds.
        var largestRiverChainKm = 0.0
        if (byDischarge.isNotEmpty()) {
            chainDownTo(drawn, trunkOf, decodeCourse(byDischarge[0]), chain)
            for (link in chain) largestRiverChainKm += courseKilometres[link]
        }
        val budgetKilometres = max(
            drawnRiverKmPerSquareKm(denominator) * landAreaSquareKm * inkScaleAt(inkStep),
            largestRiverChainKm
        )

        if (budgetKilometres > 0.0) {
            val leastDrawablePeak =
                if (inkScaleAt(inkStep).isInfinite()) radicalLawCut(rivers, sheet) else 0f
            val takenSquares = HashSet<Long>()
            var spentKilometres = 0.0

            // Two passes over the same ranking: the first holds to one course per lattice square,
            // the second spends what that left. A course deferred by the first is not penalised in
            // the second — it keeps its place in the discharge order.
            for (spreadByLattice in booleanArrayOf(spreadByCrowdingLattice, false)) {
                for (ranked in byDischarge.indices) {
                    val course = decodeCourse(byDischarge[ranked])
                    if (drawn[course]) continue
                    // The top mark's cut. It refuses a course as a candidate only: the closure
                    // walk below still brings it in where a river above the cut runs into it.
                    if (peakWidthRatio(rivers[course]) < leastDrawablePeak) continue
                    if (spreadByLattice &&
                        takenSquares.contains(latticeSquare(world, rivers[course], pitchKm))
                    ) {
                        continue
                    }
                    chainDownTo(drawn, trunkOf, course, chain)
                    var cost = 0.0
                    for (link in chain) cost += courseKilometres[link]
                    // At the top of the density scale the budget is infinite and no finite chain
                    // is ever refused, which leaves that mark to the law's cut and the trunks.
                    if (spentKilometres + cost > budgetKilometres) continue
                    spentKilometres += cost
                    for (link in chain) {
                        drawn[link] = true
                        takenSquares.add(latticeSquare(world, rivers[link], pitchKm))
                    }
                }
            }
        }

        return Selection(
            drawn = drawn,
            courseKilometres = courseKilometres,
            trunkOf = trunkOf,
            denominator = denominator,
            landAreaSquareKm = landAreaSquareKm,
            budgetKilometres = budgetKilometres,
            crowdingPitchKm = pitchKm
        )
    }

    /**
     * The peak width ratio below which the top mark takes no course at this sheet, except as the
     * trunk of one it takes.
     *
     * Töpfer and Pillewizer's radical law on the traced count, which is the rule F14 selected
     * rivers by: keep [MapSheet.featuresKept] of them, cut at the peak of the last one kept, and
     * draw everything at or above that cut - so a tie at the cut keeps every course tied with it,
     * which is why this is a ratio and not a count. Zero when the sheet keeps them all.
     */
    internal fun radicalLawCut(rivers: List<River>, sheet: MapSheet): Float {
        val kept = sheet.featuresKept(rivers.size)
        if (kept >= rivers.size) return 0f
        return rivers.map(::peakWidthRatio).sortedDescending()[kept - 1]
    }

    /**
     * The radical law alone, as the control the top of the density scale is measured against: F14's
     * rule, but on outgoing widths, where F14 counted the last vertex too (RR).
     *
     * [rivers] is the traced network in traced order and [sheet] the sheet's scale; the result is
     * the courses kept, in the same order. Nothing in the drawing calls this: [EVERY_COURSE_STEP]
     * reaches the same answer by removing the ink budget and putting [radicalLawCut] in its place, and
     * adds only the trunks below these courses that the cut left out; `RiverSelectionTest` and
     * `RiverSelectionAuditTest` assert that, course for course. It is kept, and public, so those
     * assertions have something to be against.
     */
    fun drawnByTheRadicalLaw(rivers: List<River>, sheet: MapSheet): List<River> {
        val cut = radicalLawCut(rivers, sheet)
        return rivers.filter { peakWidthRatio(it) >= cut }
    }

    /**
     * The widest outgoing segment of [river], or zero if it has none. The last vertex
     * closes the line but starts no stroke. At a junction its flow belongs to the trunk,
     * and at a lake it can include water from other courses.
     *
     * Held inside 0..1, which is what a width ratio is: [rankedByDischarge] packs its raw bits and
     * a value outside that range — or a not-a-number out of a degenerate network — would pack into
     * a key that sorted the wrong way round rather than into a river that merely looked odd.
     * Public because it is the discharge the whole ranking is by, and a guard naming "the largest
     * river" has to mean the same one.
     */
    fun peakWidthRatio(river: River): Float {
        var peak = 0f
        val widths = river.widthRatio
        for (step in 0 until widths.lastIndex) {
            if (widths[step] > peak) peak = widths[step]
        }
        return peak.coerceAtMost(1f)
    }

    /**
     * The courses' indices ordered by falling discharge, ties to the earlier-traced course.
     *
     * Packed into longs and sorted rather than sorted with a comparator, so that the order is the
     * same arithmetic on every platform: the peak's raw bits — a width ratio is never negative, so
     * they sort as the float does — complemented into the high half so a plain ascending sort puts
     * the biggest first, and the course's own index in the low half so ties fall to the course the
     * tracer reached first, which is the longer watercourse.
     */
    private fun rankedByDischarge(rivers: List<River>): LongArray {
        val ranked = LongArray(rivers.size)
        for (course in rivers.indices) {
            val bits = peakWidthRatio(rivers[course]).toRawBits().toLong()
            ranked[course] = ((BIGGEST_RATIO_BITS - bits) shl 32) or course.toLong()
        }
        ranked.sort()
        return ranked
    }

    private fun decodeCourse(ranked: Long): Int = (ranked and 0xFFFFFFFFL).toInt()

    /**
     * [course] and every trunk below it not yet drawn, nearest first, into [into].
     *
     * A trunk always stands earlier in the traced list than anything joining it, so the walk
     * strictly descends and cannot loop; the bound is belt and braces against a malformed save.
     */
    private fun chainDownTo(
        drawn: BooleanArray,
        trunkOf: IntArray,
        course: Int,
        into: ArrayList<Int>
    ) {
        into.clear()
        var link = course
        while (link != NO_TRUNK && !drawn[link] && into.size <= drawn.size) {
            into.add(link)
            link = trunkOf[link]
        }
    }

    /**
     * Which square of the crowding lattice a course ends in, packed as one key.
     *
     * The *end* and not the source, because that is where a course meets the map's other courses:
     * a mouth on the coast, or the junction where it joins its trunk. The lattice is laid out in
     * kilometres on the ground rather than in cells, because a cell of this world is twice as wide
     * as it is tall and a lattice in cells would be a lattice of rectangles.
     */
    private fun latticeSquare(world: WorldMap, river: River, pitchKm: Double): Long {
        val end = river.cells[river.cells.size - 1]
        val column = end % world.width
        val row = end / world.width
        val acrossPitch = (column * world.config.cellWidthKm / pitchKm).toLong()
        val downPitch = (row * world.config.cellHeightKm / pitchKm).toLong()
        return (downPitch shl 32) or acrossPitch
    }

    /**
     * For each course, the course carrying its water on, or [NO_TRUNK] where it reaches water.
     *
     * The tracer keeps the junction cell on the tributary so the two lines meet, then stops
     * (`RiverStage.traceRivers`), so a course's last cell is either the water it ends in or a cell
     * of its trunk. Ownership is first claim in traced order, which is the same claim the tracer
     * itself made. Two courses can reach the *same* cell of sea, which would make the later one
     * look like a tributary of the earlier, so a course ending in water is given no trunk outright.
     * The water is the water the map draws ([endsInDrawnWater]): a junction in a drowned valley too
     * narrow to be drawn as sea is a junction like one on land, and the trunk carries both down it.
     * The same holds on land where two courses end on one sink, a playa's floor or a closed lake's
     * last cell: the first to reach it owns it, and a course that ends where its owner also ends
     * has met no trunk but the same sink.
     */
    private fun trunksOf(world: WorldMap): IntArray {
        val rivers = world.rivers.rivers
        val owner = IntArray(world.width * world.height) { NO_TRUNK }
        for (course in rivers.indices) {
            for (cell in rivers[course].cells) if (owner[cell] == NO_TRUNK) owner[cell] = course
        }
        val runThrough = cellsRunThrough(world)
        return IntArray(rivers.size) { course ->
            val end = rivers[course].cells[rivers[course].cells.size - 1]
            val endOwner = owner[end]
            when {
                endsInDrawnWater(world, end, runThrough) -> NO_TRUNK
                endOwner == course -> NO_TRUNK
                rivers[endOwner].cells[rivers[endOwner].cells.size - 1] == end -> NO_TRUNK
                else -> endOwner
            }
        }
    }

    /** Where a drawn course ends, as [endings] reads it. */
    enum class Ending {
        /** On water the map draws as water: the sea it inks a coast round, or a lake's open water. */
        DRAWN_WATER,
        /** On a cell of its trunk, which the selection's closure draws with it. */
        DRAWN_TRUNK,
        /** On the floor of a basin that keeps its water: an endorheic lake, or a playa. */
        CLOSED_BASIN,
        /** Anywhere else: a line that stops short of water, of a trunk and of a sink. */
        SHORT_OF_THE_WATER
    }

    /**
     * How each course [selection] draws on [world] ends, in course order, and null for a course it
     * does not draw: the question a reader asks of the map, whether every river it draws ends in
     * something, or whether a line stops on dry ground, at a thread of sea or in a coastal pond
     * with the sea a few cells off.
     *
     * Read off the generator's whole rule for the sea a river passes through
     * ([SeaChannels.passage]) rather than off what the courses did, so that it holds the tracer to
     * the rule and not the rule to the tracer.
     */
    fun endings(world: WorldMap, selection: Selection): Array<Ending?> {
        val rivers = world.rivers.rivers
        val lakes = world.rivers.lakes
        val isLand = world.sea.isLand
        val passage = SeaChannels.passage(world.config, isLand, SeaChannels.narrow(world.config, isLand))
        return Array(rivers.size) { course ->
            if (!selection.drawn[course]) return@Array null
            val end = rivers[course].cells[rivers[course].cells.size - 1]
            val trunk = selection.trunkOf[course]
            when {
                lakes.isOpenWater(end) || (!isLand[end] && !passage[end]) -> Ending.DRAWN_WATER
                trunk != NO_TRUNK && selection.drawn[trunk] -> Ending.DRAWN_TRUNK
                isLand[end] && (lakes.isPlaya(end) ||
                    (lakes.isLake(end) && lakes.lakes[lakes.lakeId[end]].endorheic)) -> Ending.CLOSED_BASIN
                else -> Ending.SHORT_OF_THE_WATER
            }
        }
    }

    /**
     * Every cell some course of [world] runs on through rather than stops at, one entry per cell.
     *
     * A course stops at the water the map draws and runs on through everything else, sea too
     * narrow to draw and the pools along it included ([SeaChannels.passage]); so a cell of sea that
     * a course ends at and no course runs through is the drawn sea, and one that some course runs
     * through is a junction in a drowned valley. Read off the courses rather than recomputed from
     * the sea, because the drawing asks it of every course on every sheet.
     */
    internal fun cellsRunThrough(world: WorldMap): BooleanArray {
        val runThrough = BooleanArray(world.width * world.height)
        for (river in world.rivers.rivers) {
            for (step in 0 until river.cells.size - 1) runThrough[river.cells[step]] = true
        }
        return runThrough
    }

    /**
     * Whether [end], a course's last cell, is water the map draws as water: sea no course runs on
     * through ([cellsRunThrough], here [runThrough]), or a lake's open water. A course ending
     * anywhere else ends on its trunk or a closed basin's floor.
     */
    internal fun endsInDrawnWater(world: WorldMap, end: Int, runThrough: BooleanArray): Boolean =
        world.rivers.lakes.isOpenWater(end) || (!world.sea.isLand[end] && !runThrough[end])

    /**
     * How long a course runs on the ground, in kilometres.
     *
     * The traced centreline, mouth step included, which is the same quantity the Earth reference
     * measures. It is a few parts in a thousand above the ink actually laid down: the rasterizer
     * cuts the last stroke back at the shore, by half the mouth step plus half a pen width, and
     * skips any segment lying inside open water. A step east or west across the world's seam is
     * one cell like any other, not the width of the map.
     */
    fun courseKilometres(world: WorldMap, river: River): Double {
        val cellsAcross = world.width
        val cellWidthKm = world.config.cellWidthKm
        val cellHeightKm = world.config.cellHeightKm
        var kilometres = 0.0
        for (step in 0 until river.cells.size - 1) {
            val from = river.cells[step]
            val to = river.cells[step + 1]
            var across = abs(to % cellsAcross - from % cellsAcross)
            if (across > cellsAcross / 2) across = cellsAcross - across
            val down = abs(to / cellsAcross - from / cellsAcross)
            val eastWestKm = across * cellWidthKm
            val northSouthKm = down * cellHeightKm
            kilometres += sqrt(eastWestKm * eastWestKm + northSouthKm * northSouthKm)
        }
        return kilometres
    }

    /** The raw bits of 1.0f, the largest a width ratio can be. See [rankedByDischarge]. */
    private val BIGGEST_RATIO_BITS: Long = 1f.toRawBits().toLong()
}
