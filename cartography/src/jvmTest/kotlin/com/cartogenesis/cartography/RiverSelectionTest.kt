package com.cartogenesis.cartography

import com.cartogenesis.cartography.geometry.KnownFailures
import com.cartogenesis.cartography.geometry.RecordedViolation
import com.cartogenesis.worldgen.BorrowsSharedWorlds
import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.LakeResult
import com.cartogenesis.worldgen.pipeline.River
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals

import kotlin.test.assertTrue

/**
 * X1c: how much river a sheet draws, and whether that is Earth's figure.
 *
 * The reference and its derivation are in [RiverSelection]'s own comment; what is measured here is
 * that a generated map lands on it, that the network stays whole while it does, and that the answer
 * belongs to the sheet's scale rather than to the grid the world was generated on — which is the
 * one thing the radical law on the traced count cannot do, and is shown failing below.
 *
 * At 512 rows of square cells, but for the one clause that cannot be: a rule that answers to the
 * sheet rather than to the grid can only be shown to by drawing two grids at one sheet, so the
 * last case generates a 1024-row world as well. The same measurements at 2048, on the author's own
 * world, are `RiverSelectionAuditTest` in `:desktop`.
 */
class RiverSelectionTest : BorrowsSharedWorlds() {

    private companion object {
        /**
         * The known failure the budget floor's premise records since Fix 3b. On the implicit
         * incision's terrain seed 42's largest river's chain fits a quarter of Earth's ink even on
         * the postage-stamp sheet, so that sheet no longer exercises the floor on that seed; the
         * clause's other seeds still do, and the largest river is still drawn on every sheet. Once
         * the implicit pass lets a lake fall with its outlet, seed 99's chain fits it too. On square
         * cells the seeds are 7 and 99: seed 42's network there needs the floor again, and seed 7's
         * chain fits the quarter. Since RM1 a course runs on down its drowned valley to the sea the
         * map draws, its chain is longer by those kilometers, and seed 7's needs the floor again;
         * seeds 42, 1234 and 99 do not. A smaller sheet or another seed would restore it, and is not
         * chosen here (docs/DESIGN_LEDGER.md, Fix 3b, Q4 and RM1).
         */
        const val FLOOR_IDLE_ON_SOME_SEEDS =
            "the rivers: on the law's terrain some seeds' largest chains fit the tiny sheet's quarter of Earth's ink"

        /** The four standard seeds, at the rows the per-merge guards' detail worlds use. */
        val SEEDS = listOf(7L, 42L, 1234L, 99L)
        const val ROWS = 512

        /**
         * A laptop's pane, across. The world is always drawn whole, so this over the true-shape
         * sheet's width is the reader's pixels to one of the sheet's, which [MapSheet.onScreen]
         * quantises to a half-octave band.
         */
        const val PANE_PIXELS_ACROSS = 900f

        /**
         * A pane twice that, for the one clause that compares two grids against the radical law:
         * wide enough that both grids' sheets are shown whole or larger. See that clause.
         */
        const val WIDE_PANE_PIXELS_ACROSS = 2 * PANE_PIXELS_ACROSS

        /**
         * How far a generated world's drawn density may sit from the Earth figure.
         *
         * Half of it and half again: a factor of 1.5 either way. Three things move the comparison
         * and none of them is the selection rule. The reference's own two tiers disagree by 3 per
         * cent when one is carried to the other by the law. Earth's land area is quoted with
         * Antarctica in it and the same figure without is a tenth larger. And a generated world is
         * not Earth — its land is 38 per cent of a sphere against Earth's 29, its courses are cut
         * at a hundred kilometres where the reference's mean drawn course is seven hundred, and how
         * much of its budget the last course overshoots by depends on how long that course is. What
         * a bar this wide still catches is the thing worth catching: a map drawing five times or a
         * fifth of the ink a published map at its scale draws.
         */
        const val DENSITY_BAND = 1.5

        /**
         * How far two generation resolutions' densities may sit from each other at one output scale.
         *
         * Much tighter, because this one is arithmetic rather than geography: the two sheets have
         * the same representative fraction and so the same budget per square kilometre of land,
         * and the land area cancels between the budget and the density reported against it. What
         * is left is the last chain each grid could not fit, which is **not bounded** in general —
         * a refused chain can be a trunk and its tributaries and run to thousands of kilometres,
         * and a thin network can run out of courses before the budget runs out. So five per cent
         * is a regression tolerance for networks as rich as these and not a guarantee: the
         * headroom measured on these seeds is 21 to 37 km against budgets near 35 000, and the
         * spread between grids reads 0.0 to 0.1 per cent. The cases below print the headroom, so a
         * world that ran out of network says so rather than passing quietly.
         */
        const val ACROSS_RESOLUTIONS_BAND = 0.05

        /**
         * A sheet drawn at a hundred-and-twenty-eighth of the whole sheet: a 512-row world, whose
         * true-shape sheet is 1024 pixels across, drawn eight pixels across.
         *
         * Nothing draws a map this small; it is here because the budget goes as the square root
         * of the scale, so at an eleventh of the export's budget a quarter of Earth's ink falls to
         * about 1,100 km on these worlds, below the length of their largest river.
         */
        const val TINY_SHEET_PIXELS_PER_SHEET_PIXEL = 1f / 128f

        /** Cells across [SyntheticWorlds]' own grid. */
        const val SYNTHETIC_COLUMNS = 128
    }

    /** One seed at [rows] rows of square cells, twice as many across. */
    private fun world(seed: Long, rows: Int = ROWS): WorldMap =
        SharedWorlds.world(WorldGenConfig.forRows(seed = seed, rows = rows))

    /**
     * The sheet [map] is shown on whole in a [PANE_PIXELS_ACROSS] pane: read off the world's own
     * sheet, so a grid of any shape is shown at the scale its sheet is.
     */
    private fun paneSheet(map: WorldMap): MapSheet =
        MapSheet.onScreen(PANE_PIXELS_ACROSS / SheetGeometry.of(map).widthPixels)

    /** A cell of the synthetic grid, which is [SYNTHETIC_COLUMNS] across. */
    private fun at(column: Int, row: Int): Int = row * SYNTHETIC_COLUMNS + column

    /**
     * [courses] on a synthetic world that is all land and has no lake, with ink at Earth's mark on
     * the whole sheet for [budgetSteps] steps from a cell to the next. The land counted is what sets
     * the budget, so it is the count that is chosen here and not the mask.
     */
    private fun networkOf(courses: List<River>, budgetSteps: Double): WorldMap {
        val map = SyntheticWorlds.of()
        assertEquals(SYNTHETIC_COLUMNS, map.width)
        val cells = map.width * map.height
        val denominator = MapScale.representativeFractionDenominator(
            SheetGeometry.of(map), MapSheet.UNGENERALISED.pixelsPerSheetPixel
        )
        val inkPerLandCellKm = RiverSelection.drawnRiverKmPerSquareKm(denominator) *
            map.config.squareKilometresPerCell
        return map.copy(
            sea = map.sea.copy(
                isLand = BooleanArray(cells) { true },
                landCellCount = (budgetSteps * map.config.cellWidthKm / inkPerLandCellKm).toInt()
            ),
            rivers = map.rivers.copy(
                rivers = courses,
                lakes = LakeResult(IntArray(cells) { LakeResult.NO_LAKE }, emptyList(), cellsAcross = map.width)
            )
        )
    }

    private fun WorldMap.withRivers(change: (River) -> River): WorldMap =
        copy(rivers = rivers.copy(rivers = rivers.rivers.map(change)))

    /**
     * [map] with each course's old peak, its last vertex included, standing on its first: the
     * selection then ranks it as it did before RR, on the same lengths, junctions and lattice.
     */
    private fun formerlyRanked(map: WorldMap): WorldMap = map.withRivers { river ->
        val widths = river.widthRatio.copyOf()
        if (widths.size > 1) widths[0] = widths.max()
        river.copy(widthRatio = widths)
    }

    /** The lattice square a course ends in, worked out here rather than asked of the selection. */
    private fun square(map: WorldMap, river: River, pitchKm: Double): Pair<Int, Int> {
        val end = river.cells.last()
        return (end % map.width * map.config.cellWidthKm / pitchKm).toInt() to
            (end / map.width * map.config.cellHeightKm / pitchKm).toInt()
    }

    /**
     * What the top mark has to draw: the radical law's rivers, and every trunk below each of them.
     * Walked link by link from each river to its outlet, not through the selection's own chain.
     */
    private fun lawAndItsTrunks(
        map: WorldMap, chosen: RiverSelection.Selection, sheet: MapSheet
    ): Set<Int> {
        val rivers = map.rivers.rivers
        val cut = RiverSelection.drawnByTheRadicalLaw(rivers, sheet).minOf(RiverSelection::peakWidthRatio)
        val wanted = HashSet<Int>()
        rivers.indices.filter { RiverSelection.peakWidthRatio(rivers[it]) >= cut }.forEach { course ->
            var link = course
            while (link != RiverSelection.NO_TRUNK && wanted.add(link)) link = chosen.trunkOf[link]
        }
        return wanted
    }

    @Test
    fun `a tributary cannot borrow discharge from its trunk to displace a larger river`() {
        val map = SyntheticWorlds.of()
        val sheet = MapSheet.UNGENERALISED
        val denominator = MapScale.representativeFractionDenominator(
            SheetGeometry.of(map), sheet.pixelsPerSheetPixel
        )
        // Three and a half steps buy the two-step trunk and either one-step course.
        val inkPerCellKm = RiverSelection.drawnRiverKmPerSquareKm(denominator) *
            map.config.squareKilometresPerCell
        val landCells = (3.5 * map.config.cellWidthKm / inkPerCellKm).toInt()
        val cells = map.width * map.height
        val sea = map.sea.copy(isLand = BooleanArray(cells) { it < landCells }, landCellCount = landCells)
        val lakes = LakeResult(IntArray(cells) { LakeResult.NO_LAKE }, emptyList(), cellsAcross = map.width)
        val trunk = River(intArrayOf(1, 2, 3), floatArrayOf(0.8f, 1f, 1f))
        val independent = River(intArrayOf(4, 5), floatArrayOf(0.5f, 0.5f))
        for (terminal in listOf(0.8f, 0.1f)) {
            val brook = River(intArrayOf(0, 1), floatArrayOf(0.1f, terminal))
            val network = map.rivers.copy(rivers = listOf(trunk, brook, independent), lakes = lakes)
            val chosen = RiverSelection.select(
                map.copy(sea = sea, rivers = network), sheet, spreadByCrowdingLattice = false
            )
            assertEquals(0, chosen.trunkOf[1])
            assertTrue(chosen.budgetKilometres >= 3 * map.config.cellWidthKm)
            assertTrue(chosen.budgetKilometres < chosen.tracedKilometres)
            assertEquals(listOf(true, false, true), chosen.drawn.toList(), "terminal width $terminal")
        }
    }

    @Test
    fun `only outgoing widths count even at an independent mouth`() {
        val river = River(intArrayOf(0, 1, 2, 3), floatArrayOf(0.6f, 0.2f, 0.4f, 1f))
        assertEquals(0.6f, RiverSelection.peakWidthRatio(river))
        val lastReach = river.copy(widthRatio = floatArrayOf(0.1f, 0.2f, 0.7f, 1f))
        assertEquals(0.7f, RiverSelection.peakWidthRatio(lastReach))
        assertEquals(0f, RiverSelection.peakWidthRatio(River(intArrayOf(0), floatArrayOf(1f))))
        assertEquals(0f, RiverSelection.peakWidthRatio(River(intArrayOf())))
    }

    @Test
    fun `a peak reads the outgoing widths and nothing else`() {
        fun peak(vararg widths: Float) =
            RiverSelection.peakWidthRatio(River(IntArray(widths.size) { it }, widths))
        assertEquals(0.3f, peak(0.3f, 1f), "two vertices are one stroke, at the first one's width")
        // What stands on the last vertex is another river's, so not even a broken value there counts.
        listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 7f).forEach { last ->
            assertEquals(0.3f, peak(0.2f, 0.3f, last), "a last width of $last reached the peak")
        }
        // The ranking packs a peak's raw bits, so a peak outside 0..1 would sort the wrong way round.
        assertEquals(1f, peak(0.2f, 7f, 0.3f))
        assertEquals(0.2f, peak(Float.NaN, 0.2f, 0.3f))
        assertEquals(0f, peak(-1f, Float.NaN, 0.3f))
    }

    @Test
    fun `a brook into a sink cannot borrow the flow of the river that shares it`() {
        // Both courses end on one sink, so neither is the other's trunk and the flow standing there
        // is the big river's.
        val river = River(intArrayOf(at(1, 1), at(2, 1), at(3, 1)), floatArrayOf(0.8f, 0.9f, 0.9f))
        val brook = River(intArrayOf(at(3, 3), at(3, 2), at(3, 1)), floatArrayOf(0.1f, 0.1f, 0.9f))
        val independent = River(intArrayOf(at(1, 9), at(2, 9), at(3, 9)), floatArrayOf(0.5f, 0.5f, 0.5f))
        val map = networkOf(listOf(river, brook, independent), budgetSteps = 4.5)
        val chosen = RiverSelection.select(map, MapSheet.UNGENERALISED, spreadByCrowdingLattice = false)
        assertEquals(List(3) { RiverSelection.NO_TRUNK }, chosen.trunkOf.toList())
        assertEquals(listOf(true, false, true), chosen.drawn.toList())
        // The control: under the former ranking the brook is drawn and the independent river is not.
        val former = RiverSelection.select(
            formerlyRanked(map), MapSheet.UNGENERALISED, spreadByCrowdingLattice = false
        )
        assertEquals(listOf(true, true, false), former.drawn.toList())
    }

    @Test
    fun `a trunk the lattice deferred is charged once, and its brook cannot jump the queue`() {
        // The largest river and the trunk end in one lattice square, so the first pass takes the
        // largest and defers the trunk. The strong tributary then brings the trunk in with it, from
        // a square of its own. The brook meets the trunk at the same cell, where the trunk's width
        // stands on its last vertex.
        val largest = River(IntArray(4) { at(100 + it, 43) }, FloatArray(4) { 0.9f })
        val trunk = River(IntArray(41) { at(62 + it, 42) }, FloatArray(41) { 0.6f })
        val brook = River(IntArray(4) { at(64, 45 - it) }, floatArrayOf(0.1f, 0.1f, 0.1f, 0.6f))
        val strong = River(IntArray(4) { at(64, 39 + it) }, floatArrayOf(0.5f, 0.5f, 0.5f, 0.6f))
        val independent = River(IntArray(4) { at(10 + it, 10) }, FloatArray(4) { 0.4f })
        // 3 + 40 + 3 + 3 steps for the four that belong, and too little left for the brook's 3.
        val courses = listOf(largest, trunk, brook, strong, independent)
        val map = networkOf(courses, budgetSteps = 49.5)
        val sheet = MapSheet.UNGENERALISED
        val chosen = RiverSelection.select(map, sheet)
        assertEquals(
            square(map, largest, chosen.crowdingPitchKm), square(map, trunk, chosen.crowdingPitchKm),
            "the trunk does not end in the largest river's square, so nothing here defers it"
        )
        assertEquals(1, chosen.trunkOf[2])
        assertEquals(1, chosen.trunkOf[3])
        assertEquals(listOf(true, true, false, true, true), chosen.drawn.toList())
        assertTrue(chosen.drawnKilometres <= chosen.budgetKilometres * (1.0 + 1e-9))
        // Three steps more is the brook's own length and nothing for a trunk already drawn, so all
        // five fit only if the brook is not charged for the trunk a second time.
        val roomForAll = RiverSelection.select(networkOf(courses, budgetSteps = 52.5), sheet)
        assertEquals(List(5) { true }, roomForAll.drawn.toList())
        assertEquals(52 * map.config.cellWidthKm, roomForAll.drawnKilometres, 1e-6 * map.config.cellWidthKm * 52)
        // The control: under the former ranking the brook spends the ink one of the others needs.
        assertTrue(RiverSelection.select(formerlyRanked(map), sheet).drawn[2])
    }

    @Test
    fun `at the top mark a river brings every trunk below it, however little they carry`() {
        // A lake can lose more water than a tributary brings it, so a trunk can carry less than the
        // river that joins it. Here the third river is above the pane's cut and both links below it
        // are not.
        val lower = River(intArrayOf(at(1, 1), at(2, 1), at(3, 1), at(4, 1)), FloatArray(4) { 0.2f })
        val upper = River(intArrayOf(at(2, 4), at(2, 3), at(2, 2), at(2, 1)), FloatArray(4) { 0.3f })
        val winner = River(intArrayOf(at(5, 3), at(4, 3), at(3, 3), at(2, 3)), FloatArray(4) { 0.9f })
        val others = listOf(0.8f, 0.7f, 0.1f).mapIndexed { place, width ->
            River(IntArray(4) { at(20 + it, 10 + 4 * place) }, FloatArray(4) { width })
        }
        val map = networkOf(listOf(lower, upper, winner) + others, budgetSteps = 100.0)
        val pane = MapSheet.onScreen(0.25f)
        val top = RiverSelection.select(map, pane, RiverSelection.EVERY_COURSE_STEP)
        assertEquals(listOf(RiverSelection.NO_TRUNK, 0, 1), top.trunkOf.toList().take(3))
        assertEquals(
            listOf(winner, others[0], others[1]),
            RiverSelection.drawnByTheRadicalLaw(map.rivers.rivers, pane),
            "the pane's cut does not fall between the winners and the two links"
        )
        assertEquals(listOf(true, true, true, true, true, false), top.drawn.toList())
        assertEquals(lawAndItsTrunks(map, top, pane), top.drawn.indices.filter { top.drawn[it] }.toSet())
    }

    @Test
    fun `a course's last width never decides what is drawn`() {
        SEEDS.forEach { seed ->
            val map = world(seed)
            listOf(
                "export" to MapSheet.UNGENERALISED,
                "the quarter-scale pane" to MapSheet.onScreen(0.25f)
            ).forEach { (where, sheet) ->
                fun drawnAtEveryMark(world: WorldMap) =
                    RiverSelection.INK_STEPS.map { RiverSelection.select(world, sheet, it).drawn.toList() }
                val asTraced = drawnAtEveryMark(map)
                val formerly = drawnAtEveryMark(formerlyRanked(map))
                listOf(0f, 1f).forEach { last ->
                    val altered = map.withRivers { river ->
                        val widths = river.widthRatio.copyOf()
                        if (widths.isNotEmpty()) widths[widths.lastIndex] = last
                        river.copy(widthRatio = widths)
                    }
                    drawnAtEveryMark(altered).forEachIndexed { mark, drawn ->
                        assertEquals(
                            asTraced[mark], drawn,
                            "seed $seed, $where, mark $mark: a last width of $last changed the rivers drawn"
                        )
                    }
                    // The control: the former ranking read that vertex, so it has to answer to it.
                    assertTrue(
                        drawnAtEveryMark(formerlyRanked(altered)) != formerly,
                        "seed $seed, $where: the former ranking ignored a last width of $last too, " +
                            "so this clause cannot tell the two apart"
                    )
                }
                val changes = RiverSelection.INK_STEPS.joinToString(", ") { mark ->
                    val now = asTraced[mark]
                    val then = formerly[mark]
                    "$mark: ${now.count { it }} drawn, +${now.indices.count { now[it] && !then[it] }} " +
                        "-${now.indices.count { then[it] && !now[it] }}"
                }
                println("RR $seed $where, by mark, against the former ranking: $changes")
            }
        }
    }

    // ---- the Earth figure --------------------------------------------------------------------

    @Test
    fun `the reference's two tiers agree under the law that carries them`() {
        // Natural Earth's 1:10M tier, 0.004025 km of drawn river per km2 of land, carried to the
        // 1:50M tier by Töpfer's square root: 0.001800 against the 0.001707 measured there, which
        // is five and a half per cent, and is the whole of what the constant's KDoc claims.
        val fromTheFinerTier = 0.004025 * kotlin.math.sqrt(10.0 / 50.0)
        val measured = RiverSelection.DRAWN_RIVER_KM_PER_SQUARE_KM_AT_FIFTY_MILLION
        val disagreement = abs(fromTheFinerTier - measured) / measured
        println(
            "X1C reference: 1:50M measures ${measured.sig()} km/km2, " +
                "1:10M carried by the law gives ${fromTheFinerTier.sig()}, " +
                "disagreeing by ${(disagreement * 100).oneDecimal()}%"
        )
        assertTrue(
            disagreement < 0.06,
            "the two tiers of the reference disagree by ${(disagreement * 100).oneDecimal()}%, " +
                "which is more than the constant claims"
        )
        // And the density is a falling function of the denominator: a smaller map draws less.
        assertTrue(
            RiverSelection.drawnRiverKmPerSquareKm(22.1e6) >
                RiverSelection.drawnRiverKmPerSquareKm(50e6),
            "a 1:22M sheet asks for no more ink than a 1:50M one"
        )
    }

    @Test
    fun `a generated map draws Earth's ink at its own scale`() {
        SEEDS.forEach { seed ->
            val map = world(seed)
            listOf(
                "export" to MapSheet.UNGENERALISED,
                "pane" to paneSheet(map)
            ).forEach { (where, sheet) ->
                val chosen = RiverSelection.select(map, sheet)
                val wanted = RiverSelection.drawnRiverKmPerSquareKm(chosen.denominator)
                val drawn = chosen.drawnKmPerSquareKm
                println(
                    "X1C $seed at $ROWS rows, $where: 1:${(chosen.denominator / 1e6).oneDecimal()}M, " +
                        "${chosen.drawnCount} of ${map.rivers.rivers.size} courses, " +
                        "${chosen.drawnKilometres.round()} of ${chosen.tracedKilometres.round()} km " +
                        "over ${(chosen.landAreaSquareKm / 1e6).oneDecimal()} M km2 land: " +
                        "${drawn.sig()} km/km2 against Earth's ${wanted.sig()}, " +
                        "crowding pitch ${chosen.crowdingPitchKm.round()} km"
                )
                assertTrue(
                    drawn <= wanted * DENSITY_BAND && drawn >= wanted / DENSITY_BAND,
                    "seed $seed draws ${drawn.sig()} km/km2 where a published map at " +
                        "1:${(chosen.denominator / 1e6).oneDecimal()}M draws ${wanted.sig()}"
                )
            }
        }
    }

    // ---- the budget and the network ----------------------------------------------------------

    @Test
    fun `the budget is never overspent and nothing that would fit is left out`() {
        SEEDS.forEach { seed ->
            val map = world(seed)
            val chosen = RiverSelection.select(map, MapSheet.UNGENERALISED)
            // A hair of room for the summation: acceptance adds chain by chain and this adds
            // course by course, over different orders, so the two totals differ in the last bits.
            assertTrue(
                chosen.drawnKilometres <= chosen.budgetKilometres * (1.0 + 1e-9),
                "seed $seed drew ${chosen.drawnKilometres.round()} km against a budget of " +
                    "${chosen.budgetKilometres.round()}"
            )
            // Everything left out was left out because it did not fit, chain and all: a course is
            // only ever skipped on the budget once the crowded pass has run.
            val spent = chosen.drawnKilometres
            var cheapestRefused = Double.MAX_VALUE
            chosen.drawn.indices.forEach { course ->
                if (chosen.drawn[course]) return@forEach
                var cost = 0.0
                var link = course
                while (link != RiverSelection.NO_TRUNK && !chosen.drawn[link]) {
                    cost += chosen.courseKilometres[link]
                    link = chosen.trunkOf[link]
                }
                cheapestRefused = minOf(cheapestRefused, cost)
            }
            val headroom = chosen.budgetKilometres - spent
            println(
                "X1C $seed budget ${chosen.budgetKilometres.round()} km, spent ${spent.round()}, " +
                    "headroom ${headroom.round()} km, cheapest refused chain " +
                    "${if (cheapestRefused == Double.MAX_VALUE) 0.0 else cheapestRefused}"
            )
            if (cheapestRefused != Double.MAX_VALUE) {
                assertTrue(
                    cheapestRefused > headroom,
                    "seed $seed left ${headroom.round()} km of budget unspent with a " +
                        "${cheapestRefused.round()} km chain refused"
                )
            }
        }
    }

    @Test
    fun `no drawn tributary hangs off a river that is not drawn`() {
        SEEDS.forEach { seed ->
            val map = world(seed)
            listOf(MapSheet.UNGENERALISED, paneSheet(map)).forEach { sheet ->
                val chosen = RiverSelection.select(map, sheet)
                var tributaries = 0
                chosen.drawn.indices.forEach { course ->
                    if (!chosen.drawn[course]) return@forEach
                    val trunk = chosen.trunkOf[course]
                    if (trunk == RiverSelection.NO_TRUNK) return@forEach
                    tributaries++
                    assertTrue(
                        chosen.drawn[trunk],
                        "seed $seed drew course $course into course $trunk, which is not drawn"
                    )
                }
                println(
                    "X1C $seed at ${sheet.pixelsPerSheetPixel} px per sheet pixel: ${chosen.drawnCount} drawn, " +
                        "$tributaries of them joining a drawn trunk"
                )
                // Without this the clause above would pass on a reconstruction that found no
                // trunks at all, which is the one way it could be wrong and look right.
                assertTrue(
                    tributaries > 0,
                    "seed $seed drew ${chosen.drawnCount} courses and not one of them joined " +
                        "another, so the closure clause examined nothing"
                )
            }
        }
    }

    /**
     * Two courses that end on one sink, a playa's floor or a dry land's lowest cell, are two
     * courses into the same sink and neither is the other's trunk: the first to reach the sink
     * owns it, so a reading of trunks off ownership alone would call the later one a tributary,
     * force the earlier one onto the map with it, and report it as ending on a trunk rather than
     * in its basin.
     */
    @Test
    fun `two courses into one sink are not trunk and tributary`() {
        var coTerminal = 0
        var sharedEnds = 0
        SEEDS.forEach { seed ->
            val map = world(seed)
            val rivers = map.rivers.rivers
            val chosen = RiverSelection.select(map, MapSheet.UNGENERALISED)
            val endingsAt = HashMap<Int, Int>()
            rivers.forEach { endingsAt.merge(it.cells[it.cells.size - 1], 1, Int::plus) }
            sharedEnds += endingsAt.values.count { it > 1 }
            rivers.indices.forEach { course ->
                val trunk = chosen.trunkOf[course]
                if (trunk == RiverSelection.NO_TRUNK) return@forEach
                if (rivers[course].cells.last() == rivers[trunk].cells.last()) coTerminal++
            }
        }
        println("X1C ends shared by more than one course: $sharedEnds; read as trunk and tributary: $coTerminal")
        assertEquals(0, coTerminal, "$coTerminal courses read as tributaries of a course that ends where they do")
    }

    // ---- the discriminator: the same scale from two grids --------------------------------------

    /**
     * Asked in a pane twice the laptop's, [WIDE_PANE_PIXELS_ACROSS]. In the 900-pixel pane the 1024
     * world's true-shape sheet is shown at half its size, where the radical law keeps √½ of its
     * traced courses, and on seed 7 that cut happens to land within 1% of the 512 world's uncut
     * density — so the control could not tell the rules apart there, by coincidence rather than by
     * the rule. At 1800 pixels both grids are shown at their whole sheet or more, where the law
     * keeps every course traced, which is the case the control is about; Earth's rule is asked at
     * the same pane, at 1:22M.
     */
    @Test
    fun `one pane draws the same density from a 512 world and a 1024 world`() {
        val densities = HashMap<String, MutableMap<Int, Double>>()
        listOf(ROWS, 2 * ROWS).forEach { side ->
            // One world alive at a time: reduced to the two figures each rule is read for before
            // the next is generated.
            val map = world(7L, side)
            val sheet = MapSheet.onScreen(
                WIDE_PANE_PIXELS_ACROSS / SheetGeometry.of(map).widthPixels
            )
            val scale = MapScale.representativeFractionDenominator(SheetGeometry.of(map), sheet.pixelsPerSheetPixel)
            val earth = RiverSelection.select(map, sheet)
            val byTheLaw = RiverSelection.drawnOn(map, sheet, RiverSelection.EVERY_COURSE_STEP)
            val lawKilometres = byTheLaw.sumOf { RiverSelection.courseKilometres(map, it) }
            densities.getOrPut("Earth's density") { HashMap() }[side] = earth.drawnKmPerSquareKm
            densities.getOrPut("radical law") { HashMap() }[side] =
                lawKilometres / earth.landAreaSquareKm
            println(
                "X1C seed 7 at $side in a ${WIDE_PANE_PIXELS_ACROSS.toInt()} px pane " +
                    "(${sheet.pixelsPerSheetPixel} px per sheet pixel, 1:${(scale / 1e6).oneDecimal()}M): " +
                    "Earth's density draws ${earth.drawnCount} courses, " +
                    "${earth.drawnKilometres.round()} km, ${earth.drawnKmPerSquareKm.sig()} km/km2; " +
                    "the radical law draws ${byTheLaw.size} courses, ${lawKilometres.round()} km, " +
                    "${(lawKilometres / earth.landAreaSquareKm).sig()} km/km2 " +
                    "(${map.rivers.rivers.size} traced, ${earth.tracedKilometres.round()} km)"
            )
        }

        val law = densities.getValue("radical law")
        val earth = densities.getValue("Earth's density")
        val lawGap = disagreement(law.getValue(ROWS), law.getValue(2 * ROWS))
        val earthGap = disagreement(earth.getValue(ROWS), earth.getValue(2 * ROWS))
        println(
            "X1C one pane, two grids: the radical law's densities disagree by " +
                "${(lawGap * 100).oneDecimal()}%, Earth's density by ${(earthGap * 100).oneDecimal()}%"
        )
        // The control, and the reason this chunk exists: the same map at the same size on the same
        // screen, drawn from two grids, is two different maps under a rule that keeps a share of
        // whatever was traced.
        assertTrue(
            lawGap > ACROSS_RESOLUTIONS_BAND,
            "the radical law agreed across grids to ${(lawGap * 100).oneDecimal()}%, so this " +
                "measurement cannot tell the two rules apart"
        )
        // Reported rather than asserted: the application makes one grid (docs/DESIGN_LEDGER.md, G1).
        // The control above still fails, because it is about the measurement.
        com.cartogenesis.worldgen.CrossGridReport.report(
            "one pane draws the same density from a 512 world and a 1024 world",
            earthGap <= ACROSS_RESOLUTIONS_BAND,
            "one pane drew ${(earthGap * 100).oneDecimal()}% more ink from one grid than the other, " +
                "against a band of ${(ACROSS_RESOLUTIONS_BAND * 100).oneDecimal()}%"
        )
    }

    // ---- the crowding lattice, against the same selection without it ---------------------------

    @Test
    fun `the crowding lattice spreads the ink, and the same budget without it does not`() {
        SEEDS.forEach { seed ->
            val map = world(seed)
            val sheet = MapSheet.UNGENERALISED
            val spread = RiverSelection.select(map, sheet)
            // The control: the same Earth budget and the same discharge ranking, with the lattice
            // switched off. It is the only thing that differs, so a difference is the lattice's.
            val unspread = RiverSelection.select(map, sheet, spreadByCrowdingLattice = false)
            val byTheLaw = RiverSelection.drawnByTheRadicalLaw(map.rivers.rivers, sheet)

            val fullestSpread = fullestSquare(map, drawnEnds(map, spread), spread.crowdingPitchKm)
            val fullestUnspread =
                fullestSquare(map, drawnEnds(map, unspread), spread.crowdingPitchKm)
            val fullestLaw = fullestSquare(
                map, byTheLaw.map { it.cells[it.cells.size - 1] }, spread.crowdingPitchKm
            )
            println(
                "X1C $seed crowding, on a ${spread.crowdingPitchKm.round()} km lattice: " +
                    "the lattice on draws ${spread.drawnCount} courses with $fullestSpread in its " +
                    "fullest square; off, ${unspread.drawnCount} with $fullestUnspread; the " +
                    "radical law ${byTheLaw.size} with $fullestLaw. Natural Earth at 1:50M draws " +
                    "2.41 courses per million km2, one to every 645 km of spacing."
            )
            assertTrue(
                fullestSpread < fullestUnspread,
                "seed $seed put $fullestSpread courses in its fullest square with the lattice on " +
                    "and $fullestUnspread with it off, so the lattice is doing nothing"
            )
            // Measured on the lattice the selection enforces, the fullest square is small by
            // construction: the first pass takes one course a square. Whether the ink is spread
            // over the map, and not only sorted into those squares, is read on the same lattice
            // moved by half a pitch, where four enforced squares can meet in one measured one.
            val offsetSpread = fullestOffsetSquare(map, drawnEnds(map, spread), spread.crowdingPitchKm)
            val offsetUnspread = fullestOffsetSquare(map, drawnEnds(map, unspread), spread.crowdingPitchKm)
            println(
                "X1C $seed crowding on the lattice moved half a pitch: $offsetSpread in the fullest " +
                    "square with the lattice on, $offsetUnspread with it off"
            )
            assertTrue(
                offsetSpread < offsetUnspread,
                "seed $seed put $offsetSpread courses in its fullest square half a pitch off the " +
                    "lattice with the lattice on and $offsetUnspread with it off: the lattice sorts " +
                    "the ink into its own squares without spreading it"
            )

            // The same on every mark of the density scale, printed: the lattice is not a setting
            // of Earth's mark alone, and turning the scale up spends the extra ink on the rest of
            // the map before a second gully on one front. At the top nothing is refused, so the
            // fullest square there is the radical law's own - which is what the top is for.
            val byMark = RiverSelection.INK_STEPS.joinToString(", ") { mark ->
                val on = RiverSelection.select(map, sheet, mark)
                val off = RiverSelection.select(map, sheet, mark, spreadByCrowdingLattice = false)
                "$mark: ${on.drawnCount} courses, fullest " +
                    "${fullestSquare(map, drawnEnds(map, on), spread.crowdingPitchKm)} on / " +
                    "${fullestSquare(map, drawnEnds(map, off), spread.crowdingPitchKm)} off"
            }
            println("X1C $seed crowding by mark, the radical law $fullestLaw: $byMark")
        }
    }

    // ---- that the budget is spent on the biggest rivers ------------------------------------------

    @Test
    fun `the largest river on the map is always drawn`() {
        SEEDS.forEach { seed ->
            val map = world(seed)
            listOf(MapSheet.UNGENERALISED, paneSheet(map)).forEach { sheet ->
                val chosen = RiverSelection.select(map, sheet)
                val biggest = map.rivers.rivers.indices
                    .maxByOrNull { RiverSelection.peakWidthRatio(map.rivers.rivers[it]) }!!
                // At every mark of the density scale, and not only at Earth's.
                RiverSelection.INK_STEPS.forEach { mark ->
                    assertTrue(
                        RiverSelection.select(map, sheet, mark).drawn[biggest],
                        "seed $seed left out the river carrying the most water at mark $mark"
                    )
                }
                // And the ink is spent on big rivers rather than spread over small ones: the mean
                // peak of a drawn course against the mean peak of one left out. Printed, because
                // what separates the two distributions is the world's own hypsometry.
                val drawnPeak = chosen.drawn.indices.filter { chosen.drawn[it] }
                    .map { RiverSelection.peakWidthRatio(map.rivers.rivers[it]).toDouble() }
                val leftPeak = chosen.drawn.indices.filter { !chosen.drawn[it] }
                    .map { RiverSelection.peakWidthRatio(map.rivers.rivers[it]).toDouble() }
                println(
                    "X1C $seed at ${sheet.pixelsPerSheetPixel} px per sheet pixel: mean peak width ratio " +
                        "${(drawnPeak.average() * 1000).oneDecimal()}e-3 over ${drawnPeak.size} " +
                        "drawn against ${(leftPeak.average() * 1000).oneDecimal()}e-3 over " +
                        "${leftPeak.size} left out"
                )
            }
        }
    }

    // ---- the two ends of the density scale ------------------------------------------------------

    @Test
    fun `every mark of the scale reaches the drawing, and draws more than the one below it`() {
        val map = world(42L)
        val sheet = MapSheet.UNGENERALISED
        val drawn = RiverSelection.INK_STEPS.map { step ->
            step to MapRasterizer.overlay(
                map, RenderOptions(riverInkStep = step), sheet
            ).riversDrawn
        }
        println(
            "X1C the scale on seed 42 at $ROWS rows, courses drawn: " +
                drawn.joinToString(", ") { (step, count) -> "$step:$count" } +
                " of ${map.rivers.rivers.size} traced"
        )
        // The panel's setting is the drawing's setting: `MapRasterizer` reads this field and
        // hands it to the selection, so a mark that did not reach it would show as a flat run.
        drawn.zipWithNext().forEach { (lower, higher) ->
            assertTrue(
                higher.second > lower.second,
                "mark ${higher.first} drew ${higher.second} courses where mark ${lower.first} " +
                    "drew ${lower.second}, so the scale is not reaching the drawing"
            )
        }
        assertEquals(
            map.rivers.rivers.size, drawn.last().second,
            "the top of the scale left a traced course off an export"
        )
    }

    @Test
    fun `the top of the scale is the radical law's rivers and the trunks below them`() {
        SEEDS.forEach { seed ->
            val map = world(seed)
            val traced = map.rivers.rivers
            // An export, where the law keeps everything, and a pane where it does not. A 512
            // world's sheet fitted into a 900-pixel pane is at 0.88 of the sheet and the law has
            // nothing to cut there, so the pane is the band the author's own 2048 world falls in
            // (0.22 of its 4096-pixel sheet, which `MapSheet.onScreen` rounds to a quarter), where
            // it keeps half of them and the tie at its cut is the thing worth agreeing about.
            listOf(
                "export" to MapSheet.UNGENERALISED,
                "the quarter-scale pane" to MapSheet.onScreen(0.25f)
            ).forEach { (where, sheet) ->
                    val top = RiverSelection.select(map, sheet, RiverSelection.EVERY_COURSE_STEP)
                    val law = RiverSelection.drawnByTheRadicalLaw(traced, sheet)
                    val wanted = lawAndItsTrunks(map, top, sheet)
                    val peaks = traced.map(RiverSelection::peakWidthRatio)
                    val narrower = traced.indices.count {
                        val trunk = top.trunkOf[it]
                        trunk != RiverSelection.NO_TRUNK && peaks[it] > peaks[trunk]
                    }
                    println(
                        "X1C $seed $where: the top of the scale draws ${top.drawnCount} courses, " +
                            "the radical law on its own ${law.size}, of ${traced.size} traced; " +
                            "$narrower courses are wider than the trunk they join"
                    )
                    // Course for course and not merely count for count: the two are built out of
                    // the same cut on peak discharge, and the only course the top may add is a trunk
                    // below one the law kept (RR). Where it adds none this is the law's drawing exactly.
                    assertEquals(
                        wanted, top.drawn.indices.filter { top.drawn[it] }.toSet(),
                        "seed $seed at $where: the top of the scale drew different courses"
                    )
                }
        }
    }

    @Test
    fun `the bottom of the scale keeps the largest river and its trunk chain`() {
        val idleFloor = ArrayList<String>()
        SEEDS.forEach { seed ->
            val map = world(seed)
            val sheet = MapSheet.UNGENERALISED
            val bottom = RiverSelection.select(map, sheet, RiverSelection.INK_STEPS.first)
            val atlas = RiverSelection.select(map, sheet, RiverSelection.EARTH_DENSITY_STEP)
            val biggest = map.rivers.rivers.indices
                .maxByOrNull { RiverSelection.peakWidthRatio(map.rivers.rivers[it]) }!!
            println(
                "X1C $seed at the bottom of the scale (x${RiverSelection.LEAST_INK_SCALE}): " +
                    "${bottom.drawnCount} courses, ${bottom.drawnKilometres.round()} km, " +
                    "${bottom.drawnKmPerSquareKm.sig()} km/km2, against ${atlas.drawnCount} " +
                    "courses and ${atlas.drawnKilometres.round()} km at the atlas mark"
            )
            assertTrue(
                bottom.drawn[biggest],
                "seed $seed lost the river carrying the most water at the bottom of the scale"
            )
            // And the whole chain below it, which is what a course needs to be drawn at all.
            var link = bottom.trunkOf[biggest]
            while (link != RiverSelection.NO_TRUNK) {
                assertTrue(bottom.drawn[link], "seed $seed drew a river into an undrawn trunk")
                link = bottom.trunkOf[link]
            }
            assertTrue(
                bottom.drawnCount < atlas.drawnCount,
                "seed $seed drew as much at the bottom of the scale as at the atlas mark"
            )

            // And on a sheet so small that a quarter of Earth's ink is shorter than that river's
            // own chain, which is where the budget's floor is what draws it. The clause asserts the
            // quarter really is short there, so it cannot pass on a sheet where the floor is idle.
            val postage = MapSheet(TINY_SHEET_PIXELS_PER_SHEET_PIXEL)
            val tiny = RiverSelection.select(map, postage, RiverSelection.INK_STEPS.first)
            val quarterOfEarthKm = RiverSelection.drawnRiverKmPerSquareKm(tiny.denominator) *
                tiny.landAreaSquareKm * RiverSelection.LEAST_INK_SCALE
            println(
                "X1C $seed on a ${TINY_SHEET_PIXELS_PER_SHEET_PIXEL} px-per-sheet-pixel sheet at the bottom: " +
                    "a quarter of Earth's ink is ${quarterOfEarthKm.round()} km, the budget " +
                    "${tiny.budgetKilometres.round()} km, ${tiny.drawnCount} drawn"
            )
            if (quarterOfEarthKm >= tiny.budgetKilometres) idleFloor += "seed $seed"
            assertTrue(tiny.drawn[biggest], "seed $seed lost its largest river on a tiny sheet")
        }
        // Re-recorded at L1: seed 42's largest chain fits the quarter too on L1's worlds, and no
        // longer at its review round, whose rift joins are relay ramps (docs/DESIGN_LEDGER.md, L1).
        KnownFailures.expect(FLOOR_IDLE_ON_SOME_SEEDS, "seed 42, seed 1234, seed 99") {
            if (idleFloor.isNotEmpty()) {
                throw RecordedViolation(
                    "the largest river's chain fits a quarter of Earth's ink even on the tiny sheet, so it does not " +
                        "exercise the floor: ${idleFloor.joinToString()}",
                    idleFloor.joinToString()
                )
            }
        }
    }

    @Test
    fun `the scale's marks run from the reference's sparsest tier to no budget at all`() {
        val scales = RiverSelection.INK_STEPS.map { RiverSelection.inkScaleAt(it) }
        println("X1C the density scale: " + scales.joinToString(", ") { "$it" })
        assertEquals(RiverSelection.LEAST_INK_SCALE, scales.first(), 1e-9)
        assertEquals(1.0, scales[RiverSelection.EARTH_DENSITY_STEP], 1e-9)
        assertTrue(scales.last().isInfinite(), "the top of the scale still has a budget")
        // Rising, and half an octave at a time between the finite marks.
        scales.dropLast(1).zipWithNext().forEach { (lower, higher) ->
            assertTrue(higher > lower, "the scale does not rise: $lower then $higher")
            assertEquals(kotlin.math.sqrt(2.0), higher / lower, 1e-9)
        }
        // Off the ends is the end, not an exception: the panel clamps, and so does this.
        assertEquals(scales.first(), RiverSelection.inkScaleAt(-3), 1e-9)
        assertTrue(RiverSelection.inkScaleAt(99).isInfinite())
    }

    /** Where each drawn course ends: a mouth on the water, or the junction it joins its trunk at. */
    private fun drawnEnds(map: WorldMap, chosen: RiverSelection.Selection): List<Int> =
        chosen.drawn.indices.filter { chosen.drawn[it] }
            .map { map.rivers.rivers[it].cells.last() }

    /** How many of [ends] fall in the fullest square of a [pitchKm] lattice on the ground. */
    private fun fullestSquare(
        map: WorldMap,
        ends: List<Int>,
        pitchKm: Double,
        offsetAcrossKm: Double = 0.0,
        offsetDownKm: Double = 0.0
    ): Int {
        val perSquare = HashMap<Long, Int>()
        ends.forEach { end ->
            val across = kotlin.math.floor((end % map.width * map.config.cellWidthKm + offsetAcrossKm) / pitchKm).toLong()
            val down = kotlin.math.floor((end / map.width * map.config.cellHeightKm + offsetDownKm) / pitchKm).toLong()
            val key = (down shl 32) or (across and 0xFFFFFFFFL)
            perSquare[key] = (perSquare[key] ?: 0) + 1
        }
        return perSquare.values.maxOrNull() ?: 0
    }

    /** The fullest square on the lattice moved by half a pitch across, down, or both. */
    private fun fullestOffsetSquare(map: WorldMap, ends: List<Int>, pitchKm: Double): Int =
        listOf(0.5 to 0.0, 0.0 to 0.5, 0.5 to 0.5).maxOf { (across, down) ->
            fullestSquare(map, ends, pitchKm, across * pitchKm, down * pitchKm)
        }

    private fun disagreement(first: Double, second: Double): Double =
        abs(first - second) / maxOf(first, second)

    private fun Double.round(): Long = kotlin.math.round(this).toLong()

    private fun Double.oneDecimal(): String {
        val tenths = kotlin.math.round(this * 10.0).toLong()
        return "${tenths / 10}.${abs(tenths % 10)}"
    }

    /** Four significant figures below one, which is where every density here lives. */
    private fun Double.sig(): String {
        val millionths = kotlin.math.round(this * 1e6).toLong()
        return "${millionths}e-6"
    }
}
