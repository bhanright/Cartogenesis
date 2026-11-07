package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.BoundaryClass
import com.cartogenesis.worldgen.pipeline.CratonReliefSeam
import com.cartogenesis.worldgen.pipeline.CrustHistory
import com.cartogenesis.worldgen.pipeline.CrustMap
import com.cartogenesis.worldgen.pipeline.Isostasy
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.TectonicHistory
import com.cartogenesis.worldgen.pipeline.TerrainStage
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.test.Test
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue

/**
 * The continents' configuration over many worlds, as Earth's supercontinent cycle would scatter it
 * (docs/DESIGN_LEDGER.md, TH1-1): the largest landmass's share,
 * Korčák's K, the passive share of the crust's edge and the collision share of the boundaries are
 * phase-dependent, so they are read as distributions over a predeclared ensemble rather than held
 * per world.
 *
 * The categories are [CrustMeasures.Phase]'s, defined before the ensemble was first run: assembled
 * where one landmass holds three quarters of the land, as Meert's definition of a supercontinent
 * has it (Evans, Li and Murphy 2016), highly dispersed under 0.39, intermediate between. The
 * frequencies they are compared with are a calibration hypothesis, not a measurement: about a
 * quarter assembled, and the remaining three quarters split 60 to 15 between intermediate and
 * highly dispersed on no better evidence than Earth's last cycle spending most of its dispersal
 * near the middle. The history draws its worlds' phases from Earth's own cycles, a supercontinent
 * standing for 0.31 of the cycle (`TectonicsConfig.assembledShareOfCycle`), and the counts are
 * reported against the hypothesis, not fitted to it. Each count is reported with its binomial
 * interval.
 *
 * The land's hemisphere is read too, the share of all land in each world's most land-rich
 * hemisphere ([CrustMeasures.landHemisphereShare]), with the time since the world's breakup began:
 * Earth's is 0.811 some 200 Myr after Pangea began to part. A world as far into its dispersal as
 * Earth, its breakup [EARTH_LIKE_DISPERSAL_MYR] Myr ago or more, crowds its land into one hemisphere
 * no more than Earth does, on the median, give or take half the way to the 0.886 the TH1-1 history's
 * worlds read there, its continents crawling at a third of Earth's speeds (docs/DESIGN_LEDGER.md,
 * TH1-1b): the bar is midway, [CROWDED_HEMISPHERE_BAR].
 *
 * The ensemble fails where every world looks alike (the largest landmass's share spread over less
 * than the intermediate band's own width between its tenth and ninetieth percentiles), where a
 * category never appears, or where one appears so much more often than the hypothesis says that a
 * binomial count as large would come up less than once in a thousand ensembles. The same is asked of
 * an independent set of validation seeds, so the calibration seeds cannot have been fitted.
 *
 * The plate stage alone, at 512 rows: the configuration is the history's, and erosion moves no
 * landmass's share. Main's plates made one character of world on every seed (the design's measures:
 * the largest landmass 0.37 to 0.94 of the land on three seeds, with no history to place it in a
 * cycle at all).
 */
class ContinentalConfigurationEnsembleTest {

    @Test
    fun `the calibration seeds span the cycle`() = assertSpansTheCycle("calibration", CALIBRATION_SEEDS)

    @Test
    fun `the validation seeds span the cycle`() = assertSpansTheCycle("validation", VALIDATION_SEEDS)

    /**
     * The hypothesis's intermediate share, read over the sixty predeclared worlds together: the
     * count fails where a binomial draw of sixty at 0.60 would come out as low less than once in a
     * thousand ensembles, the lower tail's mirror of the excess clauses' bar; at sixty that is 23
     * or fewer. Pooled, because a set of thirty cannot tell 10 from 0.60 at that level (its bar
     * would be 9), and because a configuration is a statistic of the ensemble, not of a set. Each
     * set's own tail is printed beside it.
     *
     * Recorded where it fails: the history's worlds are intermediate a third of the time where
     * Earth's cycle says three fifths (docs/DESIGN_LEDGER.md, CP1); 20 of 60 on CA1's worlds, 18
     * again on CP2's, 22 on CP2's over the history CA1b and BR1 left (CP2).
     */
    @Test
    fun `the sixty worlds are intermediate about as often as Earth's cycle says`() {
        val readings = (CALIBRATION_SEEDS + VALIDATION_SEEDS).map { readingOf(it) }
        val target = TARGET_SHARES.getValue(CrustMeasures.Phase.INTERMEDIATE)
        fun intermediate(of: List<Reading>) = of.count { CrustMeasures.phaseOf(it.largest) == CrustMeasures.Phase.INTERMEDIATE }
        val count = intermediate(readings)
        val tail = lowerTail(count, readings.size, target)
        for ((name, seeds) in listOf("calibration" to CALIBRATION_SEEDS, "validation" to VALIDATION_SEEDS)) {
            val set = seeds.map { readingOf(it) }
            println(
                "ENSEMBLE %s intermediate %d of %d; a count this low or lower %.5f"
                    .format(Locale.ROOT, name, intermediate(set), set.size, lowerTail(intermediate(set), set.size, target))
            )
        }
        println(
            "ENSEMBLE pooled intermediate %d of %d against the hypothesis's %.2f; a count this low or lower %.5f (fails under %.3f)"
                .format(Locale.ROOT, count, readings.size, target, tail, GROSS_EXCESS_PROBABILITY)
        )
        // The signature is the count and its tail, so a world lost from the band, or regained, is a
        // different failure and fails the clause until it is recorded again; a fixed phrase would
        // take any count at or under the bar.
        KnownFailures.expect(SHORTFALL_FINDING, "22 of 60, tail 2.21e-04") {
            if (tail < GROSS_EXCESS_PROBABILITY) {
                throw RecordedViolation(
                    "the sixty worlds read intermediate %d times against the hypothesis's %.2f, a count this low %.2e (fails under %.3f)"
                        .format(Locale.ROOT, count, target, tail, GROSS_EXCESS_PROBABILITY),
                    "%d of %d, tail %.2e".format(Locale.ROOT, count, readings.size, tail)
                )
            }
        }
    }

    /**
     * Every world's plates move at every step after the first: the forces booked on the boundaries
     * move some plate, so the rotations are the forces' and not left as they were
     * (`PlateSpeedRecord.unforcedStepsMyrAgo`), and the median plate's root-mean-square speed is
     * above nothing. Every plate on Earth moves; a world whose plates stand still has nothing to
     * start it, since a boundary between still plates books no force (docs/DESIGN_LEDGER.md, CP1).
     *
     * The control is the world the history froze before CP1, seed 1004: its build left one ocean
     * plate round the supercontinent with no rotation, and it stood still for 200 Myr.
     */
    @Test
    fun `the plates move at every step of every world`() {
        val still = ArrayList<String>()
        for (seed in CALIBRATION_SEEDS + VALIDATION_SEEDS) {
            val history = historyReadingOf(seed)
            if (history.unforcedSteps > 0 || history.slowestMedianSpeedMmPerYear <= 0.0) {
                still.add(
                    "seed %d (%d steps unforced, slowest median speed %.1f mm a year)"
                        .format(Locale.ROOT, seed, history.unforcedSteps, history.slowestMedianSpeedMmPerYear)
                )
            }
        }
        println("HISTORY STILL worlds: ${still.size} of ${CALIBRATION_SEEDS.size + VALIDATION_SEEDS.size} ${still.joinToString("; ")}")
        assertTrue("worlds whose plates stand still: $still", still.isEmpty())
    }

    /**
     * The sixty worlds' interiors drown no more often than Earth's: the count of worlds whose share
     * of the drowned crust lying more than [CrustMeasures.INTERIOR_DROWNING_KM] inside the crust's
     * edge exceeds Earth's 0.291 is no larger than a fair coin would give once in a thousand
     * ensembles, by composition and by elevation. A sign test: if a world's interiors drowned as
     * Earth's do, half the sixty would read above Earth and half below, whatever the spread, and no
     * distribution is assumed. At sixty the bar is 42; CP1 read 50 and 51 (docs/DESIGN_LEDGER.md,
     * CP2).
     *
     * Printed beside it, each world's ring, the crust within the same distance of its edge: its
     * share of the crust and of the ring drowned, and the share of the interior crust drowned
     * ([CrustMeasures.ringAndInterior]; Earth 0.292, 0.681 and 0.116), so a world whose short coast
     * cannot hold the sea is seen for what it is.
     */
    @Test
    fun `the sixty worlds' interiors drown no more often than Earth's`() {
        val complaints = drowningComplaints((CALIBRATION_SEEDS + VALIDATION_SEEDS).map { readingOf(it) })
        assertTrue("the interiors drown more often than Earth's: " + complaints.joinToString("; "), complaints.isEmpty())
    }

    /**
     * The control for the drowning and layout clauses, run on demand (the environment's
     * [CONTROLS_ENVIRONMENT] set, since it reads the sixty plate stages again): the craton as it was
     * drawn before CP2, its shape at one deviation over every wavelength ([CratonReliefSeam]), with the
     * floor off as it is now. Both clauses fail on it, as on CP2's worlds; its last reading on CP2's
     * branch, 47 and 54 of the sixty drowning more than Earth's by composition and by elevation, and 2
     * of 53 worlds read away from an edge disagreeing on the layout (docs/DESIGN_LEDGER.md, CP2).
     */
    @Test
    fun `the drowning and layout clauses fail on the craton's one figure, on demand`() {
        assumeTrue("the ensemble's controls run with $CONTROLS_ENVIRONMENT set", System.getenv(CONTROLS_ENVIRONMENT) != null)
        val seeds = CALIBRATION_SEEDS + VALIDATION_SEEDS
        val readings = seeds.associateWith { read(it, CratonReliefSeam()) }
        val drowning = drowningComplaints(seeds.map { readings.getValue(it) })
        val layout = layoutDisagreements(seeds) { readings.getValue(it).largest }
        println("CONTROL the craton's one figure: drowning %s; layout %d disagree".format(Locale.ROOT, drowning, layout.size))
        assertTrue("the drowning clause passes on the craton's one figure", drowning.isNotEmpty())
        assertTrue("the layout clause passes on the craton's one figure", layout.isNotEmpty())
    }

    /** The drowning clause's complaints over [readings], printed as the clause prints them; empty where it holds. */
    private fun drowningComplaints(readings: List<Reading>): List<String> {
        val n = readings.size
        val bar = (0..n).last { upperTail(it, n, FAIR_COIN) >= GROSS_EXCESS_PROBABILITY }
        fun medianOf(values: List<Double>) = values.filter { !it.isNaN() }.sorted().let { if (it.isEmpty()) Double.NaN else it[it.size / 2] }
        println(
            "DROWNING rings over the sixty, median: %.3f of the crust (Earth %.3f), %.3f of the ring drowned (Earth %.3f), %.3f of the interior crust drowned (Earth %.3f)"
                .format(Locale.ROOT, medianOf(readings.map { it.ring.ringShareOfCrust }), CrustMeasures.EARTH_RING_SHARE_OF_CRUST,
                    medianOf(readings.map { it.ring.ringDrownedShare }), CrustMeasures.EARTH_RING_DROWNED_SHARE,
                    medianOf(readings.map { it.ring.interiorDrownedShare }), CrustMeasures.EARTH_INTERIOR_CRUST_DROWNED_SHARE)
        )
        val complaints = ArrayList<String>()
        for ((label, shares) in listOf(
            "composition" to readings.map { it.interiorDrownedByComposition },
            "elevation" to readings.map { it.interiorDrownedByElevation }
        )) {
            val above = shares.count { it > CrustMeasures.EARTH_INTERIOR_DROWNED_SHARE }
            println(
                "DROWNING the crust by %s: median %.3f; %d of %d worlds above Earth's %.3f (at most %d, a count a fair coin passes once in a thousand)"
                    .format(Locale.ROOT, label, medianOf(shares), above, n, CrustMeasures.EARTH_INTERIOR_DROWNED_SHARE, bar)
            )
            if (above > bar) complaints.add("by $label $above of $n worlds drown more of their interior than Earth's ${CrustMeasures.EARTH_INTERIOR_DROWNED_SHARE}")
        }
        return complaints
    }

    /**
     * The plate stage reads the crust's layout: on every world whose crust, read on its own, lies
     * farther from a phase's edge than [PHASE_EDGE_TOLERANCE], the stage's largest landmass is in the
     * same phase as the crust's. The crust's reading is the history's present read onto the map and
     * floated by Airy alone ([HistoryReading.crustLayoutLargest]), cut at Earth's ocean share; the
     * stage adds the base relief, the belts, the blurred heat and the fill to it. CP1 found 14 of the
     * sixty read toward dispersal by the stage alone, the shape noise drowning platforms that stood at
     * the cut (docs/DESIGN_LEDGER.md, CP1 and CP2).
     */
    @Test
    fun `the stage reads the crust's layout`() {
        val disagreeing = layoutDisagreements(CALIBRATION_SEEDS + VALIDATION_SEEDS) { readingOf(it).largest }
        assertTrue("the stage reads another phase than the crust's on ${disagreeing.size} worlds: $disagreeing", disagreeing.isEmpty())
    }

    /**
     * The layout clause's disagreements over [seeds], [stageLargest] a world's largest landmass on the
     * stage, printed as the clause prints them; empty where it holds.
     */
    private fun layoutDisagreements(seeds: List<Long>, stageLargest: (Long) -> Double): List<String> {
        val disagreeing = ArrayList<String>()
        val differences = ArrayList<Double>()
        var read = 0
        for (seed in seeds) {
            val stage = stageLargest(seed)
            val crust = historyReadingOf(seed).crustLayoutLargest
            differences.add(abs(stage - crust))
            val nearAnEdge = abs(crust - CrustMeasures.DISPERSED_LARGEST_SHARE) <= PHASE_EDGE_TOLERANCE ||
                abs(crust - CrustMeasures.ASSEMBLED_LARGEST_SHARE) <= PHASE_EDGE_TOLERANCE
            val agree = CrustMeasures.phaseOf(stage) == CrustMeasures.phaseOf(crust)
            if (!agree) {
                println(
                    "LAYOUT seed %d: the crust reads %.3f (%s), the stage %.3f (%s)%s".format(
                        Locale.ROOT, seed, crust, CrustMeasures.phaseOf(crust), stage, CrustMeasures.phaseOf(stage),
                        if (nearAnEdge) ", the crust within the tolerance of an edge" else ""
                    )
                )
            }
            if (nearAnEdge) continue
            read++
            if (!agree) disagreeing.add("%d (crust %.3f, stage %.3f)".format(Locale.ROOT, seed, crust, stage))
        }
        val sorted = differences.sorted()
        println(
            "LAYOUT the stage against the crust over %d worlds: median absolute difference %.3f (the tolerance %.3f, CP1's); %d of the %d read away from an edge disagree"
                .format(Locale.ROOT, seeds.size, sorted[sorted.size / 2], PHASE_EDGE_TOLERANCE, disagreeing.size, read)
        )
        return disagreeing
    }

    private class Reading(
        val largest: Double,
        val korcak: Double,
        val passive: Double,
        val collision: Double,
        val hemisphere: Double,
        /** When the world's supercontinent began to part, Myr ago; NaN if it has not. */
        val breakupMyrAgo: Double,
        /**
         * The share of the drowned crust lying more than [CrustMeasures.INTERIOR_DROWNING_KM] inside
         * the crust's edge, the crust read by composition and by elevation.
         */
        val interiorDrownedByComposition: Double,
        val interiorDrownedByElevation: Double,
        /** The ring and the interior of the crust by composition, and how much of each is drowned. */
        val ring: CrustMeasures.RingAndInterior
    )

    /**
     * What the history does through a world's cycle, read on its own lattice ([HistoryLand]): how
     * many steps after the first its forces moved no plate, the slowest step's median plate speed
     * (mm a year), how many Myr after the breakup its largest landmass stood at three quarters of
     * the land or more (NaN if it has not broken), and how many lasting rises that share took
     * afterwards.
     */
    private class HistoryReading(
        val breakupMyrAgo: Double,
        val unforcedSteps: Int,
        val slowestMedianSpeedMmPerYear: Double,
        val assembledMyrAfterBreakup: Double,
        val lastingRises: Int,
        /**
         * The crust's own layout: the largest landmass's share of the land where the history's
         * present, read onto the map, is floated by Airy alone ([Isostasy.Columns], the rifts' and
         * back-arcs' heat as the history left it) and cut at Earth's ocean share.
         */
        val crustLayoutLargest: Double
    )

    /** [seed]'s world read at [ROWS], its plate stage drawn with [cratonReliefSeam]'s craton where one is given (the controls). */
    private fun read(seed: Long, cratonReliefSeam: CratonReliefSeam? = null): Reading {
        val config = WorldGenConfig.forRows(seed, ROWS)
        val terrain = TerrainStage.generate(config)
        val plates = if (cratonReliefSeam == null) PlateStage.generate(config, terrain) else PlateStage.generate(config, terrain, cratonReliefSeam)
        val land = CrustMeasures.landBeforeErosion(config, plates)
        val masses = CrustMeasures.landmasses(config, land)
        val edge = CrustMeasures.crustEdgeCells(config, plates)
        val classes = CrustMeasures.boundaryClassShares(plates)
        val byComposition = BooleanArray(land.size) { plates.continentalShare.data[it] >= CRUST_SHARE }
        return Reading(
            largest = masses.largestShare,
            korcak = masses.korcakK,
            passive = CrustMeasures.shareFartherThan(config, plates, edge, PASSIVE_KM),
            collision = classes[BoundaryClass.COLLISION_PLATEAU.ordinal],
            hemisphere = CrustMeasures.landHemisphereShare(config, land),
            breakupMyrAgo = historyReadingOf(seed).breakupMyrAgo,
            interiorDrownedByComposition = CrustMeasures.interiorDrownedShare(config, byComposition, land),
            interiorDrownedByElevation = CrustMeasures.interiorDrownedShare(config, CrustMeasures.crustByElevation(config, plates.height, land), land),
            ring = CrustMeasures.ringAndInterior(config, byComposition, land)
        )
    }

    private fun readHistory(seed: Long): HistoryReading {
        val config = WorldGenConfig.forRows(seed, ROWS)
        val columns = Isostasy.Columns(config.isostasy)
        val largestByStep = ArrayList<Pair<Double, Double>>()
        val history = TectonicHistory.run(config, stepObserver = { step ->
            largestByStep.add(step.agoEndMyr to HistoryLand.largestShare(config, step, columns))
        })
        val breakup = history.breakupMyrAgo
        val speeds = history.plateSpeeds
        // The first step's speeds are the build's kick alone, the supercontinent's plates still in it.
        val firstStepMyrAgo = speeds.myrAgo.maxOrNull()
        val rowsByStep = (0 until speeds.size).filter { speeds.myrAgo[it] != firstStepMyrAgo }.groupBy { speeds.myrAgo[it] }
        val slowestMedian = rowsByStep.values.minOfOrNull { rows ->
            rows.map { speeds.rmsSpeedMmPerYear[it].toDouble() }.sorted().let { it[it.size / 2] }
        } ?: 0.0
        val stepMyr = config.tectonics.historyStepMyr
        val afterBreakup = if (breakup.isNaN()) emptyList() else largestByStep.filter { it.first <= breakup }
        val assembledMyr = afterBreakup.count { it.second >= CrustMeasures.ASSEMBLED_LARGEST_SHARE } * stepMyr
        return HistoryReading(
            breakup, speeds.unforcedStepsMyrAgo.size, slowestMedian, if (breakup.isNaN()) Double.NaN else assembledMyr,
            lastingRises(afterBreakup.filter { breakup - it.first > RISES_AFTER_MYR }.map { it.second }),
            crustLayoutLargest(config, history, columns)
        )
    }

    /** [HistoryReading.crustLayoutLargest] of [history]'s present on [config]'s map. */
    private fun crustLayoutLargest(config: WorldGenConfig, history: CrustHistory, columns: Isostasy.Columns): Double {
        val crust = CrustMap.read(config, history)
        val standardKm = config.isostasy.continentalCrustThicknessKm
        val field = FloatField(config.width, config.height)
        for (cell in field.data.indices) {
            val thickness = crust.thicknessKm[cell]
            val heat = maxOf(columns.stretchedThermalBuoyancyMetres(thickness, crust.riftAgeMyr[cell]), columns.hotBackArcBuoyancyMetres(crust.backArcAgeMyr[cell]))
            field.data[cell] = config.scale.fieldAtAltitude(
                columns.altitudeMetres(crust.continentalShare[cell], crust.seafloorAgeMyr[cell].coerceAtLeast(0f), thickness - standardKm, heat)
            )
        }
        return CrustMeasures.landmasses(config, SeaLevelStage.percentileCut(field, EARTH_OCEAN_SHARE, config.scale).isLand).largestShare
    }

    /**
     * How many times [shares], a world's largest landmass step by step, rises by [LASTING_RISE] or
     * more from the mean of [RISE_WINDOW_STEPS] steps to the mean of the next as many; each rise is
     * counted once, the count going on past its window.
     */
    private fun lastingRises(shares: List<Double>): Int {
        var rises = 0
        var step = RISE_WINDOW_STEPS
        while (step + RISE_WINDOW_STEPS <= shares.size) {
            val before = shares.subList(step - RISE_WINDOW_STEPS, step).average()
            val after = shares.subList(step, step + RISE_WINDOW_STEPS).average()
            if (after - before >= LASTING_RISE) {
                rises++
                step += RISE_WINDOW_STEPS
            } else {
                step++
            }
        }
        return rises
    }

    private fun assertSpansTheCycle(name: String, seeds: List<Long>) {
        val readings = seeds.map { seed ->
            readingOf(seed).also {
                println(
                    ("ENSEMBLE %s seed %d: largest %.3f (%s), K %.3f, passive %.3f, collision %.3f, land hemisphere %.3f, breakup %.0f Myr ago;" +
                        " drowned crust over %.0f km inside the edge %.3f by composition, %.3f by elevation;" +
                        " history lattice: %.0f Myr assembled after the breakup, %d lasting rises;" +
                        " the crust's layout %.3f (%s); ring %.3f of the crust, %.3f of it drowned, interior crust %.3f drowned")
                        .format(Locale.ROOT, name, seed, it.largest, CrustMeasures.phaseOf(it.largest), it.korcak, it.passive, it.collision,
                            it.hemisphere, it.breakupMyrAgo, CrustMeasures.INTERIOR_DROWNING_KM, it.interiorDrownedByComposition,
                            it.interiorDrownedByElevation, historyReadingOf(seed).assembledMyrAfterBreakup, historyReadingOf(seed).lastingRises,
                            historyReadingOf(seed).crustLayoutLargest, CrustMeasures.phaseOf(historyReadingOf(seed).crustLayoutLargest),
                            it.ring.ringShareOfCrust, it.ring.ringDrownedShare, it.ring.interiorDrownedShare)
                )
            }
        }
        val broken = seeds.map { historyReadingOf(it) }.filter { !it.breakupMyrAgo.isNaN() }
        val longBrokenRises = broken.filter { it.breakupMyrAgo >= LONG_BROKEN_MYR }.map { it.lastingRises }.sorted()
        println(
            ("ENSEMBLE %s history lattice: assembled for %.1f Myr after the breakup on the mean of %d broken worlds;" +
                " lasting rises over the %d broken %.0f Myr ago or more, median %s")
                .format(Locale.ROOT, name, broken.map { it.assembledMyrAfterBreakup }.average(), broken.size, longBrokenRises.size,
                    LONG_BROKEN_MYR, if (longBrokenRises.isEmpty()) "none" else longBrokenRises[longBrokenRises.size / 2].toString())
        )
        fun medianOf(values: List<Double>) = values.filter { !it.isNaN() }.sorted().let { if (it.isEmpty()) Double.NaN else it[it.size / 2] }
        println(
            "ENSEMBLE %s drowned crust over %.0f km inside the edge, median %.3f by composition and %.3f by elevation (Earth %.3f by elevation)"
                .format(Locale.ROOT, name, CrustMeasures.INTERIOR_DROWNING_KM, medianOf(readings.map { it.interiorDrownedByComposition }),
                    medianOf(readings.map { it.interiorDrownedByElevation }), CrustMeasures.EARTH_INTERIOR_DROWNED_SHARE)
        )
        fun describe(label: String, values: List<Double>) {
            val sorted = values.filter { !it.isNaN() }.sorted()
            fun at(share: Double) = sorted[((sorted.size - 1) * share).toInt()]
            println(
                "ENSEMBLE %s %s: min %.3f, p10 %.3f, p25 %.3f, median %.3f, p75 %.3f, p90 %.3f, max %.3f (n %d)"
                    .format(Locale.ROOT, name, label, sorted.first(), at(0.1), at(0.25), at(0.5), at(0.75), at(0.9), sorted.last(), sorted.size)
            )
        }
        describe("largest landmass share", readings.map { it.largest })
        describe("Korcak K", readings.map { it.korcak })
        describe("passive share", readings.map { it.passive })
        describe("collision share", readings.map { it.collision })
        describe("land hemisphere", readings.map { it.hemisphere })

        val n = readings.size
        val complaints = ArrayList<String>()
        for (phase in CrustMeasures.Phase.entries) {
            val count = readings.count { CrustMeasures.phaseOf(it.largest) == phase }
            val target = TARGET_SHARES.getValue(phase)
            val (low, high) = wilson(count, n)
            val tail = upperTail(count, n, target)
            println(
                "ENSEMBLE %s %s: %d of %d, %.2f (95%% interval %.2f-%.2f) against the hypothesis's %.2f; a count this high or higher %.4f"
                    .format(Locale.ROOT, name, phase, count, n, count.toDouble() / n, low, high, target, tail)
            )
            if (count == 0) complaints.add("$phase never appears")
            if (tail < GROSS_EXCESS_PROBABILITY) complaints.add("$phase appears $count of $n times")
        }
        val atOrUnderEarth = readings.count { it.hemisphere <= CrustMeasures.EARTH_LAND_HEMISPHERE_SHARE }
        val (earthLow, earthHigh) = wilson(atOrUnderEarth, n)
        println(
            "ENSEMBLE %s land hemisphere at or under Earth's %.3f: %d of %d, %.2f (95%% interval %.2f-%.2f)"
                .format(Locale.ROOT, name, CrustMeasures.EARTH_LAND_HEMISPHERE_SHARE, atOrUnderEarth, n, atOrUnderEarth.toDouble() / n, earthLow, earthHigh)
        )
        for ((from, to) in DISPERSAL_BINS_MYR) {
            val bin = readings.filter {
                if (from < 0.0) it.breakupMyrAgo.isNaN() else !it.breakupMyrAgo.isNaN() && it.breakupMyrAgo >= from && it.breakupMyrAgo < to
            }.map { it.hemisphere }.sorted()
            if (bin.isEmpty()) continue
            println(
                "ENSEMBLE %s land hemisphere where the breakup began %s: median %.3f of %d"
                    .format(Locale.ROOT, name, if (from < 0.0) "not yet" else "%.0f to %.0f Myr ago".format(Locale.ROOT, from, to), bin[bin.size / 2], bin.size)
            )
        }
        val dispersedAsEarth = readings.filter { !it.breakupMyrAgo.isNaN() && it.breakupMyrAgo >= EARTH_LIKE_DISPERSAL_MYR }.map { it.hemisphere }.sorted()
        if (dispersedAsEarth.isNotEmpty()) {
            val median = dispersedAsEarth[dispersedAsEarth.size / 2]
            if (median > CROWDED_HEMISPHERE_BAR) {
                complaints.add("worlds whose breakup began $EARTH_LIKE_DISPERSAL_MYR Myr ago or more crowd ${"%.3f".format(Locale.ROOT, median)} of their land into one hemisphere on the median")
            }
        }

        val sorted = readings.map { it.largest }.sorted()
        val spread = sorted[((n - 1) * 0.9).toInt()] - sorted[((n - 1) * 0.1).toInt()]
        val alike = CrustMeasures.ASSEMBLED_LARGEST_SHARE - CrustMeasures.DISPERSED_LARGEST_SHARE
        if (spread < alike) complaints.add("the largest landmass's share spreads $spread between its tenth and ninetieth percentiles")
        // Recorded where it fails: the assembled worlds are over-represented in both sets on CP2's
        // worlds, sixteen of thirty each, where the history's crust reads assembled more often than
        // the hypothesis's quarter and the stage no longer reads it otherwise (docs/DESIGN_LEDGER.md, CP2).
        // On the history CA1b and BR1 left the validation set spans the cycle again and is armed.
        val recorded = RECORDED_SPAN_COMPLAINTS[name]
        if (recorded == null) {
            assertTrue("the $name ensemble does not span the cycle: " + complaints.joinToString("; "), complaints.isEmpty())
            return
        }
        KnownFailures.expect(ASSEMBLED_EXCESS_FINDING, recorded) {
            if (complaints.isNotEmpty()) {
                throw RecordedViolation("the $name ensemble does not span the cycle: " + complaints.joinToString("; "), complaints.joinToString("; "))
            }
        }
    }

    /** Wilson's 95% interval for [count] successes in [n]. */
    private fun wilson(count: Int, n: Int): Pair<Double, Double> {
        val p = count.toDouble() / n
        val z2 = Z_95 * Z_95
        val center = (p + z2 / (2 * n)) / (1 + z2 / n)
        val half = Z_95 * sqrt(p * (1 - p) / n + z2 / (4.0 * n * n)) / (1 + z2 / n)
        return (center - half).coerceAtLeast(0.0) to (center + half).coerceAtMost(1.0)
    }

    /** The chance of [count] or fewer successes in [n] draws of probability [p]: [upperTail]'s mirror. */
    private fun lowerTail(count: Int, n: Int, p: Double): Double {
        var sum = 0.0
        for (k in 0..count) {
            var logTerm = ln(p) * k + ln(1 - p) * (n - k)
            for (i in 1..k) logTerm += ln((n - k + i).toDouble()) - ln(i.toDouble())
            sum += exp(logTerm)
        }
        return sum.coerceAtMost(1.0)
    }

    /** The chance of [count] or more successes in [n] draws of probability [p]. */
    private fun upperTail(count: Int, n: Int, p: Double): Double {
        var sum = 0.0
        for (k in count..n) {
            var logTerm = ln(p) * k + ln(1 - p) * (n - k)
            for (i in 1..k) logTerm += ln((n - k + i).toDouble()) - ln(i.toDouble())
            sum += exp(logTerm)
        }
        return sum.coerceAtMost(1.0)
    }

    private companion object {
        const val ROWS = 512

        private val readings = HashMap<Long, Reading>()
        private val historyReadings = HashMap<Long, HistoryReading>()

        /** Each world is read once a run, whichever clause asks for it first. */
        @Synchronized
        fun readingOf(seed: Long): Reading = readings.getOrPut(seed) { ContinentalConfigurationEnsembleTest().read(seed) }

        @Synchronized
        fun historyReadingOf(seed: Long): HistoryReading = historyReadings.getOrPut(seed) { ContinentalConfigurationEnsembleTest().readHistory(seed) }

        /** The environment variable that runs the drowning and layout clauses' on-demand control. */
        const val CONTROLS_ENVIRONMENT = "CARTOGENESIS_ENSEMBLE_CONTROLS"

        const val SHORTFALL_FINDING = "CP1: the history's worlds are intermediate less often than Earth's cycle says"

        const val ASSEMBLED_EXCESS_FINDING = "CP2: the history's worlds are assembled more often than Earth's cycle says"

        /** Each set's span complaints as recorded on CP2's worlds; a set without one is armed. */
        val RECORDED_SPAN_COMPLAINTS = mapOf(
            "calibration" to "ASSEMBLED appears 16 of 30 times"
        )

        /** A cell at least half continental crust is the crust, read by composition. */
        const val CRUST_SHARE = 0.5f

        /**
         * A lasting rise of the largest landmass: a tenth of the land or more, between the means of
         * three steps, 15 Myr, either side; counted from 30 Myr after the breakup, past the release
         * of its first pieces.
         */
        const val LASTING_RISE = 0.10
        const val RISE_WINDOW_STEPS = 3
        const val RISES_AFTER_MYR = 30.0

        /** A world broken this long ago has had Earth's time since Pangea's first floor to come back together. */
        const val LONG_BROKEN_MYR = 150.0

        /** Predeclared before the first run: thirty seeds for the calibration, thirty more held apart. */
        val CALIBRATION_SEEDS: List<Long> = (1L..30L).toList()
        val VALIDATION_SEEDS: List<Long> = (1001L..1030L).toList()

        val TARGET_SHARES = mapOf(
            CrustMeasures.Phase.ASSEMBLED to 0.25,
            CrustMeasures.Phase.INTERMEDIATE to 0.60,
            CrustMeasures.Phase.DISPERSED to 0.15
        )

        /** Below this chance of a count so high, a category is grossly over-represented: once in a thousand ensembles. */
        const val GROSS_EXCESS_PROBABILITY = 0.001

        /** A world's interior is as likely to drown more than Earth's as less, if it drowns as Earth's does. */
        const val FAIR_COIN = 0.5

        /**
         * How near a phase's edge the crust's own reading may lie and its world still be held to the
         * crust's phase: the two readings' median absolute difference over the sixty as CP1 measured
         * it on its own base, 0.03, a figure derived on that base and frozen there, not re-read each
         * run (docs/DESIGN_LEDGER.md, CP1). A world within it of an edge could read either way by a
         * difference no larger than the readings' usual one.
         */
        const val PHASE_EDGE_TOLERANCE = 0.03

        /** A crust edge farther than this from any plate boundary is passive: the design's measure. */
        const val PASSIVE_KM = 150.0

        /** As far into the cycle as Earth, near enough: Pangea began to part about 200 Myr ago (Zhong et al. 2007's 175, Evans et al. 2016's 200). */
        const val EARTH_LIKE_DISPERSAL_MYR = 150.0

        /** Midway between Earth's 0.811 and the TH1-1 history's 0.886 at that age: see the class. */
        const val CROWDED_HEMISPHERE_BAR = 0.849

        /** The spans of time since the breakup the land's hemisphere is reported over; a start below zero is the worlds not yet broken. */
        val DISPERSAL_BINS_MYR = listOf(-1.0 to 0.0, 0.0 to 50.0, 50.0 to 100.0, 100.0 to 150.0, 150.0 to 201.0)

        /** The normal deviate of a two-sided 95% interval. */
        const val Z_95 = 1.959964
    }
}
