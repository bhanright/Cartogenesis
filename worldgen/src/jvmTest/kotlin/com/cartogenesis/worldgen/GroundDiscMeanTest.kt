package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundDiscMean
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.CratonRelief
import com.cartogenesis.worldgen.pipeline.PlateStage
import java.util.Locale
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The disc mean the craton's long band is parted by and the shields' instrument reads with
 * ([GroundDiscMean]) is a disc on the ground at every latitude, across the poles, and the
 * area-weighted mean over it (docs/DESIGN_LEDGER.md, CP2).
 *
 * Three clauses, each on hand-made fields, each first asserting that it has cells inside the disc,
 * cells outside it and cells reached across a pole to judge:
 *
 *  - the footprint: a point source through the plate stage's own reader, `CratonRelief.inputs`, at 0,
 *    60 and 75 degrees and two rows from the pole; every cell nearer than the radius on the ground,
 *    by [GroundFrame]'s own great circle, is in the long band's footprint and no cell farther is;
 *  - the reference: on a grid of 64 by 32, a random field with a source two rows from a pole and a
 *    random mask, every cell's disc mean, masked and not, equals the mean computed outright over
 *    every cell of the grid, each cell weighed by the cosine of its latitude, to double rounding. A
 *    normalized mean does not keep a source's mass, so the far side of a pole is judged against
 *    this and not against a symmetry;
 *  - through the instrument: the footprint clause again through `ShieldBands.bandsAt`, with a mask
 *    that holds the whole fixture, since the instrument reads nothing outside its mask.
 *
 * The control is the box on the ground the long band was parted by before ([GroundBox]): run through
 * the same fixtures, its footprint reaches 1.41 times the radius along the diagonals and nothing
 * across a pole, and its mean is not the reference's.
 */
class GroundDiscMeanTest {

    private val config = WorldGenConfig.forRows(SEED, ROWS)
    private val frame = GroundFrame.of(config)
    private val radiusKm = PlateStage.cratonFlexuralWavelengthKm(config) / 2.0

    /** A footprint read against the disc on the ground: what it should hold and what it does. */
    private class Judgement(val label: String, val inside: Int, val missing: Int, val outside: Int, val included: Int, val crossPole: Int, val farthestKm: Double, val radiusKm: Double) {
        val holds: Boolean get() = missing == 0 && included == 0
        override fun toString(): String =
            "%s: inside %d (%d missing from the footprint, %d across the pole), outside %d (%d in the footprint); the footprint's farthest cell %.0f km, %.2f of the radius"
                .format(Locale.ROOT, label, inside, missing, crossPole, outside, included, farthestKm, farthestKm / radiusKm)
    }

    /** [footprint] of a point source at [source] against every cell's great-circle distance from it. */
    private fun judge(label: String, source: Int, footprint: BooleanArray, radiusKm: Double): Judgement {
        var inside = 0
        var missing = 0
        var outside = 0
        var included = 0
        var crossPole = 0
        var farthest = 0.0
        for (cell in 0 until frame.cellCount) {
            val km = frame.distanceKm(source, cell)
            if (footprint[cell]) farthest = maxOf(farthest, km)
            if (km < radiusKm * (1 - EDGE_SHARE)) {
                inside++
                if (!footprint[cell]) missing++
                if (frame.columnGap(frame.columnOf(source), frame.columnOf(cell)) > frame.cellsAcross / 4) crossPole++
            } else if (km > radiusKm * (1 + EDGE_SHARE)) {
                outside++
                if (footprint[cell]) included++
            }
        }
        return Judgement(label, inside, missing, outside, included, crossPole, farthest, radiusKm)
    }

    /** The sources: a quarter of the way round, on the rows nearest 0, 60 and 75 degrees north and the third row. */
    private val sources: List<Pair<String, Int>> = listOf(0.0, 60.0, 75.0).map { latitude ->
        val row = ((90.0 - latitude) / 180.0 * ROWS - 0.5).let { kotlin.math.round(it).toInt() }
        "%.0f degrees".format(Locale.ROOT, latitude) to row * config.width + config.width / 4
    } + ("two rows from the pole" to 2 * config.width + config.width / 4)

    private fun pointSource(source: Int) = FloatArray(frame.cellCount).also { it[source] = 1f }

    private fun assertSamples(judgements: List<Judgement>) {
        assertTrue("no cell inside a disc to judge", judgements.all { it.inside > 0 })
        assertTrue("no cell outside a disc to judge", judgements.all { it.outside > 0 })
        assertTrue("no cell across a pole to judge", judgements.sumOf { it.crossPole } > 0)
    }

    @Test
    fun `the long band's footprint is a disc on the ground`() {
        val judgements = sources.map { (label, source) ->
            val cells = frame.cellCount
            val inputs = CratonRelief.inputs(config, pointSource(source), FloatArray(cells) { 1f }, FloatArray(cells) { 1f }, FloatArray(cells))
            judge(label, source, BooleanArray(cells) { inputs.longNoise[it] != 0f }, radiusKm).also { println("DISC LONG BAND $it") }
        }
        assertSamples(judgements)
        assertTrue("the long band's footprint is not the disc: ${judgements.filter { !it.holds }}", judgements.all { it.holds })
    }

    @Test
    fun `the box on the ground fails the footprint`() {
        val judgements = sources.map { (label, source) ->
            val field = FloatField(config.width, config.height, pointSource(source))
            GroundBox.apply(field, radiusKm, config.cellWidthKm, config.cellHeightKm)
            judge(label, source, BooleanArray(frame.cellCount) { field.data[it] != 0f }, radiusKm).also { println("DISC CONTROL BOX $it") }
        }
        assertSamples(judgements)
        assertTrue("the box's footprint passed for a disc", judgements.any { !it.holds })
    }

    @Test
    fun `the disc mean is the mean over the disc computed outright`() {
        val small = GroundFrame(REFERENCE_COLUMNS, REFERENCE_ROWS, config.cellWidthKm * config.width / REFERENCE_COLUMNS, config.cellHeightKm * config.height / REFERENCE_ROWS)
        val radius = REFERENCE_RADIUS_ROWS * small.cellHeightKm
        val random = Random(SEED)
        val field = DoubleArray(small.cellCount) { random.nextDouble() * 2.0 - 1.0 }
        field[2 * small.cellsAcross + small.cellsAcross / 3] = REFERENCE_SOURCE
        val mask = BooleanArray(small.cellCount) { random.nextDouble() < REFERENCE_MASK_SHARE }
        val everywhere = BooleanArray(small.cellCount) { true }
        val disc = GroundDiscMean(small, radius)
        val largest = field.maxOf { abs(it) }
        val tolerance = referenceTolerance(small.cellsAcross, largest)
        var members = 0
        var others = 0
        var acrossThePole = 0
        val worst = DoubleArray(3)
        val masked = disc.maskedMean(field, mask)
        val whole = disc.maskedMean(field, everywhere)
        val boxed = FloatField(small.cellsAcross, small.cellsDown, FloatArray(small.cellCount) { field[it].toFloat() })
        GroundBox.apply(boxed, radius, small.cellWidthKm, small.cellHeightKm)
        for (center in 0 until small.cellCount) {
            var maskedSum = 0.0
            var maskedWeight = 0.0
            var wholeSum = 0.0
            var wholeWeight = 0.0
            for (cell in 0 until small.cellCount) {
                if (small.distanceKm(center, cell) > radius) { others++; continue }
                members++
                if (small.columnGap(small.columnOf(center), small.columnOf(cell)) > small.cellsAcross / 4) acrossThePole++
                val ground = small.cosLatitude[small.rowOf(cell)]
                wholeSum += ground * field[cell]
                wholeWeight += ground
                if (mask[cell]) {
                    maskedSum += ground * field[cell]
                    maskedWeight += ground
                }
            }
            val maskedReference = if (maskedWeight > 0.0) maskedSum / maskedWeight else 0.0
            val wholeReference = wholeSum / wholeWeight
            worst[0] = maxOf(worst[0], abs(masked[center] - maskedReference))
            worst[1] = maxOf(worst[1], abs(whole[center] - wholeReference))
            worst[2] = maxOf(worst[2], abs(boxed.data[center] - wholeReference))
        }
        println(
            "DISC REFERENCE %d by %d, radius %.0f km (%.1f rows): %d member pairs (%d across a pole), %d outside; worst gap masked %.2e, whole %.2e (tolerance %.2e); the box's worst gap %.2e"
                .format(Locale.ROOT, small.cellsAcross, small.cellsDown, radius, REFERENCE_RADIUS_ROWS, members, acrossThePole, others, worst[0], worst[1], tolerance, worst[2])
        )
        assertTrue("no member to judge", members > 0)
        assertTrue("no cell outside a disc to judge", others > 0)
        assertTrue("no member across a pole to judge", acrossThePole > 0)
        assertTrue("the masked disc mean is ${worst[0]} from the reference", worst[0] <= tolerance)
        assertTrue("the disc mean is ${worst[1]} from the reference", worst[1] <= tolerance)
        assertTrue("the box's mean passed for the disc's, at most ${worst[2]} from it", worst[2] > tolerance)
    }

    @Test
    fun `the instrument reads a disc on the ground`() {
        val judgements = sources.map { (label, source) ->
            val elevation = DoubleArray(frame.cellCount).also { it[source] = 1.0 }
            val bands = ShieldBands.bandsAt(config, elevation, BooleanArray(frame.cellCount) { true }, 2.0 * radiusKm)
            judge(label, source, BooleanArray(frame.cellCount) { bands.long[it] != 0.0 }, radiusKm).also { println("DISC INSTRUMENT $it") }
        }
        assertSamples(judgements)
        assertTrue("the instrument's long band is not the disc: ${judgements.filter { !it.holds }}", judgements.all { it.holds })
    }

    private companion object {
        const val SEED = 1L

        /** Rows of the footprint's fixture: Earth's planet at 78 km a row, the long band's disc about seven rows across. */
        const val ROWS = 256

        /** A cell this share of the radius from the rim is left unjudged: its side of the rim is the arithmetic's rounding. */
        const val EDGE_SHARE = 1e-9

        const val REFERENCE_COLUMNS = 64
        const val REFERENCE_ROWS = 32

        /** The reference's disc, in its rows: wide enough to cross the pole from the source two rows short of it. */
        const val REFERENCE_RADIUS_ROWS = 3.7

        /** The source two rows from the pole: ten times the field's largest otherwise. */
        const val REFERENCE_SOURCE = 10.0

        /** The share of cells the reference's random mask holds. */
        const val REFERENCE_MASK_SHARE = 0.6

        /**
         * How far the disc mean may stand from the reference, [largest] the field's largest
         * magnitude: each row's running sum takes at most [cellsAcross] roundings, each at most half
         * an ulp of a partial sum no larger than [cellsAcross] times the largest, and a row's
         * interval is the difference of two of them; the weighted mean of the rows' intervals adds
         * no more than that, and its own few roundings are a part in 2^52 of the mean.
         */
        fun referenceTolerance(cellsAcross: Int, largest: Double): Double =
            4.0 * cellsAcross.toDouble() * cellsAcross * DOUBLE_HALF_ULP * largest

        const val DOUBLE_HALF_ULP = 1.1102230246251565e-16
    }
}
