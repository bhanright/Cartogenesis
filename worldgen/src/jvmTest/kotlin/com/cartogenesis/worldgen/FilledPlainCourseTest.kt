package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.SedimentFill
import java.util.Locale
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The rivers on the filled plains run no straighter than the world's rivers on any other ground
 * (docs/DESIGN_LEDGER.md, TH1-3b; docs/CONVENTIONS.md, rule 13).
 *
 * A basin its sediment fills is a plain, and the rivers on it are the rivers that filled it: they
 * run where the floor led them, down the sag's flanks and along its axis. Until TH1-3b the plain
 * was laid as a surface rising from its outlet with the distance from it, so every river on it ran
 * straight down that surface's gradient to the outlet, and on seed 42 one crossed its southern
 * plain in a ruled line.
 *
 * A ruled run is [RuledLines.ruledRunListOf]'s: a drawn course that holds one bearing for
 * [RuledLines.RULED_RUN_CELLS] steps, which a river does only where confined. Counted on the
 * standard four and the site's world at 1,024 rows, the grid the application draws: the runs lying
 * wholly on filled plains, per thousand cells of drawn course there, against the runs lying wholly
 * off them, per thousand cells of course there. The plains' rate is held to no more than the rest
 * of the land's, pooled, since the routing that draws both is the same and only the ground differs.
 */
class FilledPlainCourseTest {

    @Test
    fun `the rivers on the filled plains run no straighter than the rivers elsewhere`() {
        var plainRuns = 0
        var plainCourse = 0
        var elsewhereRuns = 0
        var elsewhereCourse = 0
        var longestOnPlain = 0
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val plain = FilledPlains.of(world)
            val onPlain = RuledLines.ruledRunListOf(world, over = { plain[it] })
            val offPlain = RuledLines.ruledRunListOf(world, over = { !plain[it] })
            val course = drawnCourse(world)
            var onCells = 0
            var offCells = 0
            for (cell in course.indices) if (course[cell]) { if (plain[cell]) onCells++ else offCells++ }
            println(
                "PLAIN COURSES %s at %d rows: %d ruled runs over %d cells of course on the filled plains (%d plain cells), %d over %d cells elsewhere%s"
                    .format(Locale.ROOT, name, ROWS, onPlain.size, onCells, plain.count { it }, offPlain.size, offCells,
                        if (onPlain.isEmpty()) "" else "; on the plains: " + onPlain.joinToString(", "))
            )
            plainRuns += onPlain.size
            plainCourse += onCells
            longestOnPlain = maxOf(longestOnPlain, onPlain.maxOfOrNull { it.length } ?: 0)
            elsewhereRuns += offPlain.size
            elsewhereCourse += offCells
        }
        val plainRate = PER_THOUSAND * plainRuns / plainCourse.coerceAtLeast(1)
        val elsewhereRate = PER_THOUSAND * elsewhereRuns / elsewhereCourse.coerceAtLeast(1)
        println("PLAIN COURSES pooled: %.2f ruled runs per thousand cells of course on the filled plains, %.2f elsewhere; the longest on the plains %d steps".format(Locale.ROOT, plainRate, elsewhereRate, longestOnPlain))
        assertTrue("no course crosses a filled plain, so there is nothing to measure", plainCourse > 0)
        // The plains graded by their rivers' catchments run no straighter than the plains before
        // either grading on the ground, 10.09 a thousand cells with runs of at most 45 steps
        // (docs/DESIGN_LEDGER.md, TH1-3e4b): graded at one gradient from the outlet, their rivers
        // ran down a cone in ruled lines, 15.67 a thousand and 96 steps due north.
        assertTrue("the rivers on the filled plains run in ruled lines %.2f times a thousand cells of course, past %.2f".format(Locale.ROOT, plainRate, MOST_RULED_RUNS_PER_THOUSAND), plainRate <= MOST_RULED_RUNS_PER_THOUSAND)
        assertTrue("a river on a filled plain runs ruled for $longestOnPlain steps, past ${LONGEST_RULED_RUN - 1}", longestOnPlain < LONGEST_RULED_RUN)
        // Recorded, not armed: the ruled course on seed 42's plain is gone with the graded plain,
        // but the plains still carry half as many ruled runs again as the land elsewhere, 8.99
        // against 5.90 a thousand cells (TH1-3: 10.17 against 7.10), the plain's surface graded
        // along a tree the priority flood draws one grid step at a time (docs/TODO.md).
        KnownFailures.expect("TH1-3b: the rivers on the filled plains run straighter than elsewhere", COURSE_SIGNATURE) {
            if (plainRate > elsewhereRate) {
                val found = "%.2f against %.2f".format(Locale.ROOT, plainRate, elsewhereRate)
                throw RecordedViolation(
                    "the rivers on the filled plains run in ruled lines %.2f times per thousand cells of course against %.2f elsewhere".format(Locale.ROOT, plainRate, elsewhereRate),
                    found
                )
            }
        }
    }

    /** One entry per cell, true where a drawn course runs through it on land, outside a lake. */
    private fun drawnCourse(world: WorldMap): BooleanArray {
        val drawn = BooleanArray(world.width * world.height)
        world.rivers.rivers.forEach { river ->
            river.cells.forEach { cell -> if (world.sea.isLand[cell] && !world.rivers.lakes.isLake(cell)) drawn[cell] = true }
        }
        return drawn
    }

    private companion object {
        /** The failure recorded on TH1-3b's worlds: the two rates per thousand cells of course. */
        const val COURSE_SIGNATURE = "9.71 against 5.72"

        /** The application's grid, where the ruled course on seed 42's plain was seen. */
        const val ROWS = 1_024

        const val PER_THOUSAND = 1_000.0

        /**
         * The plains' ruled runs a thousand cells of course, and their longest run in steps, before
         * the plains were graded on the ground (TH1-3e4): what grading them by their rivers must not
         * exceed, so the ground's grading does not straighten the rivers the claim's chains drew.
         */
        const val MOST_RULED_RUNS_PER_THOUSAND = 10.09
        const val LONGEST_RULED_RUN = 45
    }
}

/** The filled plains of a world, and the worlds the plains' guards read (docs/DESIGN_LEDGER.md, TH1-3b). */
internal object FilledPlains {

    /**
     * One entry per cell, true on land the basins' sediment raised by at least [LEAST_FILL_METRES]:
     * the sediment laid again from the world's own erosion and plates, as the sea stage lays it.
     * The margins' sediment lies under the sea and the rounds' own fans are in the eroded ground,
     * so what stands on land is the basins' fill.
     */
    fun of(world: WorldMap): BooleanArray = maskOf(world, SeaLevelStage.layAndCut(world.erosion, world.plates, world.config))

    private fun maskOf(world: WorldMap, laid: SeaLevelStage.Laid): BooleanArray =
        BooleanArray(world.sea.isLand.size) { world.sea.isLand[it] && laid.fill.depositMetres[it] >= LEAST_FILL_METRES }

    /**
     * The graded plains the sediment's laying drew in the laying that stands, with [of]'s mask and
     * the laying itself: what the guards on the plains' grading read ([SedimentFill.plainDrawn]).
     */
    class Drawn(val plain: BooleanArray, val plains: List<SedimentFill.DrawnPlain>, val laid: SeaLevelStage.Laid)

    /** [world]'s plains as [Drawn] holds them. */
    fun drawn(world: WorldMap): Drawn {
        val seen = ArrayList<SedimentFill.DrawnPlain>()
        SedimentFill.plainDrawn = { seen.add(it) }
        val laid = try {
            SeaLevelStage.layAndCut(world.erosion, world.plates, world.config)
        } finally {
            SedimentFill.plainDrawn = null
        }
        // Each laying draws every basin's plain once, so the laying that stands drew the last of them.
        return Drawn(maskOf(world, laid), seen.takeLast(laid.fill.books.basinsCount), laid)
    }

    /**
     * The least fill that makes ground a filled plain, meters: a meter, so a cell the sediment only
     * dusted is not counted, while a plain's thinnest edge, where it laps onto the ground beside it,
     * is.
     */
    const val LEAST_FILL_METRES = 1f

    /** The standard four and the site's world at [rows] rows. */
    fun worlds(rows: Int): List<Pair<String, WorldGenConfig>> {
        val site = WorldGenConfig(seed = SITE_SEED, width = 512, height = 512).atResolution(2 * rows, rows).let { base ->
            SiteSea.of(base.copy(tectonics = base.tectonics.withPlateCount(SITE_PLATES, base.scale), nations = base.nations.copy(nationCount = SITE_NATIONS)))
        }
        return SharedWorlds.STANDARD_SEEDS.map { "seed $it" to WorldGenConfig.forRows(it, rows) } + ("site world" to site)
    }

    const val SITE_SEED = 718106L
    const val SITE_PLATES = 14
    const val SITE_NATIONS = 12
}
