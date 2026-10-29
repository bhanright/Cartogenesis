package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.GroundFrame
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where the plate's bend is solved on the sphere: the pieces, how far each is read, and the weight
 * each row gives each piece.
 *
 * The plate is locally flat. Its flexural parameter is some 67 km on a radius of 6,371 km, so a
 * shell's membrane and curvature terms are a part in ten thousand of the plate's own, and what goes
 * wrong when the map's grid is handed to a flat plate is only the metric: a row's cells are as wide
 * on the ground as the equator's times the cosine of its latitude. So the sphere is cut into pieces,
 * each a flat grid whose lengths differ from the ground's by at most [FLEXURE_METRIC_ERROR_BOUND]
 * wherever the piece is read, each bent by the same transform plate, and the pieces are blended
 * where they overlap:
 *
 * - **Two polar caps,** each an azimuthal equidistant grid about its pole at the map's row height.
 *   It is exact along every meridian and stretched along every parallel by `c / sin c` at an angle
 *   `c` from the pole, so a cap is read out to the colatitude [capReachColatitude] where that
 *   stretch reaches the bound, 33.7 degrees.
 * - **Latitude bands below them** ([bands]), each the map's own rows with every column as wide as at
 *   one latitude, the band's metric latitude, so off by the ratio of that latitude's cosine to the
 *   row's. The band about the equator is solved at the equator's own width and reaches 19.4 degrees
 *   either side; each band poleward of it is solved at the latitude whose cosine is the geometric
 *   mean of its two edges', which puts the two edges' errors equal, and reaches as far as that
 *   allows, about `0.117 / tan(latitude)` radians: 14.4 degrees wide about 25.9, 7.5 about 41.8,
 *   4.8 about 54.2, and a last band cut where the cap is whole at 58.1, eight in all. Each but the
 *   equator's stands for its southern twin too.
 *
 * Every piece's reach is an angle, so it is the same share of any planet, and its pad and its
 * hand-over are flexural parameters on the ground. Each piece is handed the real load [padRows] past
 * where it is read, four flexural parameters, and that pad is input only: a piece is never read
 * where its own bound fails. The weights cross from one piece to the next over [blendAngle], three
 * flexural parameters, by a smoothstep: each band poleward of the equator's rises from nothing at its
 * own equatorward edge to whole at the edge of the band before it, and the cap rises over the last
 * band the same way, so a row is read from one piece, or from two across a hand-over.
 *
 * [cellsAcross] by [cellsDown] is the map's grid; lengths are meters.
 */
internal class PlateOnTheSphere(
    val cellsAcross: Int,
    val cellsDown: Int,
    val cellWidthMeters: Double,
    val cellHeightMeters: Double,
    flexuralParameterMetres: Double,
    /** The hand-over's width in flexural parameters; anything but the default is a control's. */
    blendFlexuralParameters: Double = FLEXURE_BLEND_FLEXURAL_PARAMETERS
) {
    /** The ground under the map, whose rows' cosines weigh each cell by its area. */
    val frame = GroundFrame(cellsAcross, cellsDown, cellWidthMeters / METERS_PER_KM, cellHeightMeters / METERS_PER_KM)

    val radiusMeters: Double = frame.radiusKm * METERS_PER_KM

    /** One row of latitude, in radians: the map spans the half turn from pole to pole. */
    val rowAngle: Double = PI / cellsDown

    /**
     * How far a piece is handed the real load past where it is read, in rows: four flexural
     * parameters ([FLEXURE_PAD_FLEXURAL_PARAMETERS]), rounded up.
     */
    val padRows: Int = ceil(FLEXURE_PAD_FLEXURAL_PARAMETERS * flexuralParameterMetres / cellHeightMeters).toInt()

    /** The angle on the ground over which one piece's weight hands over to the next. */
    val blendAngle: Double = blendFlexuralParameters * flexuralParameterMetres / radiusMeters

    /**
     * The colatitude out to which a cap is read, radians: where its stretch along a parallel,
     * `c / sin c`, reaches `1 +` [FLEXURE_METRIC_ERROR_BOUND].
     */
    val capReachColatitude: Double = colatitudeOfCapStretch(1.0 + FLEXURE_METRIC_ERROR_BOUND)

    /** The latitude where a cap's weight starts to rise from nothing, and where it is whole. */
    val capBlendFromLatitude: Double = PI / 2 - capReachColatitude
    val capBlendToLatitude: Double = capBlendFromLatitude + blendAngle

    /** How far out a cap is read, and how far it is handed load, in its own grid spacings, a row each. */
    val capReachSpacings: Double = capReachColatitude / rowAngle
    val capInputSpacings: Double = capReachSpacings + FLEXURE_PAD_FLEXURAL_PARAMETERS * flexuralParameterMetres / cellHeightMeters

    /**
     * A cap grid's side, a power of two for the transform: room for the load out to
     * [capInputSpacings] either side of the pole and two spacings more, so that the transform's
     * wrap puts the far edge's load at least the pad's four flexural parameters from anywhere the cap
     * is read ([capReachSpacings] + pad + pad to the wrapped load's nearest edge), and the read's
     * cubic, two nodes either side of a point, stays inside the grid.
     */
    val capSide: Int = nextPowerOfTwo(ceil(2.0 * capInputSpacings + 2.0 * CUBIC_REACH_SPACINGS).toInt())

    /** The cap's weight on each row: none at and below [capBlendFromLatitude], whole above [capBlendToLatitude]. */
    val capWeightOfRow: FloatArray = FloatArray(cellsDown) { row ->
        smoothstep((abs(latitudeOfRow(row)) - capBlendFromLatitude) / blendAngle).toFloat()
    }

    /**
     * For each map row, how far its centers stand from their own pole on the cap's grid, in
     * spacings: half a spacing for row 0 and the last row, one more for each row in. Exact, since
     * the cap's spacing is the map's row height.
     */
    val ringSpacingsOfRow: FloatArray = FloatArray(cellsDown) { row ->
        val fromNorth = row + HALF
        if (row < cellsDown / 2) fromNorth.toFloat() else (cellsDown - fromNorth).toFloat()
    }

    /** Each row's ground per cell, relative: the cosine of its center latitude, from the frame. */
    val areaWeightOfRow: FloatArray = FloatArray(cellsDown) { row -> frame.cosLatitude[row].toFloat() }

    /** Each column's center longitude's cosine and sine, which place its cells on a cap's grid. */
    val cosLongitudeOfColumn: DoubleArray = DoubleArray(cellsAcross) { column -> cos(longitudeOfColumn(column)) }
    val sinLongitudeOfColumn: DoubleArray = DoubleArray(cellsAcross) { column -> sin(longitudeOfColumn(column)) }

    /**
     * Each column's longitude's cosine and sine, two to a column, and each row's cap weight and
     * ring, two to a row, in single precision: the tables the card is handed.
     */
    val longitudeTable: FloatArray = FloatArray(2 * cellsAcross) { index ->
        (if (index % 2 == 0) cosLongitudeOfColumn[index / 2] else sinLongitudeOfColumn[index / 2]).toFloat()
    }
    val rowTable: FloatArray = FloatArray(2 * cellsDown) { index ->
        if (index % 2 == 0) capWeightOfRow[index / 2] else ringSpacingsOfRow[index / 2]
    }

    /** One latitude band: where it is read, how wide its columns are, and which rows it takes. */
    class Band(
        /** Its edges' latitudes, radians: the equator's from minus to plus its half-width, the rest northern. */
        val equatorwardLatitude: Double,
        val polewardLatitude: Double,
        /** Where its weight starts to rise and where it is whole; the equator's band has no rise. */
        val riseFromLatitude: Double,
        val riseToLatitude: Double,
        /** The cosine of its metric latitude, which sets every column's width in its transform. */
        val metricCosine: Double,
        /** Whether a southern twin rides with it, mirrored row for row; false for the equator's. */
        val twinned: Boolean
    ) {
        /** The (northern) rows it is read on, the rows it is handed, and its transform's height. */
        var firstOutputRow = -1
            internal set
        var lastOutputRow = -1
            internal set
        var firstInputRow = 0
            internal set
        var lastInputRow = -1
            internal set
        var transformRows = 0
            internal set

        /** Where its northern and southern rows start in the packed buffer [assemble] reads. */
        var northOffset = -1
            internal set
        var southOffset = -1
            internal set

        val outputRows: Int get() = if (firstOutputRow < 0) 0 else lastOutputRow - firstOutputRow + 1
    }

    /** The bands, the equator's first, then poleward. See [layBands]. */
    val bands: List<Band> = layBands()

    /**
     * Each row's weights for the bands, [slotsPerRow] to a row: where in the packed buffer the
     * row's values for one band start, -1 where the row has no more bands, and the band's weight
     * there, the cap's share already taken out. A row's slots and its cap weight sum to one.
     */
    val slotsPerRow: Int
    val slotOffsets: IntArray
    val slotWeights: FloatArray

    /** How many values the bands' rows take, packed band after band. */
    val bandValueCount: Int

    init {
        val bandWeights = Array(cellsDown) { row -> bandWeightsAt(abs(latitudeOfRow(row)), capWeightOfRow[row].toDouble()) }
        for ((index, band) in bands.withIndex()) {
            for (row in 0 until if (band.twinned) cellsDown / 2 else cellsDown) {
                if (bandWeights[row][index] <= 0.0) continue
                if (band.firstOutputRow < 0) band.firstOutputRow = row
                band.lastOutputRow = row
            }
            if (band.firstOutputRow < 0) continue
            band.firstInputRow = (band.firstOutputRow - padRows).coerceAtLeast(0)
            band.lastInputRow = (band.lastOutputRow + padRows).coerceAtMost(cellsDown - 1)
            band.transformRows = nextPowerOfTwo(band.lastInputRow - band.firstInputRow + 1)
        }
        var packed = 0
        for (band in bands) {
            if (band.outputRows == 0) continue
            band.northOffset = packed
            packed += band.outputRows * cellsAcross
            if (band.twinned) {
                band.southOffset = packed
                packed += band.outputRows * cellsAcross
            }
        }
        bandValueCount = packed
        slotsPerRow = bandWeights.maxOf { weights -> weights.count { it > 0.0 } }.coerceAtLeast(1)
        slotOffsets = IntArray(cellsDown * slotsPerRow) { -1 }
        slotWeights = FloatArray(cellsDown * slotsPerRow)
        for (row in 0 until cellsDown) {
            var slot = row * slotsPerRow
            for ((index, band) in bands.withIndex()) {
                val weight = bandWeights[row][index]
                if (weight <= 0.0) continue
                val southern = band.twinned && row >= cellsDown / 2
                val bandRow = if (southern) cellsDown - 1 - row else row
                check(bandRow in band.firstOutputRow..band.lastOutputRow) { "row $row is weighed on band $index outside the rows it is read on" }
                slotOffsets[slot] = (if (southern) band.southOffset else band.northOffset) + (bandRow - band.firstOutputRow) * cellsAcross
                slotWeights[slot] = weight.toFloat()
                slot++
            }
        }
    }

    fun latitudeOfRow(row: Int): Double = PI / 2 - (row + HALF) * rowAngle

    fun longitudeOfColumn(column: Int): Double = (column + HALF) * 2.0 * PI / cellsAcross

    /**
     * The bands from the bound: the equator's out to where `1 / cos` reaches it, and each one after
     * it starting a hand-over short of the last one's poleward edge and reaching as far as the bound
     * allows at the geometric mean of its edges' cosines, until a band reaches the latitude where the
     * cap is whole. The last is cut there.
     */
    private fun layBands(): List<Band> {
        val stretch = 1.0 + FLEXURE_METRIC_ERROR_BOUND
        val halfWidth = equatorialHalfWidth()
        val laid = ArrayList<Band>()
        laid += Band(-halfWidth, halfWidth, Double.NaN, Double.NaN, 1.0, twinned = false)
        var reached = halfWidth
        var previousStart = 0.0
        while (reached < capBlendToLatitude) {
            // A hand-over short of where the last band stops; where the last band is no wider than
            // a hand-over, across its poleward half instead, so that every band starts poleward of
            // the one before.
            val start = (reached - blendAngle).coerceAtLeast((previousStart + reached) / 2)
            val end = min(acos(cos(start) / (stretch * stretch)), capBlendToLatitude)
            laid += Band(start, end, start, reached, sqrt(cos(start) * cos(end)), twinned = true)
            previousStart = start
            reached = end
        }
        return laid
    }

    /**
     * The weight of each band at [latitude] (its absolute value), with the cap taking [capWeight]
     * first: each band poleward of the equator's laid over the ones before it as its weight rises.
     */
    private fun bandWeightsAt(latitude: Double, capWeight: Double): DoubleArray {
        val weights = DoubleArray(bands.size)
        weights[0] = 1.0
        for (index in 1 until bands.size) {
            val band = bands[index]
            val rise = smoothstep((latitude - band.riseFromLatitude) / (band.riseToLatitude - band.riseFromLatitude))
            for (under in 0 until index) weights[under] *= 1.0 - rise
            weights[index] = rise
        }
        for (index in weights.indices) weights[index] *= 1.0 - capWeight
        return weights
    }

    /**
     * The load the map carries, gathered onto one cap's grid: each node's value is the mean of the
     * map's load over the cells round it, each weighed by its ground and by a tent one spacing wide
     * either way from the node. Writes [capSide] squared values from [offset] of [out], row-major
     * by the grid's second coordinate; nodes past [capInputSpacings] read nothing.
     *
     * A mean rather than a point read, because near the pole a node spans hundreds of the map's
     * columns, and reading two of them would alias the load's detail into the plate's wavelengths.
     * Weighed by ground, so a sliver of a polar row counts for the sliver it is. The tent is the
     * bilinear read's own weight turned round, so a load that varies linearly comes through
     * exactly. The card does the same ([IsostasyAccelerator.gatherCaps]).
     */
    fun gatherCap(load: FloatArray, northern: Boolean, out: FloatArray, offset: Int) {
        val side = capSide
        val center = side / 2
        parallelChunks(0, side) { startDown, endDown ->
            for (down in startDown until endDown) {
                val nodeY = (down - center).toDouble()
                for (across in 0 until side) {
                    val nodeX = (across - center).toDouble()
                    out[offset + down * side + across] = gatheredAt(load, northern, nodeX, nodeY)
                }
            }
        }
    }

    private fun gatheredAt(load: FloatArray, northern: Boolean, nodeX: Double, nodeY: Double): Float {
        if (nodeX * nodeX + nodeY * nodeY > capInputSpacings * capInputSpacings) return 0f
        val nearX = (abs(nodeX) - 1.0).coerceAtLeast(0.0)
        val nearY = (abs(nodeY) - 1.0).coerceAtLeast(0.0)
        val nearest = sqrt(nearX * nearX + nearY * nearY)
        val farthest = sqrt((abs(nodeX) + 1.0) * (abs(nodeX) + 1.0) + (abs(nodeY) + 1.0) * (abs(nodeY) + 1.0))
        // Rings whose radius, a row's own plus a half, falls between the two, and one either side
        // so that no rounding drops a contributing row; the tent below refuses the rest.
        val firstRing = (ceil(nearest - HALF).toInt() - 1).coerceAtLeast(0)
        val lastRing = (floor(farthest - HALF).toInt() + 1).coerceAtMost(cellsDown / 2 - 1)
        var firstColumn = 0
        var columnCount = cellsAcross
        if (nearest > 0.0) {
            val bearing = atan2(nodeY, nodeX)
            var least = 0.0
            var most = 0.0
            for (corner in 0 until CORNERS) {
                val cornerX = nodeX + if (corner and 1 == 0) -1.0 else 1.0
                val cornerY = nodeY + if (corner and 2 == 0) -1.0 else 1.0
                var turn = atan2(cornerY, cornerX) - bearing
                if (turn > PI) turn -= 2.0 * PI
                if (turn < -PI) turn += 2.0 * PI
                if (turn < least) least = turn
                if (turn > most) most = turn
            }
            val columnsPerRadian = cellsAcross / (2.0 * PI)
            firstColumn = floor((bearing + least) * columnsPerRadian - HALF).toInt() - 1
            val lastColumn = ceil((bearing + most) * columnsPerRadian - HALF).toInt() + 1
            columnCount = (lastColumn - firstColumn + 1).coerceAtMost(cellsAcross)
        }
        var weighed = 0.0
        var weights = 0.0
        for (ring in firstRing..lastRing) {
            val row = if (northern) ring else cellsDown - 1 - ring
            val radius = ring + HALF
            val ground = areaWeightOfRow[row].toDouble()
            val rowStart = row * cellsAcross
            for (step in 0 until columnCount) {
                var column = (firstColumn + step) % cellsAcross
                if (column < 0) column += cellsAcross
                val apartX = abs(radius * cosLongitudeOfColumn[column] - nodeX)
                if (apartX >= 1.0) continue
                val apartY = abs(radius * sinLongitudeOfColumn[column] - nodeY)
                if (apartY >= 1.0) continue
                val weight = ground * (1.0 - apartX) * (1.0 - apartY)
                weighed += weight * load[rowStart + column]
                weights += weight
            }
        }
        return if (weights > 0.0) (weighed / weights).toFloat() else 0f
    }

    /**
     * A cap's bend read back at map cell ([column], [row]) by a Catmull-Rom cubic through the
     * sixteen nodes round the cell's center; [caps] holds the north's [capSide] squared values and
     * then the south's. Only rows the cap is read on ask, and the grid has two spacings to spare past
     * [capReachSpacings], so every node is inside it.
     *
     * A cubic rather than a bilinear read, because a bilinear read's slope steps where the cell's
     * place crosses a node's line: on a bend whose curvature turns over a flexural parameter, three
     * of the cap's spacings, that is a lattice of kinks of a few percent of the slope, the cap's
     * square grid printed on the ground round the pole. The cubic's slope is continuous, and it
     * passes through every node, so a node's bend is read as it is.
     */
    fun sampleCap(caps: FloatArray, column: Int, row: Int): Double {
        val side = capSide
        val offset = if (row < cellsDown / 2) 0 else side * side
        val radius = ringSpacingsOfRow[row].toDouble()
        val positionX = radius * cosLongitudeOfColumn[column] + side / 2
        val positionY = radius * sinLongitudeOfColumn[column] + side / 2
        val firstX = floor(positionX).toInt()
        val firstY = floor(positionY).toInt()
        val alongX = positionX - firstX
        val alongY = positionY - firstY
        var bend = 0.0
        for (down in -1..2) {
            val weightDown = catmullRom(alongY, down)
            val rowStart = offset + (firstY + down) * side + firstX
            var across = 0.0
            for (step in -1..2) across += catmullRom(alongX, step) * caps[rowStart + step]
            bend += weightDown * across
        }
        return bend
    }

    /**
     * The map's bend from its pieces: each row's bands by their weights ([slotOffsets],
     * [slotWeights]) from [bandValues], packed as [Band.northOffset] lays them, and the cap by its
     * weight from [caps], into [deflection], meters, one per cell. The card does the same
     * ([IsostasyAccelerator.assemble]).
     */
    fun assemble(bandValues: FloatArray, caps: FloatArray, deflection: FloatArray) {
        parallelChunks(0, cellsDown) { startRow, endRow ->
            for (row in startRow until endRow) {
                val capWeight = capWeightOfRow[row].toDouble()
                val firstSlot = row * slotsPerRow
                for (column in 0 until cellsAcross) {
                    var bend = 0.0
                    for (slot in firstSlot until firstSlot + slotsPerRow) {
                        val offset = slotOffsets[slot]
                        if (offset < 0) break
                        bend += slotWeights[slot] * bandValues[offset + column]
                    }
                    if (capWeight > 0.0) bend += capWeight * sampleCap(caps, column, row)
                    deflection[row * cellsAcross + column] = bend.toFloat()
                }
            }
        }
    }

    /** What the card's gather reads for [load], the map's load less its mean on the ground. */
    fun capGatherInputs(load: FloatArray): CapGatherInputs =
        CapGatherInputs(cellsAcross, cellsDown, capSide, capInputSpacings.toFloat(), load, areaWeightOfRow, longitudeTable)

    /** What the card's assembly reads for the bands' [bandValues] and the caps' bends [caps]. */
    fun assemblyInputs(bandValues: FloatArray, caps: FloatArray): FlexureAssemblyInputs =
        FlexureAssemblyInputs(
            cellsAcross, cellsDown, capSide, slotsPerRow, bandValues, slotOffsets, slotWeights, caps, rowTable, longitudeTable
        )

    companion object {
        /**
         * The colatitude, radians, at which an azimuthal equidistant grid's stretch along a
         * parallel, `c / sin c`, reaches [stretch]: by bisection, sixty halvings of the quarter
         * turn, which leaves it exact to the last bit of a double.
         */
        fun colatitudeOfCapStretch(stretch: Double): Double {
            var inside = MIN_COLATITUDE
            var outside = PI / 2
            repeat(BISECTIONS) {
                val middle = (inside + outside) / 2
                if (middle / sin(middle) < stretch) inside = middle else outside = middle
            }
            return inside
        }

        /**
         * The half-width of the band about the equator, radians, solved at the equator's own
         * cosine: where `1 / cos(latitude)` reaches `1 +` [FLEXURE_METRIC_ERROR_BOUND].
         */
        fun equatorialHalfWidth(): Double = acos(1.0 / (1.0 + FLEXURE_METRIC_ERROR_BOUND))

        /** `3x^2 - 2x^3` on [0, 1], nothing below and one above: a weight whose slope is continuous at both ends. */
        fun smoothstep(x: Double): Double {
            if (x <= 0.0) return 0.0
            if (x >= 1.0) return 1.0
            return x * x * (3.0 - 2.0 * x)
        }

        /**
         * The Catmull-Rom cubic's weight on the node [step] (-1 to 2) from the one below a point
         * [along] (0 to 1) of the way to the next: the cubic through the four nodes whose slope at
         * each inner node is the difference of its neighbors over two.
         */
        fun catmullRom(along: Double, step: Int): Double {
            val squared = along * along
            val cubed = squared * along
            return when (step) {
                -1 -> (-along + 2.0 * squared - cubed) / 2.0
                0 -> (2.0 - 5.0 * squared + 3.0 * cubed) / 2.0
                1 -> (along + 4.0 * squared - 3.0 * cubed) / 2.0
                else -> (-squared + cubed) / 2.0
            }
        }

        fun nextPowerOfTwo(atLeast: Int): Int {
            var side = 2
            while (side < atLeast) side = side shl 1
            return side
        }

        private const val HALF = 0.5
        private const val CORNERS = 4

        /** How many of a cap's spacings past a point the read-back's cubic reaches. */
        private const val CUBIC_REACH_SPACINGS = 2.0
        private const val BISECTIONS = 60

        /** Where the bisection starts: an angle whose stretch is one to the last bit of a double. */
        private const val MIN_COLATITUDE = 1e-6

        private const val METERS_PER_KM = 1_000.0
    }
}

/**
 * The most a piece's flat grid may misstate the ground's lengths wherever the piece is read: six
 * percent, the larger of the stretch and the shrink, `max(s, 1 / s) - 1` for a grid length `s` times
 * the ground's.
 *
 * A stretch `s` along one direction is a plate whose flexural parameter is `1 / s` of its own along
 * it, and a load of a given pressure that carries `s` times its force: a narrow load's center sinks
 * and its moat reaches `s` times as far wrong, a broad load's not at all, since Airy's answer is the
 * pressure's. Six percent is the target the design set, well inside the factor of two an elastic
 * thickness carries on Earth and inside the translated disc's ten percent (`FlexureOnTheSphereTest`),
 * which leaves room for the stamp's and the grid's own discretization. It puts a cap's reach at 33.7
 * degrees from its pole, where `c / sin c` is 1.06, and allows a band about 3.9 degrees wide at 60,
 * 6.7 at 45 and 11.9 at 30, and 19.4 either side of the equator at its own cosine: the band's
 * stretch at its edges is `cos(its latitude) / cos(the edge's)` or the inverse, about `delta tan
 * latitude` for a half-width `delta`.
 */
internal const val FLEXURE_METRIC_ERROR_BOUND = 0.06

/**
 * How far past where a piece is read it is handed the real load, in flexural parameters: four,
 * where a line load's bend has fallen to `exp(-4) |cos 4 + sin 4|`, under 1.2% of the bend under it,
 * and a uniform load cut off there leaves the ground at the cut's far side within 0.6% of Airy's
 * answer (Turcotte and Schubert, section 3.17).
 */
internal const val FLEXURE_PAD_FLEXURAL_PARAMETERS = 4.0

/**
 * How wide the hand-over from one piece to the next is, in flexural parameters: three, the least
 * that keeps the blend's own slope inside the bound.
 *
 * Two pieces each within the bound E differ by at most `2E` of the bend `w`, and a smoothstep across
 * a width `d` climbs at most `1.5 / d`, so the hand-over adds a slope of at most `3E w / d`; the bend's
 * own slope is `w / alpha` at the scale the plate bends over. The two are equal at `d = 3 alpha`, so
 * from three flexural parameters on, the blend tilts the ground by no more than the bound already
 * allows each piece.
 */
internal const val FLEXURE_BLEND_FLEXURAL_PARAMETERS = 3.0
