package com.cartogenesis.cartography

import com.cartogenesis.cartography.geometry.Contours
import com.cartogenesis.cartography.geometry.GridFrame
import com.cartogenesis.cartography.geometry.Layer
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The river corridors held to their law, shared by the per-merge guards (`SatelliteStyleTest`, 512
 * rows) and the deep tier's (`LowlandTextureTest`, 1,024 rows): each corridor's half-width written
 * out again from the law it is drawn by, the channel cells whose drawn share is their own law's
 * alone, and the straight reaches on which a corridor's drawn area is measured against the law's.
 */
internal object CorridorLaw {

    /** The Nile's anchor, restated: about 84 cubic km a year below Aswan, a valley floor 12 km wide. */
    private const val NILE_CUBIC_KM_PER_YEAR = 84.0
    private const val NILE_FLOOR_KM = 12.0

    /** The widest a floodplain and a riverbank or wadi corridor are drawn either side, in km, restated. */
    private const val WIDEST_FLOODPLAIN_HALF_KM = 50.0
    private const val WIDEST_CORRIDOR_HALF_KM = 12.0

    /** The wadi's anchor, restated: a floor 1.5 km wide at 10,000 square km, none under 500. */
    private const val WADI_FLOOR_KM = 1.5
    private const val WADI_CATCHMENT_SQUARE_KM = 10_000.0
    private const val WADI_SMALLEST_CATCHMENT_SQUARE_KM = 500f

    /** The drawn floor, two cells, restated. */
    const val FLOOR_CELLS = 2f

    /** The floodplain's law half-width per land cell, by the drawing's own drainage, 0 where the channel is not wet. */
    fun floodplainHalfWidthsKm(world: WorldMap, lowland: SatelliteGround.Lowland): FloatArray {
        val land = world.sea.isLand
        val discharge = SatelliteGround.drainageOf(world, GroundFrame.of(world.config)).dischargeCubicKmPerYear
        return FloatArray(land.size) { cell ->
            if (!land[cell] || discharge[cell] <= 0f || lowland.channelWetness[cell] <= 0f) 0f
            else min(0.5 * NILE_FLOOR_KM * sqrt(discharge[cell] / NILE_CUBIC_KM_PER_YEAR), WIDEST_FLOODPLAIN_HALF_KM).toFloat()
        }
    }

    /** The riverbank's law half-width per land cell, from the river stage's discharge on the equator's cell. */
    fun riverbankHalfWidthsKm(world: WorldMap): FloatArray {
        val land = world.sea.isLand
        val cellSquareMetres = world.config.cellWidthKm * world.config.cellHeightKm * 1e6
        return FloatArray(land.size) { cell ->
            val cubicKm = world.rivers.flowAccumulation.data[cell] / 1_000.0 * cellSquareMetres / 1e9
            if (!land[cell] || cubicKm <= 0.0) 0f
            else min(0.5 * NILE_FLOOR_KM * sqrt(cubicKm / NILE_CUBIC_KM_PER_YEAR), WIDEST_CORRIDOR_HALF_KM).toFloat()
        }
    }

    /** The wadi floor's half-width per land cell, by its catchment on the ground. */
    fun wadiHalfWidthsKm(world: WorldMap): FloatArray {
        val land = world.sea.isLand
        val catchment = SatelliteGround.drainageOf(world, GroundFrame.of(world.config)).catchmentSquareKm
        return FloatArray(land.size) { cell ->
            if (!land[cell] || catchment[cell] < WADI_SMALLEST_CATCHMENT_SQUARE_KM) 0f
            else min(0.5 * WADI_FLOOR_KM * sqrt(catchment[cell] / WADI_CATCHMENT_SQUARE_KM), WIDEST_CORRIDOR_HALF_KM).toFloat()
        }
    }

    /** A cell's size for the corridors on [row], in km: the side of a square of its ground. */
    fun cellKm(frame: GroundFrame, row: Int): Double = sqrt(frame.eastWestStepKm[row] * frame.cellHeightKm)

    /**
     * What a channel's own law draws on its own cell, the floor binding: its half-width over the
     * cell's size times its reach's length factor, at most the whole cell, times its strength.
     * Where the corridor is as wide as its floor or wider, its strength alone.
     */
    private fun drawnByTheLaw(halfKm: Float, cellKm: Double, reachFactor: Float, strength: Float): Double {
        val share = if (halfKm >= cellKm) 1.0 else min(halfKm / cellKm * reachFactor, 1.0)
        return share * strength
    }

    /** One field's channel cells held to their law: how many were asked, how many missed, the worst miss. */
    class Reading(val cells: Int, val misses: Int, val worstMiss: Double) {
        override fun toString() = "$cells channel cells, $misses off the law (worst %.2e)".format(worstMiss)
    }

    /**
     * Guard 1's cells and the law's answer on each: every land cell whose own corridor is under its
     * floor (its half-width under its cell's size, so the floor binds) and on which no other
     * channel within the kernel's reach could draw more than the cell's own law, whatever its
     * rise: a competitor's overlap with the cell, at most the whole cell, times its law's share and
     * its strength, at or under the cell's own. On those cells the drawn share is the cell's own
     * law alone: [halfWidthKm] over the cell's size, times its reach's length factor, times its
     * [strength] (1 where null). Returns, per land cell, the law's share where the cell is asked
     * and NaN elsewhere.
     */
    fun lawOnLoneChannels(world: WorldMap, halfWidthKm: FloatArray, strength: FloatArray?): DoubleArray {
        val frame = GroundFrame.of(world.config)
        val land = world.sea.isLand
        val across = world.width
        val down = world.height
        val factor = SatelliteGround.reachLengthFactorOfChannels(world.rivers.flowTarget, halfWidthKm, frame, FLOOR_CELLS)
        val widest = max(halfWidthKm.max().toDouble(), (0 until down).maxOf { cellKm(frame, it) })
        val largestCellKm = (0 until down).maxOf { cellKm(frame, it) }
        val reachRows = ceil((widest + largestCellKm) / frame.cellHeightKm).toInt()
        val law = DoubleArray(land.size) { Double.NaN }
        fun strengthOf(cell: Int) = strength?.get(cell) ?: 1f
        for (cell in land.indices) {
            val half = halfWidthKm[cell]
            if (!land[cell] || half <= 0f || strengthOf(cell) <= 0f) continue
            val row = cell / across
            val column = cell % across
            val size = cellKm(frame, row)
            if (half >= size) continue
            val own = drawnByTheLaw(half, size, factor[cell], strengthOf(cell))
            var alone = true
            search@ for (rowOffset in -reachRows..reachRows) {
                val channelRow = row + rowOffset
                if (channelRow < 0 || channelRow >= down) continue
                val reachColumns = min(ceil((widest + largestCellKm) / frame.eastWestStepKm[channelRow]).toInt(), frame.halfTurnColumns)
                for (columnOffset in -reachColumns..reachColumns) {
                    if (rowOffset == 0 && columnOffset == 0) continue
                    val channelColumn = ((column + columnOffset) % across + across) % across
                    val channel = channelRow * across + channelColumn
                    val otherHalf = halfWidthKm[channel]
                    if (otherHalf <= 0f || strengthOf(channel) <= 0f) continue
                    val drawnHalf = max(otherHalf.toDouble(), size)
                    val distance = frame.arcKm(frame.haversineBetween(column, row, channelColumn, channelRow))
                    val overlapKm = min(distance + size / 2, drawnHalf) - max(distance - size / 2, -drawnHalf)
                    if (overlapKm <= 0.0) continue
                    val competitor = min(overlapKm / size, 1.0) * drawnByTheLaw(otherHalf, size, factor[channel], strengthOf(channel))
                    if (competitor > own) { alone = false; break@search }
                }
            }
            if (alone) law[cell] = own
        }
        return law
    }

    /** [drawn] against [law] on the cells [law] asks, within [tolerance]. */
    fun against(law: DoubleArray, drawn: FloatArray, tolerance: Double): Reading {
        var cells = 0
        var misses = 0
        var worst = 0.0
        for (cell in law.indices) {
            if (law[cell].isNaN()) continue
            cells++
            val miss = abs(drawn[cell] - law[cell])
            worst = max(worst, miss)
            if (miss > tolerance) misses++
        }
        return Reading(cells, misses, worst)
    }

    /** The CRC-32 of the land cells' zero mask of [share], one byte a land cell in cell order, and how many are zero. */
    fun zeroMask(world: WorldMap, share: FloatArray): Pair<Long, Int> {
        val land = world.sea.isLand
        val crc = java.util.zip.CRC32()
        var zeros = 0
        for (cell in land.indices) {
            if (!land[cell]) continue
            val zero = if (share[cell] == 0f) 1 else 0
            crc.update(zero)
            zeros += zero
        }
        return crc.value to zeros
    }

    /** Where the raw floodplain's layers are traced for the census: a twentieth of the cell, and a fifth. */
    val FLOODPLAIN_LEVELS = floatArrayOf(0.05f, 0.2f)

    /** The raw floodplain's layers as [terms] draws it, at each of [FLOODPLAIN_LEVELS]. */
    fun floodplainLayers(world: WorldMap, terms: SatelliteGround.Terms, name: String): List<Layer> {
        val frame = GridFrame.of(world.config)
        val land = world.sea.isLand
        val floodplain = SatelliteGround.lowlandOf(
            world, terms.woodlandShareOfFloodplain, terms.aridWoodlandShareOfFloodplain, terms
        ).floodplain
        return FLOODPLAIN_LEVELS.map { level ->
            Layer("$name at $level", Contours.ofField(floodplain, level, frame, land), smoothField = true)
        }
    }

    /**
     * The census's control on [floodplainLayers]: the raw floodplain as drawn, taken off every
     * other band of rows [pitchRows] apart, so the layer's level lines run along the rows wherever
     * a band's edge crosses a floodplain, at each of [FLOODPLAIN_LEVELS].
     */
    fun floodplainLayersRuledAlongTheRows(world: WorldMap, pitchRows: Double, name: String): List<Layer> {
        val frame = GridFrame.of(world.config)
        val land = world.sea.isLand
        val across = world.width
        val floodplain = SatelliteGround.lowlandOf(world).floodplain
        val ruled = FloatArray(land.size) { cell ->
            if (kotlin.math.sin(2.0 * Math.PI * (cell / across) / pitchRows) >= 0.0) floodplain[cell] else 0f
        }
        return FLOODPLAIN_LEVELS.map { level ->
            Layer("$name at $level", Contours.ofField(ruled, level, frame, land), smoothField = true)
        }
    }

    /** One straight reach's drawn area over the law's. */
    class Reach(val latitudeDegrees: Int, val bearing: String, val halfOfCell: Double, val drawnOverLaw: Double)

    /** The latitudes the straight reaches are laid at, in degrees north. */
    val REACH_LATITUDES = listOf(0, 30, 45, 60, 70, 80, 85)

    /** A straight reach's half-width as a share of its cell's size: well under the floor, so the floor binds and nothing reaches the whole cell. */
    const val REACH_HALF_OF_CELL = 0.25

    /** How many channel cells a straight reach runs, and how many of its steps the area is measured over, in the middle. */
    private const val REACH_STEPS = 61
    private const val MEASURED_STEPS = 21

    /**
     * Straight reaches of every bearing the routing takes, at each of [REACH_LATITUDES], drawn by
     * [SatelliteGround.corridorsOn] as [strengthLaw] draws them on the application's grid (1,024
     * rows of [config]'s planet), flat ground and every cell near the reach land: the area the
     * corridor lays over the middle [MEASURED_STEPS] steps (each cell's share times its ground)
     * over the law's, the corridor's width times the reach's length there.
     */
    fun straightReaches(
        config: WorldGenConfig,
        strengthLaw: SatelliteGround.CorridorStrength,
        latitudes: List<Int> = REACH_LATITUDES,
        halfOfCell: Double = REACH_HALF_OF_CELL
    ): List<Reach> {
        val grid = config.atResolution(2_048, 1_024)
        val frame = GroundFrame.of(grid)
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val bearings = listOf("along a row" to (1 to 0), "along a column" to (0 to 1), "down a diagonal" to (1 to 1), "up a diagonal" to (1 to -1))
        val readings = ArrayList<Reach>()
        for (latitude in latitudes) {
            val middleRow = ((90.0 - latitude) / 180.0 * down - 0.5).toInt().coerceIn(0, down - 1)
            for ((name, step) in bearings) {
                val (columnStep, rowStep) = step
                val middleColumn = across / 4
                val halfKm = (halfOfCell * cellKm(frame, middleRow)).toFloat()
                val land = BooleanArray(frame.cellCount)
                val halfWidthKm = FloatArray(frame.cellCount)
                val flowTarget = IntArray(frame.cellCount) { -1 }
                // Placed as the routing steps, over a pole if the reach runs that far.
                val channels = (-(REACH_STEPS / 2)..(REACH_STEPS / 2)).map { k ->
                    frame.cellAt(middleColumn, middleRow, k * columnStep, k * rowStep)
                }
                for ((index, channel) in channels.withIndex()) {
                    halfWidthKm[channel] = halfKm
                    if (index + 1 < channels.size) flowTarget[channel] = channels[index + 1]
                }
                // The band of land about the reach: every cell within a dozen cells of a channel.
                val band = 12
                for (channel in channels) {
                    val row = channel / across
                    val column = channel % across
                    for (r in max(0, row - band)..min(down - 1, row + band)) for (c in column - band..column + band) {
                        land[r * across + ((c % across) + across) % across] = true
                    }
                }
                val share = SatelliteGround.corridorsOn(
                    land, flowTarget, halfWidthKm, FloatField(across, down), frame, null, strengthLaw, FLOOR_CELLS
                )
                // The cells of the measured steps: the columns between them for a reach along a
                // row, the rows between them for every other, each of whose steps moves a row.
                val measured = MEASURED_STEPS / 2
                var drawnSquareKm = 0.0
                var lawSquareKm = 0.0
                for (cell in land.indices) {
                    if (!land[cell] || share[cell] == 0f) continue
                    val row = cell / across
                    val column = cell % across
                    val inside = if (rowStep == 0) abs(column - middleColumn) <= measured else abs(row - middleRow) <= measured
                    if (inside) drawnSquareKm += share[cell] * frame.eastWestStepKm[row] * frame.cellHeightKm
                }
                for (k in -measured..measured) {
                    val channel = channels[REACH_STEPS / 2 + k]
                    val next = channels[REACH_STEPS / 2 + k + 1]
                    val previous = channels[REACH_STEPS / 2 + k - 1]
                    // Each measured step's length, between the halfway points to its neighbors.
                    val stepKm = (frame.distanceKm(previous, channel) + frame.distanceKm(channel, next)) / 2
                    lawSquareKm += 2.0 * halfKm * stepKm
                }
                readings.add(Reach(latitude, name, halfOfCell, drawnSquareKm / lawSquareKm))
            }
        }
        return readings
    }

    /** How many rows the reach through the pole runs either side of it, and how many it is measured over. */
    private const val POLAR_REACH_ROWS = 30
    private const val POLAR_MEASURED_ROWS = 10

    /** How far from the reach through the pole the land is laid, in km: past any floor's overlap on its rows. */
    private const val POLAR_LAND_KM = 30.0

    /**
     * A reach along a meridian over the north pole, [POLAR_REACH_ROWS] rows down either side, its
     * crossing the routing's step from the first row to the same row half a turn round, drawn by
     * [SatelliteGround.corridorsOn] as [strengthLaw] draws it on the application's grid: the area
     * it lays on the [POLAR_MEASURED_ROWS] rows nearest the pole over the law's there. Its
     * half-width is [halfOfCell] of the first row's cell, so the floor binds on every row.
     */
    fun throughThePole(config: WorldGenConfig, strengthLaw: SatelliteGround.CorridorStrength, halfOfCell: Double = REACH_HALF_OF_CELL): Double {
        val frame = GroundFrame.of(config.atResolution(2_048, 1_024))
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val column = across / 4
        val channels = (0..2 * POLAR_REACH_ROWS + 1).map { k -> frame.cellAt(column, POLAR_REACH_ROWS, 0, -k) }
        val halfKm = (halfOfCell * cellKm(frame, 0)).toFloat()
        val halfWidthKm = FloatArray(frame.cellCount)
        val flowTarget = IntArray(frame.cellCount) { -1 }
        for ((index, channel) in channels.withIndex()) {
            halfWidthKm[channel] = halfKm
            if (index + 1 < channels.size) flowTarget[channel] = channels[index + 1]
        }
        val land = BooleanArray(frame.cellCount)
        for (row in 0..POLAR_REACH_ROWS + 12) for (c in 0 until across) {
            val cell = row * across + c
            land[cell] = channels.any { frame.distanceKm(cell, it) <= POLAR_LAND_KM }
        }
        val share = SatelliteGround.corridorsOn(land, flowTarget, halfWidthKm, FloatField(across, down), frame, null, strengthLaw, FLOOR_CELLS)
        var drawnSquareKm = 0.0
        for (cell in land.indices) {
            val row = cell / across
            if (land[cell] && row < POLAR_MEASURED_ROWS) drawnSquareKm += share[cell] * frame.eastWestStepKm[row] * frame.cellHeightKm
        }
        var lawSquareKm = 0.0
        for (index in 1 until channels.size - 1) {
            if (frame.rowOf(channels[index]) >= POLAR_MEASURED_ROWS) continue
            val stepKm = (frame.distanceKm(channels[index - 1], channels[index]) + frame.distanceKm(channels[index], channels[index + 1])) / 2
            lawSquareKm += 2.0 * halfKm * stepKm
        }
        return drawnSquareKm / lawSquareKm
    }
}
