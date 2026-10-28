package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.BoundaryClass
import com.cartogenesis.worldgen.pipeline.CrustHistory
import com.cartogenesis.worldgen.pipeline.OrogenyKind
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The design's named-range instrument (TH1 design, section 7), found from the ground alone and read
 * the same way on any world, and stratified by the belt's kind and age (docs/DESIGN_LEDGER.md,
 * TH1-2).
 *
 * A range's axis: the land's elevation smoothed over [SMOOTHING_KM], above [YOUNG_THRESHOLD_METERS]
 * (an old belt's own [OLD_THRESHOLD_METERS]: the young threshold misses old low belts), thinned to
 * its skeleton (Zhang and Suen), the skeleton's longest path of at least [SHORTEST_RANGE_KM]. At
 * every cell along the axis a line across it of [HALF_SWATH_KM] either way is read, and the
 * figures come from those lines: the crest's spread, the crest zone's dissection, the width's
 * variation, the high ground's runs and massifs, the crests across.
 *
 * The arithmetic is the design's tools' (`crest.py`, `ranges.py`), line for line, so a figure
 * here and one there are the same figure: Python's rounding of halves to even is kept, and a
 * percentile is numpy's linear one.
 */
internal object RangeInstrument {

    const val SMOOTHING_KM = 60.0
    const val YOUNG_THRESHOLD_METERS = 1_500.0

    /**
     * An old belt's threshold, meters: Earth's Appalachians crest at a mean of 592 m in the curated
     * table (`measures.tsv`, GMRT), under the young threshold almost everywhere, and stand at 500
     * to 1,000 m over most of their length; 500 m finds them and their kin without taking in the
     * cratons' plateaus, which stand lower once smoothed over 60 km.
     */
    const val OLD_THRESHOLD_METERS = 500.0
    const val SHORTEST_RANGE_KM = 800.0
    const val HALF_SWATH_KM = 200.0

    /** Ranges are read equatorward of this latitude, degrees, where a cell's width on the map is within a factor of three of the ground's. */
    const val MAX_LATITUDE_DEGREES = 70.0

    /** A belt older than this is old, Myr: the design's split between belts still standing on their thickening and worn ones. */
    const val OLD_AGE_MYR = 100.0

    enum class Stratum { ANDEAN, COLLISION, TERRANE, BACK_ARC, RIFT, OLD }

    /** One range's figures, as `crest.matrix_stats` reads them. */
    class Range(
        val stratum: Stratum,
        val lengthKm: Double,
        val meanM: Double,
        val cv: Double,
        val p90MinusP10M: Double,
        val passesPer1000Km: Double,
        val crestZoneLowShare: Double,
        val widthCv: Double,
        val widthMeanKm: Double,
        val highRunMeanKm: Double,
        val massifsPer1000Km: Double,
        val rangesAcrossMean: Double,
        val swathMeanCv: Double,
        /** The axis's cells, row-major indices, in order along it. */
        val axis: IntArray
    )

    /** Length-weighted means of a stratum's ranges. */
    class Pooled(val count: Int, val lengthKm: Double, val values: Map<String, Double>) {
        operator fun get(key: String): Double = values[key] ?: Double.NaN
    }

    val KEYS = listOf(
        "crestZoneLowShare", "widthCv", "highRunMeanKm", "massifsPer1000Km", "rangesAcrossMean", "cv", "p90MinusP10M",
        "meanM", "passesPer1000Km", "swathMeanCv", "widthMeanKm"
    )

    private fun valueOf(range: Range, key: String): Double = when (key) {
        "crestZoneLowShare" -> range.crestZoneLowShare
        "widthCv" -> range.widthCv
        "highRunMeanKm" -> range.highRunMeanKm
        "massifsPer1000Km" -> range.massifsPer1000Km
        "rangesAcrossMean" -> range.rangesAcrossMean
        "cv" -> range.cv
        "p90MinusP10M" -> range.p90MinusP10M
        "meanM" -> range.meanM
        "passesPer1000Km" -> range.passesPer1000Km
        "swathMeanCv" -> range.swathMeanCv
        "widthMeanKm" -> range.widthMeanKm
        else -> error("no figure $key")
    }

    fun pooled(ranges: List<Range>): Pooled {
        val length = ranges.sumOf { it.lengthKm }
        val values = HashMap<String, Double>()
        for (key in KEYS) {
            var sum = 0.0
            var weight = 0.0
            for (range in ranges) {
                val value = valueOf(range, key)
                if (!value.isFinite()) continue
                sum += value * range.lengthKm
                weight += range.lengthKm
            }
            if (weight > 0.0) values[key] = sum / weight
        }
        return Pooled(ranges.size, length, values)
    }

    /**
     * The datum [world]'s land floats at, meters against the isostatic datum (zero meters, where a
     * standard continental column stands at the declared freeboard). The erosion stage's flexure
     * answers the land's unloading with its mean taken out, so it moves the whole surface evenly by
     * that mean, the continents and the ocean floor together (docs/TODO.md, the erosion stage's
     * even sinking), and the column the plate stage stood at the datum stands that much lower. The
     * move is read where nothing else changes the ground between the plate stage and the eroded
     * one: ocean floor with no continent in its crust, beyond [FAR_FLOOR_KM] of any crust.
     */
    fun floatingDatumMeters(world: WorldMap): Double {
        val config = world.config
        val scale = config.scale
        val share = world.plates.continentalShare.data
        val cellCount = share.size
        val distance = FloatArray(cellCount) { if (share[it] >= CRUST_SHARE) 0f else JumpFloodDistance.INFINITE }
        val nearest = IntArray(cellCount) { if (share[it] >= CRUST_SHARE) it else -1 }
        JumpFloodDistance.run(config.width, config.height, distance, nearest, config.cellHeightInCellWidths)
        var moved = 0.0
        var weight = 0.0
        for (cell in 0 until cellCount) {
            if (share[cell] > OCEAN_FLOOR_SHARE || distance[cell] * config.cellWidthKm <= FAR_FLOOR_KM) continue
            val area = kotlin.math.cos(Math.PI / 2 - (cell / config.width + 0.5) / config.height * Math.PI)
            moved += area * (scale.altitudeAtField(world.erosion.height.data[cell]) - scale.altitudeAtField(world.plates.height.data[cell]))
            weight += area
        }
        return if (weight > 0.0) moved / weight else 0.0
    }

    /**
     * Each cell's ground above [floatingDatumMeters], meters, none below it: where the shoreline
     * stands plays no part, as on Earth, whose sea stands at the datum its continents float at.
     */
    fun heightAboveFloatingDatum(world: WorldMap): DoubleArray {
        val datum = floatingDatumMeters(world)
        val shore = world.config.scale.altitudeAtField(world.sea.shorelineHeight).toDouble()
        val elevation = elevationMeters(world)
        return DoubleArray(elevation.size) { max(shore + elevation[it] - datum, 0.0) }
    }

    /**
     * Far from any crust, km: past seven flexural lengths of the erosion stage's elastic plate
     * (`Isostasy.Flexure.flexuralParameterMetres`, 67.5 km for the default plate, 30 km thick at
     * 70 GPa under no fill), where its bending under a load at the crust's edge, which falls as
     * `exp(-x / alpha)`, is under a thousandth of its value there.
     */
    const val FAR_FLOOR_KM = 500.0

    /** The crust map's share at and above which a cell is the continent's, as the plate stage reads it. */
    private const val CRUST_SHARE = 0.5f

    /** The crust map's share at and under which a cell is ocean floor with no continent in its mixture. */
    private const val OCEAN_FLOOR_SHARE = 0.05f

    /** The world's land elevation, meters: above the shoreline on land, below it at sea. */
    fun elevationMeters(world: WorldMap): DoubleArray {
        val scale = world.config.scale
        val relative = world.sea.relativeElevation.data
        val land = world.sea.isLand
        return DoubleArray(relative.size) {
            if (land[it]) scale.metresAboveShoreline(relative[it]).toDouble() else scale.metresBelowShoreline(relative[it]).toDouble()
        }
    }

    /** Every range on [world], each with its stratum. */
    fun ranges(world: WorldMap): List<Range> {
        val config = world.config
        val width = config.width
        val height = config.height
        val cellWidthKm = config.cellWidthKm
        val cellHeightKm = config.cellHeightKm
        val elevation = elevationMeters(world)
        val land = world.sea.isLand
        val found = ArrayList<Range>()
        for ((threshold, oldOnly) in listOf(YOUNG_THRESHOLD_METERS to false, OLD_THRESHOLD_METERS to true)) {
            for (axis in axes(width, height, cellWidthKm, cellHeightKm, elevation, land, threshold)) {
                val stratum = stratumOf(world, axis)
                if (oldOnly != (stratum == Stratum.OLD)) continue
                val swath = swath(width, height, cellWidthKm, cellHeightKm, elevation, land, axis)
                if (swath.size < MIN_STATIONS) continue
                found.add(figures(swath, cellWidthKm, stratum, axis))
            }
        }
        return found
    }

    /**
     * The length of every range axis found at [thresholdMeters] on [world], km, whatever its stratum:
     * what Earth's own reading counts, its ranges having no stratum. A station a cell, as the swath
     * reads them, so a length here is the instrument's `lengthKm` on Earth.
     */
    fun axisLengthsKm(world: WorldMap, thresholdMeters: Double): List<Double> {
        val config = world.config
        val elevation = elevationMeters(world)
        return axes(config.width, config.height, config.cellWidthKm, config.cellHeightKm, elevation, world.sea.isLand, thresholdMeters)
            .map { axis -> axis.size * config.cellWidthKm }
    }

    /** Of a world's advancing continental trench points, how many there are and how many have a young range within reach. */
    class Margins(val points: Int, val withRange: Int)

    /**
     * How far behind a trench a young range is looked for, km: the far edge of the Andes' thrust
     * belt at 20 S, 750 km behind the trench (Allmendinger, Jordan, Kay and Isacks 1997, as the
     * history lays its thrust belts).
     */
    const val MARGIN_REACH_KM = 750.0

    /**
     * The present trench points of [history] where a continent's plate overrides a slab and moves
     * toward its trench, poleward of [MAX_LATITUDE_DEGREES] left out as the axes are, and how many
     * of them have ground of [world] at or above [YOUNG_THRESHOLD_METERS], smoothed as [axes]
     * smooths it, within [MARGIN_REACH_KM] on the sphere.
     */
    fun advancingMargins(world: WorldMap, history: CrustHistory): Margins {
        val elevation = elevationMeters(world)
        val land = world.sea.isLand
        return advancingMargins(world, history, DoubleArray(elevation.size) { if (land[it]) max(elevation[it], 0.0) else 0.0 })
    }

    /**
     * [advancingMargins] with the ground read off [groundMeters], one entry per cell, the height a
     * range is held to: [heightAboveFloatingDatum] for Earth's rule, the land above the shoreline
     * for the reading until TH1-3c.
     */
    fun advancingMargins(world: WorldMap, history: CrustHistory, groundMeters: DoubleArray): Margins {
        val config = world.config
        val width = config.width
        val height = config.height
        val ground = groundMeters
        val smooth = blur(ground, width, height, max(1, pythonRound(SMOOTHING_KM / config.cellWidthKm)))
        val sphere = history.sphere
        val radiusKm = sphere.radiusKm
        var points = 0
        var withRange = 0
        for (point in 0 until sphere.cellCount) {
            if (history.boundaryClass[point] != BoundaryClass.ANDEAN_MARGIN.ordinal) continue
            val plate = history.plateOf[point]
            if (history.boundaryOverridingPlate[point] != plate || !history.continental[point]) continue
            // The direction toward the plate across, from the neighbors on it; and the upper plate's
            // own motion along it, as the history reads Heuret and Lallemand's Vup(n).
            val other = history.boundaryOtherPlate[point]
            var nx = 0.0; var ny = 0.0; var nz = 0.0
            for (index in sphere.neighborStart[point] until sphere.neighborStart[point + 1]) {
                val next = sphere.neighbors[index]
                if (history.plateOf[next] != other) continue
                nx += sphere.x[next] - sphere.x[point]; ny += sphere.y[next] - sphere.y[point]; nz += sphere.z[next] - sphere.z[point]
            }
            val px = sphere.x[point]; val py = sphere.y[point]; val pz = sphere.z[point]
            val rotation = history.plateRotations[plate]
            val advance = (rotation[1] * pz - rotation[2] * py) * nx + (rotation[2] * px - rotation[0] * pz) * ny + (rotation[0] * py - rotation[1] * px) * nz
            if (advance <= 0.0) continue
            val latitudeDegrees = Math.toDegrees(sphere.latitudeRadians(point))
            if (abs(latitudeDegrees) >= MAX_LATITUDE_DEGREES) continue
            points++
            if (rangeWithin(config, smooth, px, py, pz, latitudeDegrees, sphere.longitudeRadians(point), radiusKm)) withRange++
        }
        return Margins(points, withRange)
    }

    private fun rangeWithin(
        config: com.cartogenesis.worldgen.model.WorldGenConfig,
        smooth: DoubleArray,
        px: Double, py: Double, pz: Double,
        latitudeDegrees: Double,
        longitudeRadians: Double,
        radiusKm: Double
    ): Boolean {
        val width = config.width
        val height = config.height
        val row = ((90.0 - latitudeDegrees) / 180.0 * height).toInt().coerceIn(0, height - 1)
        val column = (longitudeRadians / (2 * Math.PI) * width).toInt().coerceIn(0, width - 1)
        val reachRows = (MARGIN_REACH_KM / config.cellHeightKm).toInt() + 1
        val shrink = kotlin.math.cos(Math.toRadians(latitudeDegrees)).coerceAtLeast(MIN_COLUMN_SHRINK)
        val reachColumns = min(width / 2, (MARGIN_REACH_KM / (config.cellWidthKm * shrink)).toInt() + 1)
        for (rowStep in -reachRows..reachRows) {
            val near = row + rowStep
            if (near < 0 || near >= height) continue
            val latitude = Math.toRadians(90.0 - (near + 0.5) * 180.0 / height)
            for (columnStep in -reachColumns..reachColumns) {
                val across = (column + columnStep + width) % width
                if (smooth[near * width + across] < YOUNG_THRESHOLD_METERS) continue
                val longitude = (across + 0.5) / width * 2 * Math.PI
                val cosine = kotlin.math.cos(latitude) * kotlin.math.cos(longitude) * px +
                    kotlin.math.cos(latitude) * kotlin.math.sin(longitude) * py + kotlin.math.sin(latitude) * pz
                if (kotlin.math.acos(cosine.coerceIn(-1.0, 1.0)) * radiusKm <= MARGIN_REACH_KM) return true
            }
        }
        return false
    }

    /** The narrowest a row's span of longitude is taken to shrink, so the search near a pole stays bounded. */
    private const val MIN_COLUMN_SHRINK = 0.05

    /** The stratum of a range along [axis]: its commonest kind of deformation and the median age of its crust. */
    fun stratumOf(world: WorldMap, axis: IntArray): Stratum {
        val kinds = IntArray(OrogenyKind.entries.size)
        for (cell in axis) kinds[world.plates.orogenyKind[cell]]++
        var kind = 0
        for (index in 1 until kinds.size) if (kinds[index] > kinds[kind]) kind = index
        val ages = axis.map { world.plates.crustAgeMyr.data[it].toDouble() }.sorted()
        val age = median(ages)
        val orogeny = OrogenyKind.entries[kind]
        if (age > OLD_AGE_MYR || orogeny == OrogenyKind.ASSEMBLY_SUTURE || orogeny == OrogenyKind.NONE) return Stratum.OLD
        return when (orogeny) {
            OrogenyKind.ISLAND_ARC, OrogenyKind.ACCRETED_TERRANE -> Stratum.TERRANE
            OrogenyKind.COLLISION -> Stratum.COLLISION
            OrogenyKind.ANDEAN -> Stratum.ANDEAN
            OrogenyKind.RIFT -> Stratum.RIFT
            OrogenyKind.BACK_ARC_EXTENSION -> Stratum.BACK_ARC
            else -> Stratum.OLD
        }
    }

    // ------------------------------------------------------------------------------------ axes

    fun axes(width: Int, height: Int, cellWidthKm: Double, cellHeightKm: Double, elevation: DoubleArray, land: BooleanArray, threshold: Double): List<IntArray> {
        val ground = DoubleArray(width * height) { if (land[it]) max(elevation[it], 0.0) else 0.0 }
        val radius = max(1, pythonRound(SMOOTHING_KM / cellWidthKm))
        val smooth = blur(ground, width, height, radius)
        val high = BooleanArray(width * height) { cell ->
            val latitude = 90.0 - (cell / width + 0.5) * 180.0 / height
            smooth[cell] >= threshold && abs(latitude) < MAX_LATITUDE_DEGREES
        }
        val skeleton = zhangSuen(high, width, height)
        val axes = ArrayList<IntArray>()
        for (component in components(skeleton, width, height)) {
            if (component.size * cellWidthKm < SHORTEST_RANGE_KM * 0.7) continue
            val (path, length) = longestPath(component, width, height, cellWidthKm, cellHeightKm)
            if (length >= SHORTEST_RANGE_KM) axes.add(path)
        }
        return axes
    }

    /** `ranges.blur`: a Gaussian of spread [radius] cells, reach three spreads, wrapping east-west and held at the poles. */
    fun blur(values: DoubleArray, width: Int, height: Int, radius: Int): DoubleArray {
        val reach = 3 * radius
        val kernel = DoubleArray(2 * reach + 1) { exp(-0.5 * ((it - reach).toDouble() / radius).let { t -> t * t }) }
        val total = kernel.sum()
        for (index in kernel.indices) kernel[index] /= total
        val across = DoubleArray(values.size)
        for (row in 0 until height) {
            for (column in 0 until width) {
                var sum = 0.0
                for (offset in -reach..reach) sum += kernel[offset + reach] * values[row * width + (column + offset).mod(width)]
                across[row * width + column] = sum
            }
        }
        val out = DoubleArray(values.size)
        for (row in 0 until height) {
            for (column in 0 until width) {
                var sum = 0.0
                for (offset in -reach..reach) sum += kernel[offset + reach] * across[(row + offset).coerceIn(0, height - 1) * width + column]
                out[row * width + column] = sum
            }
        }
        return out
    }

    /** Zhang and Suen's thinning, the map's edges outside it (`ranges.zhang_suen`, which pads with nothing and does not wrap). */
    fun zhangSuen(mask: BooleanArray, width: Int, height: Int): BooleanArray {
        val m = mask.copyOf()
        fun at(row: Int, column: Int): Int = if (row < 0 || row >= height || column < 0 || column >= width) 0 else if (m[row * width + column]) 1 else 0
        var changed = true
        val remove = ArrayList<Int>()
        while (changed) {
            changed = false
            for (sub in 0..1) {
                remove.clear()
                for (row in 0 until height) {
                    for (column in 0 until width) {
                        if (!m[row * width + column]) continue
                        val p2 = at(row - 1, column); val p3 = at(row - 1, column + 1); val p4 = at(row, column + 1)
                        val p5 = at(row + 1, column + 1); val p6 = at(row + 1, column); val p7 = at(row + 1, column - 1)
                        val p8 = at(row, column - 1); val p9 = at(row - 1, column - 1)
                        val ring = intArrayOf(p2, p3, p4, p5, p6, p7, p8, p9, p2)
                        val b = p2 + p3 + p4 + p5 + p6 + p7 + p8 + p9
                        var a = 0
                        for (k in 0 until 8) if (ring[k] == 0 && ring[k + 1] == 1) a++
                        val c = if (sub == 0) (p2 * p4 * p6 == 0) && (p4 * p6 * p8 == 0) else (p2 * p4 * p8 == 0) && (p2 * p6 * p8 == 0)
                        if (b in 2..6 && a == 1 && c) remove.add(row * width + column)
                    }
                }
                if (remove.isNotEmpty()) {
                    for (cell in remove) m[cell] = false
                    changed = true
                }
            }
        }
        return m
    }

    /** 8-connected pieces of [mask], wrapping east-west, each its cells in ascending order; the pieces in the order of their first cell. */
    fun components(mask: BooleanArray, width: Int, height: Int): List<IntArray> {
        val label = IntArray(mask.size) { -1 }
        val pieces = ArrayList<IntArray>()
        val queue = IntArray(mask.size)
        for (start in mask.indices) {
            if (!mask[start] || label[start] >= 0) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            label[start] = pieces.size
            while (head < tail) {
                val cell = queue[head++]
                val row = cell / width
                val column = cell % width
                for (rowStep in -1..1) {
                    val next = row + rowStep
                    if (next < 0 || next >= height) continue
                    for (columnStep in -1..1) {
                        if (rowStep == 0 && columnStep == 0) continue
                        val neighbor = next * width + (column + columnStep).mod(width)
                        if (mask[neighbor] && label[neighbor] < 0) {
                            label[neighbor] = pieces.size
                            queue[tail++] = neighbor
                        }
                    }
                }
            }
            pieces.add(queue.copyOfRange(0, tail).also { it.sort() })
        }
        return pieces
    }

    /** `ranges.longest_path`: a breadth-first walk from the first cell, again from the farthest it reached; the path to the farthest of that. */
    fun longestPath(cells: IntArray, width: Int, height: Int, cellWidthKm: Double, cellHeightKm: Double): Pair<IntArray, Double> {
        val index = HashMap<Int, Int>(cells.size * 2)
        cells.forEachIndexed { k, cell -> index[cell] = k }
        fun walk(source: Int): Pair<DoubleArray, IntArray> {
            val distance = DoubleArray(cells.size) { Double.POSITIVE_INFINITY }
            val previous = IntArray(cells.size) { -1 }
            distance[source] = 0.0
            val queue = ArrayDeque<Int>()
            queue.addLast(source)
            while (queue.isNotEmpty()) {
                val k = queue.removeFirst()
                val row = cells[k] / width
                val column = cells[k] % width
                for (rowStep in -1..1) {
                    for (columnStep in -1..1) {
                        if (rowStep == 0 && columnStep == 0) continue
                        val next = row + rowStep
                        if (next < 0 || next >= height) continue
                        val j = index[next * width + (column + columnStep).mod(width)] ?: continue
                        if (distance[j] == Double.POSITIVE_INFINITY) {
                            distance[j] = distance[k] + hypot(columnStep * cellWidthKm, rowStep * cellHeightKm)
                            previous[j] = k
                            queue.addLast(j)
                        }
                    }
                }
            }
            return distance to previous
        }
        fun farthest(distance: DoubleArray): Int {
            var best = 0
            for (k in distance.indices) if (distance[k].isFinite() && distance[k] > (if (distance[best].isFinite()) distance[best] else -1.0)) best = k
            return best
        }
        val (first, _) = walk(0)
        val a = farthest(first)
        val (second, previous) = walk(a)
        val b = farthest(second)
        val path = ArrayList<Int>()
        var k = b
        while (k >= 0) {
            path.add(cells[k])
            k = previous[k]
        }
        path.reverse()
        return path.toIntArray() to second[b]
    }

    // ----------------------------------------------------------------------------------- swath

    /** `strata.swath`: the lines across the axis, a station per axis cell, offsets every cell either way; NaN off the map. */
    fun swath(width: Int, height: Int, cellWidthKm: Double, cellHeightKm: Double, elevation: DoubleArray, land: BooleanArray, axis: IntArray): Array<DoubleArray> {
        val ground = DoubleArray(elevation.size) { if (land[it]) elevation[it] else 0.0 }
        val n = axis.size
        val ys = DoubleArray(n) { (axis[it] / width).toDouble() }
        val xs = DoubleArray(n) { (axis[it] % width).toDouble() }
        // numpy's unwrap of the columns as angles, back to columns.
        val unwrapped = DoubleArray(n)
        unwrapped[0] = xs[0]
        for (i in 1 until n) {
            var step = xs[i] - xs[i - 1]
            if (step > width / 2.0) step -= width
            if (step < -width / 2.0) step += width
            unwrapped[i] = unwrapped[i - 1] + step
        }
        val k = floor(HALF_SWATH_KM / cellWidthKm).toInt()
        val rows = ArrayList<DoubleArray>()
        for (i in 0 until n) {
            val a = max(0, i - 2)
            val b = min(n - 1, i + 2)
            val tx = (unwrapped[b] - unwrapped[a]) * cellWidthKm
            val ty = (ys[b] - ys[a]) * cellHeightKm
            val length = hypot(tx, ty)
            if (length == 0.0) continue
            val nx = -ty / length
            val ny = tx / length
            rows.add(DoubleArray(2 * k + 1) { slot ->
                val j = slot - k
                val px = pythonRound(unwrapped[i] + nx * j).mod(width)
                val py = pythonRound(ys[i] + ny * j * cellWidthKm / cellHeightKm)
                if (py in 0 until height) max(0.0, ground[py * width + px]) else Double.NaN
            })
        }
        return rows.toTypedArray()
    }

    // --------------------------------------------------------------------------------- figures

    fun figures(swath: Array<DoubleArray>, stepKm: Double, stratum: Stratum, axis: IntArray): Range {
        val crest = DoubleArray(swath.size) { row -> swath[row].filter { it.isFinite() }.maxOrNull() ?: Double.NaN }.filter { it.isFinite() }.toDoubleArray()
        val n = crest.size
        val lengthKm = n * stepKm
        val mean = crest.average()
        val std = sqrt(crest.sumOf { (it - mean) * (it - mean) } / n)
        val sorted = crest.sorted()
        val p10 = percentile(sorted, 10.0)
        val p90 = percentile(sorted, 90.0)
        // Passes: the crest's local minima deeper than a quarter under the highest crest within 150 km either side.
        val window = max(1, pythonRound(PASS_WINDOW_KM / stepKm))
        var passes = 0
        for (i in 1 until n - 1) {
            if (crest[i] <= crest[i - 1] && crest[i] <= crest[i + 1]) {
                var left = Double.NEGATIVE_INFINITY
                for (j in max(0, i - window) until i) left = max(left, crest[j])
                var right = Double.NEGATIVE_INFINITY
                for (j in i + 1 until min(n, i + window + 1)) right = max(right, crest[j])
                if (crest[i] < PASS_DEPTH_SHARE * min(left, right)) passes++
            }
        }
        // The strip's mean over its land, along strike.
        val stripMeans = swath.mapNotNull { row ->
            val positive = row.filter { it.isFinite() && it > 0.0 }
            if (positive.isEmpty()) null else positive.average()
        }
        val stripMean = stripMeans.average()
        val stripCv = sqrt(stripMeans.sumOf { (it - stripMean) * (it - stripMean) } / stripMeans.size) / stripMean
        val across = swath.map { rangesAcross(it) }
        // The high ground's runs above 70% of the crest's 90th percentile.
        val runs = ArrayList<Int>()
        var current = 0
        for (value in crest) {
            if (value >= HIGH_RUN_SHARE * p90) current++ else if (current > 0) { runs.add(current); current = 0 }
        }
        if (current > 0) runs.add(current)
        val highRunKm = if (runs.isEmpty()) 0.0 else runs.average() * stepKm
        // The width at half the crest, along strike.
        val widths = swath.map { row ->
            val top = row.filter { it.isFinite() }.maxOrNull() ?: Double.NaN
            row.count { (if (it.isFinite()) it else MISSING_METERS) >= 0.5 * top } * stepKm
        }
        val widthMean = widths.average()
        val widthCv = sqrt(widths.sumOf { (it - widthMean) * (it - widthMean) } / widths.size) / widthMean
        // Massifs: the strip's cells at 75% of the crest's 90th percentile, 8-connected in the strip.
        val massifThreshold = MASSIF_SHARE * p90
        val stations = swath.size
        val offsets = swath[0].size
        val high = BooleanArray(stations * offsets) { val value = swath[it / offsets][it % offsets]; (if (value.isFinite()) value else MISSING_METERS) >= massifThreshold }
        val massifs = stripComponents(high, stations, offsets)
        // The crest zone's dissection: within 80 km of each station's crest, the share under 60% of it.
        val zone = max(1, pythonRound(CREST_ZONE_KM / stepKm))
        var low = 0
        var total = 0
        for (row in swath) {
            val values = DoubleArray(row.size) { if (row[it].isFinite()) row[it] else 0.0 }
            var j = 0
            for (index in 1 until values.size) if (values[index] > values[j]) j = index
            val top = values[j]
            if (top <= 0.0) continue
            val from = max(0, j - zone)
            val to = min(values.size, j + zone + 1)
            for (index in from until to) if (values[index] < CREST_ZONE_LOW_SHARE * top) low++
            total += to - from - 1
        }
        return Range(
            stratum = stratum,
            lengthKm = lengthKm,
            meanM = mean,
            cv = std / mean,
            p90MinusP10M = p90 - p10,
            passesPer1000Km = passes / lengthKm * 1_000.0,
            crestZoneLowShare = low.toDouble() / max(1, total),
            widthCv = widthCv,
            widthMeanKm = widthMean,
            highRunMeanKm = highRunKm,
            massifsPer1000Km = massifs / (crest.size * stepKm) * 1_000.0,
            rangesAcrossMean = across.average(),
            swathMeanCv = stripCv,
            axis = axis
        )
    }

    /** `crest.ranges_across`: crests on a line of at least [PROMINENCE_METERS] over the higher of their two saddles, standing over 200 m. */
    fun rangesAcross(row: DoubleArray): Int {
        val v = DoubleArray(row.size) { if (row[it].isFinite()) row[it] else MISSING_METERS }
        val n = v.size
        var count = 0
        for (i in 0 until n) {
            if ((i > 0 && v[i - 1] > v[i]) || (i < n - 1 && v[i + 1] > v[i]) || v[i] < LOWEST_CREST_METERS) continue
            var lowLeft = v[i]
            var j = i - 1
            while (j >= 0 && v[j] <= v[i]) { lowLeft = min(lowLeft, v[j]); j-- }
            var lowRight = v[i]
            j = i + 1
            while (j < n && v[j] <= v[i]) { lowRight = min(lowRight, v[j]); j++ }
            if (v[i] - max(lowLeft, lowRight) >= PROMINENCE_METERS) count++
        }
        return count
    }

    /** 8-connected pieces of the strip's high cells, not wrapping. */
    private fun stripComponents(mask: BooleanArray, rows: Int, columns: Int): Int {
        val seen = BooleanArray(mask.size)
        var pieces = 0
        val stack = IntArray(mask.size)
        for (start in mask.indices) {
            if (!mask[start] || seen[start]) continue
            pieces++
            var top = 0
            stack[top++] = start
            seen[start] = true
            while (top > 0) {
                val cell = stack[--top]
                val row = cell / columns
                val column = cell % columns
                for (rowStep in -1..1) for (columnStep in -1..1) {
                    val r = row + rowStep
                    val c = column + columnStep
                    if (r < 0 || r >= rows || c < 0 || c >= columns) continue
                    val next = r * columns + c
                    if (mask[next] && !seen[next]) {
                        seen[next] = true
                        stack[top++] = next
                    }
                }
            }
        }
        return pieces
    }

    /** numpy's percentile, linear between the order statistics. */
    fun percentile(sorted: List<Double>, percent: Double): Double {
        if (sorted.isEmpty()) return Double.NaN
        val position = percent / 100.0 * (sorted.size - 1)
        val lower = floor(position).toInt()
        val upper = min(lower + 1, sorted.size - 1)
        return sorted[lower] + (sorted[upper] - sorted[lower]) * (position - lower)
    }

    private fun median(sorted: List<Double>): Double = percentile(sorted, 50.0)

    /** Python's `round`, halves to the even neighbor. */
    fun pythonRound(value: Double): Int = Math.rint(value).roundToInt()

    private const val MIN_STATIONS = 10
    private const val PASS_WINDOW_KM = 150.0
    private const val PASS_DEPTH_SHARE = 0.75
    private const val HIGH_RUN_SHARE = 0.7
    private const val MASSIF_SHARE = 0.75
    private const val CREST_ZONE_KM = 80.0
    private const val CREST_ZONE_LOW_SHARE = 0.6
    private const val PROMINENCE_METERS = 500.0
    private const val LOWEST_CREST_METERS = 200.0
    private const val MISSING_METERS = -1e4
}
