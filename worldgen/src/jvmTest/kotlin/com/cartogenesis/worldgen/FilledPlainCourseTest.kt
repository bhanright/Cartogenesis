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
 * Three clauses on the interior, each run whatever the others find, so that one failing hides none:
 * - **Within 60 degrees of the equator**, its rate and its longest run, against 05e2daab's: held.
 * - **Pooled over every latitude**, its rate against 05e2daab's: a known failure, the routing
 *   chunk's (docs/TODO.md). It fails on the polar bands alone, and they are the river stage's sheet
 *   router's, which routes every row on the equator's step east: traced on the five worlds at
 *   TH1-3e4d's head, the pooled rate read 0.9754 (60 to 75 degrees 1.854, 75 to 90 degrees 1.682),
 *   0.9281 with the plains' own courses routed on each row's steps, and 0.6396 with the river
 *   stage's router given each row's steps instead, its polar bands 0.761 and 0.709, its longest run
 *   387.2 km and its bands within 60 degrees unchanged. Every run that moved was a tributary's
 *   (726 to 337, 498 of the 726 poleward of 60 degrees); the trunks' 191 to 194 runs stayed. The
 *   polar runs are listed with their places.
 * - **In grid steps**, the plains' rate against the land's elsewhere: a known failure since TH1-3b.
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
            classes.add(worldClasses)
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
        // Recorded, not armed: the pooled rate fails on the polar bands, the river stage's sheet
        // router's, and the routing chunk owns it (docs/TODO.md).
        val interiorRate = classes.rate(PlainCourseClasses.INTERIOR)
        complaints.addAll(failureOf {
            KnownFailures.expect("TH1-3e4d: the plains' interiors run straighter pooled over every latitude, the sheet router's polar runs (the routing chunk)", POOLED_INTERIOR_SIGNATURE) {
                if (interiorRate > MOST_INTERIOR_RUNS_PER_THOUSAND_KM) {
                    throw RecordedViolation(
                        "the rivers through the filled plains' interiors run in ruled lines %.4f times a thousand km of course over every latitude, past %.4f".format(
                            Locale.ROOT, interiorRate, MOST_INTERIOR_RUNS_PER_THOUSAND_KM),
                        "%.3f against %.4f".format(Locale.ROOT, interiorRate, MOST_INTERIOR_RUNS_PER_THOUSAND_KM)
                    )
                }
            }
        })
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
        /** The failure recorded on TH1-3b's worlds: the two rates per thousand cells of course, as TH1-3e4d's worlds read them. */
        const val COURSE_SIGNATURE = "11.76 against 6.33"

        /** The pooled interior's failure, recorded: its rate, and its bar ([MOST_INTERIOR_RUNS_PER_THOUSAND_KM]). */
        const val POOLED_INTERIOR_SIGNATURE = "0.983 against 0.8420"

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
         * The interior's ruled runs a thousand kilometers of its own course within [HELD_LATITUDE_DEGREES]
         * of the equator, a run in its first cell's latitude and a step in its first cell's, before the
         * plains were graded on the ground: measured on 05e2daab with [PlainCourseClasses]' classes,
         * 485 runs over 728,021 km, 0.6662. TH1-3e4c's least-path grading read 1.306 (790 over 605,029 km).
         */
        const val MOST_HELD_INTERIOR_RUNS_PER_THOUSAND_KM = 0.6662

        /**
         * The latitudes the interior's rate and its longest run are held within, degrees: 60. Poleward
         * of them the runs are meridians the river stage routes on the equator's step east
         * (docs/TODO.md), listed and not held.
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

    /** One counted run: its world, first cell, bearing, ground, class, and its first cell's latitude. */
    class Run(val world: String, val cellsAcross: Int, val start: Int, val east: Int, val south: Int, val km: Double, val kind: Int, val latitudeDegrees: Double) {
        override fun toString(): String = "%s: %.0f km from (%d,%d) at %.1f degrees, bearing (%d,%d), %s".format(
            Locale.ROOT, world, km, start % cellsAcross, start / cellsAcross, latitudeDegrees, east, south, NAMES[kind])
    }

    fun add(other: PlainCourseClasses) {
        for (kind in 0 until CLASSES) {
            runs[kind] += other.runs[kind]
            courseKm[kind] += other.courseKm[kind]
            longestKm[kind] = maxOf(longestKm[kind], other.longestKm[kind])
            courseKmWithinPolar[kind] += other.courseKmWithinPolar[kind]
        }
        listed.addAll(other.listed)
    }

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
                    classes.listed.add(Run(name, cellsAcross, start, lastEast, lastSouth, km, kind, latitude))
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
                    if (abs(Math.toDegrees(kotlin.math.asin(frame.sinLatitude[frame.rowOf(from)]))) < POLAR_DEGREES) {
                        classes.courseKmWithinPolar[kindOf[from]] += stepKm
                    }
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
    }
}
