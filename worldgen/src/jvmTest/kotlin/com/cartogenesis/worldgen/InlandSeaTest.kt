package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import java.util.Locale
import java.util.PriorityQueue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * Shallow water standing on continental crust away from the ocean's reach or far inside a
 * continent, held to Earth's (docs/DESIGN_LEDGER.md, TH1-1c).
 *
 * Earth's drowned continental crust is mostly its margins: on ETOPO5 averaged onto 512 rows, the
 * crust taken as everything above the 2,000 m isobath (the edge `CrustMeasures` reads Earth's
 * continents by), 0.70 of the drowned crust lies within 300 km of that edge. Its epicontinental
 * seas, Hudson Bay, the Baltic and the North Sea the large ones, lie farther in, and the water the
 * ocean cannot reach (the Caspian) stands at its own level, as a lake. The history's worlds drowned
 * their interiors instead: on the TH1 merge, enclosed seas of 0.06 to 0.14 of the continental crust
 * on the site's world and two assembled ones, at the ocean's level, studded with the craton's relief
 * as islets.
 *
 * Two clauses, each world on its own: no water the ocean cannot reach stands on continental crust
 * at the sea's level, Earth having none; and the shallow water on continental crust that is either
 * enclosed or more than [INTERIOR_KM] from the crust's edge covers no more of the crust than
 * Earth's did at its Cretaceous highstand. The worlds are the standard four, two the ensemble
 * draws assembled, and the site's world.
 */
class InlandSeaTest {

    @Test
    fun `water stands on continental crust no more than Earth's has`() {
        val enclosed = ArrayList<String>()
        val interior = ArrayList<String>()
        for ((name, config) in worlds()) {
            val reading = read(SharedWorlds.world(config))
            println(
                "INLAND %s: enclosed water on the crust %.4f of it, shallow interior water %.4f (Earth %.4f, its highstand bar %.4f)"
                    .format(Locale.ROOT, name, reading.enclosedShare, reading.interiorShare, EARTH_INTERIOR_SHARE, INTERIOR_BAR)
            )
            if (reading.enclosedShare > 0.0) enclosed.add("$name %.4f".format(Locale.ROOT, reading.enclosedShare))
            if (reading.interiorShare > INTERIOR_BAR) interior.add("$name %.4f".format(Locale.ROOT, reading.interiorShare))
        }
        assertTrue("water the ocean cannot reach stands on continental crust at the sea's level: $enclosed", enclosed.isEmpty())
        assertTrue("shallow interior water covers more of the crust than Earth's at its highstand: $interior", interior.isEmpty())
    }

    private class Reading(val enclosedShare: Double, val interiorShare: Double)

    /** The two shares on [world]: water the ocean cannot reach, and shallow water enclosed or far from the edge, over the crust. */
    private fun read(world: WorldMap): Reading {
        val config = world.config
        val width = config.width
        val height = config.height
        val share = world.plates.continentalShare.data
        val land = world.sea.isLand
        val scale = config.scale
        val relative = world.sea.relativeElevation.data
        val rowArea = DoubleArray(height) { config.cellWidthKm * config.cellHeightKm * cos(PI / 2 - (it + 0.5) / height * PI) }
        val crust = BooleanArray(share.size) { share[it] >= CONTINENT_SHARE }
        val water = BooleanArray(share.size) { !land[it] }
        val body = labels(width, height, water)
        val cells = HashMap<Int, Int>()
        for (cell in body.indices) if (body[cell] >= 0) cells.merge(body[cell], 1, Int::plus)
        val ocean = cells.entries.sortedWith(compareBy({ -it.value }, { it.key })).firstOrNull()?.key ?: -1
        val edgeKm = distanceKm(config, BooleanArray(share.size) { !crust[it] })
        var crustKm2 = 0.0
        var enclosedKm2 = 0.0
        var interiorKm2 = 0.0
        for (cell in share.indices) {
            if (!crust[cell]) continue
            val area = rowArea[cell / width]
            crustKm2 += area
            if (land[cell]) continue
            val enclosed = body[cell] != ocean
            if (enclosed) enclosedKm2 += area
            val depthMeters = -scale.metresBelowShoreline(relative[cell])
            if (depthMeters < SHALLOW_METERS && (enclosed || edgeKm[cell] > INTERIOR_KM)) interiorKm2 += area
        }
        return Reading(enclosedKm2 / crustKm2, interiorKm2 / crustKm2)
    }

    private fun labels(width: Int, height: Int, mask: BooleanArray): IntArray {
        val label = IntArray(mask.size) { -1 }
        val stack = IntArray(mask.size)
        for (start in mask.indices) {
            if (!mask[start] || label[start] >= 0) continue
            var top = 0
            label[start] = start
            stack[top++] = start
            while (top > 0) {
                val cell = stack[--top]
                val row = cell / width
                val column = cell % width
                for (rowStep in -1..1) for (columnStep in -1..1) {
                    val near = row + rowStep
                    if (near < 0 || near >= height) continue
                    val neighbor = near * width + (column + columnStep + width) % width
                    if (mask[neighbor] && label[neighbor] < 0) {
                        label[neighbor] = start
                        stack[top++] = neighbor
                    }
                }
            }
        }
        return label
    }

    /** Distance on the ground from the nearest cell of [sources], km, along eight-neighbor steps (a chamfer within 8% of the straight line). */
    private fun distanceKm(config: WorldGenConfig, sources: BooleanArray): DoubleArray {
        val width = config.width
        val height = config.height
        val distance = DoubleArray(sources.size) { Double.MAX_VALUE }
        val queue = PriorityQueue<Pair<Double, Int>>(compareBy({ it.first }, { it.second }))
        for (cell in sources.indices) if (sources[cell]) { distance[cell] = 0.0; queue.add(0.0 to cell) }
        while (queue.isNotEmpty()) {
            val (here, cell) = queue.poll()
            if (here > distance[cell]) continue
            val row = cell / width
            val column = cell % width
            for (rowStep in -1..1) for (columnStep in -1..1) {
                if (rowStep == 0 && columnStep == 0) continue
                val near = row + rowStep
                if (near < 0 || near >= height) continue
                val neighbor = near * width + (column + columnStep + width) % width
                val latitude = PI / 2 - (row + 0.5 + rowStep / 2.0) / height * PI
                val step = hypot(columnStep * config.cellWidthKm * cos(latitude), rowStep * config.cellHeightKm)
                if (here + step < distance[neighbor]) {
                    distance[neighbor] = here + step
                    queue.add(here + step to neighbor)
                }
            }
        }
        return distance
    }

    private fun worlds(): List<Pair<String, WorldGenConfig>> {
        val rows = SharedWorlds.DETAIL_ROWS
        val site = WorldGenConfig(seed = SITE_SEED, width = 512, height = 512).atResolution(2 * rows, rows).let { base ->
            base.copy(seaLevel = SITE_SEA_LEVEL, tectonics = base.tectonics.withPlateCount(SITE_PLATES, base.scale), nations = base.nations.copy(nationCount = SITE_NATIONS))
        }
        return (SharedWorlds.STANDARD_SEEDS + ASSEMBLED_SEEDS).map { "seed $it" to WorldGenConfig.forRows(it, rows) } + ("site world" to site)
    }

    private companion object {
        /** A cell is continental crust where it is more continent than floor. */
        const val CONTINENT_SHARE = 0.5f

        /** Shallow: the depth the brief's epicontinental water is read under, Earth's shelves' 200 m. */
        const val SHALLOW_METERS = 200f

        /**
         * Interior: farther from the crust's edge than two rifted margins' widths
         * (`TectonicsConfig.riftedMarginWidthKm`, Watts's 300 km): crust a margin's stretching
         * never reached, where Earth's epicontinental seas lie.
         */
        const val INTERIOR_KM = 600.0

        /**
         * Earth's own reading by the same instrument, ETOPO5 averaged onto 512 rows, the crust above
         * the 2,000 m isobath: 7.78 million km² of its 206.2, the Caspian and the Black Sea counted
         * as enclosed at that grid (TH1-1c's probe).
         */
        const val EARTH_INTERIOR_SHARE = 0.0377

        /**
         * Earth's crust flooded at its Cretaceous highstand beyond today's: Heine, Yeo and Müller
         * (2015, figure 3) read the land on today's continental crust falling from about 0.70 of it
         * now to about 0.50 near 80 Ma in Smith et al.'s (1994) atlas, so a fifth more of the crust
         * stood under shallow water. A world's interior water is held to Earth's today plus that.
         */
        const val EARTH_HIGHSTAND_EXTRA_FLOODED_SHARE = 0.20
        const val INTERIOR_BAR = EARTH_INTERIOR_SHARE + EARTH_HIGHSTAND_EXTRA_FLOODED_SHARE

        /** Two calibration seeds the ensemble draws assembled at 512 rows (`ContinentalConfigurationEnsembleTest`). */
        val ASSEMBLED_SEEDS = listOf(8L, 22L)

        const val SITE_SEED = 718106L
        const val SITE_SEA_LEVEL = 0.62f
        const val SITE_PLATES = 14
        const val SITE_NATIONS = 12
    }
}
