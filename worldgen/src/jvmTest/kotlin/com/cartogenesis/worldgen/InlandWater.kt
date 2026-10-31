package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.PlateResult
import java.util.PriorityQueue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

/**
 * The water standing on a world's continental crust, read as Earth's was on ETOPO5 averaged onto
 * 512 rows (docs/DESIGN_LEDGER.md, TH1-1c): what the ocean cannot reach, and the shallow water that
 * is either that or more than [INTERIOR_KM] inside the crust, each over the crust's area; and the
 * land on the crust over the crust's area, the measure Earth's flooding history is kept in.
 */
internal object InlandWater {

    class Reading(
        /** Water on continental crust that the largest body of water does not reach, over the crust. */
        val enclosedShare: Double,
        /** Water shallower than [SHALLOW_METERS] on continental crust, enclosed or farther than [INTERIOR_KM] from its edge, over the crust. */
        val interiorShare: Double,
        /** Land on continental crust, over the crust. */
        val landOnCrustShare: Double,
        /** Continental crust, over the sphere. */
        val crustShare: Double
    )

    fun read(world: WorldMap): Reading {
        val scale = world.config.scale
        val relative = world.sea.relativeElevation.data
        return read(world.config, world.plates.continentalShare.data, world.sea.isLand) { cell -> -scale.metresBelowShoreline(relative[cell]) }
    }

    /**
     * The same reading on the plate stage's present, before erosion and before the sediment fills
     * a sag: the land Earth's ocean share leaves on [plates]' height (`CrustMeasures.landBeforeErosion`),
     * a cell's depth its height under the lowest land cell's. The surface erosion starts from, which
     * the finished world's sediment has since filled.
     */
    fun readBeforeErosion(config: WorldGenConfig, plates: PlateResult): Reading {
        val land = CrustMeasures.landBeforeErosion(config, plates)
        val altitude = FloatArray(land.size) { config.scale.altitudeAtField(plates.height.data[it]) }
        var shorelineMetres = Float.MAX_VALUE
        for (cell in land.indices) if (land[cell]) shorelineMetres = minOf(shorelineMetres, altitude[cell])
        return read(config, plates.continentalShare.data, land) { cell -> shorelineMetres - altitude[cell] }
    }

    private inline fun read(config: WorldGenConfig, share: FloatArray, land: BooleanArray, depthMetres: (Int) -> Float): Reading {
        val width = config.width
        val height = config.height
        val rowArea = DoubleArray(height) { config.cellWidthKm * config.cellHeightKm * cos(PI / 2 - (it + 0.5) / height * PI) }
        val crust = BooleanArray(share.size) { share[it] >= CONTINENT_SHARE }
        val water = BooleanArray(share.size) { !land[it] }
        val body = labels(width, height, water)
        val cells = HashMap<Int, Int>()
        for (cell in body.indices) if (body[cell] >= 0) cells.merge(body[cell], 1, Int::plus)
        val ocean = cells.entries.sortedWith(compareBy({ -it.value }, { it.key })).firstOrNull()?.key ?: -1
        val edgeKm = distanceKm(config, BooleanArray(share.size) { !crust[it] })
        var sphereKm2 = 0.0
        var crustKm2 = 0.0
        var landKm2 = 0.0
        var enclosedKm2 = 0.0
        var interiorKm2 = 0.0
        for (cell in share.indices) {
            val area = rowArea[cell / width]
            sphereKm2 += area
            if (!crust[cell]) continue
            crustKm2 += area
            if (land[cell]) {
                landKm2 += area
                continue
            }
            val enclosed = body[cell] != ocean
            if (enclosed) enclosedKm2 += area
            val depthMeters = depthMetres(cell)
            if (depthMeters < SHALLOW_METERS && (enclosed || edgeKm[cell] > INTERIOR_KM)) interiorKm2 += area
        }
        return Reading(enclosedKm2 / crustKm2, interiorKm2 / crustKm2, landKm2 / crustKm2, crustKm2 / sphereKm2)
    }

    fun labels(width: Int, height: Int, mask: BooleanArray): IntArray {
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
    fun distanceKm(config: WorldGenConfig, sources: BooleanArray): DoubleArray {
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
     * (2015, figure 3) show the land on today's continental crust at 0.68 to 0.71 of it now, in
     * Smith and others' (1994) atlas and Golonka and others' (2006), and at its least 0.50 near
     * 75 Ma in the first (0.55 in the second), so a fifth more of the crust stood under shallow
     * water. Their crust is today's, 2.22e8 km², to the boundary of the ocean's crust.
     */
    const val EARTH_HIGHSTAND_EXTRA_FLOODED_SHARE = 0.20
    const val EARTH_LAND_ON_CRUST_TODAY = 0.70
    const val EARTH_LAND_ON_CRUST_AT_HIGHSTAND = EARTH_LAND_ON_CRUST_TODAY - EARTH_HIGHSTAND_EXTRA_FLOODED_SHARE
    const val INTERIOR_BAR = EARTH_INTERIOR_SHARE + EARTH_HIGHSTAND_EXTRA_FLOODED_SHARE
}
