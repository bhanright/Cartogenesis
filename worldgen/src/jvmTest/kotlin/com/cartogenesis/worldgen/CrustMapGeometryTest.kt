package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.AssemblySeam
import com.cartogenesis.worldgen.pipeline.CrustHistory
import com.cartogenesis.worldgen.pipeline.CrustMap
import com.cartogenesis.worldgen.pipeline.TectonicHistory
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * Rule 13 for the crust the history draws (docs/CONVENTIONS.md; docs/DESIGN_LEDGER.md, TH1-1):
 * nothing of the history's sphere grid, nor of the map's, shows in the crust's edge or the plates.
 *
 * The map's own geometry — straight runs along its rows and columns, square corners, arcs, a
 * preferred bearing — is the geometry guard's census, which reads the crust's edge and the plate
 * boundaries with every other layer (`:cartography`'s `MapLayers`). What only the history can show
 * is here: that turning the lattice changes nothing about the edge's shape, that the lattice's
 * spacing leaves no polygon in it, and that the map has no seam where its columns wrap or at its
 * poles.
 */
class CrustMapGeometryTest {

    /**
     * The crust's edge pooled over the standard seeds, drawn once on the lattice as each world lays
     * it and once on the lattice turned through a fixed rotation: its divider dimension, its sharp corners
     * and its straight runs agree within twice the standard error of their difference, the error
     * taken from the worlds' own spread. A history whose shapes came from its lattice would carry
     * the lattice's turn into them.
     */
    @Test
    fun `turning the lattice leaves the crust's edge as it was`() {
        val asDrawn = SharedWorlds.STANDARD_SEEDS.map { edgeFigures(it, null) }
        val turned = SharedWorlds.STANDARD_SEEDS.map { edgeFigures(it, TURN) }
        val n = asDrawn.size
        for ((index, name) in listOf("divider dimension", "sharp corners", "straight runs").withIndex()) {
            val first = asDrawn.map { it[index] }
            val second = turned.map { it[index] }
            val all = first + second
            val mean = all.average()
            val spread = sqrt(all.sumOf { (it - mean) * (it - mean) } / (all.size - 1))
            val bar = STANDARD_ERRORS * spread * sqrt(2.0 / n)
            val difference = abs(first.average() - second.average())
            println(
                "LATTICE %s: %.3f as drawn, %.3f turned, difference %.3f (bar %.3f)"
                    .format(Locale.ROOT, name, first.average(), second.average(), difference, bar)
            )
            // The lattice drawn round the planet's axis carried its bearings into the edge's straight
            // runs and its dimension (TH1-2 and TH1-2b, recorded); each world's lattice now lies at a
            // turn its seed draws, and every figure is held (docs/DESIGN_LEDGER.md, TH1-2c).
            assertTrue("the crust's $name moves by $difference when the lattice turns, more than $bar", difference <= bar)
        }
    }

    /**
     * The edges the reworked crust draws, which the Satellite style's stain takes its shape from
     * (it blends its weathering by the share; docs/DESIGN_LEDGER.md, CA1), keep no bearing of the
     * history's lattice. Over the standard seeds at 1,024 rows, the map's reworked share is cut at
     * a half on the continent and its edge walked by Douglas and Peucker at a cell; every straight
     * run over [LONG_RUN_KM] is set against the local axes of the lattice under its middle, the
     * bearings from the nearest point to its six nearest neighbors, and its length binned by how far
     * it lies from the nearest axis. As `BearingIsotropy` reads a layer against the grid's bearings:
     * the length within [AXIS_BIN_HALF_DEGREES] of an axis against the mean of the two bins as wide
     * either side, one shortest run's length added to each as a prior, the lower bound by a
     * bootstrap over the runs at [STANDARD_ERRORS]. A ratio of [AXIS_EFFECT_RATIO] past that bound is
     * the lattice's.
     *
     * The control is the assembly's sutures as they were drawn before ([AssemblySeam]): the
     * lattice's cells for sources and the belt stamped to 300 km, whose treads lie along the axes.
     */
    @Test
    fun `the reworked crust's long straight edges do not follow the lattice's axes`() {
        val asBuilt = ArrayList<AxisRun>()
        val stamped = ArrayList<AxisRun>()
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val config = WorldGenConfig.forRows(seed, 2 * SharedWorlds.DETAIL_ROWS)
            asBuilt += axisRuns(config, TectonicHistory.run(config))
            val seam = AssemblySeam(TectonicHistory.ASSEMBLY_MARK_REACH_KM, latticeCellSources = true)
            stamped += axisRuns(config, TectonicHistory.run(config, assemblySeam = seam))
        }
        val built = axisReading(asBuilt, "as built")
        axisReading(asBuilt.filter { it.assembly }, "as built, the assembly's belts")
        axisReading(asBuilt.filter { !it.assembly }, "as built, the history's own orogenies")
        val control = axisReading(stamped, "the control, stamped on the lattice's cells")
        assertTrue("the reworked crust's long edges follow the lattice's axes: $built", !built.violation)
        assertTrue("the control's stamped belts pass: $control", control.violation)
    }

    /** A straight run of an edge: its length on the ground, km, and how far it lies from the nearest local lattice axis, degrees. */
    private class AxisRun(val lengthKm: Double, val offAxisDegrees: Double, val assembly: Boolean)

    private class AxisReading(val runs: Int, val ratio: Double, val lower: Double) {
        val violation: Boolean get() = ratio >= AXIS_EFFECT_RATIO && lower > 1.0
        override fun toString(): String = "%d runs, ratio %.2f (lower %.2f)".format(Locale.ROOT, runs, ratio, lower)
    }

    /** [config]'s reworked share read off [history], cut at a half on the continent: its long straight runs against the lattice's axes. */
    private fun axisRuns(config: WorldGenConfig, history: CrustHistory): List<AxisRun> {
        val crust = CrustMap.read(config, history)
        val continent = BooleanArray(crust.continentalShare.size) { crust.continentalShare[it] >= 0.5f }
        val reworked = BooleanArray(continent.size) { continent[it] && crust.reworkedShare[it] >= REWORKED_HALF * crust.continentalShare[it] }
        val lines = CrustMeasures.traceLines(config, reworked, continent)
        val runs = ArrayList<AxisRun>()
        val heightKm = config.height * config.cellHeightKm
        fun latitudeAt(yKm: Double) = PI / 2 - yKm / heightKm * PI
        for ((mapXs, ys) in lines.polylines) {
            if (mapXs.size < 2) continue
            // The map's kilometers east are the equator's: on the ground a step east is shrunk by its latitude's cosine.
            val xs = DoubleArray(mapXs.size)
            for (index in 1 until mapXs.size) {
                xs[index] = xs[index - 1] + (mapXs[index] - mapXs[index - 1]) * cos(latitudeAt(0.5 * (ys[index - 1] + ys[index])))
            }
            val kept = douglasPeucker(xs, ys, config.cellHeightKm)
            for (index in 1 until kept.size) {
                val from = kept[index - 1]
                val to = kept[index]
                val dx = xs[to] - xs[from]
                val dy = ys[to] - ys[from]
                val lengthKm = hypot(dx, dy)
                if (lengthKm < LONG_RUN_KM) continue
                val latitude = latitudeAt(0.5 * (ys[from] + ys[to]))
                if (abs(Math.toDegrees(latitude)) >= CrustMeasures.MAX_LINE_LATITUDE) continue
                val longitude = (0.5 * (mapXs[from] + mapXs[to]) / (config.width * config.cellWidthKm)).mod(1.0) * 2 * PI
                val bearing = undirected(Math.toDegrees(atan2(dy, dx)))
                val off = latticeAxesDegrees(history, latitude, longitude).minOf { gapDegrees(bearing, it) }
                // Whose edge the run is: the assembly's where the reworked part beside its middle is
                // older than the history, else an orogeny of the history's own.
                val row = ((0.5 * (ys[from] + ys[to])) / config.cellHeightKm).toInt().coerceIn(0, config.height - 1)
                val column = (((0.5 * (mapXs[from] + mapXs[to])) / config.cellWidthKm).toInt()).mod(config.width)
                val cell = row * config.width + column
                val share = crust.reworkedShare[cell]
                val assembly = share > 0f && crust.reworkedMomentMyr[cell] / share >= history.historyMyr
                runs.add(AxisRun(lengthKm, off, assembly))
            }
        }
        return runs
    }

    /**
     * The ground bearings from the lattice point nearest the place to its six nearest neighbors,
     * degrees in 0 until 180, measured as the map's are: from east, with the map's rows counted
     * down, so south is 90.
     */
    private fun latticeAxesDegrees(history: CrustHistory, latitude: Double, longitude: Double): List<Double> {
        val sphere = history.sphere
        val point = sphere.nearest(cos(latitude) * cos(longitude), cos(latitude) * sin(longitude), sin(latitude))
        val px = sphere.x[point]; val py = sphere.y[point]; val pz = sphere.z[point]
        val pointLatitude = sphere.latitudeRadians(point)
        val pointLongitude = sphere.longitudeRadians(point)
        val east = doubleArrayOf(-sin(pointLongitude), cos(pointLongitude), 0.0)
        val north = doubleArrayOf(-sin(pointLatitude) * cos(pointLongitude), -sin(pointLatitude) * sin(pointLongitude), cos(pointLatitude))
        val axes = ArrayList<Double>()
        val first = sphere.neighborStart[point]
        for (index in first until minOf(first + LATTICE_NEAREST_NEIGHBORS, sphere.neighborStart[point + 1])) {
            val next = sphere.neighbors[index]
            val along = sphere.x[next] * px + sphere.y[next] * py + sphere.z[next] * pz
            val tx = sphere.x[next] - along * px
            val ty = sphere.y[next] - along * py
            val tz = sphere.z[next] - along * pz
            val eastward = tx * east[0] + ty * east[1] + tz * east[2]
            val northward = tx * north[0] + ty * north[1] + tz * north[2]
            axes.add(undirected(Math.toDegrees(atan2(-northward, eastward))))
        }
        return axes
    }

    /** The runs' length within an axis's bin against its flanks', with its bootstrap's lower bound, printed. */
    private fun axisReading(runs: List<AxisRun>, label: String): AxisReading {
        val prior = LONG_RUN_KM
        fun ratioOf(sample: List<AxisRun>): Double {
            val central = sample.filter { it.offAxisDegrees <= AXIS_BIN_HALF_DEGREES }.sumOf { it.lengthKm }
            val flanks = sample.filter { it.offAxisDegrees > AXIS_BIN_HALF_DEGREES && it.offAxisDegrees <= 3 * AXIS_BIN_HALF_DEGREES }.sumOf { it.lengthKm }
            return (central + prior) / ((flanks + 2 * prior) / 2.0)
        }
        val ratio = ratioOf(runs)
        val random = Random(BOOTSTRAP_SEED)
        val logs = DoubleArray(BOOTSTRAP_RESAMPLES) { ln(ratioOf(List(runs.size) { runs[random.nextInt(runs.size)] })) }
        val mean = logs.average()
        val spread = sqrt(logs.sumOf { (it - mean) * (it - mean) } / (logs.size - 1))
        val reading = AxisReading(runs.size, ratio, exp(ln(ratio) - STANDARD_ERRORS * spread))
        val lengths = (0 until AXIS_GAP_BINS).map { bin ->
            runs.filter { it.offAxisDegrees >= bin * AXIS_GAP_BIN_DEGREES && it.offAxisDegrees < (bin + 1) * AXIS_GAP_BIN_DEGREES }.sumOf { it.lengthKm }
        }
        println(
            "LATTICE AXES %s: %s; run length by degrees off the nearest axis, per %d degrees: %s km"
                .format(Locale.ROOT, label, reading, AXIS_GAP_BIN_DEGREES.toInt(), lengths.joinToString(" ") { "%.0f".format(Locale.ROOT, it) })
        )
        return reading
    }

    /** The indices of the vertices Douglas and Peucker keep of a line at [toleranceKm]. */
    private fun douglasPeucker(xs: DoubleArray, ys: DoubleArray, toleranceKm: Double): List<Int> {
        val keep = BooleanArray(xs.size)
        keep[0] = true
        keep[xs.size - 1] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to xs.size - 1)
        while (stack.isNotEmpty()) {
            val (from, to) = stack.removeLast()
            if (to - from < 2) continue
            val dx = xs[to] - xs[from]
            val dy = ys[to] - ys[from]
            val length = hypot(dx, dy)
            var worst = -1.0
            var worstAt = -1
            for (index in from + 1 until to) {
                val offset = if (length == 0.0) hypot(xs[index] - xs[from], ys[index] - ys[from])
                else abs(dx * (ys[from] - ys[index]) - dy * (xs[from] - xs[index])) / length
                if (offset > worst) { worst = offset; worstAt = index }
            }
            if (worst > toleranceKm) {
                keep[worstAt] = true
                stack.addLast(from to worstAt)
                stack.addLast(worstAt to to)
            }
        }
        return keep.indices.filter { keep[it] }
    }

    private fun undirected(degrees: Double): Double {
        var value = degrees % 180.0
        if (value < 0.0) value += 180.0
        return value
    }

    private fun gapDegrees(first: Double, second: Double): Double {
        val difference = abs(first - second) % 180.0
        return if (difference > 90.0) 180.0 - difference else difference
    }

    /**
     * At 1,024 rows, a map cell is a quarter of the lattice's spacing, so a polygon of lattice
     * points would show: the edge walked in chords of one spacing would turn by the lattice's own
     * angles, about sixty degrees between its neighbors, more often than by the gentler angles
     * before them. A natural edge turns less often the sharper the turn. The control reads each map cell at its
     * nearest lattice point, which draws the lattice's own cells, and fails.
     */
    @Test
    fun `the lattice's spacing leaves no polygon in the crust's edge`() {
        for (seed in SharedWorlds.STANDARD_SEEDS.take(2)) {
            val config = WorldGenConfig.forRows(seed, 2 * SharedWorlds.DETAIL_ROWS)
            val history = TectonicHistory.run(config)
            val crust = CrustMap.read(config, history)
            val mask = BooleanArray(crust.continentalShare.size) { crust.continentalShare[it] >= 0.5f }
            assertTrue(
                "seed $seed: the lattice's polygons show in the crust's edge",
                !turnsAtTheLatticeAngle(config, mask, history.sphere.spacingKm, "seed $seed")
            )
            val nearest = BooleanArray(mask.size) { cell ->
                val latitude = PI / 2 - (cell / config.width + 0.5) / config.height * PI
                val longitude = (cell % config.width + 0.5) / config.width * 2 * PI
                history.continental[history.sphere.nearest(cos(latitude) * cos(longitude), cos(latitude) * sin(longitude), sin(latitude))]
            }
            assertTrue(
                "seed $seed: the control's lattice cells pass",
                turnsAtTheLatticeAngle(config, nearest, history.sphere.spacingKm, "seed $seed, the control")
            )
        }
    }

    /**
     * Where the map's columns wrap and at its poles, the crust is as continuous as anywhere: the
     * mean difference in the crust's share across the seam between the last column and the first
     * is no larger than across the largest of the other column pairs, and the same across the pole
     * (a cell against the one half the map away in its own row) against the other row pairs. The
     * control reads the last column a third of the map away, as an error in the wrap would, and
     * fails.
     *
     * Read on the lattice as drawn round the polar axis, with a point at each pole, so the pole is
     * one place of the crust and its first row one ring: the clause is about the map pass's own
     * seams. On a lattice lying at another turn a coast may cross the pole's small cap, and every
     * cell of the first row then stands across it from the cell half the map away, a coast and not
     * a seam (docs/DESIGN_LEDGER.md, TH1-2c). A coast can pass by the pole on the lattice as drawn
     * too, as seed 7's south pole does since TH1-1c's splits, so the step across a pole is held to
     * the ground's own there, read at the lattice point nearest each cell, plus the largest row step.
     */
    @Test
    fun `the map has no seam at its wrap or its poles`() {
        val config = WorldGenConfig.forRows(SharedWorlds.STANDARD_SEEDS.first(), SharedWorlds.DETAIL_ROWS)
        val history = TectonicHistory.run(config, latticeOrientation = AS_DRAWN)
        val crust = CrustMap.read(config, history)
        val share = crust.continentalShare
        val width = config.width
        val height = config.height
        fun columnStep(column: Int, next: Int): Double {
            var sum = 0.0
            for (row in 0 until height) sum += abs(share[row * width + next] - share[row * width + column])
            return sum / height
        }
        val seam = columnStep(width - 1, 0)
        val others = (0 until width - 1).map { columnStep(it, it + 1) }
        val control = columnStep(width / 3, 0)
        println(
            "SEAM the wrap's step %.4f, the other column pairs' largest %.4f, mean %.4f; the control's %.4f"
                .format(Locale.ROOT, seam, others.max(), others.average(), control)
        )
        assertTrue("the crust steps by $seam across the wrap, more than across any other column pair", seam <= others.max())
        assertTrue("the control's broken wrap passes", control > others.max())

        fun rowStep(row: Int): Double {
            var sum = 0.0
            for (column in 0 until width) sum += abs(share[(row + 1) * width + column] - share[row * width + column])
            return sum / width
        }
        fun acrossPole(row: Int): Double {
            var sum = 0.0
            for (column in 0 until width / 2) sum += abs(share[row * width + column] - share[row * width + column + width / 2])
            return sum / (width / 2)
        }
        val rowSteps = (0 until height - 1).map { rowStep(it) }
        // The crust a coast running by the pole puts on either side of it: the same row read at
        // the lattice point nearest each cell's center, with no map pass at all. Across the pole the
        // map may step by that much, which is the ground's, and by no more than its largest row step
        // besides (docs/DESIGN_LEDGER.md, TH1-1c).
        fun latticeAcrossPole(row: Int): Double {
            val latitude = PI / 2 - (row + 0.5) / height * PI
            fun continental(column: Int): Double {
                val longitude = (column + 0.5) / width * 2 * PI
                val point = history.sphere.nearest(cos(latitude) * cos(longitude), cos(latitude) * sin(longitude), sin(latitude))
                return if (history.continental[point]) 1.0 else 0.0
            }
            var sum = 0.0
            for (column in 0 until width / 2) sum += abs(continental(column) - continental(column + width / 2))
            return sum / (width / 2)
        }
        for (row in listOf(0, height - 1)) {
            val pole = acrossPole(row)
            val ground = latticeAcrossPole(row)
            println("SEAM across the pole at row %d: %.4f; the ground's own %.4f, the row pairs' largest %.4f".format(Locale.ROOT, row, pole, ground, rowSteps.max()))
            assertTrue("the crust steps by $pole across the pole at row $row", pole <= ground + rowSteps.max())
        }
    }

    /** Divider dimension, sharp corners and straight runs of [seed]'s crust edge on a lattice turned by [turn]. */
    private fun edgeFigures(seed: Long, turn: DoubleArray?): List<Double> {
        val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)
        val crust = CrustMap.read(config, TectonicHistory.run(config, latticeOrientation = turn))
        val mask = BooleanArray(crust.continentalShare.size) { crust.continentalShare[it] >= 0.5f }
        val lines = CrustMeasures.traceLines(config, mask)
        return listOf(CrustMeasures.dividerDimension(lines), CrustMeasures.cornerShare(lines), CrustMeasures.straightShare(lines))
    }

    /**
     * Whether [mask]'s edge, walked in chords of [chordKm] on the ground, turns by the lattice's
     * angle more often than by the gentler angles before it: a natural edge turns less often the
     * sharper the turn, and a polygon of lattice cells puts a bump at its corners' angle. The map's
     * kilometers east are the equator's, so a line's eastward steps are shrunk by its latitude's
     * cosine first, and the angles are the ground's whatever way the lattice lies. The spiral
     * lattice's cells are not regular, so their corners spread over the two bins about sixty
     * degrees, and the bump is read on that pair against the pair before it (docs/DESIGN_LEDGER.md,
     * TH1-2c).
     */
    private fun turnsAtTheLatticeAngle(config: WorldGenConfig, mask: BooleanArray, chordKm: Double, label: String): Boolean {
        val lines = CrustMeasures.traceLines(config, mask)
        val bins = IntArray(TURN_BINS)
        for ((mapXs, ys) in lines.polylines) {
            val xs = DoubleArray(mapXs.size)
            for (index in 1 until mapXs.size) {
                val latitude = (90.0 - (ys[index - 1] + ys[index]) / 2 / (config.height * config.cellHeightKm) * 180.0) * PI / 180.0
                xs[index] = xs[index - 1] + (mapXs[index] - mapXs[index - 1]) * cos(latitude)
            }
            val (px, py) = walk(xs, ys, chordKm)
            for (index in 2 until px.size) {
                val latitude = 90.0 - py[index - 1] / (config.height * config.cellHeightKm) * 180.0
                if (abs(latitude) >= CrustMeasures.MAX_LINE_LATITUDE) continue
                val first = atan2(py[index - 1] - py[index - 2], px[index - 1] - px[index - 2])
                val second = atan2(py[index] - py[index - 1], px[index] - px[index - 1])
                var turn = abs(second - first)
                if (turn > PI) turn = 2 * PI - turn
                val degrees = turn * 180.0 / PI
                if (degrees < TURN_BINS * TURN_BIN_DEGREES) bins[(degrees / TURN_BIN_DEGREES).toInt()]++
            }
        }
        println("LATTICE %s: turns per %d degrees at the lattice's spacing %s".format(Locale.ROOT, label, TURN_BIN_DEGREES.toInt(), bins.joinToString(" ")))
        // The bin holding sixty degrees against the two either side of it.
        val sixty = (LATTICE_TURN_DEGREES / TURN_BIN_DEGREES).toInt()
        val atTheCorners = bins[sixty - 1] + bins[sixty]
        val gentler = bins[sixty - 3] + bins[sixty - 2]
        return atTheCorners > gentler
    }

    /** The points a polyline is walked through with chords [chordKm] long. */
    private fun walk(xs: DoubleArray, ys: DoubleArray, chordKm: Double): Pair<DoubleArray, DoubleArray> {
        val outX = ArrayList<Double>()
        val outY = ArrayList<Double>()
        var px = xs[0]
        var py = ys[0]
        outX.add(px); outY.add(py)
        for (index in 1 until xs.size) {
            while (hypot(xs[index] - px, ys[index] - py) >= chordKm) {
                val dx = xs[index] - px
                val dy = ys[index] - py
                val length = hypot(dx, dy)
                px += dx / length * chordKm
                py += dy / length * chordKm
                outX.add(px); outY.add(py)
            }
        }
        return outX.toDoubleArray() to outY.toDoubleArray()
    }

    private companion object {
        /** No turn: the lattice drawn round the polar axis. */
        val AS_DRAWN: DoubleArray = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)

        /** A turn of one radian about an axis that is no axis of the map's: (1, 2, 3) normalized. */
        val TURN: DoubleArray = run {
            val length = sqrt(1.0 + 4.0 + 9.0)
            val ax = 1.0 / length
            val ay = 2.0 / length
            val az = 3.0 / length
            val c = cos(1.0)
            val s = sin(1.0)
            val t = 1.0 - c
            doubleArrayOf(
                t * ax * ax + c, t * ax * ay - s * az, t * ax * az + s * ay,
                t * ax * ay + s * az, t * ay * ay + c, t * ay * az - s * ax,
                t * ax * az - s * ay, t * ay * az + s * ax, t * az * az + c
            )
        }

        /** Two standard errors: a difference this large comes by chance one time in twenty. */
        const val STANDARD_ERRORS = 2.0

        const val TURN_BIN_DEGREES = 10.0
        const val TURN_BINS = 9

        /** The angle between a lattice point's neighbors, as seen from it: a near-hexagonal lattice's sixty. */
        const val LATTICE_TURN_DEGREES = 60.0

        /** A straight run the night trace counted: ten cells at 1,024 rows, about 200 km. */
        const val LONG_RUN_KM = 200.0

        /** The share of the record past which a place reads as reworked, where the stain's blend turns: a half. */
        const val REWORKED_HALF = 0.5f

        /** `BearingIsotropy`'s bin half-width and effect ratio, read against the lattice's axes in place of the grid's. */
        const val AXIS_BIN_HALF_DEGREES = 4.0
        const val AXIS_EFFECT_RATIO = 1.5

        /** A near-hexagonal lattice's point has six nearest neighbors, three axes. */
        const val LATTICE_NEAREST_NEIGHBORS = 6

        const val BOOTSTRAP_RESAMPLES = 1_000
        const val BOOTSTRAP_SEED = 1L

        /** The printout's bins of the angle to the nearest axis, which three axes sixty degrees apart hold to thirty. */
        const val AXIS_GAP_BIN_DEGREES = 4.0
        const val AXIS_GAP_BINS = 8
    }
}
