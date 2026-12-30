package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.noise.GroundLattice
import com.cartogenesis.worldgen.noise.PerlinNoise
import com.cartogenesis.worldgen.noise.SphereNoise
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The noise repeats at its lattice's period and nowhere inside it (docs/CONVENTIONS.md, rule 13).
 *
 * Perlin's permutation table tells 256 corners apart along an axis. A lattice longer than that, which
 * the Earth-sized planet asks for (the plate stage's fine relief is 321 cycles round, the terrain's
 * finest octave 1,664), read corner `c` and corner `c + 256` as one, so its field repeated 256
 * lattice cells along, inside the map; on the sphere an octave wider than the table read the same
 * field at two points of the planet 256 cells apart along an axis. Those lattices now hash their
 * corners whole. The four clauses: no repeat inside the period, on the map and on the sphere; the
 * seam still joins to the bit; every lattice the table covers keeps the values it had, which is
 * what keeps the change to what was wrong; and the whole-corner hash spreads the gradients as evenly
 * and as independently as a fair draw would (docs/DESIGN_LEDGER.md, P5b).
 */
class NoiseLatticeTest {

    @Test
    fun `a lattice longer than the table does not repeat inside its period`() {
        val noise = PerlinNoise(SEED)
        val wrong = ArrayList<String>()
        for (period in LONG_PERIODS) {
            // Across the map: column c against c + 256, as far as both stay inside the period.
            val columns = minOf(SAMPLES_ALONG, period - TABLE_SIZE - 1)
            val here = ArrayList<Double>()
            val along = ArrayList<Double>()
            for (column in 0 until columns) for (row in 0 until SAMPLES_ALONG) {
                val x = column + OFFSET_X
                val y = row + OFFSET_Y
                here += noise.noise(x, y, period, period).toDouble()
                along += noise.noise(x + TABLE_SIZE, y, period, period).toDouble()
            }
            val across = correlation(here, along)
            if (across >= REPEAT_CORRELATION_BAR) wrong += "period $period: column c and c + 256 correlate at $across"

            // Down the map, where the lattice's rows reach past the table.
            if (period > TABLE_SIZE + SAMPLES_ALONG) {
                val top = ArrayList<Double>()
                val below = ArrayList<Double>()
                for (column in 0 until SAMPLES_ALONG) for (row in 0 until SAMPLES_ALONG) {
                    val x = column + OFFSET_X
                    val y = row + OFFSET_Y
                    top += noise.noise(x, y, period, period).toDouble()
                    below += noise.noise(x, y + TABLE_SIZE, period, period).toDouble()
                }
                val down = correlation(top, below)
                if (down >= REPEAT_CORRELATION_BAR) wrong += "period $period: row r and r + 256 correlate at $down"
            }
        }
        assertTrue(wrong.isEmpty(), "the noise repeats inside its period:\n" + wrong.joinToString("\n"))
    }

    @Test
    fun `an octave wider than the table on the sphere does not read one field at two places`() {
        val noise = SphereNoise(SEED)
        // One octave on a sphere WIDE_RADIUS lattice cells round: two unit vectors whose lattice
        // coordinates are -128 and +128 along an axis and equal along the other two are 256 cells
        // apart on that axis, and both lie on the sphere wherever the other two coordinates make up
        // the rest of the unit length: a circle of such pairs for each axis.
        val half = (TABLE_SIZE / 2).toDouble() / WIDE_RADIUS
        val ring = sqrt(1.0 - half * half)
        val wrong = ArrayList<String>()
        for (axis in 0 until 3) {
            val first = ArrayList<Double>()
            val second = ArrayList<Double>()
            for (step in 0 until SPHERE_SAMPLES) {
                val turn = 2.0 * kotlin.math.PI * (step + 0.5) / SPHERE_SAMPLES
                val u = ring * kotlin.math.cos(turn)
                val v = ring * kotlin.math.sin(turn)
                first += sphereAt(noise, axis, -half, u, v)
                second += sphereAt(noise, axis, half, u, v)
            }
            val alike = correlation(first, second)
            if (alike >= REPEAT_CORRELATION_BAR) wrong += "axis $axis: points 256 cells apart correlate at $alike"
        }
        assertTrue(wrong.isEmpty(), "the sphere's noise repeats:\n" + wrong.joinToString("\n"))
    }

    @Test
    fun `the seam joins to the bit, whichever hash a lattice reads`() {
        val noise = PerlinNoise(SEED)
        val wrong = ArrayList<String>()
        for (period in SEAM_PERIODS) for (octaves in 1..SEAM_OCTAVES) {
            for (column in 0 until SAMPLES_ALONG) for (row in 0 until SAMPLES_ALONG) {
                // Quarters and halves, so a step of a whole period, doubled each octave, is exact.
                val x = column * SEAM_STEP + 0.25f
                val y = row * SEAM_STEP + 0.5f
                val home = noise.fbm(x, y, octaves, period, period)
                val east = noise.fbm(x + period, y, octaves, period, period)
                val west = noise.fbm(x - period, y, octaves, period, period)
                if (home != east || home != west) {
                    wrong += "period $period, $octaves octaves, at ($x, $y): $home here, $east a period east, $west a period west"
                }
            }
        }
        assertTrue(wrong.isEmpty(), "the noise does not join at its period:\n" + wrong.take(10).joinToString("\n"))
    }

    @Test
    fun `a lattice the table covers keeps the values it had`() {
        val noise = PerlinNoise(SEED)
        val table = TablePerlin(SEED)
        var differing = 0
        var first = ""
        for (period in SHORT_PERIODS) for (column in 0 until SAMPLES_ALONG) for (row in 0 until SAMPLES_ALONG) {
            val x = column * (period.toFloat() / SAMPLES_ALONG) + OFFSET_X
            val y = row * (period.toFloat() / SAMPLES_ALONG) + OFFSET_Y
            val now = noise.noise(x, y, period, period)
            val before = table.noise(x, y, period, period)
            if (now != before) {
                if (differing++ == 0) first = "period $period at ($x, $y): $now against $before"
            }
        }
        // The terrain's base field: 13 cycles round and five octaves, periods 13 to 208.
        for (column in 0 until SAMPLES_ALONG) for (row in 0 until SAMPLES_ALONG) {
            val x = column * 13f / SAMPLES_ALONG
            val y = row * 6.5f / SAMPLES_ALONG
            val now = noise.fbm(x, y, 5, 13, 13, 2f, 1f)
            val before = table.fbm(x, y, 5, 13, 13, 2f, 1f)
            if (now != before) {
                if (differing++ == 0) first = "the terrain's five octaves at ($x, $y): $now against $before"
            }
        }
        assertEquals(0, differing, "a lattice inside the table moved: $first")

        val sphere = SphereNoise(SEED)
        val sphereTable = TableSphere(sphere.permutationTable())
        var sphereDiffering = 0
        val random = Random(SEED)
        repeat(SPHERE_SAMPLES) {
            val (x, y, z) = unitVector(random)
            // Every octave a sphere 20 cells round asks for, up to 80, inside the table's reach.
            val now = sphere.fbmOnSphere(x, y, z, 20.0, 1.0, 3)
            val before = sphereTable.fbmOnSphere(x, y, z, 20.0, 1.0, 3)
            if (now != before) sphereDiffering++
        }
        assertEquals(0, sphereDiffering, "a sphere's octave inside the table moved")
    }

    @Test
    fun `a sum on the sphere of no octaves or no wavelength is refused and not answered with NaN`() {
        val sphere = SphereNoise(SEED)
        for ((wavelengthKm, octaves) in listOf(500.0 to 0, 500.0 to -1, 0.0 to 3, -500.0 to 3, Double.NaN to 3)) {
            assertFailsWith<IllegalArgumentException>("$octaves octaves at $wavelengthKm km") {
                sphere.fbmOnSphere(0.0, 0.6, 0.8, 6371.0, wavelengthKm, octaves)
            }
        }
    }

    @Test
    fun `a lattice of no wavelength is refused and not given a count of cycles`() {
        for (wavelengthKm in listOf(0.0, -500.0, Double.NaN)) {
            assertFailsWith<IllegalArgumentException>("$wavelengthKm km") { GroundLattice.wholeCycles(40_075.0, wavelengthKm) }
        }
        assertEquals(80, GroundLattice.wholeCycles(40_075.0, 500.0))
        assertEquals(1, GroundLattice.wholeCycles(40_075.0, 100_000.0), "a planet smaller than one wavelength")
    }

    /**
     * Every map is half as tall as it is wide now, so none reaches its lattice's period going down.
     * One taller than it is wide would, and read the same field twice in one column.
     */
    @Test
    fun `a map of any proportions does not repeat a lattice down a column`() {
        val period = 13
        for (heightInWidths in listOf(0.5, 0.75, 0.97, 1.0, 1.5, 2.0, 3.2)) {
            val cyclesDown = period * heightInWidths
            val periodDown = GroundLattice.periodPast(period, cyclesDown)
            if (heightInWidths == 0.5) assertEquals(period, periodDown, "a map half as tall as it is wide")
            val corners = (0..floor(cyclesDown - 1e-6).toInt() + 1).map { it % periodDown }
            assertEquals(corners.size, corners.toSet().size, "$cyclesDown cycles down read a corner twice at a period of $periodDown")
        }
        // And the field itself, on a map twice as tall as it is wide.
        val noise = PerlinNoise(SEED)
        val periodDown = GroundLattice.periodPast(period, period * 2.0)
        val differs = (0 until 200).count { step ->
            val y = step * period / 200f
            noise.noise(3.4f, y, period, periodDown) != noise.noise(3.4f, y + period, period, periodDown)
        }
        assertTrue(differs > 180, "the column's second half is its first again at ${200 - differs} of 200 points")
    }

    @Test
    fun `the whole-corner hash spreads the gradients like a fair draw`() {
        val period = LONGEST_PERIOD
        val rows = period / 2
        val labels = gradientLabels(PerlinNoise(SEED), period, rows)
        val failures = gradientStatisticsFailures(labels, period, rows)
        assertTrue(failures.isEmpty(), "the gradients of a $period-cycle lattice are not a fair draw:\n" + failures.joinToString("\n"))

        // The statistics' controls: a lattice whose gradient turns one step per column has every
        // direction equally often and fails on its neighbors; one from the product of the column
        // and the row favors the axes and fails on its counts.
        val stepping = IntArray(period * rows) { (it % period + it / period) and (GRADIENT_DIRECTIONS - 1) }
        assertTrue(gradientStatisticsFailures(stepping, period, rows).any { it.startsWith("east") }, "the neighbor statistic passed a stepping lattice")
        val product = IntArray(period * rows) { ((it % period) * (it / period)) and (GRADIENT_DIRECTIONS - 1) }
        assertTrue(gradientStatisticsFailures(product, period, rows).any { it.startsWith("counts") }, "the count statistic passed a product lattice")
    }

    /**
     * Each corner's gradient direction, 0 to 7 in [PerlinNoise]'s order, read through the public noise:
     * a step of [PROBE_STEP] from a corner along an axis reads that corner's gradient on the axis
     * times the step, the other corners weighed by the quintic fade's `10 t^3`, under a millionth.
     */
    private fun gradientLabels(noise: PerlinNoise, period: Int, rows: Int): IntArray = IntArray(period * rows) { corner ->
        val column = (corner % period).toFloat()
        val row = (corner / period).toFloat()
        val east = (noise.noise(column + PROBE_STEP, row, period, period) / PROBE_STEP).roundToInt()
        val south = (noise.noise(column, row + PROBE_STEP, period, period) / PROBE_STEP).roundToInt()
        DIRECTIONS.indexOfFirst { it.first == east && it.second == south }.also {
            check(it >= 0) { "corner ($column, $row) read a gradient ($east, $south) outside the set" }
        }
    }

    /**
     * Pearson's chi-square on the eight directions' counts and on the 64 pairs each corner makes
     * with its neighbor east and its neighbor south, each against its bar; the failures, named.
     */
    private fun gradientStatisticsFailures(labels: IntArray, columns: Int, rows: Int): List<String> {
        val failures = ArrayList<String>()
        val counts = LongArray(GRADIENT_DIRECTIONS)
        labels.forEach { counts[it]++ }
        val countsChi = chiSquare(counts)
        if (countsChi > chiSquareBar(GRADIENT_DIRECTIONS - 1)) failures += "counts: chi-square $countsChi over ${chiSquareBar(GRADIENT_DIRECTIONS - 1)}"
        val pairs = GRADIENT_DIRECTIONS * GRADIENT_DIRECTIONS
        for ((name, step) in listOf("east" to Pair(1, 0), "south" to Pair(0, 1))) {
            val joint = LongArray(pairs)
            for (row in 0 until rows - step.second) for (column in 0 until columns - step.first) {
                val here = labels[row * columns + column]
                val next = labels[(row + step.second) * columns + column + step.first]
                joint[here * GRADIENT_DIRECTIONS + next]++
            }
            val chi = chiSquare(joint)
            if (chi > chiSquareBar(pairs - 1)) failures += "$name neighbors: chi-square $chi over ${chiSquareBar(pairs - 1)}"
        }
        return failures
    }

    private fun chiSquare(counts: LongArray): Double {
        val expected = counts.sum().toDouble() / counts.size
        return counts.sumOf { (it - expected) * (it - expected) / expected }
    }

    /**
     * The chi-square a fair draw of [degrees] degrees of freedom exceeds once in a million, by
     * Wilson and Hilferty's cube-root normal approximation (1931), good to a few percent here: a
     * failure is a hash that is not fair, not one unlucky lattice.
     */
    private fun chiSquareBar(degrees: Int): Double {
        val spread = 2.0 / (9.0 * degrees)
        return degrees * (1.0 - spread + NORMAL_ONE_IN_A_MILLION * sqrt(spread)).pow(3)
    }

    private fun sphereAt(noise: SphereNoise, axis: Int, along: Double, u: Double, v: Double): Double = when (axis) {
        0 -> noise.fbmOnSphere(along, u, v, WIDE_RADIUS, 1.0, 1)
        1 -> noise.fbmOnSphere(u, along, v, WIDE_RADIUS, 1.0, 1)
        else -> noise.fbmOnSphere(u, v, along, WIDE_RADIUS, 1.0, 1)
    }

    private fun unitVector(random: Random): Triple<Double, Double, Double> {
        val z = 2.0 * random.nextDouble() - 1.0
        val turn = 2.0 * kotlin.math.PI * random.nextDouble()
        val ring = sqrt(1.0 - z * z)
        return Triple(ring * kotlin.math.cos(turn), ring * kotlin.math.sin(turn), z)
    }

    private fun correlation(first: List<Double>, second: List<Double>): Double {
        val meanFirst = first.average()
        val meanSecond = second.average()
        var shared = 0.0
        var firstSpread = 0.0
        var secondSpread = 0.0
        for (index in first.indices) {
            val a = first[index] - meanFirst
            val b = second[index] - meanSecond
            shared += a * b
            firstSpread += a * a
            secondSpread += b * b
        }
        return shared / sqrt(firstSpread * secondSpread)
    }

    /**
     * [PerlinNoise] as it was, the table's hash for every lattice: the reference a lattice inside the
     * table is held to, to the bit. The same shuffle from the same seed and the same arithmetic in
     * the same order.
     */
    private class TablePerlin(seed: Long) {
        private val permutation = IntArray(2 * TABLE_SIZE)

        init {
            val shuffled = IntArray(TABLE_SIZE) { it }
            val random = Random(seed)
            for (slot in TABLE_SIZE - 1 downTo 1) {
                val pick = random.nextInt(slot + 1)
                val swapped = shuffled[slot]
                shuffled[slot] = shuffled[pick]
                shuffled[pick] = swapped
            }
            for (slot in 0 until 2 * TABLE_SIZE) permutation[slot] = shuffled[slot and (TABLE_SIZE - 1)]
        }

        fun noise(x: Float, y: Float, periodX: Int, periodY: Int): Float {
            val latticeX = floor(x).toInt()
            val latticeY = floor(y).toInt()
            val offsetX = x - latticeX
            val offsetY = y - latticeY
            val westColumn = wrap(latticeX, periodX)
            val eastColumn = wrap(latticeX + 1, periodX)
            val northRow = wrap(latticeY, periodY)
            val southRow = wrap(latticeY + 1, periodY)
            val blendX = fade(offsetX)
            val blendY = fade(offsetY)
            val northEdge = lerp(dot(hashAt(westColumn, northRow), offsetX, offsetY), dot(hashAt(eastColumn, northRow), offsetX - 1f, offsetY), blendX)
            val southEdge = lerp(dot(hashAt(westColumn, southRow), offsetX, offsetY - 1f), dot(hashAt(eastColumn, southRow), offsetX - 1f, offsetY - 1f), blendX)
            return lerp(northEdge, southEdge, blendY)
        }

        fun fbm(x: Float, y: Float, octaves: Int, periodX: Int, periodY: Int, lacunarity: Float, gain: Float): Float {
            var sum = 0f
            var amplitude = 1f
            var totalAmplitude = 0f
            var frequency = 1f
            var octavePeriodX = periodX
            var octavePeriodY = periodY
            repeat(octaves) {
                sum += amplitude * noise(x * frequency, y * frequency, octavePeriodX, octavePeriodY)
                totalAmplitude += amplitude
                amplitude *= gain
                frequency *= lacunarity
                octavePeriodX = (octavePeriodX * lacunarity).toInt().coerceAtLeast(1)
                octavePeriodY = (octavePeriodY * lacunarity).toInt().coerceAtLeast(1)
            }
            return if (totalAmplitude > 0f) sum / totalAmplitude else 0f
        }

        private fun hashAt(column: Int, row: Int): Int =
            permutation[(permutation[column and (TABLE_SIZE - 1)] + (row and (TABLE_SIZE - 1))) and (2 * TABLE_SIZE - 1)]

        private fun wrap(index: Int, period: Int): Int {
            val remainder = index % period
            return if (remainder < 0) remainder + period else remainder
        }

        private fun fade(t: Float): Float = t * t * t * (t * (t * 6f - 15f) + 10f)
        private fun lerp(from: Float, to: Float, t: Float): Float = from + t * (to - from)
        private fun dot(hash: Int, x: Float, y: Float): Float = when (hash and 7) {
            0 -> x
            1 -> x + y
            2 -> y
            3 -> -x + y
            4 -> -x
            5 -> -x - y
            6 -> -y
            else -> x - y
        }
    }

    /** [SphereNoise] as it was, the table's hash for every octave, read off the noise's own table. */
    private class TableSphere(private val permutation: IntArray) {

        fun fbmOnSphere(x: Double, y: Double, z: Double, radiusKm: Double, wavelengthKm: Double, octaves: Int): Double {
            var frequency = radiusKm / wavelengthKm
            var amplitude = 1.0
            var sum = 0.0
            var amplitudes = 0.0
            for (octave in 0 until octaves) {
                sum += amplitude * noise(x * frequency + SphereNoise.OCTAVE_OFFSET * octave, y * frequency, z * frequency)
                amplitudes += amplitude
                frequency *= 2.0
                amplitude *= 0.5
            }
            return sum / amplitudes
        }

        private fun noise(x: Double, y: Double, z: Double): Double {
            val cornerX = floor(x).toInt()
            val cornerY = floor(y).toInt()
            val cornerZ = floor(z).toInt()
            val offsetX = x - cornerX
            val offsetY = y - cornerY
            val offsetZ = z - cornerZ
            val blendX = fade(offsetX)
            val blendY = fade(offsetY)
            val blendZ = fade(offsetZ)
            val hashX = cornerX and (TABLE_SIZE - 1)
            val hashY = cornerY and (TABLE_SIZE - 1)
            val hashZ = cornerZ and (TABLE_SIZE - 1)
            val a = permutation[hashX] + hashY
            val aa = permutation[a] + hashZ
            val ab = permutation[a + 1] + hashZ
            val b = permutation[hashX + 1] + hashY
            val ba = permutation[b] + hashZ
            val bb = permutation[b + 1] + hashZ
            val near = lerp(
                lerp(dot(permutation[aa], offsetX, offsetY, offsetZ), dot(permutation[ba], offsetX - 1, offsetY, offsetZ), blendX),
                lerp(dot(permutation[ab], offsetX, offsetY - 1, offsetZ), dot(permutation[bb], offsetX - 1, offsetY - 1, offsetZ), blendX),
                blendY
            )
            val far = lerp(
                lerp(dot(permutation[aa + 1], offsetX, offsetY, offsetZ - 1), dot(permutation[ba + 1], offsetX - 1, offsetY, offsetZ - 1), blendX),
                lerp(dot(permutation[ab + 1], offsetX, offsetY - 1, offsetZ - 1), dot(permutation[bb + 1], offsetX - 1, offsetY - 1, offsetZ - 1), blendX),
                blendY
            )
            return lerp(near, far, blendZ)
        }

        private fun fade(t: Double): Double = t * t * t * (t * (t * 6 - 15) + 10)
        private fun lerp(from: Double, to: Double, t: Double): Double = from + t * (to - from)
        private fun dot(hash: Int, x: Double, y: Double, z: Double): Double {
            val selector = hash and 15
            val first = if (selector < 8) x else y
            val second = if (selector < 4) y else if (selector == 12 || selector == 14) x else z
            return (if (selector and 1 == 0) first else -first) + (if (selector and 2 == 0) second else -second)
        }
    }

    private companion object {
        const val SEED = 42L

        /** Perlin's table: the corners it tells apart along an axis. */
        const val TABLE_SIZE = 256

        /**
         * The lattices the Earth-sized planet asks for that are longer than the table: the ice's
         * hummocks (261 cycles round), the plate stage's fine relief (321), the terrain's sixth and
         * eighth octaves (416, 1,664), and the fine relief's fourth (2,568).
         */
        val LONG_PERIODS = intArrayOf(261, 321, 416, 1_664, 2_568)

        /** The longest of them, whose corners the gradient statistics count. */
        const val LONGEST_PERIOD = 2_568

        /** Periods the table covers: the terrain's base lattice, the roughness, the relay, and the table's own. */
        val SHORT_PERIODS = intArrayOf(13, 40, 200, 256)

        /** Both hashes, either side of the table's length. */
        val SEAM_PERIODS = intArrayOf(13, 200, 256, 257, 321, 2_568)
        const val SEAM_OCTAVES = 4
        const val SEAM_STEP = 3

        /** Sample points along each axis, one a lattice cell, at a point inside the cell. */
        const val SAMPLES_ALONG = 64
        const val OFFSET_X = 0.37f
        const val OFFSET_Y = 0.61f

        /** A sphere 300 lattice cells round: wider than the table, so its corners are hashed whole. */
        const val WIDE_RADIUS = 300.0
        const val SPHERE_SAMPLES = 4_096

        /**
         * Two fields drawn independently, over 4,096 samples a cell apart, correlate within about
         * `1 / sqrt(4096)`, 0.016, and within twice that counting neighbors' shared corners as
         * halving the samples; 0.2 is six of those, and a repeat is 1.
         */
        const val REPEAT_CORRELATION_BAR = 0.2

        /** A step from a corner small enough that the other corners' weight, `10 t^3`, is under a millionth of it. */
        const val PROBE_STEP = 1f / 1024f

        const val GRADIENT_DIRECTIONS = 8

        /** [PerlinNoise]'s eight gradients in its own order, each as its (column, row) components. */
        val DIRECTIONS = listOf(1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)

        /** The standard normal's one-sided point for one in a million. */
        const val NORMAL_ONE_IN_A_MILLION = 4.753424
    }
}
