package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.AssemblySeam
import com.cartogenesis.worldgen.pipeline.BoundaryClass
import com.cartogenesis.worldgen.pipeline.CrustBudget
import com.cartogenesis.worldgen.pipeline.CrustHistory
import com.cartogenesis.worldgen.pipeline.CrustParticles
import com.cartogenesis.worldgen.pipeline.FibonacciSphere
import com.cartogenesis.worldgen.pipeline.TectonicHistory
import java.lang.reflect.Field
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2

/**
 * What the history's guards cannot read through its public surface, read from the running
 * simulation itself: the crust samples as the build leaves them, and each craton sample the wear at
 * a trench removes as it is removed (the history keeps only the area, [CrustBudget]).
 *
 * The production code is read, never steered or changed: [builtCrust] is the simulation's own
 * `build()`, and [tracedHistory] runs the simulation's own steps in the order `runSteps` runs them,
 * pausing between two of them to read. A copy of a loop is a claim that it is the loop, so
 * [tracedHistory] holds its result to the history `TectonicHistory.run` makes of the same world, to
 * the bit, and to the budget's own count of what it traced; a step added, reordered or removed in
 * production fails there and not silently.
 */
internal object HistoryReach {

    /**
     * The crust samples the build makes, one per lattice point (a sample is its point's index at the
     * build): whether each is continental, the terrane it began as (a craton's full label on the
     * supercontinent), and when it was formed, Myr before the present.
     */
    class BuiltCrust(val continental: BooleanArray, val terrane: IntArray, val formedMyrAgo: FloatArray)

    /** The simulation of [config] under [seam], built and nothing more. */
    fun builtCrust(config: WorldGenConfig, seam: AssemblySeam? = null): BuiltCrust {
        val simulation = simulationOf(config, seam)
        simulation.call("build")
        val samples = simulation.field("samples").get(simulation) as CrustParticles
        val cells = (simulation.field("sphere").get(simulation) as com.cartogenesis.worldgen.pipeline.FibonacciSphere).cellCount
        return BuiltCrust(
            BooleanArray(cells) { samples.continental[it] }, IntArray(cells) { samples.terrane[it] }, FloatArray(cells) { samples.formedMyrAgo[it] }
        )
    }

    /**
     * One craton sample worn away behind a trench read as an island arc ([CrustBudget.cratonCrustWornBehindIslandArcsAreaKm2]):
     * when the step ended, Myr before the present, where the sample stood, the craton and block of
     * its label, and the area it stood for.
     */
    class WornAway(val agoMyr: Double, val latitudeDegrees: Double, val longitudeDegrees: Double, val craton: Int, val block: Int, val areaKm2: Double) {
        /** Every figure the sample is told by, the place to a hundredth of a degree, so that a move re-arms a signature made of it. */
        fun described(): String =
            "%.1f Myr ago (%.2f, %.2f) craton %d block %d %.0f km2".format(java.util.Locale.ROOT, agoMyr, latitudeDegrees, longitudeDegrees, craton, block, areaKm2)
    }

    /** The history of [config] under [seam], with the craton samples its forearcs wore away behind trenches read as island arcs, in step order and then sample order. */
    class Traced(val history: CrustHistory, val wornAway: List<WornAway>)

    /**
     * Runs [config]'s simulation under [seam] as `TectonicHistory.run` does, and reads, around
     * each step's boundary classification (where the forearcs wear), which craton samples that
     * step's wear removed. Wear takes a sample out by flagging it, and the flag is cleared when the
     * step's samples are compacted, so it is read in between. Of the craton samples a classification
     * removes, those the history books as worn behind an island arc are the ones the wear left standing
     * (a margin's crust given up to shortening is taken to nothing) that lay behind a trench of ocean
     * floor ([oceanicTrenchReach]) in a step that books any; the book's own area for the step must equal their count,
     * or the trace stops: where wear behind a trench and a collision zone's wear both reach craton samples the book is the judge.
     */
    fun tracedHistory(config: WorldGenConfig, seam: AssemblySeam?, reference: CrustHistory): Traced {
        val simulation = simulationOf(config, seam)
        simulation.call("build")
        val samplesField = simulation.field("samples")
        val removedField = simulation.field("removed")
        val budget = simulation.field("budget").get(simulation) as CrustBudget
        val brokenUpField = simulation.field("brokenUp")
        val stepAgoEndField = simulation.field("stepAgoEnd")
        val stepCount = simulation.field("stepCount").getInt(simulation)
        val historyMyr = simulation.field("historyMyr").getDouble(simulation)
        val stepMyr = simulation.field("stepMyr").getDouble(simulation)
        val breakupMyrAgo = simulation.field("breakupMyrAgo").getDouble(simulation)
        val sampleAreaKm2 = simulation.field("sampleAreaKm2").getDouble(simulation)
        val cratonCount = simulation.call("cratonCount") as Int
        val worn = ArrayList<WornAway>()
        val unreconciled = ArrayList<String>()
        for (step in 0 until stepCount) {
            val agoStart = historyMyr - step * stepMyr
            val agoEnd = agoStart - stepMyr
            stepAgoEndField.setDouble(simulation, agoEnd)
            simulation.call("openStepBooks")
            if (!brokenUpField.getBoolean(simulation) && breakupMyrAgo > 0.0 && breakupMyrAgo >= agoEnd) simulation.call("breakUp")
            if (brokenUpField.getBoolean(simulation) && step > 0) simulation.call("releaseRiftingPlates")
            if (step > 0) simulation.call("settleMotions")
            simulation.call("maintainPlates", agoEnd)
            simulation.call("carry")
            simulation.call("assignOwners")
            val collisions = simulation.call("consumeOverriddenCrust")
            simulation.call("fillGaps", agoEnd)
            simulation.call("rebuildBuckets")
            val before = (removedField.get(simulation) as BooleanArray).copyOf()
            val bookedBefore = budget.cratonCrustWornBehindIslandArcsAreaKm2
            simulation.call("classifyBoundaries", agoEnd, true)
            val samples = samplesField.get(simulation) as CrustParticles
            val after = removedField.get(simulation) as BooleanArray
            val removedHere = (0 until samples.count).filter {
                after[it] && !before[it] && samples.continental[it] && samples.terrane[it] in 0 until MICROCONTINENT_TERRANE_BASE && samples.thicknessKm(it) > 0f
            }
            val booked = budget.cratonCrustWornBehindIslandArcsAreaKm2 - bookedBefore
            // A step that books none has none: a craton sample taken out behind an oceanic trench may have been taken by the collision zones' wear instead.
            val standing = if (booked <= 0.0 || removedHere.isEmpty()) emptyList() else oceanicTrenchReach(simulation, config).let { reaches -> removedHere.filter(reaches) }
            if (abs(standing.size * sampleAreaKm2 - booked) > BOOKS_TOLERANCE_KM2) {
                unreconciled.add("the step ending $agoEnd Myr ago books $booked km2 worn behind island arcs and the trace finds ${standing.size} samples of $sampleAreaKm2 km2 (of ${removedHere.size} craton samples the step's wear took out)")
            }
            if (booked > 0.0) {
                for (sample in standing) {
                    val label = samples.terrane[sample]
                    worn.add(
                        WornAway(
                            agoEnd, Math.toDegrees(asin(samples.z[sample].coerceIn(-1.0, 1.0))), Math.toDegrees(atan2(samples.y[sample], samples.x[sample])),
                            label % cratonCount, label / cratonCount, sampleAreaKm2
                        )
                    )
                }
            }
            simulation.call("recordSpeeds", agoEnd)
            simulation.call("distributeCollisions", collisions, agoEnd)
            simulation.call("flowAndWear")
            simulation.call("closeStepBooks", agoStart, agoEnd)
            simulation.call("weldLockedCollisions", collisions)
            simulation.call("compact")
        }
        val history = simulation.call("present") as CrustHistory
        check(history.plateOf.contentEquals(reference.plateOf) && history.continental.contentEquals(reference.continental) &&
            history.baseKm.contentEquals(reference.baseKm) && history.excessKm.contentEquals(reference.excessKm) &&
            history.budget.endingAreaKm2 == reference.budget.endingAreaKm2 &&
            history.budget.cratonCrustWornBehindIslandArcsAreaKm2 == reference.budget.cratonCrustWornBehindIslandArcsAreaKm2
        ) { "the traced steps are not the history's own steps: the loop copied here has drifted from TectonicHistory's" }
        check(unreconciled.isEmpty()) { "the trace does not reconcile with the budget: $unreconciled" }
        check(worn.sumOf { it.areaKm2 } == history.budget.cratonCrustWornBehindIslandArcsAreaKm2) {
            "the samples traced (${worn.sumOf { it.areaKm2 }} km2) are not the budget's own count (${history.budget.cratonCrustWornBehindIslandArcsAreaKm2} km2)"
        }
        return Traced(history, worn)
    }

    /**
     * Whether a sample the step's wear took out stood where a forearc's wear would take it behind a
     * trench of ocean floor: the nearest trench of its plate within the arc's reach, found by the same
     * flood from the same trench points, has an oceanic sample at it and lies within an island arc's
     * offset. The trench points are the boundary points of an Andean or island-arc class whose own
     * plate is the one that stays on top, as the classification leaves them. A step where these
     * samples are not the budget's count stops the trace, so a reading of the trench that has drifted
     * from the history's own cannot pass for it.
     */
    private fun oceanicTrenchReach(simulation: Any, config: WorldGenConfig): (Int) -> Boolean {
        val sphere = simulation.field("sphere").get(simulation) as FibonacciSphere
        val samples = simulation.field("samples").get(simulation) as CrustParticles
        val owner = simulation.field("owner").get(simulation) as IntArray
        val ownerSample = simulation.field("ownerSample").get(simulation) as IntArray
        val sampleCell = simulation.field("sampleCell").get(simulation) as IntArray
        val boundaryClass = simulation.field("boundaryClass").get(simulation) as IntArray
        val boundaryOther = simulation.field("boundaryOther").get(simulation) as IntArray
        val boundaryOverriding = simulation.field("boundaryOverriding").get(simulation) as IntArray
        val trenchClasses = setOf(BoundaryClass.ANDEAN_MARGIN.ordinal, BoundaryClass.ISLAND_ARC.ordinal)
        val trenches = (0 until sphere.cellCount).filter { boundaryOther[it] >= 0 && boundaryClass[it] in trenchClasses && boundaryOverriding[it] == owner[it] }
        val (distanceKm, nearest) = sphere.distanceFlood(trenches.toIntArray(), reachKm = config.tectonics.arcOffsetKm, region = owner)
        return { sample ->
            val cell = sampleCell[sample]
            val source = nearest[cell]
            source >= 0 && samples.plate[sample] == owner[source] && !samples.continental[ownerSample[source]] && distanceKm[cell] <= config.tectonics.islandArcOffsetKm
        }
    }

    private fun simulationOf(config: WorldGenConfig, seam: AssemblySeam?): Any {
        val constructor = SIMULATION.constructors.single()
        constructor.isAccessible = true
        return constructor.newInstance(config, null, TectonicHistory.latticeTurnOf(config.seed), null, null, seam)
    }

    private fun Any.field(name: String): Field = javaClass.getDeclaredField(name).also { it.isAccessible = true }

    private fun Any.call(name: String, vararg arguments: Any?): Any? {
        val method = javaClass.declaredMethods.single { it.name == name && it.parameterCount == arguments.size }
        method.isAccessible = true
        return method.invoke(this, *arguments)
    }

    private val SIMULATION = Class.forName("com.cartogenesis.worldgen.pipeline.TectonicHistory\$Simulation")

    /**
     * The terrane number below which a sample's terrane is a craton's label (a microcontinent's and an
     * arc's begin here and at twice it): a copy of `TectonicHistory`'s private constant, which the
     * trace's own equality with the budget's count holds to it.
     */
    private const val MICROCONTINENT_TERRANE_BASE = 10_000

    /** How far the budget's running sum of areas may stand from a count of whole samples, km2: the rounding of a sum of a few dozen areas of 6,400 km2. */
    private const val BOOKS_TOLERANCE_KM2 = 1e-6
}
