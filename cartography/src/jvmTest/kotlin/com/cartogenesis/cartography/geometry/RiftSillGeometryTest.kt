package com.cartogenesis.cartography.geometry

import com.cartogenesis.worldgen.CalibrationPlanet
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.BoundaryClass
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.PlateType
import com.cartogenesis.worldgen.pipeline.TerrainStage
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The sills between a rift's half-grabens are not straight bars across the trough.
 *
 * Since L1 a rift breaks every 60 to 160 km, and a join drawn square to the rift's axis is a rung
 * across the trough: on a rift running north-south it is a grid row, on one running east-west a
 * column, which is rule 13's straight grid-bearing edge. Earth's accommodation zones are relay
 * ramps where overlapping border faults hand the extension on, oblique and curved (Rosendahl 1987;
 * Morley and others 1990 on transfer zones).
 *
 * Read on the plate floor, where the sills are made: its level lines every [LEVEL_STEP_METERS]
 * over the valley and its shoulders on their continental flanks within [JOIN_REACH_KM] of a join,
 * through every detector of the geometry census, on the chosen seed's ([SEED_RULE]) north-south
 * rift and its two east-west ones separately. The bars are the census's natural controls at a place family sized to
 * this layer ([SILL_PLACES]) rather than to a whole world's, since the lines here are the sills and
 * nothing else. No detector may find a violation; the three that read a line's own shape,
 * [MEASURED], must have lines enough to read, and the layer-wide ones have too few components on a
 * few rifts' joins to be measured and say so.
 *
 * Shown failing on the joins drawn square to the axis, before the relay ramps, on the trough then
 * 328 km across: on the north-south rift the straight runs along the east-west bearing read 1.53
 * times the others' (the rungs), and the crease detector 9.98 against its natural bar of 4.37, a
 * turn of 177 degrees at cell (259, 279), where a level line ran up one side of a rung and back
 * down the other. With the relay ramps the bearing count read 1.19, and the crease 9.38 while the
 * trough stayed that wide. At Earth's valley width, 55 km, the ramps read 1.03 and 3.17, and so
 * would the rungs, 1.03 and 2.56: a join square to a valley 4.7 cells across at 512 rows is too
 * short a line for the census to tell from natural ground, so at this width the test no longer
 * separates the two and stands as a check on the valley and its shoulders, not as the rungs'
 * guard (docs/DESIGN_LEDGER.md, L1). The straight-facet and aligned-side detectors never caught
 * the rungs, each being a few cells long. The east-west rifts read clean throughout: too few joins
 * for the bearing count, and their rungs, down columns, made no crease past the bar. Since P1d the
 * bearing count calls a reading past its bar a violation however few blocks hold it, and the
 * east-west rifts' level lines prefer the rows' bearing, the rifts' own axis, not the rungs'
 * (recorded below; docs/DESIGN_LEDGER.md, P1d).
 */
class RiftSillGeometryTest {

    @Test
    fun `a rift's sills cross its trough as ragged oblique ramps, not straight rungs`() {
        // On the 12,000 km planet with its fourteen plates, where a valley 55 km across is four
        // cells at 512 rows; on the Earth-sized planet's 39 km cells it is one and a half, too few
        // for a level line's shape. The seed is the lowest with rifts long enough both ways.
        val (seed, config, report) = (1L..LAST_SEED_TRIED).asSequence().map { seed ->
            val config = CalibrationPlanet.of(WorldGenConfig.forRows(seed, ROWS))
            Triple(seed, config, PlateStage.presentRiftSegments(config))
        }.firstOrNull { (_, config, report) ->
            val spans = spansOf(config, report).values
            val minimumKm = SPAN_IN_LONGEST_HALF_GRABENS * config.tectonics.riftSegmentMaxKm
            spans.any { it.first > BEARING_DOMINANCE * it.second && it.first >= minimumKm } &&
                spans.any { it.second > BEARING_DOMINANCE * it.first && it.second >= minimumKm }
        } ?: fail("no seed from 1 to $LAST_SEED_TRIED is $SEED_RULE")
        val plates = PlateStage.generate(config, TerrainStage.generate(config))
        val frame = GridFrame(config.width, config.height, config.cellWidthKm, config.cellHeightKm)
        val failures = ArrayList<String>()
        val (northSouth, eastWest) = riftsByBearing(config, report)
        println("RIFT SILLS seed $seed: north-south pairs $northSouth, east-west pairs $eastWest")
        assertTrue(northSouth.isNotEmpty() && eastWest.isNotEmpty(), "seed $seed has no rift of one bearing or the other to read")
        listOf("north-south" to northSouth, "east-west" to eastWest).forEach { (name, pairs) ->
            val nearJoin = sillCells(config, report, plates, pairs)
            val heights = plates.height.data
            val inside = nearJoin.indices.filter { nearJoin[it] }
            val low = inside.minOf { heights[it] }
            val high = inside.maxOf { heights[it] }
            val step = (LEVEL_STEP_METERS / config.scale.reliefSpanMetres).toFloat()
            val levels = generateSequence(low + step / 2) { it + step }.takeWhile { it < high }.toList().toFloatArray()
            val layer = Layer("$name rift sills", MapLayers.levelLines(heights, levels, frame, nearJoin))
            val reading = GeometryGuard.read(layer, frame, Judge(GeometryGuard.TESTS_PER_LAYER, Judge.PLACE_TESTS * SILL_PLACES))
            Detector.entries.forEach { detector ->
                val verdict = reading.verdict(detector)
                println("RIFT SILLS seed $seed at $ROWS rows, $name rifts, ${inside.size} cells, ${levels.size} levels: ${detector.label} ${verdict.outcome} ${verdict.text}")
                if (verdict.outcome == Outcome.VIOLATION) {
                    failures += "$name ${detector.label}: ${verdict.text}"
                }
                if (verdict.outcome == Outcome.INSUFFICIENT && detector in MEASURED) {
                    failures += "$name ${detector.label} could not be measured: ${verdict.text}"
                }
            }
        }
        // Recorded at TH1-1: on the history's seed 42 every detector read its rifts clean, but the
        // longest level line over its east-west rifts ran 385 km, short of the 429 km the straight
        // facets need, so that one could not read them (docs/DESIGN_LEDGER.md, TH1-1). TH1-2 draws a
        // rift only with continent on both sides, and seed 42 keeps no north-south rift; seed 14,
        // the lowest seed whose rifts ran both ways for hundreds of kilometers (762 km north-south,
        // 984 km east-west), stood in (docs/DESIGN_LEDGER.md, TH1-2). TH1-2c's lattice turn took
        // seed 14's north-south rift away, and seed 29 is the lowest seed whose rifts run both ways
        // for hundreds of kilometers now (1,078 km north-south, 1,805 km east-west; seeds 1 to 28
        // carry one way or the other, or a north-south rift of 316 km or less), which stands in
        // (docs/DESIGN_LEDGER.md, TH1-2c). Phase 5's fixes to the history moved every world and took
        // seed 29's north-south rift away too, so the seed is now chosen by [SEED_RULE]'s rule:
        // seed 13 on those worlds (1,464 km north-south; 1,125 and 363 km east-west).
        // Recorded at P1d, whose bearing count calls a reading past its bar a violation however few
        // blocks hold it: seed 29's east-west rifts' level lines ran along the rows' bearing 2.22
        // times the neighbors' (lower bound 1.38) over 71 blocks, short of the 239 a clean reading
        // needs, while its north-south rift's read 1.01 along its axis; not separated
        // (docs/DESIGN_LEDGER.md, P1d). Seed 13's east-west rifts hold 3 blocks at that bearing,
        // 1.02 times, too few to say either way, so that half is not shown gone, only unread.
        // What seed 13 records is the other half, TH1-1's: the level lines near its joins run 341 km
        // at the longest north-south and 224 km east-west, short of the 429 km the straight facets
        // need, the 284 km of an aligned side and the 287 km of a crease's two arms.
        // The signature keeps each verdict's reading up to its first semicolon: the run the bar
        // needs and the longest line the rift offers, without the window count and the worst cell.
        KnownFailures.expect(
            "TH1-1: the history's rifts are too short near their joins for every detector to read their sills",
            "north-south straight facets could not be measured: no line long enough to hold a run at the bar of 36.6 cell widths: 429 km needed, the longest 341 km; east-west straight aligned side could not be measured: no line long enough to hold a side at the bar of 24.2 steps: 284 km needed, the longest 224 km; east-west straight facets could not be measured: no line long enough to hold a run at the bar of 36.6 cell widths: 429 km needed, the longest 224 km; east-west creases could not be measured: no line long enough to hold two arms reaching the crease bar of 4.37: 287 km needed, the longest 224 km"
        ) {
            if (failures.isNotEmpty()) {
                throw RecordedViolation("a rift's sills run straight: $failures", failures.joinToString("; ") { it.substringBefore("; ") })
            }
        }
    }

    /**
     * The seed's longest rift running north-south and its two longest running east-west, as plate
     * pairs: a rift runs one way where its cells span [BEARING_DOMINANCE] times as far on the ground
     * that way as the other. Chosen from the world rather than named, since the tectonic history
     * makes the plates (docs/DESIGN_LEDGER.md, TH1-1); main named its pairs 2-7, 10-11 and 1-4.
     */
    private fun riftsByBearing(config: WorldGenConfig, report: PlateStage.RiftSegmentReport): Pair<Set<Int>, Set<Int>> {
        val spans = spansOf(config, report)
        val northSouth = spans.filter { (_, s) -> s.first > BEARING_DOMINANCE * s.second }.entries
            .sortedByDescending { it.value.first }.take(1).map { it.key }.toSet()
        val eastWest = spans.filter { (_, s) -> s.second > BEARING_DOMINANCE * s.first }.entries
            .sortedByDescending { it.value.second }.take(2).map { it.key }.toSet()
        return northSouth to eastWest
    }

    /** Each rift's span on the ground, by its plate pair: north-south and east-west, km. */
    private fun spansOf(config: WorldGenConfig, report: PlateStage.RiftSegmentReport): Map<Int, Pair<Double, Double>> {
        val byPair = report.cell.indices.groupBy { report.lowId[it] * PAIR_STRIDE + report.highId[it] }
        return byPair.mapValues { (_, entries) ->
            val rows = entries.map { report.cell[it] / config.width }
            val columns = entries.map { report.cell[it] % config.width }
            // A rift that crosses the wrap is read the short way round.
            val sorted = columns.sorted()
            var widestGap = config.width - sorted.last() + sorted.first()
            for (index in 1 until sorted.size) widestGap = maxOf(widestGap, sorted[index] - sorted[index - 1])
            val acrossKm = (config.width - widestGap) * config.cellWidthKm
            val alongKm = (rows.max() - rows.min()) * config.cellHeightKm
            alongKm to acrossKm
        }
    }

    /**
     * The rift within [JOIN_REACH_KM] of a join of the rifts in [pairs]: every cell of the rift's
     * corridor on a continental plate no further on the ground from one of the rift's own cells
     * than its shoulders reach, `riftShoulderOffsetKm` and `riftShoulderWidthKm` together, taking
     * the nearest such cell's distance to its join. The valley itself, 27.5 km either side, is two
     * or three cells at 512 rows, too few for a line's shape to be read; the shoulders are where a
     * join drawn square to the rift would run on as a bar. The oceanic side of a
     * pair that has one is a spreading ridge's flank and has no half-grabens or sills; its level
     * lines run the length of the rift and are the ridge's to answer for, not this test's.
     */
    private fun sillCells(
        config: WorldGenConfig,
        report: PlateStage.RiftSegmentReport,
        plates: PlateResult,
        pairs: Set<Int>
    ): BooleanArray {
        val nearestClass = plates.nearestBoundaryClass
        val cellsAcross = config.width
        val cellsDown = config.height
        val toJoinKm = FloatArray(cellsAcross * cellsDown) { Float.NaN }
        val nearestKm = DoubleArray(cellsAcross * cellsDown) { Double.MAX_VALUE }
        val reachKm = config.tectonics.riftShoulderOffsetKm + config.tectonics.riftShoulderWidthKm
        val reachColumns = ceil(reachKm / config.cellWidthKm).toInt()
        val reachRows = ceil(reachKm / config.cellHeightKm).toInt()
        val rift = BoundaryClass.CONTINENTAL_RIFT.ordinal
        report.cell.indices.forEach { entry ->
            if (report.lowId[entry] * PAIR_STRIDE + report.highId[entry] !in pairs) return@forEach
            val column = report.cell[entry] % cellsAcross
            val row = report.cell[entry] / cellsAcross
            for (rowStep in -reachRows..reachRows) {
                val atRow = row + rowStep
                if (atRow < 0 || atRow >= cellsDown) continue
                for (columnStep in -reachColumns..reachColumns) {
                    val km = sqrt(
                        (columnStep * config.cellWidthKm).let { it * it } + (rowStep * config.cellHeightKm).let { it * it }
                    )
                    if (km > reachKm) continue
                    val cell = atRow * cellsAcross + (column + columnStep).mod(cellsAcross)
                    if (nearestClass[cell] != rift || km >= nearestKm[cell]) continue
                    if (plates.plates[plates.plateId[cell]].type != PlateType.CONTINENTAL) continue
                    nearestKm[cell] = km
                    toJoinKm[cell] = report.toJoinKm[entry]
                }
            }
        }
        return BooleanArray(toJoinKm.size) { !toJoinKm[it].isNaN() && abs(toJoinKm[it]) <= JOIN_REACH_KM }
    }

    private companion object {
        /**
         * The rule the seed is chosen by: the lowest from 1 whose longest rift running north-south
         * and whose longest running east-west each span at least [SPAN_IN_LONGEST_HALF_GRABENS] of
         * the longest half-grabens, `riftSegmentMaxKm`, so each way holds a run of joins and not one
         * or two. The seeds the case stood on before were picked by the same question by hand:
         * seed 14 (762 and 984 km), then seed 29 (1,078 and 1,805 km).
         */
        const val SEED_RULE = "the lowest seed with rifts of four longest half-grabens both ways"
        const val SPAN_IN_LONGEST_HALF_GRABENS = 4.0

        /**
         * How far the rule looks before it gives up, a policy: of seeds 1 to 60 two meet it on
         * today's worlds (13 and 18), so two hundred leaves room for worlds whose long rifts are
         * rarer. A seed's rifts on this planet cost under half a second to read.
         */
        const val LAST_SEED_TRIED = 200L
        const val ROWS = 512
        const val PAIR_STRIDE = 1000

        /** How many times farther one way a rift's cells must span than the other for it to run that way. */
        const val BEARING_DOMINANCE = 2.0

        /**
         * How far along the rift from a join the sill's ground is read: twice the accommodation
         * zone's 25 km half-length, so the whole sill at the axis and the start of each basin either
         * side of it. A relay moves the join by up to half the half-graben's length less 12.5 km
         * toward the walls, so there the read takes in most of a saddle and not all of it.
         */
        const val JOIN_REACH_KM = 50f

        /** The floor's level lines' spacing: a hundred meters, a tenth of a sill's height or less. */
        const val LEVEL_STEP_METERS = 100.0

        /** The detectors that read each line's own shape, which every rift here has lines enough for. */
        val MEASURED = setOf(Detector.ALIGNED_SIDE, Detector.FACETS, Detector.CREASES)

        /**
         * The place family's size, in windows: this layer's own, a few hundred on these rifts, held
         * at two thousand so a busier rift does not lower the bar under it.
         */
        const val SILL_PLACES = 2_000
    }
}
