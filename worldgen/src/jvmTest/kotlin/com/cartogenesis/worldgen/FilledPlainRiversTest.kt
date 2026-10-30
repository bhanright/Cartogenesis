package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.FlintsLaw
import com.cartogenesis.worldgen.pipeline.FlowRouting
import com.cartogenesis.worldgen.pipeline.SedimentFill
import java.util.Locale
import kotlin.math.ln
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The rivers on the filled plains are the plains' builders, graded by what they drain and gathered
 * into trunks (docs/DESIGN_LEDGER.md, TH1-3e4b; docs/CONVENTIONS.md, rule 13).
 *
 * A plain graded at one gradient from its outlet is a cone: its every fall points straight back to
 * the outlet, so its rivers run down it side by side to the coast or fan out from the outlet, each
 * its own course, and where the fall lies near a grid bearing each is a ruled line. A plain built
 * by its rivers grades each at the slope its catchment sets ([FlintsLaw]), the trunk flattest, so
 * the trunk is its low line and the rivers gather on it. Three things tell the two apart, each read
 * on the census's four worlds and the site's at 1,024 rows, the grid the application draws:
 *
 * - **The law.** Along the plain's own courses, a course's grade falls with its catchment as
 *   Earth's do: the least-squares slope of ln S on ln A over every reach of the courses, inside
 *   Earth's range of the exponent. On a cone every course grades alike, and the slope is nothing.
 * - **One mouth.** A cratonic sea's plain takes the rivers entering it to the sea mostly by one
 *   mouth, as the Ob takes West Siberia's, the Amazon its lowland's and the Mississippi its
 *   embayment's. On a cone each river crosses to the nearest coast on its own.
 *
 * Junctions, a course cell with two or more courses draining into it, are reported beside the
 * mouths, on the plains and off them a 10,000 km² of ground, and not guarded: the cone's plains
 * already carry more of them than the land around them, the drawn courses being denser there, so
 * a bar on them could not tell the cone from a plain built by its rivers. So are the share of
 * cells whose course the second grading moved, and the ruled runs along the trunks of the floor's
 * tree and of the first grading's courses, which say whether a ruled trunk is the floor's or the
 * march's.
 */
class FilledPlainRiversTest {

    @Test
    fun `the plains' courses grade flatter the more ground they drain, as Flint's law has it`() {
        val pooled = PlainRivers.LawFit()
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val drawn = FilledPlains.drawn(SharedWorlds.world(config))
            val fit = PlainRivers.LawFit().also { it.add(config, drawn) }
            pooled.add(config, drawn)
            println("PLAIN LAW %s at %d rows: %s".format(Locale.ROOT, name, fit))
        }
        println("PLAIN LAW pooled: $pooled")
        val slope = pooled.slope()
        assertTrue("no course on the plains to fit", pooled.samples > 0)
        assertTrue(
            "the plains' courses grade at ln S = %.3f ln A, outside Earth's %.2f to %.2f".format(Locale.ROOT, slope, -MOST_CONCAVITY, -LEAST_CONCAVITY),
            slope <= -LEAST_CONCAVITY && slope >= -MOST_CONCAVITY
        )
    }

    @Test
    fun `a cratonic sea's plain takes the rivers entering it to the sea mostly by one mouth`() {
        var entering = 0.0
        var byTheLargest = 0.0
        val on = PlainRivers.Junctions()
        val off = PlainRivers.Junctions()
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val drawn = FilledPlains.drawn(world)
            for (share in PlainRivers.mouthShares(world, drawn)) {
                println("PLAIN MOUTHS %s at %d rows: %s".format(Locale.ROOT, name, ROWS, share))
                entering += share.enteringKm2
                byTheLargest += share.largestMouthKm2
            }
            val (worldOn, worldOff) = PlainRivers.junctions(world, drawn.plain)
            println("PLAIN JUNCTIONS %s at %d rows: on the plains %s; off them %s".format(Locale.ROOT, name, ROWS, worldOn, worldOff))
            on.add(worldOn)
            off.add(worldOff)
            println("PLAIN COURSES MOVED %s at %d rows: %s; %s".format(Locale.ROOT, name, ROWS, PlainRivers.receiverChange(drawn), PlainRivers.trunksTraced(config, drawn)))
        }
        println("PLAIN JUNCTIONS pooled: on the plains %s; off them %s".format(Locale.ROOT, on, off))
        val share = if (entering > 0.0) byTheLargest / entering else 0.0
        println("PLAIN MOUTHS pooled: %.3f of %.0f km2 entering the sags' plains leaves by each plain's largest mouth".format(Locale.ROOT, share, entering))
        assertTrue("no river enters a sag's plain", entering > 0.0)
        assertTrue("the sags' plains take %.3f of what enters them to the sea by their largest mouths, under %.2f".format(Locale.ROOT, share, LEAST_LARGEST_MOUTH_SHARE), share >= LEAST_LARGEST_MOUTH_SHARE)
    }

    private companion object {
        const val ROWS = 1_024

        /** Earth's range of the law's exponent ([FlintsLaw.CONCAVITY]): 0.35 to 0.6 (Whipple and Tucker 1999). */
        const val LEAST_CONCAVITY = 0.35
        const val MOST_CONCAVITY = 0.6

        /**
         * The least share of what enters the sags' plains that leaves by each plain's largest mouth,
         * pooled: a half. Earth's filled cratonic plains take nearly all of it by one mouth, the Ob
         * all of West Siberia's that comes off the Altai, the Kazakh uplands and the Urals, the
         * Amazon its lowland's and the Mississippi its embayment's; a half is the least that is
         * "most", and a cone, whose every river reaches its own stretch of coast, takes a few
         * percent.
         */
        const val LEAST_LARGEST_MOUTH_SHARE = 0.5
    }
}

/** The measures on the filled plains' rivers that [FilledPlainRiversTest] and the probes read. */
internal object PlainRivers {

    /**
     * The least catchment of a course whose grade [LawFit] reads, km²: ten thousand, where a
     * course's own catchment, spread across its belt, outweighs the interfluves' around it, and a
     * decade under the smallest Earth reach the law was fitted to (the Kosi's apex, 59,540 km²).
     */
    const val LAW_LEAST_CATCHMENT_KM2 = 1e4

    /** The steps down a course a grade is read over: three, so a reach is four cells. */
    const val REACH_STEPS = 3

    /** A trunk, for the grades reported against Earth's trunks: 10⁵ km². */
    const val TRUNK_CATCHMENT_KM2 = 1e5

    /**
     * The least-squares fit of ln S on ln A over the reaches of the plains' courses as the second
     * grading's surface draws them (`SedimentFill.PlainPass`), A the catchment re-accumulated along
     * those courses and not the spread one the grades were set from, S the fall over [REACH_STEPS]
     * steps of course over the ground walked. With the trunks' grades and each plain's mean rise.
     */
    class LawFit {
        var samples = 0
            private set
        private var sumX = 0.0
        private var sumY = 0.0
        private var sumXX = 0.0
        private var sumXY = 0.0
        private val trunkGrades = ArrayList<Double>()
        private var riseWeighted = 0.0
        private var riseGround = 0.0
        private val plainRises = ArrayList<Double>()

        fun add(config: WorldGenConfig, drawn: FilledPlains.Drawn) {
            val frame = GroundFrame.of(config)
            val metresPerField = config.scale.reliefSpanMetres.toDouble()
            val indexOf = IntArray(frame.cellCount) { -1 }
            for (plain in drawn.plains) {
                // The second grading's courses are over the plain as it stands, cell for cell.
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
                    val x = ln(catchment)
                    val y = ln(gradeMetresPerKm)
                    samples++
                    sumX += x
                    sumY += y
                    sumXX += x * x
                    sumXY += x * y
                    if (catchment >= TRUNK_CATCHMENT_KM2) trunkGrades.add(gradeMetresPerKm)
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
                    val cellKm2 = frame.eastWestStepKm[frame.rowOf(pass.cells[index])] * frame.cellHeightKm
                    weighted += cellKm2 * (surface[index] - outletSurface[index]) * metresPerField / toOutletKm[index]
                    ground += cellKm2
                }
                if (ground > 0.0) plainRises.add(weighted / ground)
                riseWeighted += weighted
                riseGround += ground
                pass.cells.forEach { indexOf[it] = -1 }
            }
        }

        fun slope(): Double = (samples * sumXY - sumX * sumY) / (samples * sumXX - sumX * sumX)

        override fun toString(): String {
            val trunks = trunkGrades.sorted()
            val inEarthsBand = trunks.count { it >= EARTH_TRUNK_LEAST_GRADE && it <= EARTH_TRUNK_MOST_GRADE }
            val rises = plainRises.sorted()
            return "%d reaches of courses draining %.0f km2 or more: ln S = %.3f ln A; %d reaches of trunks over %.0f km2, median grade %.4f m/km, %.3f of them at %.2f to %.2f m/km; the plains' mean rise to their outlets %.4f m/km, %d plains, their medians %.4f (%.4f to %.4f)".format(
                Locale.ROOT, samples, LAW_LEAST_CATCHMENT_KM2, if (samples > 1) slope() else Double.NaN,
                trunks.size, TRUNK_CATCHMENT_KM2, trunks.getOrElse(trunks.size / 2) { Double.NaN },
                if (trunks.isEmpty()) 0.0 else inEarthsBand.toDouble() / trunks.size, EARTH_TRUNK_LEAST_GRADE, EARTH_TRUNK_MOST_GRADE,
                if (riseGround > 0.0) riseWeighted / riseGround else Double.NaN, rises.size,
                rises.getOrElse(rises.size / 2) { Double.NaN }, rises.firstOrNull() ?: Double.NaN, rises.lastOrNull() ?: Double.NaN
            )
        }
    }

    /** Earth's trunks over 10⁵ km² on their plains grade at 0.02 to 0.1 m/km ([FlintsLaw.EARTH_REACHES]). */
    const val EARTH_TRUNK_LEAST_GRADE = 0.02
    const val EARTH_TRUNK_MOST_GRADE = 0.1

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
     * Ruled runs along the trunks of a tree over the plains, as [RuledLines.ruledRunListOf] counts a
     * drawn course's: each trunk cell, one whose catchment is [TRUNK_CATCHMENT_KM2] or more, walked
     * down its receivers while they stay trunk, every run of [RuledLines.RULED_RUN_CELLS] steps or more
     * at one bearing counted once. Per thousand trunk cells, with the longest run.
     */
    fun ruledTrunkRuns(frame: GroundFrame, cells: IntArray, receiver: IntArray, catchmentKm2: FloatArray): String {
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
        var runs = 0
        var longest = 0
        var trunkCells = 0
        for (start in cells.indices) {
            if (!trunk[start] || fedByTrunk[start]) continue
            var here = start
            var run = 0
            var lastEast = 99
            var lastSouth = 99
            while (true) {
                if (walked[here]) break
                walked[here] = true
                trunkCells++
                val below = indexOf[receiver[here]] ?: break
                if (!trunk[below]) break
                var east = frame.columnOf(cells[below]) - frame.columnOf(cells[here])
                if (east > frame.cellsAcross / 2) east -= frame.cellsAcross
                if (east < -frame.cellsAcross / 2) east += frame.cellsAcross
                val south = frame.rowOf(cells[below]) - frame.rowOf(cells[here])
                if (east == lastEast && south == lastSouth) run++ else {
                    if (run >= RuledLines.RULED_RUN_CELLS) runs++
                    run = 1
                }
                longest = maxOf(longest, run)
                lastEast = east
                lastSouth = south
                here = below
            }
            if (run >= RuledLines.RULED_RUN_CELLS) runs++
        }
        return "%d ruled runs over %d trunk cells, %.2f a thousand, the longest %d steps".format(
            Locale.ROOT, runs, trunkCells, if (trunkCells > 0) 1000.0 * runs / trunkCells else 0.0, longest
        )
    }

    /** [ruledTrunkRuns] over the floor's tree and over the first grading's courses, and the floor's ties broken by index, for every plain of [drawn]. */
    fun trunksTraced(config: WorldGenConfig, drawn: FilledPlains.Drawn): String {
        val frame = GroundFrame.of(config)
        val cells = drawn.plains.flatMap { it.cells.asList() }.toIntArray()
        val floorReceiver = drawn.plains.flatMap { it.floorReceiver.asList() }.toIntArray()
        val floorCatchment = drawn.plains.flatMap { it.floorCatchmentKm2.asList() }.toFloatArray()
        val firstCells = drawn.plains.flatMap { it.passes[0].cells.asList() }.toIntArray()
        val firstReceiver = drawn.plains.flatMap { it.passes[0].receiver.asList() }.toIntArray()
        val firstCatchment = drawn.plains.flatMap { it.passes[0].catchmentKm2.asList() }.toFloatArray()
        val ties = drawn.plains.sumOf { plain -> plain.tiedOnTheFloor.count { it } }
        return "the floor's tree: " + ruledTrunkRuns(frame, cells, floorReceiver, floorCatchment) +
            "; the first grading's courses: " + ruledTrunkRuns(frame, firstCells, firstReceiver, firstCatchment) +
            "; %d of %d plain cells taken by the floor's flood at a tie broken by index".format(Locale.ROOT, ties, cells.size)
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
