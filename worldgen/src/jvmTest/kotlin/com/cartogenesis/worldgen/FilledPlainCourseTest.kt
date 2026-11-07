package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.FlowRouting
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
 *
 * What is held is the plains' interior ([PlainCourseClasses]): each run is put in the class most of
 * its cells are in, a valley the plain backfills (a finger, straight because the eroded valley is),
 * the plain's own ground within two cells of ground off it (its edge, where the cover stops against
 * the ground's own rise), or its own ground further in (its interior), where the grading alone
 * decides the course. The rate is each class's runs a thousand km of its own course. A flatter plain
 * backfills further up its valleys, so a right grading moves the fingers and the edges while it
 * removes the interior's chords, and the rate over every class cannot judge it; that rate, the
 * fingers' and the edges' are printed (docs/DESIGN_LEDGER.md, TH1-3e4d).
 *
 * The clauses on the interior, each run whatever the others find, so that one failing hides none:
 * - **Within 60 degrees of the equator**, its rate and its longest run, against 05e2daab's: held.
 * - **Pooled over every latitude**, its rate against 05e2daab's, and its longest run anywhere
 *   against the bar held within 60 degrees: held.
 * - **From 60 to 75 degrees and poleward of 75**, its rate against 05e2daab's own in each band:
 *   held. These were the river stage's router's, which routed every row on the equator's step east,
 *   so a fall east or west read up to twenty times too gentle near the poles and the polar runs ran
 *   down the meridians; routed on each row's own steps they are a river's again
 *   (docs/DESIGN_LEDGER.md, R1 row steps). The polar runs are listed with their places.
 * - **In grid steps**, the plains' rate against the land's elsewhere: a known failure since TH1-3b.
 *
 * Beside them the holds are printed, not asserted: the rate within 30 degrees and from 30 to 60,
 * and the trunks' runs, each against R1's base within two of its between-world errors.
 */
class FilledPlainCourseTest {

    @Test
    fun `the rivers on the filled plains run no straighter than the rivers elsewhere`() {
        val classes = PlainCourseClasses()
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
        val perWorld = ArrayList<Pair<String, PlainCourseClasses>>()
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
            val worldClasses = PlainCourseClasses.of(name, world, FilledPlains.drawn(world))
            println("PLAIN COURSE CLASSES %s at %d rows: %s".format(Locale.ROOT, name, ROWS, worldClasses))
            println("PLAIN COURSE BANDS %s at %d rows: %s".format(Locale.ROOT, name, ROWS, bandsOf(worldClasses)))
            classes.add(worldClasses)
            perWorld.add(name to worldClasses)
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
        println("PLAIN COURSE CLASSES pooled: $classes")
        println("PLAIN COURSES pooled against the plains before any grading on the ground: %.4f a thousand km (05e2daab %.4f), the longest %.2f km (%.2f)".format(
            Locale.ROOT, plainRate, POOLED_BEFORE_THE_GROUND_PER_THOUSAND_KM, longestOnPlainKm, POOLED_LONGEST_BEFORE_THE_GROUND_KM))
        classes.polarRuns(REPORTED_POLAR_RUNS).forEach { println("PLAIN COURSE POLAR INTERIOR RUN $it") }
        assertTrue("no course crosses a filled plain, so there is nothing to measure", plainKm > 0.0)
        // The plains graded by their channels run no straighter through their interiors than the
        // plains before any grading on the ground (docs/DESIGN_LEDGER.md, TH1-3e4c and TH1-3e4d):
        // graded at one gradient from the outlet their rivers ran down a cone in ruled lines, graded
        // by a Gaussian of their catchments along the march's straight rays, and graded as the least
        // path from the outlet across the chords of the floor's bends. Every clause runs, and what
        // each finds is gathered, so a failing clause hides none after it.
        val complaints = ArrayList<String>()
        val heldRate = classes.rateWithin(PlainCourseClasses.INTERIOR, HELD_LATITUDE_DEGREES)
        println("PLAIN COURSE INTERIOR within %.0f degrees: %.4f a thousand km (05e2daab %.4f)".format(Locale.ROOT, HELD_LATITUDE_DEGREES, heldRate, MOST_HELD_INTERIOR_RUNS_PER_THOUSAND_KM))
        if (heldRate > MOST_HELD_INTERIOR_RUNS_PER_THOUSAND_KM) {
            complaints.add(
                "the rivers through the filled plains' interiors within %.0f degrees of the equator run in ruled lines %.4f times a thousand km of course, past %.4f".format(
                    Locale.ROOT, HELD_LATITUDE_DEGREES, heldRate, MOST_HELD_INTERIOR_RUNS_PER_THOUSAND_KM)
            )
        }
        val longestInterior = classes.longestWithin(PlainCourseClasses.INTERIOR, HELD_LATITUDE_DEGREES)
        if (longestInterior > LONGEST_INTERIOR_RUN_KM) {
            complaints.add(
                "a river through a filled plain's interior within %.0f degrees of the equator runs ruled for %.2f km, past %.2f".format(
                    Locale.ROOT, HELD_LATITUDE_DEGREES, longestInterior, LONGEST_INTERIOR_RUN_KM)
            )
        }
        // Pooled over every latitude, and by the two polar bands: the interior's rate against
        // 05e2daab's, and its longest run anywhere against the bar held within 60 degrees. The polar
        // runs were the river stage's router's, which routed every row on the equator's step east
        // (docs/DESIGN_LEDGER.md, R1 row steps).
        val interiorRate = classes.rate(PlainCourseClasses.INTERIOR)
        println("PLAIN COURSE INTERIOR pooled: %.4f a thousand km (05e2daab %.4f); by band %s".format(
            Locale.ROOT, interiorRate, MOST_INTERIOR_RUNS_PER_THOUSAND_KM, bandsOf(classes)))
        if (interiorRate > MOST_INTERIOR_RUNS_PER_THOUSAND_KM) {
            complaints.add(
                "the rivers through the filled plains' interiors run in ruled lines %.4f times a thousand km of course over every latitude, past %.4f".format(
                    Locale.ROOT, interiorRate, MOST_INTERIOR_RUNS_PER_THOUSAND_KM)
            )
        }
        for ((band, bar) in POLAR_BAND_BARS) {
            val rate = classes.rateInBand(PlainCourseClasses.INTERIOR, band)
            if (rate > bar) {
                complaints.add(
                    "the rivers through the filled plains' interiors %s run in ruled lines %.4f times a thousand km of course, past 05e2daab's %.4f".format(
                        Locale.ROOT, bandName(band), rate, bar)
                )
            }
        }
        val longestAnywhere = classes.longest(PlainCourseClasses.INTERIOR)
        if (longestAnywhere > LONGEST_INTERIOR_RUN_KM) {
            complaints.add(
                "a river through a filled plain's interior runs ruled for %.2f km, past %.2f".format(Locale.ROOT, longestAnywhere, LONGEST_INTERIOR_RUN_KM)
            )
        }
        reportHolds(classes, perWorld)
        // Recorded, not armed, in the grid steps it was recorded in: the plains carry more ruled runs
        // than the land elsewhere, the plain's surface graded along a tree the priority flood draws
        // one grid step at a time (docs/TODO.md).
        complaints.addAll(failureOf {
            KnownFailures.expect("TH1-3b: the rivers on the filled plains run straighter than elsewhere", COURSE_SIGNATURE) {
                if (plainGridRate > elsewhereGridRate) {
                    val found = "%.2f against %.2f".format(Locale.ROOT, plainGridRate, elsewhereGridRate)
                    throw RecordedViolation(
                        "the rivers on the filled plains run in ruled lines %.2f times per thousand cells of course against %.2f elsewhere".format(Locale.ROOT, plainGridRate, elsewhereGridRate),
                        found
                    )
                }
            }
        })
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())
    }

    /** Each band's interior rate, runs and course, as the report prints them. */
    private fun bandsOf(classes: PlainCourseClasses): String = (0 until PlainCourseClasses.BANDS).joinToString("; ") { band ->
        "%s %.4f (%d runs over %.0f km)".format(Locale.ROOT, bandName(band), classes.rateInBand(PlainCourseClasses.INTERIOR, band),
            classes.runsInBand(PlainCourseClasses.INTERIOR, band), classes.courseKmInBand(PlainCourseClasses.INTERIOR, band))
    }

    private fun bandName(band: Int): String = "%.0f to %.0f degrees".format(
        Locale.ROOT, PlainCourseClasses.BAND_EDGES_DEGREES[band], PlainCourseClasses.BAND_EDGES_DEGREES[band + 1])

    /**
     * The holds, printed and not asserted (docs/DESIGN_LEDGER.md, R1 row steps): the interior's rate within 30
     * degrees and from 30 to 60, and its trunks' runs and ground, each against the figure R1's base
     * read, within two of the base's between-world standard errors. Runs within one world share its
     * plains and its rivers, so they are not independent events and a Poisson error from their count
     * would be too narrow; the error is the five worlds' spread instead, over the square root of five
     * for a rate (a mean of the worlds') and times it for a count (their sum). A hold passes on the
     * base by construction; one that moves past its band is a change to trace and report, not a
     * regression this test decides.
     */
    private fun reportHolds(classes: PlainCourseClasses, perWorld: List<Pair<String, PlainCourseClasses>>) {
        val interior = PlainCourseClasses.INTERIOR
        fun hold(what: String, pooled: Double, perWorldFigures: List<Double>, summed: Boolean, base: Double, baseError: Double) {
            val error = betweenWorldErrorOf(perWorldFigures, summed)
            val within = kotlin.math.abs(pooled - base) <= HOLD_ERRORS * baseError
            println("PLAIN COURSE HOLD %s: %.4f pooled (per world %s, between-world error %.4f) against the base's %.4f, within %.1f of its %.4f: %s".format(
                Locale.ROOT, what, pooled, perWorldFigures.joinToString("/") { "%.4f".format(Locale.ROOT, it) }, error, base, HOLD_ERRORS, baseError,
                if (within) "held" else "MOVED PAST THE HOLD, to trace"))
        }
        for (band in 0..1) {
            hold("interior " + bandName(band), classes.rateInBand(interior, band), perWorld.map { it.second.rateInBand(interior, band) }, false,
                BASE_LOW_LATITUDE_RATES[band], BASE_LOW_LATITUDE_ERRORS[band])
        }
        hold("trunk runs", classes.trunkRuns(interior).toDouble(), perWorld.map { it.second.trunkRuns(interior).toDouble() }, true, BASE_TRUNK_RUNS, BASE_TRUNK_RUNS_ERROR)
        hold("trunk km", classes.trunkKm(interior), perWorld.map { it.second.trunkKm(interior) }, true, BASE_TRUNK_KM, BASE_TRUNK_KM_ERROR)
    }

    /**
     * The standard error of a figure pooled over [figures], one a world, from their sample spread:
     * of their mean, or of their sum where [summed].
     */
    private fun betweenWorldErrorOf(figures: List<Double>, summed: Boolean): Double {
        if (figures.size < 2) return 0.0
        val mean = figures.average()
        val variance = figures.sumOf { (it - mean) * (it - mean) } / (figures.size - 1)
        return if (summed) kotlin.math.sqrt(variance * figures.size) else kotlin.math.sqrt(variance / figures.size)
    }

    /** What [clause] failed with, as one complaint, or none where it passed. */
    private fun failureOf(clause: () -> Unit): List<String> =
        try {
            clause()
            emptyList()
        } catch (failure: AssertionError) {
            listOf(failure.message ?: failure.toString())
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
        /** The failure recorded on TH1-3b's worlds: the two rates per thousand cells of course, as CP2's worlds over the history CA1b and BR1 left read them. */
        const val COURSE_SIGNATURE = "10.88 against 7.97"


        /** The application's grid, where the ruled course on seed 42's plain was seen. */
        const val ROWS = 1_024

        const val PER_THOUSAND = 1_000.0

        /** The latitudes the low-latitude rate is read within, degrees. */
        const val LOW_LATITUDE_DEGREES = 30.0

        /** The longest runs on the plains printed for each world. */
        const val REPORTED_RUNS = 5

        /**
         * The plains' ruled runs a thousand kilometers of course, and their longest run in km, before
         * the plains were graded on the ground (TH1-3e4), pooled over every class: printed beside the
         * interior's, not held. Measured on 05e2daab, 0.48120 a thousand km and 450.06 km.
         */
        const val POOLED_BEFORE_THE_GROUND_PER_THOUSAND_KM = 0.4812
        const val POOLED_LONGEST_BEFORE_THE_GROUND_KM = 450.06

        /**
         * The interior's ruled runs a thousand kilometers of its own course over every latitude, and its
         * longest run within [HELD_LATITUDE_DEGREES] of the equator, km, before the plains were graded on
         * the ground (TH1-3e4): what grading them by their channels must not exceed. Measured on
         * 05e2daab with [PlainCourseClasses], 788 runs over 935,859 km and 394.13 km, and set at 0.8420
         * and 394.1 km (docs/DESIGN_LEDGER.md, TH1-3e4d). TH1-3e4c's least-path grading read 1.3785 and
         * 467.2 km.
         */
        const val MOST_INTERIOR_RUNS_PER_THOUSAND_KM = 0.8420
        const val LONGEST_INTERIOR_RUN_KM = 394.1

        /**
         * The interior's ruled runs a thousand km of its own course from 60 to 75 degrees and poleward
         * of 75, before the plains were graded on the ground: 05e2daab's own bands, 1.546 and 1.237,
         * what the bands may not exceed now the rivers are routed on each row's own steps
         * (docs/DESIGN_LEDGER.md, R1 row steps). On the sheet's router they read 1.854 and 1.682.
         */
        val POLAR_BAND_BARS = listOf(2 to 1.546, 3 to 1.237)

        /** How many of the base's between-world standard errors a hold may move. */
        const val HOLD_ERRORS = 2.0

        /**
         * The holds' figures on R1's base, 89562028, every router on the equator's step east, and their
         * between-world standard errors, read by this test there: the interior's rate within 30 degrees
         * (297 runs over 449,629 km) and from 30 to 60 (124 over 213,160), each world's rate's spread
         * over the root of five; and its trunks' runs and their ground in km, summed over the five,
         * whose error is the spread times the root of five, wide because the site's world carries 81
         * of the 193.
         */
        val BASE_LOW_LATITUDE_RATES = doubleArrayOf(0.6605, 0.5817)
        val BASE_LOW_LATITUDE_ERRORS = doubleArrayOf(0.0496, 0.0676)
        const val BASE_TRUNK_RUNS = 193.0
        const val BASE_TRUNK_RUNS_ERROR = 53.16
        const val BASE_TRUNK_KM = 33_309.3
        const val BASE_TRUNK_KM_ERROR = 8_833.8

        /**
         * The interior's ruled runs a thousand kilometers of its own course within [HELD_LATITUDE_DEGREES]
         * of the equator, a run in its first cell's latitude and a step in its first cell's, before the
         * plains were graded on the ground: measured on 05e2daab with [PlainCourseClasses]' classes,
         * 485 runs over 728,021 km, 0.6662. TH1-3e4c's least-path grading read 1.306 (790 over 605,029 km).
         */
        const val MOST_HELD_INTERIOR_RUNS_PER_THOUSAND_KM = 0.6662

        /**
         * The latitudes the interior's rate and its longest run were first held within, degrees: 60,
         * where 05e2daab's bars were measured. Poleward of them each band has its own bar
         * ([POLAR_BAND_BARS]), and the polar runs are listed.
         */
        const val HELD_LATITUDE_DEGREES = 60.0

        /** The polar interior runs listed. */
        const val REPORTED_POLAR_RUNS = 8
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

/**
 * The filled plains' drawn courses by where they run ([FilledPlainCourseTest]): each step of a drawn
 * course with both ends on the plains, put in the class of the cell it leaves, and each ruled run
 * ([RuledLines.RULED_RUN_KM] of one grid bearing) in the class most of its cells are in. The classes:
 * a valley cell the plain backfills ([FINGER]); the plain's own cell within [EDGE_CELLS] cells
 * (chessboard) of ground off the plain ([EDGE]); its own cell further in ([INTERIOR]).
 */
internal class PlainCourseClasses {
    private val runs = IntArray(CLASSES)
    private val courseKm = DoubleArray(CLASSES)
    private val longestKm = DoubleArray(CLASSES)
    private val listed = ArrayList<Run>()

    /** Each class's course within [POLAR_DEGREES] of the equator, km, a step by the cell it leaves. */
    private val courseKmWithinPolar = DoubleArray(CLASSES)

    /** Each class's course in each band of [BAND_EDGES_DEGREES], km, a step by the latitude of the cell it leaves. */
    private val courseKmByBand = Array(CLASSES) { DoubleArray(BANDS) }

    /**
     * One counted run: its world, first cell, bearing, ground, class, its first cell's latitude, and
     * whether the river stage's routing drains [TRUNK_KM2] or more to its first cell (a trunk's run).
     */
    class Run(val world: String, val cellsAcross: Int, val start: Int, val east: Int, val south: Int, val km: Double, val kind: Int, val latitudeDegrees: Double, val trunk: Boolean = false) {
        override fun toString(): String = "%s: %.0f km from (%d,%d) at %.1f degrees, bearing (%d,%d), %s%s".format(
            Locale.ROOT, world, km, start % cellsAcross, start / cellsAcross, latitudeDegrees, east, south, NAMES[kind], if (trunk) ", a trunk's" else "")
    }

    fun add(other: PlainCourseClasses) {
        for (kind in 0 until CLASSES) {
            runs[kind] += other.runs[kind]
            courseKm[kind] += other.courseKm[kind]
            longestKm[kind] = maxOf(longestKm[kind], other.longestKm[kind])
            courseKmWithinPolar[kind] += other.courseKmWithinPolar[kind]
            for (band in 0 until BANDS) courseKmByBand[kind][band] += other.courseKmByBand[kind][band]
        }
        listed.addAll(other.listed)
    }

    /**
     * [kind]'s runs a thousand km of its own course in band [band] of [BAND_EDGES_DEGREES], a run by
     * its first cell's latitude and a step by the latitude of the cell it leaves.
     */
    fun rateInBand(kind: Int, band: Int): Double =
        PER_THOUSAND_KM * runsInBand(kind, band) / courseKmByBand[kind][band].coerceAtLeast(1.0)

    /** [kind]'s runs whose first cell lies in band [band]. */
    fun runsInBand(kind: Int, band: Int): Int = listed.count { it.kind == kind && bandOf(it.latitudeDegrees) == band }

    /** [kind]'s course in band [band], km. */
    fun courseKmInBand(kind: Int, band: Int): Double = courseKmByBand[kind][band]

    /** [kind]'s longest run at any latitude, km. */
    fun longest(kind: Int): Double = longestKm[kind]

    /** [kind]'s runs that are a trunk's ([Run.trunk]). */
    fun trunkRuns(kind: Int): Int = listed.count { it.kind == kind && it.trunk }

    /** The ground of [kind]'s runs that are a trunk's, km. */
    fun trunkKm(kind: Int): Double = listed.filter { it.kind == kind && it.trunk }.sumOf { it.km }

    /** [kind]'s runs a thousand km of its own course. */
    fun rate(kind: Int): Double = PER_THOUSAND_KM * runs[kind] / courseKm[kind].coerceAtLeast(1.0)

    /**
     * [kind]'s runs a thousand km of its own course within [degrees] of the equator, a run by its first
     * cell's latitude and a step by the latitude of the cell it leaves. Only [POLAR_DEGREES] is kept.
     */
    fun rateWithin(kind: Int, degrees: Double): Double {
        require(degrees == POLAR_DEGREES) { "the course is kept within $POLAR_DEGREES degrees only, not $degrees" }
        val runsWithin = listed.count { it.kind == kind && abs(it.latitudeDegrees) < degrees }
        return PER_THOUSAND_KM * runsWithin / courseKmWithinPolar[kind].coerceAtLeast(1.0)
    }

    /** [kind]'s longest run whose first cell lies within [degrees] of the equator, km. */
    fun longestWithin(kind: Int, degrees: Double): Double = listed.filter { it.kind == kind && abs(it.latitudeDegrees) < degrees }.maxOfOrNull { it.km } ?: 0.0

    /** The [count] longest interior runs poleward of 60 degrees. */
    fun polarRuns(count: Int): List<Run> = listed.filter { it.kind == INTERIOR && abs(it.latitudeDegrees) >= POLAR_DEGREES }.sortedByDescending { it.km }.take(count)

    override fun toString(): String = (0 until CLASSES).joinToString("; ") { kind ->
        "%s %d runs over %.0f km of its course, %.4f a thousand km, the longest %.2f km (within 60 degrees %.4f a thousand km, the longest %.2f)".format(
            Locale.ROOT, NAMES[kind], runs[kind], courseKm[kind], rate(kind), longestKm[kind], rateWithin(kind, POLAR_DEGREES), longestWithin(kind, POLAR_DEGREES))
    }

    companion object {
        const val FINGER = 0
        const val EDGE = 1
        const val INTERIOR = 2
        private const val CLASSES = 3
        private val NAMES = arrayOf("finger", "edge", "interior")

        /** How near ground off the plain an own cell of it is its edge, cells (chessboard): two. */
        const val EDGE_CELLS = 2

        private const val PER_THOUSAND_KM = 1_000.0
        private const val POLAR_DEGREES = 60.0
        private const val OFF_THE_COMPASS = 99

        /**
         * The latitude bands the interior is read by, degrees from the equator: within 30, where a
         * row's step east is within 13% of a step north; 30 to 60; 60 to 75; and poleward of 75,
         * where it is a quarter of the equator's and less. The polar trace's bands
         * (docs/DESIGN_LEDGER.md, R1 row steps).
         */
        val BAND_EDGES_DEGREES = doubleArrayOf(0.0, 30.0, 60.0, 75.0, 90.0)
        const val BANDS = 4

        /** The band of [BAND_EDGES_DEGREES] a latitude of [degrees] lies in, in either hemisphere. */
        fun bandOf(degrees: Double): Int {
            val away = abs(degrees)
            var band = 0
            while (band < BANDS - 1 && away >= BAND_EDGES_DEGREES[band + 1]) band++
            return band
        }

        /**
         * The ground drained to a run's first cell along the river stage's routing that makes it a
         * trunk's run, km^2: a hundred thousand, a large river's catchment, the polar trace's split.
         */
        const val TRUNK_KM2 = 1e5

        /** [world]'s drawn courses on [drawn]'s plains, classed. */
        fun of(name: String, world: WorldMap, drawn: FilledPlains.Drawn): PlainCourseClasses {
            val frame = GroundFrame.of(world.config)
            val cellsAcross = world.width
            val own = IntArray(frame.cellCount) { -1 }
            for (plain in drawn.plains) plain.cells.forEachIndexed { index, cell -> if (plain.isOwn[index]) own[cell] = 1 else if (own[cell] < 0) own[cell] = 0 }
            val kindOf = IntArray(frame.cellCount) { -1 }
            for (cell in 0 until frame.cellCount) {
                if (!drawn.plain[cell] || own[cell] < 0) continue
                if (own[cell] == 0) {
                    kindOf[cell] = FINGER
                    continue
                }
                var nearOff = false
                for (rowStep in -EDGE_CELLS..EDGE_CELLS) for (columnStep in -EDGE_CELLS..EDGE_CELLS) {
                    val near = frame.cellAt(frame.columnOf(cell), frame.rowOf(cell), columnStep, rowStep)
                    if (near >= 0 && !drawn.plain[near]) nearOff = true
                }
                kindOf[cell] = if (nearOff) EDGE else INTERIOR
            }
            val course = BooleanArray(frame.cellCount)
            world.rivers.rivers.forEach { river -> river.cells.forEach { if (world.sea.isLand[it] && !world.rivers.lakes.isLake(it)) course[it] = true } }
            val drainedKm2 = drainedKm2Of(world, frame)
            val classes = PlainCourseClasses()
            world.rivers.rivers.forEach { river ->
                var km = 0.0
                var start = -1
                var lastEast = OFF_THE_COMPASS
                var lastSouth = OFF_THE_COMPASS
                val cells = ArrayList<Int>()
                fun close() {
                    if (start < 0 || km < RuledLines.RULED_RUN_KM) return
                    val counts = IntArray(CLASSES)
                    for (cell in cells) if (kindOf[cell] >= 0) counts[kindOf[cell]]++
                    var kind = 0
                    for (other in 1 until CLASSES) if (counts[other] > counts[kind]) kind = other
                    classes.runs[kind]++
                    classes.longestKm[kind] = maxOf(classes.longestKm[kind], km)
                    val latitude = Math.toDegrees(kotlin.math.asin(frame.sinLatitude[frame.rowOf(start)]))
                    classes.listed.add(Run(name, cellsAcross, start, lastEast, lastSouth, km, kind, latitude, drainedKm2[start] >= TRUNK_KM2))
                }
                for (step in 0 until river.cells.size - 1) {
                    val from = river.cells[step]
                    val to = river.cells[step + 1]
                    if (!course[from] || !course[to] || kindOf[from] < 0 || kindOf[to] < 0) {
                        close()
                        km = 0.0
                        start = -1
                        lastEast = OFF_THE_COMPASS
                        lastSouth = OFF_THE_COMPASS
                        cells.clear()
                        continue
                    }
                    val stepKm = RuledLines.groundOfStep(frame, from, to)
                    classes.courseKm[kindOf[from]] += stepKm
                    val fromLatitude = Math.toDegrees(kotlin.math.asin(frame.sinLatitude[frame.rowOf(from)]))
                    if (abs(fromLatitude) < POLAR_DEGREES) {
                        classes.courseKmWithinPolar[kindOf[from]] += stepKm
                    }
                    classes.courseKmByBand[kindOf[from]][bandOf(fromLatitude)] += stepKm
                    var east = to % cellsAcross - from % cellsAcross
                    if (east > cellsAcross / 2) east -= cellsAcross
                    if (east < -cellsAcross / 2) east += cellsAcross
                    val south = to / cellsAcross - from / cellsAcross
                    if (east == lastEast && south == lastSouth) {
                        km += stepKm
                        cells.add(to)
                    } else {
                        close()
                        km = stepKm
                        start = from
                        cells.clear()
                        cells.add(from)
                        cells.add(to)
                    }
                    lastEast = east
                    lastSouth = south
                }
                close()
            }
            return classes
        }

        /** The ground each land cell drains along the river stage's routing, its own with it, km^2. */
        private fun drainedKm2Of(world: WorldMap, frame: GroundFrame): DoubleArray {
            val land = world.sea.isLand
            val target = world.rivers.flowTarget
            val cellKm2 = frame.cellWidthKm * frame.cellHeightKm
            val drained = DoubleArray(frame.cellCount) { if (land[it]) cellKm2 * frame.cosLatitude[frame.rowOf(it)] else 0.0 }
            for (cell in FlowRouting.drainageOrder(frame.cellsAcross, frame.cellsDown, land, target, land.count { it })) {
                val down = target[cell]
                if (down >= 0 && land[down]) drained[down] += drained[cell]
            }
            return drained
        }
    }
}
