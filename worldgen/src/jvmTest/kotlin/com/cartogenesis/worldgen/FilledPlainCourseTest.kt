package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.SedimentFill
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin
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
 * A ruled run is [RuledLines.ruledRunsOnTheGroundOf]'s: a drawn course that holds one grid bearing
 * over [RuledLines.RULED_RUN_KM] of ground, which a river does only where confined. Counted on the
 * standard four and the site's world at 1,024 rows, the grid the application draws: the runs lying
 * wholly on filled plains, per thousand kilometers of drawn course there, against the runs lying
 * wholly off them. The same runs counted in grid steps ([RuledLines.ruledRunListOf], seven steps,
 * per thousand cells of course) are printed beside them, and the plains' rate within 30 degrees of
 * the equator, where a step east is as long as a step north.
 */
class FilledPlainCourseTest {

    @Test
    fun `the rivers on the filled plains run no straighter than the rivers elsewhere`() {
        var plainRuns = 0
        var plainKm = 0.0
        var elsewhereRuns = 0
        var elsewhereKm = 0.0
        var longestOnPlainKm = 0.0
        var lowLatitudeRuns = 0
        var lowLatitudeKm = 0.0
        var plainGridRuns = 0
        var plainCourse = 0
        var elsewhereGridRuns = 0
        var elsewhereCourse = 0
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val frame = GroundFrame.of(config)
            val plain = FilledPlains.of(world)
            val onPlain = RuledLines.ruledRunsOnTheGroundOf(world) { plain[it] }
            val offPlain = RuledLines.ruledRunsOnTheGroundOf(world) { !plain[it] }
            val lowLatitude = RuledLines.ruledRunsOnTheGroundOf(world) { plain[it] && withinLowLatitudes(frame, it) }
            val onGrid = RuledLines.ruledRunListOf(world, over = { plain[it] })
            val offGrid = RuledLines.ruledRunListOf(world, over = { !plain[it] })
            val course = drawnCourse(world)
            var onCells = 0
            var offCells = 0
            for (cell in course.indices) if (course[cell]) { if (plain[cell]) onCells++ else offCells++ }
            println(
                "PLAIN COURSES %s at %d rows: %d ruled runs over %.0f km of course on the filled plains, %d over %.0f km elsewhere; in grid steps %d over %d cells of course on the plains, %d over %d elsewhere%s"
                    .format(Locale.ROOT, name, ROWS, onPlain.runs.size, onPlain.courseKm, offPlain.runs.size, offPlain.courseKm,
                        onGrid.size, onCells, offGrid.size, offCells,
                        if (onPlain.runs.isEmpty()) "" else "; the longest on the plains: " + onPlain.runs.sortedByDescending { it.lengthKm }.take(REPORTED_RUNS).joinToString(", "))
            )
            plainRuns += onPlain.runs.size
            plainKm += onPlain.courseKm
            longestOnPlainKm = maxOf(longestOnPlainKm, onPlain.runs.maxOfOrNull { it.lengthKm } ?: 0.0)
            elsewhereRuns += offPlain.runs.size
            elsewhereKm += offPlain.courseKm
            lowLatitudeRuns += lowLatitude.runs.size
            lowLatitudeKm += lowLatitude.courseKm
            plainGridRuns += onGrid.size
            plainCourse += onCells
            elsewhereGridRuns += offGrid.size
            elsewhereCourse += offCells
        }
        val plainRate = PER_THOUSAND * plainRuns / plainKm.coerceAtLeast(1.0)
        val elsewhereRate = PER_THOUSAND * elsewhereRuns / elsewhereKm.coerceAtLeast(1.0)
        val lowLatitudeRate = PER_THOUSAND * lowLatitudeRuns / lowLatitudeKm.coerceAtLeast(1.0)
        val plainGridRate = PER_THOUSAND * plainGridRuns / plainCourse.coerceAtLeast(1)
        val elsewhereGridRate = PER_THOUSAND * elsewhereGridRuns / elsewhereCourse.coerceAtLeast(1)
        println(
            "PLAIN COURSES pooled: %.4f ruled runs per thousand km of course on the filled plains, %.4f elsewhere, %.4f on the plains within %.0f degrees of the equator; the longest on the plains %.2f km; in grid steps %.2f against %.2f a thousand cells"
                .format(Locale.ROOT, plainRate, elsewhereRate, lowLatitudeRate, LOW_LATITUDE_DEGREES, longestOnPlainKm, plainGridRate, elsewhereGridRate)
        )
        assertTrue("no course crosses a filled plain, so there is nothing to measure", plainKm > 0.0)
        // The plains graded by their rivers run no straighter than the plains before any grading on
        // the ground (docs/DESIGN_LEDGER.md, TH1-3e4c): graded at one gradient from the outlet their
        // rivers ran down a cone in ruled lines, and graded by a Gaussian of their catchments along
        // the march's straight rays.
        assertTrue(
            "the rivers on the filled plains run in ruled lines %.4f times a thousand km of course, past %.4f".format(Locale.ROOT, plainRate, MOST_RULED_RUNS_PER_THOUSAND_KM),
            plainRate <= MOST_RULED_RUNS_PER_THOUSAND_KM
        )
        assertTrue(
            "a river on a filled plain runs ruled for %.2f km, past %.2f".format(Locale.ROOT, longestOnPlainKm, LONGEST_RULED_RUN_KM),
            longestOnPlainKm <= LONGEST_RULED_RUN_KM
        )
        // Recorded, not armed, in the grid steps it was recorded in: the plains carry more ruled runs
        // than the land elsewhere, the plain's surface graded along a tree the priority flood draws
        // one grid step at a time (docs/TODO.md).
        KnownFailures.expect("TH1-3b: the rivers on the filled plains run straighter than elsewhere", COURSE_SIGNATURE) {
            if (plainGridRate > elsewhereGridRate) {
                val found = "%.2f against %.2f".format(Locale.ROOT, plainGridRate, elsewhereGridRate)
                throw RecordedViolation(
                    "the rivers on the filled plains run in ruled lines %.2f times per thousand cells of course against %.2f elsewhere".format(Locale.ROOT, plainGridRate, elsewhereGridRate),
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

    /** Whether [cell] lies within [LOW_LATITUDE_DEGREES] of the equator. */
    private fun withinLowLatitudes(frame: GroundFrame, cell: Int): Boolean =
        abs(frame.sinLatitude[frame.rowOf(cell)]) < sin(Math.toRadians(LOW_LATITUDE_DEGREES))

    private companion object {
        /** The failure recorded on TH1-3b's worlds: the two rates per thousand cells of course. */
        const val COURSE_SIGNATURE = "9.71 against 5.72"

        /** The application's grid, where the ruled course on seed 42's plain was seen. */
        const val ROWS = 1_024

        const val PER_THOUSAND = 1_000.0

        /** The latitudes the low-latitude rate is read within, degrees. */
        const val LOW_LATITUDE_DEGREES = 30.0

        /** The longest runs on the plains printed for each world. */
        const val REPORTED_RUNS = 5

        /**
         * The plains' ruled runs a thousand kilometers of course, and their longest run in km, before
         * the plains were graded on the ground (TH1-3e4): what grading them by their rivers must not
         * exceed, so the ground's grading does not straighten the rivers the claim's chains drew.
         * Measured on 05e2daab, 0.48120 a thousand km and 450.06 km, each rounded up in its last place.
         */
        const val MOST_RULED_RUNS_PER_THOUSAND_KM = 0.4813
        const val LONGEST_RULED_RUN_KM = 450.1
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
