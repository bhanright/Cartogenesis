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
 *   stretch reaches the bound, about 33.7 degrees. The cap's radius is an angle, so it is the same
 *   share of any planet.
 * - **Below them, the rest of the sphere,** which is the map's own grid.
 *
 * Each piece is handed the real load [padRows] past where it is read, four flexural parameters, and
 * that pad is input only: a piece is never read where its own bound fails. The weights cross from one
 * piece to the next over [blendAngle], three flexural parameters on the ground, by a smoothstep
 * ([capWeightOfRow]).
 *
 * [cellsAcross] by [cellsDown] is the map's grid; lengths are meters.
 */
internal class PlateOnTheSphere(
    val cellsAcross: Int,
    val cellsDown: Int,
    val cellWidthMetres: Double,
    val cellHeightMetres: Double,
    flexuralParameterMetres: Double
) {
    /** The ground under the map, whose rows' cosines weigh each cell by its area. */
    val frame = GroundFrame(cellsAcross, cellsDown, cellWidthMetres / METRES_PER_KM, cellHeightMetres / METRES_PER_KM)

    val radiusMetres: Double = frame.radiusKm * METRES_PER_KM

    /** One row of latitude, in radians: the map spans the half turn from pole to pole. */
    val rowAngle: Double = PI / cellsDown

    /**
     * How far a piece is handed the real load past where it is read, in rows: four flexural
     * parameters ([FLEXURE_PAD_FLEXURAL_PARAMETERS]), rounded up.
     */
    val padRows: Int = ceil(FLEXURE_PAD_FLEXURAL_PARAMETERS * flexuralParameterMetres / cellHeightMetres).toInt()

    /** The angle on the ground over which one piece's weight hands over to the next. */
    val blendAngle: Double = FLEXURE_BLEND_FLEXURAL_PARAMETERS * flexuralParameterMetres / radiusMetres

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
    val capInputSpacings: Double = capReachSpacings + FLEXURE_PAD_FLEXURAL_PARAMETERS * flexuralParameterMetres / cellHeightMetres

    /**
     * A cap grid's side, a power of two for the transform: room for the load out to
     * [capInputSpacings] either side of the pole and one spacing more, so that the transform's wrap
     * puts the far edge's load at least the pad's four flexural parameters from anywhere the cap is
     * read ([capReachSpacings] + pad + pad to the wrapped load's nearest edge).
     */
    val capSide: Int = nextPowerOfTwo(ceil(2.0 * capInputSpacings + 2.0).toInt())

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

    fun latitudeOfRow(row: Int): Double = PI / 2 - (row + HALF) * rowAngle

    fun longitudeOfColumn(column: Int): Double = (column + HALF) * 2.0 * PI / cellsAcross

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
     * exactly.
     */
    fun gatherCap(load: FloatArray, northern: Boolean, out: FloatArray, offset: Int) {
        val side = capSide
        val centre = side / 2
        parallelChunks(0, side) { startDown, endDown ->
            for (down in startDown until endDown) {
                val nodeY = (down - centre).toDouble()
                for (across in 0 until side) {
                    val nodeX = (across - centre).toDouble()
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
     * A cap's bend read back at map cell ([column], [row]), bilinear between the four nodes round
     * the cell's center; [cap] is [capSide] squared values from [offset]. Only rows the cap is read
     * on ask, so the four nodes are inside the grid.
     */
    fun sampleCap(cap: FloatArray, offset: Int, column: Int, row: Int): Float {
        val side = capSide
        val radius = ringSpacingsOfRow[row].toDouble()
        val positionX = radius * cosLongitudeOfColumn[column] + side / 2
        val positionY = radius * sinLongitudeOfColumn[column] + side / 2
        val firstX = floor(positionX).toInt()
        val firstY = floor(positionY).toInt()
        val alongX = positionX - firstX
        val alongY = positionY - firstY
        val at = offset + firstY * side + firstX
        val near = (1.0 - alongX) * cap[at] + alongX * cap[at + 1]
        val far = (1.0 - alongX) * cap[at + side] + alongX * cap[at + side + 1]
        return ((1.0 - alongY) * near + alongY * far).toFloat()
    }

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

        fun nextPowerOfTwo(atLeast: Int): Int {
            var side = 2
            while (side < atLeast) side = side shl 1
            return side
        }

        private const val HALF = 0.5
        private const val CORNERS = 4
        private const val BISECTIONS = 60

        /** Where the bisection starts: an angle whose stretch is one to the last bit of a double. */
        private const val MIN_COLATITUDE = 1e-6

        private const val METRES_PER_KM = 1_000.0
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
 * degrees from its pole, and bands 3.9 degrees wide at 60, 6.7 at 45, 11.9 at 30 and 19.4 either side
 * of the equator at its own cosine.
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
