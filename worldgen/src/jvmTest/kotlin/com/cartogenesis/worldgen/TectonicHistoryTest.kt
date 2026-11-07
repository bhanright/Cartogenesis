package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.AssemblySeam
import com.cartogenesis.worldgen.pipeline.BoundaryClass
import com.cartogenesis.worldgen.pipeline.CrustHistory
import com.cartogenesis.worldgen.pipeline.CrustReworking
import com.cartogenesis.worldgen.pipeline.TectonicHistory
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.test.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * The tectonic history's own guards, read on its lattice before any map is drawn
 * (docs/DESIGN_LEDGER.md, TH1-1 and TH1-1b): the crust's budget closes, the plates are Earth's in
 * number, size and speed, the floor ages from its ridges, the crust stands within Earth's
 * thicknesses, and the same seed makes the same history.
 *
 * The history does not depend on the map's grid, so one history per standard seed serves every
 * clause; it is run once and kept for the class.
 *
 * Main had no history: its crust was a plate's type, its area whatever the plates' polygons
 * enclosed and its floor's age a blur of the boundary distance, so none of these has a figure on
 * main to fail on, and each clause's control is said where it is written.
 */
class TectonicHistoryTest {

    /**
     * The crust's area and volume at the end are what they were at the start plus everything the
     * budget booked as made and less everything it booked as lost; the net gain is no more than
     * stretching could make, and the gross loss no more than Earth's own over the span.
     *
     * The closing is an independent count: the end is the samples counted, the closing is the start
     * plus the budget's terms, and every place crust is made or lost books itself.
     *
     * The gain side reads the net: twice what Earth's own rifted margins added, Bradley's 105,000 km
     * of passive margin today, each adding `W (1 - 1/1.853)` of stretched crust per kilometer of its
     * length ([TectonicHistory.STRETCHED_WIDTH_PER_UNSTRETCHED], Watts's 300 km), over Earth's
     * continental crust, 0.41 of the sphere: 6.9%. Earth is midway through its dispersal; a world
     * dispersed twice as far, or assembled as tightly as it is dispersed, moves twice that.
     *
     * The loss side reads the gross loss, every area the books lost (shortened under another
     * continent, given up at margins, worn away at forearcs and in collision zones), against Earth's
     * over the history's span, the two ways Earth loses continental area added:
     * - its ocean-margin subduction zones recycle 2.5 km³ a year, about 60% of it by subduction
     *   erosion (Scholl and von Huene, *Implications of estimated magmatic additions and recycling
     *   losses at the subduction zones of accretionary (non-collisional) and collisional (suturing)
     *   orogens*, Geol. Soc. London Spec. Publ. 318, 2009, doi:10.1144/SP318.4), an area at the
     *   continental crust's thickness;
     * - a collision consumes its two continents' area, shortened into thickness or carried into the
     *   mantle: India's crust in the collision from 3.1 to 0.83 million km² and Asia's (Tibet and
     *   Indochina, their boundary at the Bangong suture) from 13.3 to 8.6 million km² over the 45 Myr
     *   since its onset (Replumaz, Negredo, Guillot, van der Beek and Villaseñor, *Crustal mass budget
     *   and recycling during the India/Asia collision*, Tectonophysics 492, 2010, Tables 1 and 3),
     *   taken as Earth's rate over the span, India against Asia being the largest collision running.
     * On 200 Myr and 41 km that is 5.8% and 14.8%, 20.6% in all. The crust that collision zones
     * recycle into the mantle (Scholl and von Huene's crust-suturing zones, 115 km³ per Myr per km
     * over some 6,000 km, 0.7 km³ a year) is not added again: it lies inside the area Replumaz et al.
     * count consumed, which holds the half of India's crust that went down. An upper plate's crust
     * shortened behind its arc has no figure here; Earth's loss is the larger by it.
     */
    @Test
    fun `the crust's area and volume budgets close`() {
        val failing = ArrayList<String>()
        for (seed in SEEDS) {
            val history = historyOf(seed)
            val budget = history.budget
            val areaGap = abs(budget.closingAreaKm2 - budget.endingAreaKm2) / budget.startingAreaKm2
            val volumeGap = abs(budget.closingVolumeKm3 - budget.endingVolumeKm3) / budget.startingVolumeKm3
            val net = budget.endingAreaKm2 / budget.startingAreaKm2 - 1.0
            val grossGain = (budget.arcAreaMadeKm2 + budget.stretchedAreaMadeKm2 + budget.escapedAreaMadeKm2) / budget.startingAreaKm2
            val grossLoss = (budget.shortenedAreaKm2 + budget.shortenedAtMarginsAreaKm2 + budget.erodedForearcAreaKm2 + budget.erodedInCollisionZonesAreaKm2) /
                budget.startingAreaKm2
            val config = configOf(seed)
            val netBar = netGainBar(config)
            val lossBar = earthGrossLossShare(config)
            println(
                ("HISTORY BUDGET seed %d: area %.4g -> %.4g km2 (net %+.4f, the gain side's bar %.4f; gross gain %.4f, gross loss %.4f, the loss side's bar %.4f), " +
                    "closing gap %.2e; volume %.4g -> %.4g km3, closing gap %.2e; lost: shortened %.4g, given up at margins %.4g, worn away at forearcs %.4g and in collision zones %.4g km2")
                    .format(Locale.ROOT, seed, budget.startingAreaKm2, budget.endingAreaKm2, net, netBar, grossGain, grossLoss, lossBar, areaGap,
                        budget.startingVolumeKm3, budget.endingVolumeKm3, volumeGap, budget.shortenedAreaKm2, budget.shortenedAtMarginsAreaKm2,
                        budget.erodedForearcAreaKm2, budget.erodedInCollisionZonesAreaKm2)
            )
            if (areaGap > CLOSING_TOLERANCE) failing.add("seed $seed: the area budget does not close, gap $areaGap of the start")
            if (volumeGap > CLOSING_TOLERANCE) failing.add("seed $seed: the volume budget does not close, gap $volumeGap of the start")
            if (net > netBar) failing.add("seed $seed: the crust's area grew by $net, more than $netBar")
            if (grossLoss > lossBar) failing.add("seed $seed: the crust lost $grossLoss of its area, more than Earth's $lossBar")
        }
        assertTrue("the crust's budgets: $failing", failing.isEmpty())
    }

    /**
     * No craton's crust is worn away behind a trench read as an island arc's (docs/DESIGN_LEDGER.md,
     * CA1b; docs/TODO.md). A trench is classed by the one sample of its upper plate at the trench
     * point, and the forearc's subduction erosion reaches every sample of that plate within the arc's
     * offset; where the sample is ocean floor the trench is an island arc's, and arc crust grown into
     * continent or a microcontinent worn back there is lawful, as at Tonga and the Marianas. A
     * craton's crust is not an island arc's forearc: where it is worn away behind such a trench, a
     * continental margin with a strip of its own ocean floor in front was read as an island arc. The
     * clause fails today on the five worlds and is kept running under its finding, its signature every
     * sample so worn away, each with the step it went at, the place it stood to a hundredth of a
     * degree, its craton and block and its area ([HistoryReach.tracedHistory], read from the
     * simulation's own steps and held to the budget's count
     * [com.cartogenesis.worldgen.pipeline.CrustBudget.cratonCrustWornBehindIslandArcsAreaKm2]), in
     * step order, so a loss that moves, heals, appears or is exchanged for another of the same area
     * re-arms it; the classification is the owner's item.
     */
    @Test
    fun `no craton's crust is worn away behind a trench read as an island arc`() {
        val found = ArrayList<String>()
        for (seed in SEEDS) {
            val worn = tracedOf(seed).wornAway
            println("HISTORY ISLAND ARCS seed %d: a craton's crust worn away behind a trench read as an island arc's, %d samples, %.0f km2: %s"
                .format(Locale.ROOT, seed, worn.size, worn.sumOf { it.areaKm2 }, worn.map { it.described() }))
            for (each in worn) found.add("seed %d %s".format(Locale.ROOT, seed, each.described()))
        }
        KnownFailures.expect(ISLAND_ARC_FINDING, ISLAND_ARC_SIGNATURE) {
            if (found.isNotEmpty()) throw RecordedViolation("a craton's crust is worn away behind trenches read as island arcs': ${found.size} samples", found.joinToString("; "))
        }
    }

    /**
     * The island-arc signature re-arms on a loss that moves, heals or appears, and the signature it
     * had once, each world's total area, does not. Over seed 7's worn-away samples, as the history
     * wears them: one moved to another place, one healed while another of the same area is lost
     * elsewhere, one added, and one healed. The totals are blind to the first two and see the other
     * two; the signature of the samples tells all four from the original.
     */
    @Test
    fun `the island-arc signature re-arms on a removal that moves, heals or appears`() {
        val worn = tracedOf(SEEDS.first()).wornAway
        assertTrue("seed ${SEEDS.first()} wears no craton's crust away behind an island arc, so there is nothing to move", worn.isNotEmpty())
        val first = worn.first()
        val elsewhere = HistoryReach.WornAway(first.agoMyr, first.latitudeDegrees + RELOCATION_DEGREES, first.longitudeDegrees, first.craton, first.block, first.areaKm2)
        val moved = listOf(elsewhere) + worn.drop(1)
        val exchanged = worn.drop(1) + elsewhere
        val added = worn + elsewhere
        val healed = worn.drop(1)
        fun totals(list: List<HistoryReach.WornAway>) = "seed %d %.0f km2".format(Locale.ROOT, SEEDS.first(), list.sumOf { it.areaKm2 })
        fun signature(list: List<HistoryReach.WornAway>) = list.joinToString("; ") { it.described() }
        println(
            "HISTORY ISLAND ARCS controls: the totals read %s for the original, %s moved, %s exchanged (one healed, one lost elsewhere), %s added, %s healed"
                .format(Locale.ROOT, totals(worn), totals(moved), totals(exchanged), totals(added), totals(healed))
        )
        assertTrue("the area totals tell a moved removal from the original, so the control does not show them blind", totals(moved) == totals(worn))
        assertTrue("the area totals tell an exchanged removal from the original, so the control does not show them blind", totals(exchanged) == totals(worn))
        assertTrue("the area totals do not tell an added or a healed removal from the original, which they could", totals(added) != totals(worn) && totals(healed) != totals(worn))
        assertTrue("the signature of the samples does not tell a moved removal from the original", signature(moved) != signature(worn))
        assertTrue("the signature of the samples does not tell an exchanged removal from the original", signature(exchanged) != signature(worn))
        assertTrue("the signature of the samples does not tell an added removal from the original", signature(added) != signature(worn))
        assertTrue("the signature of the samples does not tell a healed removal from the original", signature(healed) != signature(worn))
    }

    /** The same seed, run twice, makes the same history to the bit. */
    @Test
    fun `the same seed makes the same history`() {
        val seed = SEEDS.first()
        val first = historyOf(seed)
        val second = TectonicHistory.run(configOf(seed))
        assertTrue(first.plateOf.contentEquals(second.plateOf))
        assertTrue(first.continental.contentEquals(second.continental))
        assertTrue(first.baseKm.contentEquals(second.baseKm))
        assertTrue(first.excessKm.contentEquals(second.excessKm))
        assertTrue(first.formedMyrAgo.contentEquals(second.formedMyrAgo))
        assertTrue(first.boundaryClass.contentEquals(second.boundaryClass))
        assertTrue(first.reworkedShare.contentEquals(second.reworkedShare))
        assertTrue(first.reworkedMomentMyr.contentEquals(second.reworkedMomentMyr))
        assertTrue(first.reworkedThickeningKm.contentEquals(second.reworkedThickeningKm))
        assertEquals(first.budget.endingVolumeKm3, second.budget.endingVolumeKm3, 0.0)
        for (plate in first.plateRotations.indices) assertTrue(first.plateRotations[plate].contentEquals(second.plateRotations[plate]))
    }

    /**
     * A dozen plates or more, and none larger than [LARGEST_PLATE_SHARE] of the sphere: Earth had
     * a dozen or more even while Pangaea stood, and its largest, the Pacific, is 0.205 of the sphere
     * (Bird 2003, Table 1: 2.577 of 12.566 steradians). The lattice is equal-area, so a plate's
     * share is its share of the points.
     *
     * Main's plates were drawn, not grown, and stood inside this (0.13 to 0.25 on the design's three
     * seeds); the design's prototype, which welded whole plates at every collision, did not, at 0.27
     * to 0.35, and that is the failure this guard is for.
     */
    @Test
    fun `the plates are Earth's in number and size`() {
        for (seed in SEEDS) {
            val history = historyOf(seed)
            val counts = IntArray(history.plateRotations.size)
            for (plate in history.plateOf) counts[plate]++
            val live = counts.count { it > 0 }
            val largest = counts.max().toDouble() / history.plateOf.size
            println("HISTORY PLATES seed %d: %d plates, the largest %.3f of the sphere".format(Locale.ROOT, seed, live, largest))
            assertTrue("seed $seed: $live plates, fewer than $FEWEST_PLATES", live >= FEWEST_PLATES)
            assertTrue("seed $seed: the largest plate is $largest of the sphere", largest <= LARGEST_PLATE_SHARE)
        }
    }

    /**
     * Once the supercontinent parts, the plates move at Earth's speeds: those more than half
     * continental at Zahirovic et al.'s 28 mm a year, the median of every such plate over the last
     * 200 Myr (*Tectonic speed limits from plate kinematic reconstructions*, EPSL 418, 2015,
     * section 3.5), the plates a slab pulls being scaled to their 85.
     *
     * The speeds are each live plate's root-mean-square speed at every step after the breakup, the
     * sample Zahirovic et al. take of Earth's plates since Pangea's; pooled over the seeds that
     * broke. The bars stand midway between Earth's figure and the history TH1-1 left, whose plates
     * felt only the drag under their bases: plates more than half continental at a median of 8 mm a
     * year against Earth's 28, so the bar is 18, and above it midway to the 85 of the fastest kind of
     * plate, 56.5. Printed beside it, not held: how a slab-pulled plate's speed falls with its area,
     * the slope of its log speed on its log area, where Earth's NNR-MORVEL56 Pacific, Nazca, Cocos and
     * Philippine Sea plates, 36 times apart in area, read 0.00 (Argus, Gordon and DeMets 2011,
     * Table 1); the slab's resistance takes the history's from basal drag's -0.29 to -0.23, a
     * fifth of the way.
     *
     * The control is the same histories with the slab's resistance at nothing, basal drag alone
     * (`TectonicsConfig.slabResistanceKm`), which fails it.
     */
    @Test
    fun `the plates move at Earth's speeds once the supercontinent parts`() {
        val model = speedsOf(SEEDS.map { historyOf(it) }, "model")
        val control = speedsOf(SEEDS.map { TectonicHistory.run(configOf(it).let { config -> config.copy(tectonics = config.tectonics.copy(slabResistanceKm = 0.0)) }) }, "basal drag alone")
        assertTrue("plates more than half continental move at ${model.first} mm a year at the median, under $CONTINENTAL_SPEED_LOW_BAR", model.first >= CONTINENTAL_SPEED_LOW_BAR)
        assertTrue("plates more than half continental move at ${model.first} mm a year at the median, over $CONTINENTAL_SPEED_HIGH_BAR", model.first <= CONTINENTAL_SPEED_HIGH_BAR)
        assertTrue(
            "the control passes, so the slab's resistance is not what brings the speeds to Earth's: ${control.first}",
            control.first < CONTINENTAL_SPEED_LOW_BAR
        )
    }

    /**
     * The median speed of the plates more than half continental after their breakup, mm a year, and
     * the slope of a slab-pulled plate's log speed against its log area, over [histories]; printed
     * with Zahirovic et al.'s other categories beside Earth's figures.
     */
    private fun speedsOf(histories: List<CrustHistory>, label: String): Pair<Double, Double> {
        val continental = ArrayList<Double>()
        val bounded = ArrayList<Double>()
        val noTrench = ArrayList<Double>()
        val all = ArrayList<Double>()
        val logArea = ArrayList<Double>()
        val logSpeed = ArrayList<Double>()
        for (history in histories) {
            if (history.breakupMyrAgo.isNaN()) continue
            val record = history.plateSpeeds
            for (index in 0 until record.size) {
                if (record.myrAgo[index] >= history.breakupMyrAgo) continue
                val speed = record.rmsSpeedMmPerYear[index].toDouble()
                val continent = record.continentalShare[index]
                val subducting = record.subductingEdgeShare[index]
                all.add(speed)
                if (continent > CONTINENTAL_PLATE_SHARE) continental.add(speed)
                if (subducting == 0f) noTrench.add(speed)
                if (continent < OCEANIC_PLATE_SHARE && subducting > SLAB_BOUNDED_EDGE_SHARE) {
                    bounded.add(speed)
                    if (speed > 0.0) {
                        logArea.add(ln(record.areaShare[index].toDouble()))
                        logSpeed.add(ln(speed))
                    }
                }
            }
        }
        fun median(values: List<Double>) = values.sorted().let { if (it.isEmpty()) Double.NaN else it[it.size / 2] }
        val meanArea = logArea.average()
        val meanSpeed = logSpeed.average()
        var covariance = 0.0
        var variance = 0.0
        for (index in logArea.indices) {
            covariance += (logArea[index] - meanArea) * (logSpeed[index] - meanSpeed)
            variance += (logArea[index] - meanArea) * (logArea[index] - meanArea)
        }
        val slope = if (variance > 0.0) covariance / variance else Double.NaN
        println(
            ("HISTORY SPEEDS %s: every plate %.1f mm/yr (Earth 42), over half continental %.1f (28), slab-bounded oceanic %.1f (85)," +
                " no trench %.1f (26); slope of log speed on log area for the slab-bounded %.3f (Earth 0.00); samples %d, %d, %d, %d")
                .format(Locale.ROOT, label, median(all), median(continental), median(bounded), median(noTrench), slope,
                    all.size, continental.size, bounded.size, noTrench.size)
        )
        return median(continental) to slope
    }

    /**
     * The floor is youngest at its ridges and falls in area with age: the floor at a ridge is no
     * older than its own spreading made it, and each sixty million years of age holds less floor than
     * the sixty before. A ridge point lies within a neighbor's reach of the axis, 1.6 of the
     * lattice's spacings, and floor that far out has been spreading for that distance over the
     * ridge's half rate; one step's carry besides, since a point is read at the end of the step it
     * moved in. The median, not the mean: a ridge newly opened through old floor, as a ridge jump
     * opens one, has old floor at its axis for its first steps. A floor made at the ridges and consumed at the trenches, oldest first, has its area
     * fall with age; one whose age were drawn some other way, as main's blur of the boundary
     * distance, has no reason to (main's floor read 12 Myr mean, 24 at its 90th percentile: the
     * design's measures).
     */
    @Test
    fun `the ocean floor ages from its ridges`() {
        for (seed in SEEDS) {
            val history = historyOf(seed)
            val config = configOf(seed)
            var ridgePoints = 0
            val ridgeAges = ArrayList<Double>()
            var ridgeHalfRateSum = 0.0
            val bins = DoubleArray(AGE_BINS)
            for (point in history.plateOf.indices) {
                if (history.continental[point]) continue
                val age = history.formedMyrAgo[point].toDouble()
                if (history.boundaryClass[point] == BoundaryClass.OCEAN_RIDGE.ordinal) {
                    ridgePoints++
                    ridgeAges.add(age)
                    // Opening is a negative closing; mm a year is km per Myr; half of it is each flank's.
                    ridgeHalfRateSum += -history.boundaryClosingMmPerYear[point] / 2.0
                }
                val bin = (age / AGE_BIN_MYR).toInt()
                if (bin < AGE_BINS) bins[bin]++
            }
            val ridgeMedian = ridgeAges.sorted().getOrElse(ridgeAges.size / 2) { 0.0 }
            val halfRate = ridgeHalfRateSum / ridgePoints.coerceAtLeast(1)
            val bound = RIDGE_REACH_SPACINGS * history.sphere.spacingKm / halfRate + config.tectonics.historyStepMyr
            println(
                "HISTORY FLOOR seed %d: %d ridge points of median age %.1f Myr, mean half rate %.1f km/Myr, bound %.1f; floor by 60 Myr of age %s"
                    .format(Locale.ROOT, seed, ridgePoints, ridgeMedian, halfRate, bound, bins.joinToString(" ") { "%.0f".format(Locale.ROOT, it) })
            )
            assertTrue("seed $seed: no ridge at all", ridgePoints > 0)
            assertTrue("seed $seed: the ridges do not open, half rate $halfRate", halfRate > 0.0)
            assertTrue("seed $seed: the floor at the ridges is $ridgeMedian Myr old at the median, older than $bound", ridgeMedian <= bound)
            for (bin in 1 until AGE_BINS) {
                assertTrue("seed $seed: more floor ${bin * 60}-${bin * 60 + 60} Myr old than younger", bins[bin] < bins[bin - 1])
            }
        }
    }

    /**
     * Continental crust thinner than the ocean's own has been stretched at a rift, as the
     * hyper-extended margins off Iberia and Newfoundland have; and crust thicker than Tibet's covers
     * no more of the continents than Earth's land above 4 km covers of its land.
     *
     * Tibet's crust is the standard column and the 33 km of excess the history's sutures begin with,
     * 74 km, which stands about 4.6 km above the standard column by Airy; Earth's land above 4 km is
     * 2.0% of its land (ETOPO5 at 39 km, the design's measures), and a share of the land is more
     * than the same area's share of the crust, so the bar is loose by the land's share of the crust.
     * No cap holds the crust under it: the lower crust's flow and erosion do (docs/DESIGN_LEDGER.md,
     * TH1-1).
     */
    @Test
    fun `the crust stands within Earth's thicknesses`() {
        for (seed in SEEDS) {
            val history = historyOf(seed)
            val config = configOf(seed)
            val tibetKm = config.isostasy.continentalCrustThicknessKm + TectonicHistory.TIBET_EXCESS_KM.toFloat()
            var continental = 0
            var thicker = 0
            var thinnest = Float.MAX_VALUE
            var thickest = 0f
            var thinUnstretched = 0
            for (point in history.plateOf.indices) {
                if (!history.continental[point]) continue
                val thickness = history.baseKm[point] + history.excessKm[point]
                continental++
                if (thickness > tibetKm) thicker++
                thinnest = minOf(thinnest, thickness)
                thickest = maxOf(thickest, thickness)
                if (thickness < config.isostasy.oceanicCrustThicknessKm && history.riftMyrAgo[point].isNaN()) thinUnstretched++
            }
            val share = thicker.toDouble() / continental
            println(
                "HISTORY THICKNESS seed %d: %.1f to %.1f km, %.4f of the crust thicker than Tibet's %.0f"
                    .format(Locale.ROOT, seed, thinnest, thickest, share, tibetKm)
            )
            assertEquals("seed $seed: continental points thinner than ocean floor that were never stretched", 0, thinUnstretched)
            assertTrue("seed $seed: $share of the crust is thicker than Tibet's", share <= EARTH_LAND_ABOVE_FOUR_KM_SHARE)
        }
    }

    /**
     * The history's continents meet Earth's length of trench: the trench under a continental upper
     * plate, averaged over the history's steps, pooled over the standard worlds, no longer than
     * Earth's (docs/DESIGN_LEDGER.md, TH1-1c).
     *
     * Earth's is read from Heuret and Lallemand's (2005) Table 1, which samples every oceanic
     * subduction zone at two degrees of trench, 159 segments over "nearly 40,000 km": counted
     * segment by segment by the upper plate's crust at the trench, 80 of 160 rows lie on continental
     * crust (Sumatra, Java, the Ryukyu, Nankai and Japan, Kamchatka, Alaska, Cascadia, Mexico, the
     * Chortis block and the Andes), 14 on arcs built on thinned or transitional crust (the Andaman
     * and Kuril arcs) and 66 on intra-oceanic arcs, so 20,000 to 23,500 km. Bird's (2003, Table 3)
     * subduction zones total 51,310 km, and the 11,300 km Heuret and Lallemand left out (subduction
     * of arcs, plateaus and continent, and short slabs) is the most that could be added, so the bar
     * is 34,800 km, on a planet of Earth's radius and in proportion on another. TH1-2c read the
     * history's continents as meeting about twice Earth's trench; the history's mean does not.
     *
     * Lengths on the lattice: the trench points of one side of a boundary, times the lattice's
     * spacing, over how many such points a great circle of known length carries per spacing,
     * measured here on the same lattice. The control counts the intra-oceanic arcs' trench as well,
     * which Earth's figure leaves out, and must fail.
     */
    @Test
    fun `the history's continents meet Earth's length of trench`() {
        var continentalKm = 0.0
        var everyKm = 0.0
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val history = historyOf(seed)
            val record = history.trenches
            val kmPerPoint = history.sphere.spacingKm / boundaryPointsPerSpacing(history)
            val scale = configOf(seed).scale.radiusMeters / EARTH_RADIUS_METERS
            val continental = (0 until record.size).sumOf { record.continentalPoints[it].sum() } * kmPerPoint / record.size / scale
            val every = (0 until record.size).sumOf { record.continentalPoints[it].sum() + record.oceanicPoints[it].sum() } * kmPerPoint / record.size / scale
            println(
                "TRENCH seed %d: under continents %.0f km on the history's mean, every trench %.0f km (Earth %.0f to %.0f under continents)"
                    .format(Locale.ROOT, seed, continental, every, EARTH_CONTINENTAL_TRENCH_LOW_KM, EARTH_CONTINENTAL_TRENCH_HIGH_KM)
            )
            continentalKm += continental / SharedWorlds.STANDARD_SEEDS.size
            everyKm += every / SharedWorlds.STANDARD_SEEDS.size
        }
        println("TRENCH pooled: under continents %.0f km, every trench %.0f km; bar %.0f".format(Locale.ROOT, continentalKm, everyKm, EARTH_CONTINENTAL_TRENCH_HIGH_KM))
        assertTrue("the control, every trench counted, reads %.0f km and passes the bar".format(Locale.ROOT, everyKm), everyKm > EARTH_CONTINENTAL_TRENCH_HIGH_KM)
        assertTrue(
            "the history's continents meet %.0f km of trench on the mean against Earth's %.0f at most".format(Locale.ROOT, continentalKm, EARTH_CONTINENTAL_TRENCH_HIGH_KM),
            continentalKm <= EARTH_CONTINENTAL_TRENCH_HIGH_KM
        )
    }

    /**
     * The history's back-arcs heat about Earth's share of the continents: the continental crust's
     * share heat-weighted by how much of a live back-arc's heat it still holds
     * (`Isostasy.Columns.hotBackArcBuoyancyMetres`), pooled over the standard worlds, against
     * Hyndman, Currie and Mazzotti's (2005) mobile belts, "nearly a quarter of the continents". The
     * figure carries no stated uncertainty; the bar is half as much again, three eighths, under the
     * twice TH1-2c read (docs/DESIGN_LEDGER.md, TH1-1c). Recorded where it fails.
     */
    @Test
    fun `the history's back-arcs heat Earth's share of the continents`() {
        val columns = com.cartogenesis.worldgen.pipeline.Isostasy.Columns(configOf(SEEDS.first()).isostasy)
        val fullHeat = columns.hotBackArcBuoyancyMetres(0f)
        var pooled = 0.0
        val readings = ArrayList<String>()
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val history = historyOf(seed)
            var continental = 0
            var heat = 0.0
            for (point in history.plateOf.indices) {
                if (!history.continental[point]) continue
                continental++
                val age = history.backArcMyrAgo[point]
                if (!age.isNaN()) heat += columns.hotBackArcBuoyancyMetres(age) / fullHeat
            }
            val share = heat / continental
            readings.add("seed $seed %.3f".format(Locale.ROOT, share))
            pooled += share / SharedWorlds.STANDARD_SEEDS.size
        }
        println("BACK-ARC heat-weighted share of the continents: ${readings.joinToString(", ")}; pooled %.3f against Earth's %.2f (bar %.3f)"
            .format(Locale.ROOT, pooled, EARTH_HOT_SHARE_OF_CONTINENTS, HOT_SHARE_BAR))
        KnownFailures.expect(HOT_SHARE_FINDING, "pooled over the bar") {
            if (pooled > HOT_SHARE_BAR) {
                throw RecordedViolation(
                    "the history's back-arcs heat %.3f of the continents, pooled, against Earth's %.2f (bar %.3f): %s"
                        .format(Locale.ROOT, pooled, EARTH_HOT_SHARE_OF_CONTINENTS, HOT_SHARE_BAR, readings.joinToString(", ")),
                    "pooled over the bar"
                )
            }
        }
    }

    /**
     * No step in the reworked record without a step in the thickening (docs/DESIGN_LEDGER.md, CA1).
     * The share a point's record was reworked is `1 - exp(-L / E_c)` of its lifetime's tectonic
     * change of thickness `L`, either way, so two neighbors on one plate's continent whose `L`
     * differ by under [ELIGIBLE_THICKENING_KM] differ in share by at most `1 - exp(-0.1 / E_c)`, the
     * law's own bound, past which only a single precision's rounding over the history's steps may
     * stand ([SHARE_ROUNDING]). Every such pair is read on the standard seeds and 718106.
     *
     * The control stamps the assembly's belt as it once was ([AssemblySeam.stampedReachKm]): one age
     * to 300 km and none beyond, the thickening it records unchanged, so neighbors along the stamp's
     * edge, a few kilometers apart in distance from the suture, step from all reworked to none.
     */
    @Test
    fun `the reworked share steps only where the thickening does`() {
        val bar = 1.0 - exp(-ELIGIBLE_THICKENING_KM / CrustReworking.REWORKING_BURIAL_KM) + SHARE_ROUNDING
        for (seed in SEEDS) {
            val steps = shareSteps(historyOf(seed))
            println("REWORKED share steps seed $seed: $steps (bar %.5f)".format(Locale.ROOT, bar))
            assertTrue("seed $seed: the reworked share steps without the thickening: $steps, bar $bar", steps.worst <= bar)
        }
        val stamped = TectonicHistory.run(configOf(SEEDS.first()), assemblySeam = AssemblySeam(TectonicHistory.ASSEMBLY_MARK_REACH_KM))
        val control = shareSteps(stamped)
        println("REWORKED share steps, the control stamped to 300 km: $control")
        assertTrue("the control's stamped belt passes: $control", control.worst > bar)
    }

    /** Neighbors' steps in the reworked share where their thickening is all but the same. */
    private class ShareSteps(val pairs: Int, val worst: Double, val over: Int) {
        override fun toString(): String = "%d pairs within %.1f km of thickening, the largest step %.5f, %d over".format(Locale.ROOT, pairs, ELIGIBLE_THICKENING_KM, worst, over)
    }

    private fun shareSteps(history: CrustHistory): ShareSteps {
        val sphere = history.sphere
        val bar = 1.0 - exp(-ELIGIBLE_THICKENING_KM / CrustReworking.REWORKING_BURIAL_KM) + SHARE_ROUNDING
        var pairs = 0
        var worst = 0.0
        var over = 0
        for (point in 0 until sphere.cellCount) {
            if (!history.continental[point]) continue
            for (index in sphere.neighborStart[point] until sphere.neighborStart[point + 1]) {
                val next = sphere.neighbors[index]
                if (next <= point || !history.continental[next] || history.plateOf[next] != history.plateOf[point]) continue
                if (abs(history.reworkedThickeningKm[point] - history.reworkedThickeningKm[next]) >= ELIGIBLE_THICKENING_KM) continue
                pairs++
                val step = abs(history.reworkedShare[point] - history.reworkedShare[next]).toDouble()
                worst = maxOf(worst, step)
                if (step > bar) over++
            }
        }
        return ShareSteps(pairs, worst, over)
    }

    /**
     * Printed, not held: the width over which the assembly's reworking passes from a quarter of the
     * record to three quarters, on the lattice's points, against Earth's 15 to 300 km (Haggart and
     * others' 1993 Grenville Front transect, 15 km; the Himalaya's belt from front to suture, 200 to
     * 300). At a point whose share lies between, the share's gradient over its neighbors gives the
     * width a half of the share takes, `0.5 / |grad r|`; the law alone puts it at
     * `lambda ln(ln 4 / ln(4/3))`, 157 km. The assembly's points are those whose reworked part is
     * older than the history. Also printed: what the law leaves deep in a craton, the apparent age's
     * shortfall from the protolith's at points whose whole lifetime's change is under the
     * assembly's thickening 600 km from a suture; and what the belt's thickening, no longer cut at
     * 300 km, adds beyond it, against the same history with the belt stamped and cut there.
     */
    @Test
    fun `the assembly's reworking band, the craton interiors and the belt's tail, printed`() {
        val lawBandKm = TectonicHistory.BELT_EFOLD_KM * ln(ln(4.0) / ln(4.0 / 3.0))
        val farThickeningKm = TectonicHistory.TIBET_EXCESS_KM * exp(-INTERIOR_KM / TectonicHistory.BELT_EFOLD_KM)
        for (seed in SEEDS) {
            val history = historyOf(seed)
            val widths = bandWidthsKm(history).sorted()
            fun quantile(share: Double) = if (widths.isEmpty()) Double.NaN else widths[((widths.size - 1) * share).toInt()]
            var interior = 0
            var shortfallSum = 0.0
            var shortfallMost = 0.0
            for (point in history.plateOf.indices) {
                if (!history.continental[point] || history.reworkedThickeningKm[point] >= farThickeningKm) continue
                interior++
                val apparent = (1f - history.reworkedShare[point]) * history.formedMyrAgo[point] + history.reworkedMomentMyr[point]
                val shortfall = (history.formedMyrAgo[point] - apparent).toDouble()
                shortfallSum += shortfall
                shortfallMost = maxOf(shortfallMost, shortfall)
            }
            println(
                ("REWORKED band seed %d: %d points between a quarter and three quarters, width %.0f, %.0f, %.0f km (quartiles; the law's %.0f, Earth's 15 to 300); " +
                    "craton interiors, %d points under %.3f km of change: the apparent age short of the protolith's by %.1f Myr on average, %.1f at most")
                    .format(Locale.ROOT, seed, widths.size, quantile(0.25), quantile(0.5), quantile(0.75), lawBandKm, interior, farThickeningKm,
                        shortfallSum / maxOf(1, interior), shortfallMost)
            )
        }
        val stamped = TectonicHistory.run(configOf(SEEDS.first()), assemblySeam = AssemblySeam(TectonicHistory.ASSEMBLY_MARK_REACH_KM))
        println("REWORKED band, the control stamped to 300 km, seed ${SEEDS.first()}: ${bandWidthsKm(stamped).size} points between a quarter and three quarters")
        // The belt's tail at the history's first step, against the same build with the excess cut
        // at 300 km: the two differ there in nothing but the excess beyond the cut. Later the two
        // histories part, as any two do that differ at all.
        for (seed in SEEDS.take(TAIL_SEEDS)) {
            var graded: com.cartogenesis.worldgen.pipeline.HistoryStep? = null
            var cut: com.cartogenesis.worldgen.pipeline.HistoryStep? = null
            TectonicHistory.run(
                configOf(seed), stepObserver = { if (cut == null) cut = it }, assemblySeam = AssemblySeam(excessCutKm = TectonicHistory.ASSEMBLY_MARK_REACH_KM)
            )
            TectonicHistory.run(configOf(seed), stepObserver = { if (graded == null) graded = it })
            val isostasy = configOf(seed).isostasy
            val airyMetersPerKm = 1_000.0 * (isostasy.mantleDensity - isostasy.continentalCrustDensity) / isostasy.mantleDensity
            var changed = 0
            var addedSum = 0.0
            var addedMost = 0.0
            val first = graded!!
            val other = cut!!
            for (point in first.plateOf.indices) {
                if (!first.continental[point] || !other.continental[point]) continue
                val added = (first.thicknessKm[point] - other.thicknessKm[point]).toDouble()
                if (abs(added) < TAIL_RESOLVED_KM) continue
                changed++
                addedSum += added
                addedMost = maxOf(addedMost, abs(added))
            }
            println(
                ("REWORKED the belt's tail past the old cut, seed %d, after the first step: %d continental points' crust differs by %.3f km or more, " +
                    "%.4f km on average (%.1f m of altitude) and %.3f km at most (%.0f m)")
                    .format(Locale.ROOT, seed, changed, TAIL_RESOLVED_KM, addedSum / maxOf(1, changed), airyMetersPerKm * addedSum / maxOf(1, changed),
                        addedMost, airyMetersPerKm * addedMost)
            )
        }
    }

    /** At each continental point the assembly reworked between a quarter and three quarters: the width a half of the share takes there, km. */
    private fun bandWidthsKm(history: CrustHistory): List<Double> {
        val sphere = history.sphere
        val widths = ArrayList<Double>()
        for (point in 0 until sphere.cellCount) {
            val share = history.reworkedShare[point]
            if (!history.continental[point] || share < QUARTER || share > THREE_QUARTERS) continue
            if (history.reworkedMomentMyr[point] / share < history.historyMyr) continue
            // The share's gradient in the tangent plane by least squares over the neighbors, km^-1.
            val px = sphere.x[point]; val py = sphere.y[point]; val pz = sphere.z[point]
            var axx = 0.0; var axy = 0.0; var axz = 0.0; var ayy = 0.0; var ayz = 0.0; var azz = 0.0
            var bx = 0.0; var by = 0.0; var bz = 0.0
            for (index in sphere.neighborStart[point] until sphere.neighborStart[point + 1]) {
                val next = sphere.neighbors[index]
                if (!history.continental[next]) continue
                var tx = sphere.x[next] - px; var ty = sphere.y[next] - py; var tz = sphere.z[next] - pz
                val radial = tx * px + ty * py + tz * pz
                tx = (tx - radial * px) * sphere.radiusKm; ty = (ty - radial * py) * sphere.radiusKm; tz = (tz - radial * pz) * sphere.radiusKm
                val rise = (history.reworkedShare[next] - share).toDouble()
                axx += tx * tx; axy += tx * ty; axz += tx * tz; ayy += ty * ty; ayz += ty * tz; azz += tz * tz
                bx += rise * tx; by += rise * ty; bz += rise * tz
            }
            val scale = axx + ayy + azz
            if (scale <= 0.0) continue
            axx += scale * px * px; axy += scale * px * py; axz += scale * px * pz
            ayy += scale * py * py; ayz += scale * py * pz; azz += scale * pz * pz
            val c00 = ayy * azz - ayz * ayz
            val c01 = axz * ayz - axy * azz
            val c02 = axy * ayz - axz * ayy
            val determinant = axx * c00 + axy * c01 + axz * c02
            if (determinant == 0.0) continue
            val c11 = axx * azz - axz * axz
            val c12 = axy * axz - axx * ayz
            val c22 = axx * ayy - axy * axy
            val gx = (c00 * bx + c01 * by + c02 * bz) / determinant
            val gy = (c01 * bx + c11 * by + c12 * bz) / determinant
            val gz = (c02 * bx + c12 * by + c22 * bz) / determinant
            val gradient = kotlin.math.sqrt(gx * gx + gy * gy + gz * gz)
            if (gradient > 0.0) widths.add(HALF_SHARE / gradient)
        }
        return widths
    }

    /**
     * Boundary points per lattice spacing of a boundary's length on [history]'s lattice: the points
     * on one side of each of [CALIBRATION_CIRCLES] great circles drawn from a fixed stream that have
     * a neighbor across, times the spacing, over the circle's length.
     */
    private fun boundaryPointsPerSpacing(history: CrustHistory): Double {
        val sphere = history.sphere
        val random = java.util.Random(CALIBRATION_STREAM)
        var points = 0.0
        var lengthKm = 0.0
        repeat(CALIBRATION_CIRCLES) {
            var nx = random.nextGaussian(); var ny = random.nextGaussian(); var nz = random.nextGaussian()
            val length = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            nx /= length; ny /= length; nz /= length
            for (point in 0 until sphere.cellCount) {
                if (sphere.x[point] * nx + sphere.y[point] * ny + sphere.z[point] * nz <= 0.0) continue
                var across = false
                for (index in sphere.neighborStart[point] until sphere.neighborStart[point + 1]) {
                    val next = sphere.neighbors[index]
                    if (sphere.x[next] * nx + sphere.y[next] * ny + sphere.z[next] * nz <= 0.0) across = true
                }
                if (across) points++
            }
            lengthKm += 2.0 * Math.PI * sphere.radiusKm
        }
        return points * sphere.spacingKm / lengthKm
    }

    private companion object {
        /** The standard seeds the rest of the suite reads, plus the author's own world. */
        val SEEDS = SharedWorlds.STANDARD_SEEDS + 718106L

        /** Neighbors whose lifetime thickening differs by under this, km, are held to the law's bound on their share: a tenth of a kilometer. */
        const val ELIGIBLE_THICKENING_KM = 0.1

        /**
         * A share's rounding over a history: each step's update is a few single-precision operations,
         * 2^-24 of the share each, over the history's forty steps and the build, a few dozen times over:
         * a hundred thousandth.
         */
        const val SHARE_ROUNDING = 1e-5

        /** The band's ends, a quarter and three quarters of the record, and the half between them. */
        const val QUARTER = 0.25f
        const val THREE_QUARTERS = 0.75f
        const val HALF_SHARE = 0.5

        /** How far from a suture a craton's interior is read, km: past the law's tail of a few hundredths. */
        const val INTERIOR_KM = 600.0

        /** A difference in crust the tail's reading counts, km: a meter, past a float's rounding of a 41 km column. */
        const val TAIL_RESOLVED_KM = 1e-3

        /** The worlds the tail is read on: two, each run twice more. */
        const val TAIL_SEEDS = 2

        /** Earth's trench under continental upper plates, km: see the trench clause for the count. */
        const val EARTH_CONTINENTAL_TRENCH_LOW_KM = 20_000.0
        const val EARTH_CONTINENTAL_TRENCH_HIGH_KM = 34_800.0
        const val EARTH_RADIUS_METERS = 6_371_000.0

        /** Great circles the lattice's boundary density is measured on, and their stream. */
        const val CALIBRATION_CIRCLES = 8
        const val CALIBRATION_STREAM = 1_166L

        /** Hyndman, Currie and Mazzotti 2005: the hot mobile belts, nearly a quarter of the continents. */
        const val EARTH_HOT_SHARE_OF_CONTINENTS = 0.25
        const val HOT_SHARE_BAR = 1.5 * EARTH_HOT_SHARE_OF_CONTINENTS
        const val HOT_SHARE_FINDING = "TH1-1c: the history's back-arcs heat more of the continents than Earth's do"

        /**
         * The island arcs' finding, and its signature: every craton sample worn away behind them, by
         * seed, the step it went at, the place it stood to a hundredth of a degree, its craton and block
         * and its area (the budget's, 6,400 km2 a sample: 51,200, 0, 12,800, 19,200 and 12,800 km2 a world).
         */
        const val ISLAND_ARC_FINDING = "CA1b: a craton's crust worn away behind a trench read as an island arc"
        const val ISLAND_ARC_SIGNATURE =
            "seed 7 110.0 Myr ago (3.27, 122.99) craton 14 block 2 6400 km2; " +
                "seed 7 100.0 Myr ago (-15.06, 127.59) craton 26 block 2 6400 km2; " +
                "seed 7 100.0 Myr ago (-85.95, -116.94) craton 33 block 1 6400 km2; " +
                "seed 7 100.0 Myr ago (-85.38, -111.50) craton 33 block 1 6400 km2; " +
                "seed 7 100.0 Myr ago (-84.79, -107.23) craton 33 block 1 6400 km2; " +
                "seed 7 80.0 Myr ago (-27.97, 153.67) craton 7 block 0 6400 km2; " +
                "seed 7 55.0 Myr ago (-59.13, -9.05) craton 17 block 1 6400 km2; " +
                "seed 7 25.0 Myr ago (2.12, 27.65) craton 31 block 5 6400 km2; " +
                "seed 1234 45.0 Myr ago (16.61, 110.75) craton 2 block 4 6400 km2; " +
                "seed 1234 25.0 Myr ago (13.58, 126.56) craton 2 block 4 6400 km2; " +
                "seed 99 30.0 Myr ago (51.34, 149.80) craton 22 block 2 6400 km2; " +
                "seed 99 30.0 Myr ago (-1.90, 132.95) craton 24 block 1 6400 km2; " +
                "seed 99 25.0 Myr ago (-0.56, 133.58) craton 24 block 1 6400 km2; " +
                "seed 718106 15.0 Myr ago (-17.31, -137.02) craton 20 block 0 6400 km2; " +
                "seed 718106 0.0 Myr ago (-16.77, -135.93) craton 20 block 0 6400 km2"

        /** How far the island-arc signature's control moves a worn-away sample, degrees of latitude: a lattice step's worth and more (80 km is 0.72 degrees). */
        const val RELOCATION_DEGREES = 1.0

        private val traced = HashMap<Long, HistoryReach.Traced>()

        /** [seed]'s history run again step by step, to read which craton samples its forearcs wear away behind island arcs. */
        @Synchronized
        fun tracedOf(seed: Long): HistoryReach.Traced = traced.getOrPut(seed) { HistoryReach.tracedHistory(configOf(seed), null, historyOf(seed)) }

        private val histories = HashMap<Long, CrustHistory>()

        fun configOf(seed: Long): WorldGenConfig = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)

        @Synchronized
        fun historyOf(seed: Long): CrustHistory = histories.getOrPut(seed) { TectonicHistory.run(configOf(seed)) }

        /**
         * How far a budget's closing may sit from its count, as a share of the start: a sample's
         * thickness is single precision, 6e-8 of itself, and a history changes it a dozen times
         * or so; the area is counted in whole samples and closes to the double's own rounding.
         */
        const val CLOSING_TOLERANCE = 1e-6

        /** Bradley 2008: the length of Earth's passive margins today. */
        const val EARTH_PASSIVE_MARGIN_KM = 105_000.0

        /** Earth's continental crust, as a share of the sphere: the design's 0.41 (decisions 1). */
        const val EARTH_CONTINENTAL_CRUST_SHARE = 0.41
        const val EARTH_SURFACE_KM2 = 510.1e6

        /** The net bar in Earth's own gains from its rifted margins: see the budget clause. */
        const val NET_BAR_IN_EARTH_GAINS = 2.0

        /** The budget clause's gain side: twice Earth's rifted margins' gain, a share of the starting continent. */
        fun netGainBar(config: WorldGenConfig): Double {
            val gainPerKm = config.tectonics.riftedMarginWidthKm * (1.0 - 1.0 / TectonicHistory.STRETCHED_WIDTH_PER_UNSTRETCHED)
            return NET_BAR_IN_EARTH_GAINS * EARTH_PASSIVE_MARGIN_KM * gainPerKm / (EARTH_CONTINENTAL_CRUST_SHARE * EARTH_SURFACE_KM2)
        }

        /**
         * The budget clause's loss side: Earth's gross loss of continental area over the history's span,
         * a share of its continental crust's area, its ocean margins' recycling at the crust's thickness
         * and its collisions' consumption added (see the clause).
         */
        fun earthGrossLossShare(config: WorldGenConfig): Double {
            val spanMyr = config.tectonics.historyLengthMyr
            val continentKm2 = EARTH_CONTINENTAL_CRUST_SHARE * EARTH_SURFACE_KM2
            val recycledKm2 = EARTH_OCEAN_MARGIN_RECYCLING_KM3_PER_YEAR * YEARS_PER_MYR * spanMyr / config.isostasy.continentalCrustThicknessKm
            val consumedKm2PerMyr = (INDIA_COLLIDING_AREA_KM2 - INDIA_COLLIDED_AREA_KM2 + ASIA_COLLIDING_AREA_KM2 - ASIA_COLLIDED_AREA_KM2) / INDIA_ASIA_COLLISION_MYR
            return (recycledKm2 + consumedKm2PerMyr * spanMyr) / continentKm2
        }

        /** Scholl and von Huene 2009: what Earth's ocean-margin subduction zones recycle, km³ a year. */
        const val EARTH_OCEAN_MARGIN_RECYCLING_KM3_PER_YEAR = 2.5
        const val YEARS_PER_MYR = 1e6

        /**
         * Replumaz et al. 2010, Tables 1 and 3: the area of India's and of Asia's crust in the collision
         * at its onset, 45 Myr ago, and now, km² (Asia's Tibet and Indochina, parted at the Bangong suture).
         */
        const val INDIA_COLLIDING_AREA_KM2 = 3.1e6
        const val INDIA_COLLIDED_AREA_KM2 = 0.83e6
        const val ASIA_COLLIDING_AREA_KM2 = 13.3e6
        const val ASIA_COLLIDED_AREA_KM2 = 6.4e6 + 2.2e6
        const val INDIA_ASIA_COLLISION_MYR = 45.0

        const val FEWEST_PLATES = 12

        /**
         * Earth's Pacific's 0.205 and the five hundredths of the sphere a world's largest plate may
         * stand above it while a split through its floor is still being looked for (the history
         * looks again every few steps): the design's bar.
         */
        const val LARGEST_PLATE_SHARE = 0.25

        /** How far from a ridge's axis a point still reads as the ridge: a neighbor's reach (`FibonacciSphere`). */
        const val RIDGE_REACH_SPACINGS = 1.6

        const val AGE_BIN_MYR = 60.0
        const val AGE_BINS = 3

        const val EARTH_LAND_ABOVE_FOUR_KM_SHARE = 0.020

        /** Zahirovic et al.'s sorting of plates: over half continental, under a quarter, and more than a fifth of the edge subducting. */
        const val CONTINENTAL_PLATE_SHARE = 0.5f
        const val OCEANIC_PLATE_SHARE = 0.25f
        const val SLAB_BOUNDED_EDGE_SHARE = 0.2f

        /** Midway between Earth's 28 mm a year and the 8 of basal drag alone, and midway from 28 to the fastest plates' 85: see the clause. */
        const val CONTINENTAL_SPEED_LOW_BAR = 18.0
        const val CONTINENTAL_SPEED_HIGH_BAR = 56.5
    }
}
