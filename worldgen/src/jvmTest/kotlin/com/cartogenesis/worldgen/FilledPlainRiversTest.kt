package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.FlintsLaw
import com.cartogenesis.worldgen.pipeline.FlowRouting
import com.cartogenesis.worldgen.pipeline.SedimentFill
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ln
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The rivers on the filled plains are the plains' builders, graded by what they drain
 * (docs/DESIGN_LEDGER.md, TH1-3e4b and TH1-3e4c; docs/CONVENTIONS.md, rule 13).
 *
 * A plain graded at one gradient from its outlet is a cone: every course on it grades alike,
 * whatever it drains. A plain built by its rivers grades each at the slope its catchment sets
 * ([FlintsLaw]), the trunk flattest, so the trunk is its low line, and the ground between its trunks
 * at the nearest trunk's grade (`ChannelBelt`). Read on the census's four worlds and the site's at
 * 1,024 rows, the grid the application draws, along the courses over the surface that stands
 * (`SedimentFill.PlainPass`), and held to five guards:
 * - **The law's slope.** Over the reaches that grade at their own catchment, those whose belt
 *   catchment is within a tenth of what the course drains, the least-squares slope of ln S on ln A
 *   lies inside Earth's range of the exponent, 0.35 to 0.6 (Whipple and Tucker 1999; Gailleton and
 *   others 2021). A tributary near a trunk grades at the trunk's grade by design, which is the doab,
 *   so the slope over every reach is reported beside it, not held. On a cone the slope is nothing.
 * - **The law's level.** Over the trunks draining 10⁵ km² or more, the median of each reach's grade
 *   against the law's at its catchment lies within two thirds to one and a half: a trunk grades at
 *   the law's own grade, not a share of it. The share of those trunks at Earth's 0.02 to 0.1 m/km
 *   is reported: by the law that share is set by the trunks' catchments, not by their grading.
 * - **Courses follow the tree.** The courses' trunks run ruled, on the ground
 *   ([RuledLines.RULED_RUN_KM]), at most one and a half times as often a kilometer of trunk as the
 *   floor's own tree's ([SedimentFill.DrawnPlain.floorReceiver]), the water's paths before the basin
 *   filled. One and a half is a tolerance, not derived: the two trees are the same routing's in kind,
 *   and a march's straight rays ruled three to four times as often.
 * - **The channel is the low line** ([PlainRivers.LowLine]). Of the steps the courses' trunks take
 *   (10⁵ km² after the courses' own accumulation), at least [LEAST_LOW_LINE_SHARE] land on a cell of
 *   the floor's own trunks: a plain built by its channels keeps its trunks where the floor's water
 *   ran. A tolerance for the loops a channel cuts and the tributaries a trunk's apron captures, not
 *   Earth's figure; the least path from the outlet kept 0.34 to 0.56 of them. The share that follows
 *   the floor tree's own edge is printed, and the shortfall by its cause.
 * - **Relief across the plain**, the height above the nearest trunk of 10⁵ km² of ground 50 to 100 km
 *   from it, area-weighted: its median within 10 to 30 m and its 90th percentile under 60 m. The
 *   median's band is the overbank's grade ([PlainApron]) over 50 to 100 km, 12.5 to 25 m, bracketed;
 *   the Ganga's doabs stand 10 to 25 m over their rivers (Sinha and others 2005, from abstracts), an
 *   upper bound, since much of that is incision. A regression guard: the least path from the outlet
 *   at the trunks' grade left 5 m there, the cone 2 m.
 *
 * Reported beside them, and not guarded:
 * - The plains' mean rise to their outlets, Earth's about 0.02 to 0.2 m/km; the trunks' grade against
 *   their bearing on the ground; the share of cells whose course the second grading moved, and of
 *   the cells it moved onto or off a channel ([PlainRivers.ChannelStatus]); the cells
 *   the plain took by ancestry beside a cell it left; and the cells of plains above where its
 *   candidates stopped.
 * - **One mouth.** The share of the ground entering each cratonic sea's plain off the land around
 *   it that leaves by the plain's largest mouth, pooled. Earth's filled cratonic plains take most of
 *   it by one mouth (the Ob West Siberia's, the Amazon its lowland's, the Mississippi its
 *   embayment's), but so does the cone, since the river stage gathers the entering rivers before
 *   they reach its coast; a bar between the two would be fitted to them, not to Earth.
 * - **Junctions**, a course cell with two or more courses draining into it, on the plains and off
 *   them a 10,000 km² of ground: the cone's plains already carry more of them than the land around
 *   them, the drawn courses being denser there.
 */
class FilledPlainRiversTest {

    @Test
    fun `the plains' courses grade flatter the more ground they drain, as Flint's law has it`() {
        val pooled = PlainRivers.LawFit()
        var entering = 0.0
        var byTheLargest = 0.0
        val on = PlainRivers.Junctions()
        val off = PlainRivers.Junctions()
        val floorTree = PlainRivers.TrunkRuns()
        val plainCourses = PlainRivers.TrunkRuns()
        val relief = PlainRivers.Relief()
        val lowLine = PlainRivers.LowLine()
        val channelStatus = PlainRivers.ChannelStatus()
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val drawn = FilledPlains.drawn(world)
            val fit = PlainRivers.LawFit().also { it.add(config, drawn) }
            pooled.add(config, drawn)
            println("PLAIN LAW %s at %d rows: %s".format(Locale.ROOT, name, ROWS, fit))
            val frame = GroundFrame.of(config)
            val worldFloor = PlainRivers.TrunkRuns()
            val worldCourses = PlainRivers.TrunkRuns()
            for (plain in drawn.plains) {
                worldFloor.add(frame, plain.cells, plain.floorReceiver, plain.floorCatchmentKm2)
                val pass = plain.passes.last()
                worldCourses.add(frame, pass.cells, pass.receiver, pass.catchmentKm2)
            }
            floorTree.add(worldFloor)
            plainCourses.add(worldCourses)
            println("PLAIN TREES %s at %d rows: the floor's %s; the courses' %s".format(Locale.ROOT, name, ROWS, worldFloor, worldCourses))
            val worldRelief = PlainRivers.Relief().also { it.add(config, drawn) }
            relief.add(worldRelief)
            println("PLAIN RELIEF %s at %d rows: %s".format(Locale.ROOT, name, ROWS, worldRelief))
            val worldLowLine = PlainRivers.LowLine().also { it.add(drawn) }
            lowLine.add(worldLowLine)
            println("PLAIN LOW LINE %s at %d rows: %s".format(Locale.ROOT, name, ROWS, worldLowLine))
            for (share in PlainRivers.mouthShares(world, drawn)) {
                println("PLAIN MOUTHS %s at %d rows: %s".format(Locale.ROOT, name, ROWS, share))
                entering += share.enteringKm2
                byTheLargest += share.largestMouthKm2
            }
            val (worldOn, worldOff) = PlainRivers.junctions(world, drawn.plain)
            println("PLAIN JUNCTIONS %s at %d rows: on the plains %s; off them %s".format(Locale.ROOT, name, ROWS, worldOn, worldOff))
            on.add(worldOn)
            off.add(worldOff)
            println("PLAIN COURSES MOVED %s at %d rows: %s; %s".format(Locale.ROOT, name, ROWS, PlainRivers.receiverChange(drawn), PlainRivers.admittedBeside(drawn)))
            val worldStatus = PlainRivers.ChannelStatus().also { it.add(drawn) }
            channelStatus.add(worldStatus)
            println("PLAIN CHANNELS MOVED %s at %d rows: %s".format(Locale.ROOT, name, ROWS, worldStatus))
        }
        println("PLAIN CHANNELS MOVED pooled: $channelStatus")
        println("PLAIN MOUTHS pooled: %.3f of %.0f km2 entering the sags' plains leaves by each plain's largest mouth".format(
            Locale.ROOT, if (entering > 0.0) byTheLargest / entering else 0.0, entering))
        println("PLAIN JUNCTIONS pooled: on the plains %s; off them %s".format(Locale.ROOT, on, off))
        println("PLAIN TREES pooled: the floor's %s; the courses' %s; the courses' ruled runs a km of trunk %.2f times the floor's on the ground, %.2f in grid steps".format(
            Locale.ROOT, floorTree, plainCourses, plainCourses.groundRate() / floorTree.groundRate(), plainCourses.gridRate() / floorTree.gridRate()))
        println("PLAIN RELIEF pooled: $relief")
        println("PLAIN LOW LINE pooled: $lowLine")
        println("PLAIN LAW pooled: $pooled")
        val complaints = ArrayList<String>()
        if (pooled.selfGradedSamples() == 0) complaints.add("no self-graded reach on the plains to fit")
        val slope = pooled.selfGradedSlope()
        if (!(slope <= -LEAST_CONCAVITY && slope >= -MOST_CONCAVITY)) {
            complaints.add("the plains' self-graded courses grade at ln S = %.3f ln A, outside Earth's %.2f to %.2f".format(Locale.ROOT, slope, -MOST_CONCAVITY, -LEAST_CONCAVITY))
        }
        val level = pooled.medianLevel()
        if (!(level >= LEAST_LEVEL && level <= MOST_LEVEL)) {
            complaints.add("the plains' trunks grade at %.3f of the law's grade on the median, outside %.2f to %.2f".format(Locale.ROOT, level, LEAST_LEVEL, MOST_LEVEL))
        }
        val treeRatio = plainCourses.groundRate() / floorTree.groundRate()
        if (!(treeRatio <= MOST_RULED_OVER_THE_FLOOR)) {
            complaints.add("the plains' trunks run ruled %.2f times as often a km as the floor's tree, past %.2f".format(Locale.ROOT, treeRatio, MOST_RULED_OVER_THE_FLOOR))
        }
        val lowLineShare = lowLine.share()
        if (!(lowLineShare >= LEAST_LOW_LINE_SHARE)) {
            complaints.add("%.3f of the plains' trunk steps land on the floor's trunks, under %.2f".format(Locale.ROOT, lowLineShare, LEAST_LOW_LINE_SHARE))
        }
        val reliefMedian = relief.quantileMetres(0.5)
        val reliefNinetieth = relief.quantileMetres(0.9)
        if (!(reliefMedian >= LEAST_RELIEF_METRES && reliefMedian <= MOST_RELIEF_METRES)) {
            complaints.add("the plains stand %.1f m over their trunks 50 to 100 km from them on the median, outside %.0f to %.0f".format(Locale.ROOT, reliefMedian, LEAST_RELIEF_METRES, MOST_RELIEF_METRES))
        }
        if (!(reliefNinetieth < MOST_RELIEF_NINETIETH_METRES)) {
            complaints.add("the plains' 90th percentile stands %.1f m over their trunks, past %.0f".format(Locale.ROOT, reliefNinetieth, MOST_RELIEF_NINETIETH_METRES))
        }
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())
    }

    private companion object {
        const val ROWS = 1_024

        /** Earth's range of the law's exponent ([FlintsLaw.CONCAVITY]): 0.35 to 0.6 (Whipple and Tucker 1999). */
        const val LEAST_CONCAVITY = 0.35
        const val MOST_CONCAVITY = 0.6

        /**
         * The band the trunks' median grade may stand in against the law's, two thirds to one and a
         * half: about the first-order error of a march's update across a trunk's diagonal side
         * cells, a third, either way, and well inside the ×2.8 scatter of Earth's reaches about the
         * fit ([FlintsLaw.STEEPNESS]). A Gaussian mean of the catchment graded trunks at 1.9 times it.
         */
        const val LEAST_LEVEL = 2.0 / 3.0
        const val MOST_LEVEL = 1.5

        /** How much more often a km the plains' trunks may run ruled than the floor's tree's: a tolerance, not derived. */
        const val MOST_RULED_OVER_THE_FLOOR = 1.5

        /** The least share of the trunks' steps on the floor's trunks: a declared tolerance for cut loops and captures, not Earth's. */
        const val LEAST_LOW_LINE_SHARE = 0.8

        /**
         * The band the plains' median height over their trunks 50 to 100 km off stands in, m: the
         * overbank's grade over that ground, 12.5 to 25 m, bracketed; and the most their 90th
         * percentile may stand, m, a doab's twice over.
         */
        const val LEAST_RELIEF_METRES = 10.0
        const val MOST_RELIEF_METRES = 30.0
        const val MOST_RELIEF_NINETIETH_METRES = 60.0
    }
}

/** The measures on the filled plains' rivers that [FilledPlainRiversTest] and the probes read. */
internal object PlainRivers {

    /**
     * The least catchment of a course whose grade [LawFit] reads, km²: ten thousand, where a
     * course's own catchment outweighs one cell's, and a decade under the smallest Earth reach the
     * law was fitted to (the Kosi's apex, 59,540 km²).
     */
    const val LAW_LEAST_CATCHMENT_KM2 = 1e4

    /** The steps down a course a grade is read over: three, so a reach is four cells. */
    const val REACH_STEPS = 3

    /** A trunk, for the grades reported against Earth's trunks: 10⁵ km². */
    const val TRUNK_CATCHMENT_KM2 = 1e5

    /**
     * How near a reach's belt catchment must stand to what its course drains for the reach to grade
     * at its own catchment, as a share: a tenth.
     */
    const val SELF_GRADED_SHARE = 0.1

    /** The bearings the trunks' grades are binned by, degrees from east-west (0) to north-south (90). */
    const val BEARING_BIN_DEGREES = 15.0
    private const val BEARING_BINS = 6
    private const val QUARTER_TURN_DEGREES = 90.0

    /** A least-squares line of y on x. */
    class Regression {
        var samples = 0
            private set
        private var sumX = 0.0
        private var sumY = 0.0
        private var sumXX = 0.0
        private var sumXY = 0.0

        fun add(x: Double, y: Double) {
            samples++
            sumX += x
            sumY += y
            sumXX += x * x
            sumXY += x * y
        }

        fun slope(): Double = (samples * sumXY - sumX * sumY) / (samples * sumXX - sumX * sumX)
    }

    /**
     * Flint's law read off the plains' courses as the surface that stands draws them
     * (`SedimentFill.PlainPass`, the last): over every reach of [REACH_STEPS] steps on a course
     * draining [LAW_LEAST_CATCHMENT_KM2] or more, A the catchment re-accumulated along those courses,
     * S the fall over the ground walked. The fit of ln S on ln A over every reach and over the
     * self-graded ones ([SELF_GRADED_SHARE]); the trunks' grades against the law's, by their bearing
     * on the ground; and each plain's mean rise to its outlets.
     */
    class LawFit {
        private val every = Regression()
        private val selfGraded = Regression()
        private val alongTheirChannels = Regression()
        private val trunkGrades = ArrayList<Double>()
        private val levels = ArrayList<Double>()
        private val levelsByBearing = Array(BEARING_BINS) { ArrayList<Double>() }
        private var riseWeighted = 0.0
        private var riseGround = 0.0
        private val plainRises = ArrayList<Double>()

        fun add(config: WorldGenConfig, drawn: FilledPlains.Drawn) {
            val frame = GroundFrame.of(config)
            val metresPerField = config.scale.reliefSpanMetres.toDouble()
            val indexOf = IntArray(frame.cellCount) { -1 }
            for (plain in drawn.plains) {
                // The last grading's courses are over the plain as it stands, cell for cell.
                val pass = plain.passes.last()
                check(pass.cells.contentEquals(plain.cells)) { "basin ${plain.basin}'s last courses are not over its plain" }
                pass.cells.forEachIndexed { index, cell -> indexOf[cell] = index }
                val surface = DoubleArray(pass.cells.size) { plain.surface[it].toDouble() }
                for ((index, cell) in pass.cells.withIndex()) {
                    val catchment = pass.catchmentKm2[index].toDouble()
                    if (catchment < LAW_LEAST_CATCHMENT_KM2) continue
                    var here = cell
                    var groundKm = 0.0
                    var steps = 0
                    while (steps < REACH_STEPS) {
                        val down = pass.receiver[indexOf[here]]
                        if (down < 0) break
                        groundKm += frame.distanceKm(here, down)
                        here = down
                        steps++
                    }
                    if (steps < REACH_STEPS) continue
                    val gradeMetresPerKm = (surface[index] - surface[indexOf[here]]) * metresPerField / groundKm
                    if (!(gradeMetresPerKm > 0.0)) continue
                    every.add(ln(catchment), ln(gradeMetresPerKm))
                    if (abs(pass.beltCatchmentKm2[index] / catchment - 1.0) <= SELF_GRADED_SHARE) selfGraded.add(ln(catchment), ln(gradeMetresPerKm))
                    if (plain.arrivedBy[index] == SedimentFill.DrawnPlain.TREE) alongTheirChannels.add(ln(catchment), ln(gradeMetresPerKm))
                    if (catchment >= TRUNK_CATCHMENT_KM2) {
                        trunkGrades.add(gradeMetresPerKm)
                        val level = gradeMetresPerKm / FlintsLaw.gradeMetresPerKm(catchment)
                        levels.add(level)
                        levelsByBearing[binOf(groundBearingDegrees(frame, cell, here))].add(level)
                    }
                }
                // Each cell's rise to its outlet over the ground along its course, weighed by its ground.
                val order = pass.cells.indices.sortedBy { surface[it] }
                val toOutletKm = DoubleArray(pass.cells.size)
                val outletSurface = DoubleArray(pass.cells.size)
                var weighted = 0.0
                var ground = 0.0
                for (index in order) {
                    val down = pass.receiver[index]
                    if (down < 0) {
                        outletSurface[index] = surface[index]
                        continue
                    }
                    val below = indexOf[down]
                    toOutletKm[index] = toOutletKm[below] + frame.distanceKm(pass.cells[index], down)
                    outletSurface[index] = outletSurface[below]
                    val cellKm2 = cellKm2(frame, pass.cells[index])
                    weighted += cellKm2 * (surface[index] - outletSurface[index]) * metresPerField / toOutletKm[index]
                    ground += cellKm2
                }
                if (ground > 0.0) plainRises.add(weighted / ground)
                riseWeighted += weighted
                riseGround += ground
                pass.cells.forEach { indexOf[it] = -1 }
            }
        }

        fun slope(): Double = every.slope()
        fun selfGradedSlope(): Double = selfGraded.slope()
        fun selfGradedSamples(): Int = selfGraded.samples
        fun medianLevel(): Double = median(levels)

        override fun toString(): String {
            val trunks = trunkGrades.sorted()
            val inEarthsBand = trunks.count { it >= EARTH_TRUNK_LEAST_GRADE && it <= EARTH_TRUNK_MOST_GRADE }
            val rises = plainRises.sorted()
            return ("%d reaches of courses draining %.0f km2 or more: ln S = %.3f ln A; %d of them self-graded: ln S = %.3f ln A; %d leaving a cell whose level came along its channel: ln S = %.3f ln A; %d reaches of trunks over %.0f km2, " +
                "median grade %.4f m/km, %.3f of the law's on the median, %.3f of them at %.2f to %.2f m/km; by bearing %s; " +
                "the plains' mean rise to their outlets %.4f m/km, %d plains, their medians %.4f (%.4f to %.4f)").format(
                Locale.ROOT, every.samples, LAW_LEAST_CATCHMENT_KM2, if (every.samples > 1) every.slope() else Double.NaN,
                selfGraded.samples, if (selfGraded.samples > 1) selfGraded.slope() else Double.NaN,
                alongTheirChannels.samples, if (alongTheirChannels.samples > 1) alongTheirChannels.slope() else Double.NaN,
                trunks.size, TRUNK_CATCHMENT_KM2, trunks.getOrElse(trunks.size / 2) { Double.NaN }, median(levels),
                if (trunks.isEmpty()) 0.0 else inEarthsBand.toDouble() / trunks.size, EARTH_TRUNK_LEAST_GRADE, EARTH_TRUNK_MOST_GRADE,
                (0 until BEARING_BINS).joinToString(", ") { bin ->
                    "%.0f-%.0f: %.3f (%d)".format(Locale.ROOT, bin * BEARING_BIN_DEGREES, (bin + 1) * BEARING_BIN_DEGREES, median(levelsByBearing[bin]), levelsByBearing[bin].size)
                },
                if (riseGround > 0.0) riseWeighted / riseGround else Double.NaN, rises.size,
                rises.getOrElse(rises.size / 2) { Double.NaN }, rises.firstOrNull() ?: Double.NaN, rises.lastOrNull() ?: Double.NaN
            )
        }

        private fun binOf(bearingDegrees: Double): Int = minOf(BEARING_BINS - 1, (bearingDegrees / BEARING_BIN_DEGREES).toInt())
    }

    private fun median(values: List<Double>): Double = values.sorted().let { it.getOrElse(it.size / 2) { Double.NaN } }

    /** The bearing on the ground from [from] to [to], folded to 0 (east-west) to 90 degrees (north-south). */
    fun groundBearingDegrees(frame: GroundFrame, from: Int, to: Int): Double {
        val northKm = (frame.rowOf(from) - frame.rowOf(to)) * frame.cellHeightKm
        var eastColumns = frame.columnOf(to) - frame.columnOf(from)
        if (eastColumns > frame.cellsAcross / 2) eastColumns -= frame.cellsAcross
        if (eastColumns < -frame.cellsAcross / 2) eastColumns += frame.cellsAcross
        val eastKm = eastColumns * frame.eastWestStepKm[frame.rowOf(from)]
        return Math.toDegrees(atan2(abs(northKm), abs(eastKm))).coerceIn(0.0, QUARTER_TURN_DEGREES)
    }

    /** Earth's trunks over 10⁵ km² on their plains grade at 0.02 to 0.1 m/km ([FlintsLaw.EARTH_REACHES]). */
    const val EARTH_TRUNK_LEAST_GRADE = 0.02
    const val EARTH_TRUNK_MOST_GRADE = 0.1

    /**
     * Ruled runs along the trunks of trees over the plains, as [RuledLines.ruledRunsOnTheGroundOf]
     * counts a drawn course's: each trunk cell, one whose catchment is [TRUNK_CATCHMENT_KM2] or more,
     * walked down its receivers while they stay trunk, every run at one bearing over
     * [RuledLines.RULED_RUN_KM] of ground counted once, and in grid steps every run of
     * [RuledLines.RULED_RUN_CELLS] steps, against the trunk's km and its cells.
     */
    class TrunkRuns(
        var groundRuns: Int = 0,
        var gridRuns: Int = 0,
        var trunkKm: Double = 0.0,
        var trunkCells: Int = 0,
        var longestKm: Double = 0.0
    ) {
        fun add(other: TrunkRuns) {
            groundRuns += other.groundRuns
            gridRuns += other.gridRuns
            trunkKm += other.trunkKm
            trunkCells += other.trunkCells
            longestKm = maxOf(longestKm, other.longestKm)
        }

        /** Adds the trunks of the tree whose [cells] drain to [receiver] with [catchmentKm2], at the same index. */
        fun add(frame: GroundFrame, cells: IntArray, receiver: IntArray, catchmentKm2: FloatArray) {
            val indexOf = HashMap<Int, Int>(cells.size * 2)
            cells.forEachIndexed { index, cell -> indexOf[cell] = index }
            val trunk = BooleanArray(cells.size) { catchmentKm2[it] >= TRUNK_CATCHMENT_KM2 }
            val fedByTrunk = BooleanArray(cells.size)
            for (index in cells.indices) {
                if (!trunk[index]) continue
                val below = indexOf[receiver[index]] ?: continue
                if (trunk[below]) fedByTrunk[below] = true
            }
            val walked = BooleanArray(cells.size)
            for (start in cells.indices) {
                if (!trunk[start] || fedByTrunk[start]) continue
                var here = start
                var steps = 0
                var runKm = 0.0
                var lastEast = OFF_THE_COMPASS
                var lastSouth = OFF_THE_COMPASS
                fun close() {
                    if (steps >= RuledLines.RULED_RUN_CELLS) gridRuns++
                    if (runKm >= RuledLines.RULED_RUN_KM) groundRuns++
                    longestKm = maxOf(longestKm, runKm)
                }
                while (true) {
                    if (walked[here]) break
                    walked[here] = true
                    trunkCells++
                    val below = indexOf[receiver[here]] ?: break
                    if (!trunk[below]) break
                    val from = cells[here]
                    val to = cells[below]
                    var east = frame.columnOf(to) - frame.columnOf(from)
                    if (east > frame.cellsAcross / 2) east -= frame.cellsAcross
                    if (east < -frame.cellsAcross / 2) east += frame.cellsAcross
                    val south = frame.rowOf(to) - frame.rowOf(from)
                    val stepKm = RuledLines.groundOfStep(frame, from, to)
                    trunkKm += stepKm
                    if (east == lastEast && south == lastSouth) {
                        steps++
                        runKm += stepKm
                    } else {
                        close()
                        steps = 1
                        runKm = stepKm
                    }
                    lastEast = east
                    lastSouth = south
                    here = below
                }
                close()
            }
        }

        fun groundRate(): Double = if (trunkKm > 0.0) PER_THOUSAND * groundRuns / trunkKm else 0.0
        fun gridRate(): Double = if (trunkCells > 0) PER_THOUSAND * gridRuns / trunkCells else 0.0

        override fun toString(): String =
            "%d ruled runs over %.0f km of trunk, %.3f a thousand km, the longest %.0f km; in grid steps %d over %d trunk cells, %.2f a thousand".format(
                Locale.ROOT, groundRuns, trunkKm, groundRate(), longestKm, gridRuns, trunkCells, gridRate()
            )

        private companion object {
            const val OFF_THE_COMPASS = 99
        }
    }

    private const val PER_THOUSAND = 1_000.0

    /**
     * The height of the plains above their trunks, read off the surface that stands: each plain
     * cell on filled land between [RELIEF_NEAREST_KM] and [RELIEF_FARTHEST_KM] of ground from the
     * nearest cell of the plain's own courses draining [TRUNK_CATCHMENT_KM2] or more, the distance
     * walked through the plain by the grid's march ([FastMarchingDistance.runWeighted]), against that
     * trunk cell, weighed by its ground. A plain with no such trunk adds nothing.
     */
    class Relief {
        private val heights = ArrayList<Pair<Double, Double>>()
        private var plainsWithATrunk = 0

        fun add(other: Relief) {
            heights.addAll(other.heights)
            plainsWithATrunk += other.plainsWithATrunk
        }

        fun add(config: WorldGenConfig, drawn: FilledPlains.Drawn) {
            val frame = GroundFrame.of(config)
            val metresPerField = config.scale.reliefSpanMetres.toDouble()
            val unitCost = FloatArray(frame.cellCount) { 1f }
            for (plain in drawn.plains) {
                val pass = plain.passes.last()
                val trunks = pass.cells.indices.filter { pass.catchmentKm2[it] >= TRUNK_CATCHMENT_KM2 }
                if (trunks.isEmpty()) continue
                plainsWithATrunk++
                val indexOf = HashMap<Int, Int>(plain.cells.size * 2)
                plain.cells.forEachIndexed { index, cell -> indexOf[cell] = index }
                val permitted = BooleanArray(frame.cellCount)
                for (cell in plain.cells) permitted[cell] = true
                val distanceKm = FloatArray(frame.cellCount) { FastMarchingDistance.UNREACHED }
                val nearestTrunk = IntArray(frame.cellCount) { -1 }
                for (index in trunks) {
                    distanceKm[pass.cells[index]] = 0f
                    nearestTrunk[pass.cells[index]] = pass.cells[index]
                }
                FastMarchingDistance.runWeighted(frame, distanceKm, permitted, unitCost, nearestTrunk)
                for ((index, cell) in plain.cells.withIndex()) {
                    if (!drawn.plain[cell] || nearestTrunk[cell] < 0) continue
                    if (distanceKm[cell] < RELIEF_NEAREST_KM || distanceKm[cell] > RELIEF_FARTHEST_KM) continue
                    val aboveMetres = (plain.surface[index] - plain.surface[indexOf.getValue(nearestTrunk[cell])]) * metresPerField
                    heights.add(aboveMetres to cellKm2(frame, cell))
                }
            }
        }

        /** The height below which [share] of the sampled ground stands, meters. */
        fun quantileMetres(share: Double): Double {
            if (heights.isEmpty()) return Double.NaN
            val sorted = heights.sortedBy { it.first }
            val total = sorted.sumOf { it.second }
            var below = 0.0
            for ((metres, km2) in sorted) {
                below += km2
                if (below >= share * total) return metres
            }
            return sorted.last().first
        }

        override fun toString(): String =
            "%d cells %.0f to %.0f km from a trunk of %.0f km2 on %d plains: the median %.1f m above it, the 90th percentile %.1f m".format(
                Locale.ROOT, heights.size, RELIEF_NEAREST_KM, RELIEF_FARTHEST_KM, TRUNK_CATCHMENT_KM2, plainsWithATrunk,
                quantileMetres(MEDIAN_SHARE), quantileMetres(NINETIETH_SHARE)
            )
    }

    /**
     * Where the plains' trunks run against the floor's ([FilledPlainRiversTest]): each step of the
     * last grading's courses from a cell draining [TRUNK_CATCHMENT_KM2] or more along them, landing on
     * a cell of the floor's own trunks or not, and following the floor tree's own edge or not. A step
     * that lands off the floor's trunks is put down to the apron where its cell took its level from
     * its side, to a confluence where it lands on a cell draining on the floor to the floor receiver
     * its own cell drains to, and to a capture of another branch otherwise. And the floor's trunk
     * cells whose level did not come along their channel, by the cell that set it.
     */
    class LowLine {
        var steps = 0
        var onTheFloorsTrunks = 0
        var alongTheFloorTree = 0
        var apron = 0
        var confluence = 0
        var capture = 0
        var floorTrunkCells = 0
        var notAlongTheirChannel = 0

        fun add(other: LowLine) {
            steps += other.steps
            onTheFloorsTrunks += other.onTheFloorsTrunks
            alongTheFloorTree += other.alongTheFloorTree
            apron += other.apron
            confluence += other.confluence
            capture += other.capture
            floorTrunkCells += other.floorTrunkCells
            notAlongTheirChannel += other.notAlongTheirChannel
        }

        fun add(drawn: FilledPlains.Drawn) {
            for (plain in drawn.plains) {
                val pass = plain.passes.last()
                check(pass.cells.contentEquals(plain.cells)) { "basin ${plain.basin}'s last courses are not over its plain" }
                val indexOf = HashMap<Int, Int>(plain.cells.size * 2)
                plain.cells.forEachIndexed { index, cell -> indexOf[cell] = index }
                for (index in plain.cells.indices) {
                    if (plain.floorCatchmentKm2[index] >= TRUNK_CATCHMENT_KM2) {
                        floorTrunkCells++
                        if (plain.arrivedBy[index] != SedimentFill.DrawnPlain.TREE && !plain.isSource[index]) notAlongTheirChannel++
                    }
                    if (pass.catchmentKm2[index] < TRUNK_CATCHMENT_KM2) continue
                    val receiver = pass.receiver[index]
                    val below = if (receiver >= 0) indexOf[receiver] else null
                    if (below == null) continue
                    steps++
                    if (receiver == plain.floorReceiver[index]) alongTheFloorTree++
                    when {
                        plain.floorCatchmentKm2[below] >= TRUNK_CATCHMENT_KM2 -> onTheFloorsTrunks++
                        plain.arrivedBy[index] == SedimentFill.DrawnPlain.SIDE -> apron++
                        plain.floorReceiver[below] == plain.floorReceiver[index] -> confluence++
                        else -> capture++
                    }
                }
            }
        }

        fun share(): Double = if (steps > 0) onTheFloorsTrunks.toDouble() / steps else Double.NaN

        override fun toString(): String =
            ("%d trunk steps, %.3f onto the floor's trunks, %.3f along the floor tree's own edge; off them: %d from cells the apron set, %d confluences, %d captures; " +
                "%d of %d floor trunk cells, %.3f, took their level otherwise than along their channel").format(
                Locale.ROOT, steps, share(), if (steps > 0) alongTheFloorTree.toDouble() / steps else Double.NaN, apron, confluence, capture,
                notAlongTheirChannel, floorTrunkCells, if (floorTrunkCells > 0) notAlongTheirChannel.toDouble() / floorTrunkCells else Double.NaN
            )
    }

    /** The ring [Relief] reads: 50 to 100 km from the nearest trunk. */
    const val RELIEF_NEAREST_KM = 50f
    const val RELIEF_FARTHEST_KM = 100f
    private const val MEDIAN_SHARE = 0.5
    private const val NINETIETH_SHARE = 0.9

    /**
     * The plains' valley cells taken while the cell their water ran to was not, a wall of the
     * grading or never reached: the cells their ancestry admitted beside a cell the surface left; and
     * the cells of plains drawn before that a plain buried.
     */
    fun admittedBeside(drawn: FilledPlains.Drawn): String {
        var valleyCells = 0
        var besideACellLeft = 0
        var buried = 0
        for (plain in drawn.plains) {
            val onThePlain = HashSet<Int>(plain.cells.size * 2)
            plain.cells.forEach { onThePlain.add(it) }
            for ((index, cell) in plain.cells.withIndex()) {
                if (plain.isOwn[index]) continue
                valleyCells++
                if (plain.drainsTo[index] !in onThePlain) besideACellLeft++
            }
            buried += plain.buried
        }
        return "%d of %d valley cells taken beside the cell their water ran to, which the plain left; %d cells of plains drawn before buried".format(
            Locale.ROOT, besideACellLeft, valleyCells, buried
        )
    }

    /** The least filled land a sag's plain must hold for its mouths to be read, km²: 10⁵, the Earth trunks' own floor. */
    const val LEAST_SAG_PLAIN_KM2 = 1e5

    /** One sag's plain: the ground entering it from off it along the world's rivers, and how much of that leaves by its largest mouth. */
    class MouthShare(val basin: Int, val plainKm2: Double, val enteringKm2: Double, val largestMouthKm2: Double, val mouths: Int, val largestMouth: Int, val cellsAcross: Int) {
        override fun toString(): String =
            "basin %d's plain of %.0f km2: %.0f km2 enters it, %.3f by its largest mouth at (%d, %d), %d mouths".format(
                Locale.ROOT, basin, plainKm2, enteringKm2, if (enteringKm2 > 0.0) largestMouthKm2 / enteringKm2 else 0.0,
                largestMouth % cellsAcross, largestMouth / cellsAcross, mouths
            )
    }

    /**
     * Every sag's plain holding [LEAST_SAG_PLAIN_KM2] of filled land, read off the world's own
     * rivers: the ground draining onto the plain from the land off it, along the river stage's
     * routing, and the sea cell each such river reaches, its mouth being the last land it crosses.
     */
    fun mouthShares(world: WorldMap, drawn: FilledPlains.Drawn): List<MouthShare> {
        val frame = GroundFrame.of(world.config)
        val land = world.sea.isLand
        val target = world.rivers.flowTarget
        val drainedKm2 = groundDrained(world)
        val plainOf = IntArray(frame.cellCount) { -1 }
        val shares = ArrayList<MouthShare>()
        for (plain in drawn.plains) {
            if (!plain.isCratonicSea) continue
            var plainKm2 = 0.0
            for (cell in plain.cells) if (drawn.plain[cell]) {
                plainOf[cell] = plain.basin
                plainKm2 += cellKm2(frame, cell)
            }
            if (plainKm2 >= LEAST_SAG_PLAIN_KM2) {
                val byMouth = HashMap<Int, Double>()
                var entering = 0.0
                for (cell in plain.cells) {
                    if (plainOf[cell] != plain.basin) continue
                    FlowRouting.forEachNeighbour(frame.cellsAcross, frame.cellsDown, frame.columnOf(cell), frame.rowOf(cell)) { next ->
                        if (land[next] && plainOf[next] != plain.basin && target[next] == cell) {
                            entering += drainedKm2[next]
                            val mouth = mouthOf(next, land, target)
                            byMouth[mouth] = (byMouth[mouth] ?: 0.0) + drainedKm2[next]
                        }
                    }
                }
                val largest = byMouth.maxByOrNull { it.value }
                shares.add(MouthShare(plain.basin, plainKm2, entering, largest?.value ?: 0.0, byMouth.size, largest?.key ?: -1, frame.cellsAcross))
            }
            for (cell in plain.cells) plainOf[cell] = -1
        }
        return shares
    }

    /** The last land cell on [cell]'s way down the routing: where it reaches the sea, or stops. */
    private fun mouthOf(cell: Int, land: BooleanArray, target: IntArray): Int {
        var here = cell
        var steps = 0
        while (steps++ < land.size) {
            val down = target[here]
            if (down < 0 || !land[down]) return here
            here = down
        }
        return here
    }

    /** Each land cell's ground and every land cell's upstream of it along the river stage's routing, km². */
    private fun groundDrained(world: WorldMap): DoubleArray {
        val frame = GroundFrame.of(world.config)
        val land = world.sea.isLand
        val target = world.rivers.flowTarget
        val drained = DoubleArray(frame.cellCount) { if (land[it]) cellKm2(frame, it) else 0.0 }
        val order = FlowRouting.drainageOrder(frame.cellsAcross, frame.cellsDown, land, target, land.count { it })
        for (cell in order) {
            val down = target[cell]
            if (down >= 0 && land[down]) drained[down] += drained[cell]
        }
        return drained
    }

    private fun cellKm2(frame: GroundFrame, cell: Int): Double = frame.eastWestStepKm[frame.rowOf(cell)] * frame.cellHeightKm

    /** Junctions of the drawn courses over some ground: course cells with two or more course cells draining into them. */
    class Junctions(var junctions: Int = 0, var groundKm2: Double = 0.0, var courseCells: Int = 0) {
        fun add(other: Junctions) {
            junctions += other.junctions
            groundKm2 += other.groundKm2
            courseCells += other.courseCells
        }

        fun perTenThousandKm2(): Double = if (groundKm2 > 0.0) junctions * TEN_THOUSAND / groundKm2 else 0.0

        override fun toString(): String =
            "%d junctions over %.0f km2, %.3f a 10,000 km2, %.2f a thousand cells of course (%d cells)".format(
                Locale.ROOT, junctions, groundKm2, perTenThousandKm2(), if (courseCells > 0) 1000.0 * junctions / courseCells else 0.0, courseCells
            )
    }

    /** The drawn courses' junctions on [plain]'s cells and on the rest of the land outside the lakes, with each's ground. */
    fun junctions(world: WorldMap, plain: BooleanArray): Pair<Junctions, Junctions> {
        val frame = GroundFrame.of(world.config)
        val land = world.sea.isLand
        val lakes = world.rivers.lakes
        val target = world.rivers.flowTarget
        val course = BooleanArray(frame.cellCount)
        world.rivers.rivers.forEach { river -> river.cells.forEach { if (land[it] && !lakes.isLake(it)) course[it] = true } }
        val feeding = IntArray(frame.cellCount)
        for (cell in 0 until frame.cellCount) if (course[cell] && target[cell] >= 0 && course[target[cell]]) feeding[target[cell]]++
        val on = Junctions()
        val off = Junctions()
        for (cell in 0 until frame.cellCount) {
            if (!land[cell] || lakes.isLake(cell)) continue
            val side = if (plain[cell]) on else off
            side.groundKm2 += cellKm2(frame, cell)
            if (course[cell]) side.courseCells++
            if (course[cell] && feeding[cell] >= 2) side.junctions++
        }
        return on to off
    }

    private const val TEN_THOUSAND = 10_000.0

    /** The share of the plains' cells, in both gradings, whose course the second grading moved. */
    fun receiverChange(drawn: FilledPlains.Drawn): String {
        var both = 0
        var moved = 0
        for (plain in drawn.plains) {
            if (plain.passes.size < 2) continue
            val first = HashMap<Int, Int>(plain.passes[0].cells.size * 2)
            plain.passes[0].cells.forEachIndexed { index, cell -> first[cell] = plain.passes[0].receiver[index] }
            val second = plain.passes[1]
            for ((index, cell) in second.cells.withIndex()) {
                val before = first[cell] ?: continue
                both++
                if (before != second.receiver[index]) moved++
            }
        }
        return "%d of %d cells in both gradings, %.3f, took another course in the second".format(Locale.ROOT, moved, both, if (both > 0) moved.toDouble() / both else 0.0)
    }

    /**
     * The plains' cells by whether their surface came to them along their channel, a tree offer
     * ([SedimentFill.DrawnPlain.TREE]), in each of the two gradings: of the cells both gradings took,
     * how many the second moved onto a channel and how many off one, reported and not held
     * (docs/DESIGN_LEDGER.md, TH1-3e4d).
     */
    class ChannelStatus {
        var both = 0
        var channelInTheFirst = 0
        var channelInTheSecond = 0
        var movedOnto = 0
        var movedOff = 0
        var secondOnly = 0

        fun add(drawn: FilledPlains.Drawn) {
            for (plain in drawn.plains) for (index in plain.cells.indices) {
                val first = plain.firstArrivedBy[index]
                if (first == SedimentFill.DrawnPlain.NOT_IN_THE_FIRST) {
                    secondOnly++
                    continue
                }
                both++
                val wasChannel = first == SedimentFill.DrawnPlain.TREE
                val isChannel = plain.arrivedBy[index] == SedimentFill.DrawnPlain.TREE
                if (wasChannel) channelInTheFirst++
                if (isChannel) channelInTheSecond++
                if (isChannel && !wasChannel) movedOnto++
                if (wasChannel && !isChannel) movedOff++
            }
        }

        fun add(other: ChannelStatus) {
            both += other.both
            channelInTheFirst += other.channelInTheFirst
            channelInTheSecond += other.channelInTheSecond
            movedOnto += other.movedOnto
            movedOff += other.movedOff
            secondOnly += other.secondOnly
        }

        override fun toString(): String =
            "%d of %d cells in both gradings, %.3f, changed whether their surface came along their channel: %d onto one, %d off one; along a channel %d in the first, %d in the second (%.3f of the first's channel cells left it); %d cells in the second only".format(
                Locale.ROOT, movedOnto + movedOff, both, if (both > 0) (movedOnto + movedOff).toDouble() / both else 0.0, movedOnto, movedOff,
                channelInTheFirst, channelInTheSecond, if (channelInTheFirst > 0) movedOff.toDouble() / channelInTheFirst else 0.0, secondOnly
            )
    }

    /** The plains' cells whose surface stands no higher than a source's or has no course down, for the record: see [SedimentFill.PlainPass]. */
    fun strandedCourses(drawn: FilledPlains.Drawn): Int =
        drawn.plains.sumOf { plain ->
            val pass = plain.passes.last()
            val sources = HashSet<Int>()
            plain.cells.forEachIndexed { index, cell -> if (plain.isSource[index]) sources.add(cell) }
            pass.cells.indices.count { pass.receiver[it] < 0 && pass.cells[it] !in sources }
        }
}
