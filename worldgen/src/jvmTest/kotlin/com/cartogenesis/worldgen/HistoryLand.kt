package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.HistoryStep
import com.cartogenesis.worldgen.pipeline.Isostasy

/**
 * The land the history itself stands at each of its steps, read on its own lattice
 * (docs/DESIGN_LEDGER.md, CP1): every point's column floated by Airy as the plate stage floats it,
 * its crust continental or ocean floor by the sample that owns it, with its extra thickness, its
 * floor's age, and the larger of its stretched margin's and its back-arc's heat; the land the
 * highest [EARTH_LAND_SHARE] of the points, the share `CrustMeasures.landBeforeErosion` cuts the
 * map at, since the lattice's points are of equal area; and its landmasses joined across the
 * lattice's neighbors.
 *
 * A reading of the history, not of the map: it has none of the plate stage's relief, so it joins
 * land the stage's interior lows part, and reads a world's largest landmass a median 0.02 above
 * the ensemble's instrument and up to 0.58 above it (CP1's probe on the sixty predeclared worlds).
 * Its figures are labeled as the history's wherever they are printed.
 */
internal object HistoryLand {

    /** Earth's land share of its surface, the share above the configuration instruments' cut. */
    const val EARTH_LAND_SHARE = 1.0 - EARTH_OCEAN_SHARE

    /** The largest landmass's share of the land at [step], on the lattice. */
    fun largestShare(config: WorldGenConfig, step: HistoryStep, columns: Isostasy.Columns = Isostasy.Columns(config.isostasy)): Double {
        val land = landAt(config, step, columns)
        val sizes = landmassSizes(step, land)
        val total = sizes.sum()
        return if (total == 0) 0.0 else sizes.max().toDouble() / total
    }

    /** Which of [step]'s lattice points are land, as the class says. */
    fun landAt(config: WorldGenConfig, step: HistoryStep, columns: Isostasy.Columns): BooleanArray {
        val count = step.plateOf.size
        val standardKm = config.isostasy.continentalCrustThicknessKm
        val agoEnd = step.agoEndMyr.toFloat()
        val altitudeMeters = FloatArray(count) { point ->
            when {
                step.plateOf[point] < 0 -> Float.NEGATIVE_INFINITY
                step.continental[point] -> {
                    val thicknessKm = step.thicknessKm[point]
                    val riftAgeMyr = step.riftMyrAgo[point].let { if (it.isNaN()) NEVER else (it - agoEnd).coerceAtLeast(0f) }
                    val backArcAgeMyr = step.backArcMyrAgo[point].let { if (it.isNaN()) NEVER else (it - agoEnd).coerceAtLeast(0f) }
                    val heatMeters = maxOf(
                        columns.stretchedThermalBuoyancyMetres(thicknessKm, riftAgeMyr),
                        columns.hotBackArcBuoyancyMetres(backArcAgeMyr)
                    )
                    columns.altitudeMetres(1f, 0f, thicknessKm - standardKm, heatMeters)
                }
                else -> columns.altitudeMetres(0f, (step.formedMyrAgo[point] - agoEnd).coerceAtLeast(0f))
            }
        }
        val highestFirst = (0 until count).sortedWith(compareByDescending<Int> { altitudeMeters[it] }.thenBy { it })
        val landPoints = Math.round(EARTH_LAND_SHARE * count).toInt()
        val land = BooleanArray(count)
        for (rank in 0 until landPoints) land[highestFirst[rank]] = true
        return land
    }

    /** The number of lattice points in each landmass of [land], joined across [step]'s lattice neighbors. */
    fun landmassSizes(step: HistoryStep, land: BooleanArray): IntArray {
        val sphere = step.sphere
        val labeled = BooleanArray(land.size)
        val queue = IntArray(land.size)
        val sizes = ArrayList<Int>()
        for (start in land.indices) {
            if (!land[start] || labeled[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            labeled[start] = true
            while (head < tail) {
                val point = queue[head++]
                for (index in sphere.neighborStart[point] until sphere.neighborStart[point + 1]) {
                    val next = sphere.neighbors[index]
                    if (land[next] && !labeled[next]) {
                        labeled[next] = true
                        queue[tail++] = next
                    }
                }
            }
            sizes.add(tail)
        }
        return sizes.toIntArray()
    }

    /** An age for crust never stretched or never behind a trench: the columns read a negative age as none. */
    private const val NEVER = -1f
}
