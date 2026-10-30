package com.cartogenesis.worldgen.math

import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The ground under the equirectangular grid: what one step of the grid is on the sphere, row by
 * row, and where a step past a pole lands.
 *
 * Each row is a parallel and each column a meridian. A row is one band of latitude, so a step north
 * or south is [cellHeightKm] everywhere; a step east or west is a column's share of that parallel,
 * the equator's [cellWidthKm] times the cosine of the row's latitude ([eastWestStepKm]), so a row
 * at 75 degrees is a quarter as long on the ground as the equator though both are as many cells. A
 * length counted in cells as if every row were the equator's is a defect near the poles, not a
 * convention: a disc stamped in cells there is a wedge on the ground, `1 / cos(latitude)` too wide.
 *
 * Every latitude is a row's *center*: row 0's is 90 degrees less half a row, so no row's cosine is
 * zero and no step east is empty, and the rows stand symmetric about the equator. The grid wraps
 * east to west, and past a pole it continues as the sphere does: the point beyond the pole on one
 * meridian is the point short of it on the meridian half a turn round, so a step `k` rows north of
 * row `r < k` lands on row `k - r - 1` at the column `cellsAcross / 2` away ([cellAt]).
 *
 * Distance is the great circle's, through the haversine of [haversineBetween]: `sin^2(dPhi / 2) +
 * cos(phi1) cos(phi2) sin^2(dLambda / 2)`, which keeps its precision at one cell's angle where the
 * chord or `acos` of a dot product lose two digits in a float (one row is three thousandths of a
 * radian at 1,024 rows). The key grows with the angle, so a search compares keys and turns only
 * its winner into kilometers ([arcKm]).
 *
 * The tables are built here and nowhere else, by the same arithmetic for every reader, so the
 * generator's distance tools, its steps and the geometry guard's frame read the same bits for the
 * same row. Nothing is cached per cell: three tables of a row's or a column offset's length carry
 * all of it. The radius and the latitudes both come from the grid and the world's width, so the
 * frame holds for a planet of any size.
 *
 * [cellsAcross] must be even, as a world's always is (its sides are powers of two), so that half a
 * turn is a whole number of columns.
 */
class GroundFrame(
    val cellsAcross: Int,
    val cellsDown: Int,
    /** How wide a cell is at the equator, in kilometers: the world's width over [cellsAcross]. */
    val cellWidthKm: Double,
    /** How tall every cell is, in kilometers: the north-south step, the same on every row. */
    val cellHeightKm: Double
) {
    init {
        require(cellsAcross > 0 && cellsDown > 0) { "a frame needs cells (got $cellsAcross x $cellsDown)" }
        require(cellsAcross % 2 == 0) { "half a turn must be whole columns (got $cellsAcross across)" }
    }

    val cellCount: Int = cellsAcross * cellsDown

    /** The planet's radius, in kilometers: the equator, [cellsAcross] cells of [cellWidthKm], over two pi. */
    val radiusKm: Double = cellsAcross * cellWidthKm / (2.0 * PI)

    /** Half a turn of longitude, in columns: where a step past a pole comes back. */
    val halfTurnColumns: Int = cellsAcross / 2

    /** The sine of each row's center latitude: positive in the north, row 0 nearest the north pole. */
    val sinLatitude: DoubleArray = DoubleArray(cellsDown) { row -> sinLatitudeOfRow(row, cellsDown) }

    /** The cosine of each row's center latitude: never zero, since no row's center is a pole. */
    val cosLatitude: DoubleArray = DoubleArray(cellsDown) { row -> cosLatitudeOfRow(row, cellsDown) }

    /** How far one step east or west runs on the ground on each row, in kilometers. */
    val eastWestStepKm: DoubleArray = DoubleArray(cellsDown) { row -> cellWidthKm * cosLatitude[row] }

    /**
     * `sin^2(dLambda / 2)` for a gap of each whole number of columns, 0 to [halfTurnColumns]: the
     * longitude term of the haversine, a column being `2 pi / cellsAcross` of longitude.
     */
    val sinSquaredHalfColumnGap: DoubleArray = DoubleArray(halfTurnColumns + 1) { columns ->
        val half = sin(PI * columns / cellsAcross)
        half * half
    }

    /**
     * `sin^2(dPhi / 2)` for a gap of each whole number of rows, 0 to [cellsDown] - 1: the
     * latitude term of the haversine, a row being `pi / cellsDown` of latitude. A table by the gap
     * rather than `(1 - cos dPhi) / 2` from each row's sine and cosine, which would lose its
     * digits to cancellation at one row's angle.
     */
    val sinSquaredHalfRowGap: DoubleArray = DoubleArray(cellsDown) { rows ->
        val half = sin(PI * rows / (2.0 * cellsDown))
        half * half
    }

    /**
     * The three tables above in float, one after another, as a graphics card is handed them and as
     * every processor reference a card is held to reads them: [cosLatitude] by row from 0,
     * [sinSquaredHalfRowGap] by gap from [cellsDown], and [sinSquaredHalfColumnGap] by gap from
     * `2 * cellsDown`. Each value is the double table's rounded once, so a card that uploads this
     * array and the processor that reads it start from the same bits; laid out in one array
     * because a compute pass is promised only eight storage bindings.
     */
    val floatTables: FloatArray by lazy {
        val tables = FloatArray(2 * cellsDown + halfTurnColumns + 1)
        for (row in 0 until cellsDown) {
            tables[row] = cosLatitude[row].toFloat()
            tables[cellsDown + row] = sinSquaredHalfRowGap[row].toFloat()
        }
        for (gap in 0..halfTurnColumns) tables[2 * cellsDown + gap] = sinSquaredHalfColumnGap[gap].toFloat()
        tables
    }

    /** The planet's diameter in kilometers, rounded once to a float: what [floatChordKm] scales by. */
    val floatDiameterKm: Float = (2.0 * radiusKm).toFloat()

    /**
     * The straight chord through the planet between the centers of two cells, in kilometers, in
     * float from [floatTables]: `diameter * sqrt(h)` with `h` the haversine, summed as `row term +
     * cos(phi1) * cos(phi2) * column term` in that order, the order a card's kernel computes it in.
     * The chord is short of the arc by `theta^2 / 24` of it, four parts in ten million at one cell
     * of 1,024 rows, which is why a step's length can be read without an arc sine.
     */
    fun floatChordKm(columnA: Int, rowA: Int, columnB: Int, rowB: Int): Float {
        val tables = floatTables
        var rows = rowA - rowB
        if (rows < 0) rows = -rows
        val haversine = tables[cellsDown + rows] +
            tables[rowA] * tables[rowB] * tables[2 * cellsDown + columnGap(columnA, columnB)]
        return floatDiameterKm * kotlin.math.sqrt(haversine)
    }

    /**
     * The bearing the great circle from the center of [fromCell] toward the center of [toCell]
     * sets out on, in degrees clockwise from north, -180 to 180: the directed bearing a step or a
     * line of sight has on the ground where it starts. No row's center is a pole, so it is defined
     * for every pair of distinct cells, and a step across a pole is read as the sphere reads it:
     * from row 0 to the cell half a turn round on row 0 it sets out due north.
     */
    fun initialBearingDegrees(fromCell: Int, toCell: Int): Double {
        val rowFrom = rowOf(fromCell)
        val rowTo = rowOf(toCell)
        var columns = columnOf(toCell) - columnOf(fromCell)
        if (columns > halfTurnColumns) columns -= cellsAcross
        if (columns < -halfTurnColumns) columns += cellsAcross
        val eastward = 2.0 * PI * columns / cellsAcross
        val east = sin(eastward) * cosLatitude[rowTo]
        val north = cosLatitude[rowFrom] * sinLatitude[rowTo] - sinLatitude[rowFrom] * cosLatitude[rowTo] * cos(eastward)
        return kotlin.math.atan2(east, north) * 180.0 / PI
    }

    /** The column a cell lies in, and its row. */
    fun columnOf(cell: Int): Int = cell % cellsAcross
    fun rowOf(cell: Int): Int = cell / cellsAcross

    /** The shorter way round between two columns, in columns: 0 to [halfTurnColumns]. */
    fun columnGap(columnA: Int, columnB: Int): Int {
        var gap = columnA - columnB
        if (gap < 0) gap = -gap
        gap %= cellsAcross
        return if (gap > cellsAcross - gap) cellsAcross - gap else gap
    }

    /**
     * The haversine of the great-circle angle between the centers of two cells: `sin^2` of half
     * the angle, 0 for one cell and 1 for antipodes. It grows with the angle, so comparing these is
     * comparing distances.
     */
    fun haversineBetween(columnA: Int, rowA: Int, columnB: Int, rowB: Int): Double {
        var rows = rowA - rowB
        if (rows < 0) rows = -rows
        return sinSquaredHalfRowGap[rows] +
            cosLatitude[rowA] * cosLatitude[rowB] * sinSquaredHalfColumnGap[columnGap(columnA, columnB)]
    }

    /** [haversineBetween] two cells by their indices. */
    fun haversineBetween(cellA: Int, cellB: Int): Double =
        haversineBetween(columnOf(cellA), rowOf(cellA), columnOf(cellB), rowOf(cellB))

    /**
     * The great-circle distance a [haversine] stands for, in kilometers: `2 asin(sqrt(h))` times
     * the radius. A haversine rounded past 1 at an antipode is read as 1.
     */
    fun arcKm(haversine: Double): Double {
        val half = sqrt(haversine.coerceIn(0.0, 1.0))
        return 2.0 * asin(half) * radiusKm
    }

    /** The great-circle distance between the centers of two cells, in kilometers. */
    fun distanceKm(cellA: Int, cellB: Int): Double = arcKm(haversineBetween(cellA, cellB))

    /**
     * The cell [columnStep] columns east and [rowStep] rows south of ([column], [row]), on the
     * sphere: columns wrap, and a step past a pole continues down the meridian half a turn round,
     * so `k` rows north of row `r < k` is row `k - r - 1` at [halfTurnColumns] away, and likewise
     * past the south pole. -1 for a step so long it would pass both poles.
     */
    fun cellAt(column: Int, row: Int, columnStep: Int, rowStep: Int): Int {
        var landingRow = row + rowStep
        var landingColumn = column + columnStep
        if (landingRow < 0) {
            landingRow = -landingRow - 1
            landingColumn += halfTurnColumns
        } else if (landingRow >= cellsDown) {
            landingRow = 2 * cellsDown - landingRow - 1
            landingColumn += halfTurnColumns
        }
        if (landingRow < 0 || landingRow >= cellsDown) return -1
        landingColumn %= cellsAcross
        if (landingColumn < 0) landingColumn += cellsAcross
        return landingRow * cellsAcross + landingColumn
    }

    /**
     * The cell one step north of [cell], across the north pole from row 0: [cellAt]'s answer, in
     * the few operations a march takes it in at every cell it settles.
     */
    fun northOf(cell: Int): Int {
        if (cell >= cellsAcross) return cell - cellsAcross
        val across = cell + halfTurnColumns
        return if (across >= cellsAcross) across - cellsAcross else across
    }

    /** The cell one step south of [cell], across the south pole from the last row, as [northOf] is. */
    fun southOf(cell: Int): Int {
        val lastRowStart = cellCount - cellsAcross
        if (cell < lastRowStart) return cell + cellsAcross
        val across = cell + halfTurnColumns
        return if (across >= cellCount) across - cellsAcross else across
    }

    companion object {
        /** A world's frame: its grid over its own planet. */
        fun of(config: WorldGenConfig): GroundFrame =
            GroundFrame(config.width, config.height, config.cellWidthKm, config.cellHeightKm)

        /**
         * The cosine of the latitude at [rowPosition] rows down from the north pole, on a grid of
         * [cellsDown] rows: the sine of the colatitude `pi rowPosition / cellsDown`. A row's center
         * is at its index plus a half. The one definition of a row's east-west scale, which
         * [cosLatitude], [GroundSteps.atRow] and the geometry guard's frame all read.
         */
        fun cosLatitudeAtRowPosition(rowPosition: Double, cellsDown: Int): Double =
            sin(PI * rowPosition / cellsDown)

        /** The sine of the latitude at [rowPosition] rows down: the cosine of the colatitude. */
        fun sinLatitudeAtRowPosition(rowPosition: Double, cellsDown: Int): Double =
            cos(PI * rowPosition / cellsDown)

        /** The cosine of [row]'s center latitude on a grid of [cellsDown] rows. */
        fun cosLatitudeOfRow(row: Int, cellsDown: Int): Double =
            cosLatitudeAtRowPosition(row + HALF_A_ROW, cellsDown)

        /** The sine of [row]'s center latitude on a grid of [cellsDown] rows. */
        fun sinLatitudeOfRow(row: Int, cellsDown: Int): Double =
            sinLatitudeAtRowPosition(row + HALF_A_ROW, cellsDown)

        /** From a row's edge to its center, in rows. */
        private const val HALF_A_ROW = 0.5
    }
}
