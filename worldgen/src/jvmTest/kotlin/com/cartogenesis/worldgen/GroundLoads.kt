package com.cartogenesis.worldgen

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Loads laid round on the ground, and the readings the flexure's guards take of the bend under
 * them, all on the sphere: a disc here is every point within one great-circle angle of its center,
 * whatever row it stands on, and a reading walks great circles out from it.
 *
 * Angles are radians and latitudes and longitudes are a row's and a column's centers, row 0 half a
 * row from the north pole and column 0 half a column east of the zero meridian, as `GroundFrame`
 * puts them. A field is row-major over the map, one entry per cell.
 */
internal object GroundLoads {

    fun latitudeOfRow(row: Int, rows: Int): Double = PI / 2 - (row + HALF) * PI / rows

    fun longitudeOfColumn(column: Int, columns: Int): Double = (column + HALF) * 2 * PI / columns

    /** The great-circle angle between two points, by the haversine. */
    fun angleBetween(latitudeA: Double, longitudeA: Double, latitudeB: Double, longitudeB: Double): Double {
        val halfLatitude = sin((latitudeB - latitudeA) / 2)
        val halfLongitude = sin((longitudeB - longitudeA) / 2)
        val haversine = halfLatitude * halfLatitude + cos(latitudeA) * cos(latitudeB) * halfLongitude * halfLongitude
        return 2 * asin(sqrt(min(1.0, haversine)))
    }

    /**
     * Where the great circle leaving ([latitude], [longitude]) at [bearing] (from north, toward the
     * east) stands after [angle]: its latitude and longitude. It crosses a pole as the sphere does.
     */
    fun destination(latitude: Double, longitude: Double, bearing: Double, angle: Double): DoubleArray {
        val sinLatitude = sin(latitude) * cos(angle) + cos(latitude) * sin(angle) * cos(bearing)
        val reached = asin(sinLatitude.coerceIn(-1.0, 1.0))
        val east = atan2(sin(bearing) * sin(angle) * cos(latitude), cos(angle) - sin(latitude) * sinLatitude)
        return doubleArrayOf(reached, longitude + east)
    }

    /**
     * Adds [pascals] to every cell of [load] by the share of the cell's ground within [radius] of
     * ([latitude], [longitude]): whole cells whole, and a cell the rim crosses by how many of a
     * grid of points over it, each weighed by its own ground, fall inside. So the disc carries its
     * own area's load on any row, to within a sixty-fourth of a rim cell.
     */
    fun addDisc(load: FloatArray, columns: Int, rows: Int, latitude: Double, longitude: Double, radius: Double, pascals: Float) {
        val rowAngle = PI / rows
        val columnAngle = 2 * PI / columns
        for (row in 0 until rows) {
            val rowLatitude = latitudeOfRow(row, rows)
            if (kotlin.math.abs(rowLatitude - latitude) > radius + rowAngle) continue
            val halfDiagonal = sqrt((rowAngle / 2) * (rowAngle / 2) + (columnAngle * cos(rowLatitude) / 2).let { it * it })
            for (column in 0 until columns) {
                val columnLongitude = longitudeOfColumn(column, columns)
                val apart = angleBetween(latitude, longitude, rowLatitude, columnLongitude)
                if (apart > radius + halfDiagonal) continue
                val share = if (apart < radius - halfDiagonal) 1.0 else {
                    var inside = 0.0
                    var ground = 0.0
                    for (down in 0 until RIM_SAMPLES) {
                        val pointLatitude = rowLatitude + rowAngle * (HALF - (down + HALF) / RIM_SAMPLES)
                        val weight = cos(pointLatitude)
                        for (across in 0 until RIM_SAMPLES) {
                            val pointLongitude = columnLongitude + columnAngle * ((across + HALF) / RIM_SAMPLES - HALF)
                            ground += weight
                            if (angleBetween(latitude, longitude, pointLatitude, pointLongitude) <= radius) inside += weight
                        }
                    }
                    inside / ground
                }
                load[row * columns + column] += (pascals * share).toFloat()
            }
        }
    }

    /**
     * [field] at ([latitude], [longitude]), bilinear between the four cell centers round it, a row
     * past a pole being the row short of it half a turn round.
     */
    fun sample(field: FloatArray, columns: Int, rows: Int, latitude: Double, longitude: Double): Double {
        val rowPosition = (PI / 2 - latitude) / (PI / rows) - HALF
        val columnPosition = longitude / (2 * PI / columns) - HALF
        val firstRow = floor(rowPosition).toInt()
        val firstColumn = floor(columnPosition).toInt()
        val down = rowPosition - firstRow
        val across = columnPosition - firstColumn
        fun at(row: Int, column: Int): Double {
            var landingRow = row
            var landingColumn = column
            if (landingRow < 0) {
                landingRow = -landingRow - 1
                landingColumn += columns / 2
            } else if (landingRow >= rows) {
                landingRow = 2 * rows - landingRow - 1
                landingColumn += columns / 2
            }
            landingColumn = ((landingColumn % columns) + columns) % columns
            return field[landingRow * columns + landingColumn].toDouble()
        }
        return (1 - down) * ((1 - across) * at(firstRow, firstColumn) + across * at(firstRow, firstColumn + 1)) +
            down * ((1 - across) * at(firstRow + 1, firstColumn) + across * at(firstRow + 1, firstColumn + 1))
    }

    /**
     * The bend far from every load: the median of [deflection] over the cells further than
     * [clearAngle] from each of [centers] (latitude, longitude pairs), a cell in [STRIDE] read.
     * What a load's own bend is measured from, whatever uniform level the solver leaves the
     * planet at.
     */
    fun farField(deflection: FloatArray, columns: Int, rows: Int, centers: List<DoubleArray>, clearAngle: Double): Double {
        val far = ArrayList<Float>()
        var cell = 0
        while (cell < deflection.size) {
            val latitude = latitudeOfRow(cell / columns, rows)
            val longitude = longitudeOfColumn(cell % columns, columns)
            if (centers.all { angleBetween(it[0], it[1], latitude, longitude) > clearAngle }) far += deflection[cell]
            cell += STRIDE
        }
        far.sort()
        return far[far.size / 2].toDouble()
    }

    /** What a disc's bend reads: its depth at the center, how far out its moat reaches, its volume. */
    class DiscReading(
        /** The bend at the disc's center below the far field, meters. */
        val centerMeters: Double,
        /** The angle from the center at which the bend first rises through the far field, north, east, south, west. */
        val moatAngles: DoubleArray,
        /** The bend's volume within [VOLUME_REACH] of the center over the load's own, each by its ground. */
        val volumeShare: Double
    )

    /**
     * Reads the bend under a disc centered at ([latitude], [longitude]) carrying [load], against
     * [farField]; [alphaAngle] is the flexural parameter as an angle, the scale every reach here is
     * counted in, and [restoringPerMetre] the mantle's push back per meter of bend, which turns a
     * load into the volume Airy's answer sinks.
     */
    fun readDisc(
        deflection: FloatArray,
        load: FloatArray,
        columns: Int,
        rows: Int,
        latitude: Double,
        longitude: Double,
        farField: Double,
        alphaAngle: Double,
        restoringPerMetre: Double
    ): DiscReading {
        val center = sample(deflection, columns, rows, latitude, longitude) - farField
        val moat = DoubleArray(BEARINGS) { quarter ->
            val bearing = quarter * PI / 2
            val step = alphaAngle / MOAT_STEPS_PER_ALPHA
            var previous = center
            var found = Double.NaN
            var walked = 0.0
            while (walked < MOAT_REACH * alphaAngle) {
                walked += step
                val point = destination(latitude, longitude, bearing, walked)
                val here = sample(deflection, columns, rows, point[0], point[1]) - farField
                if (previous > 0 && here <= 0) {
                    found = walked - step * here / (here - previous)
                    break
                }
                previous = here
            }
            found
        }
        var bend = 0.0
        var weight = 0.0
        for (row in 0 until rows) {
            val rowLatitude = latitudeOfRow(row, rows)
            if (kotlin.math.abs(rowLatitude - latitude) > VOLUME_REACH * alphaAngle + PI / rows) continue
            val ground = cos(rowLatitude)
            for (column in 0 until columns) {
                val cell = row * columns + column
                if (angleBetween(latitude, longitude, rowLatitude, longitudeOfColumn(column, columns)) > VOLUME_REACH * alphaAngle) continue
                bend += ground * (deflection[cell] - farField)
                weight += ground * load[cell] / restoringPerMetre
            }
        }
        return DiscReading(center, moat, bend / weight)
    }

    private const val HALF = 0.5

    /** Points a side over a cell the disc's rim crosses. */
    private const val RIM_SAMPLES = 8

    /** One cell in this many is read for the far field: enough cells for a median, few enough to be quick. */
    private const val STRIDE = 7

    /** The four bearings a moat is read along. */
    private const val BEARINGS = 4

    /** A moat is walked out in thirty-seconds of a flexural parameter, out to eight. */
    private const val MOAT_STEPS_PER_ALPHA = 32.0
    private const val MOAT_REACH = 8.0

    /**
     * How far round a disc its bend's volume is summed, in flexural parameters: eight, where a load's
     * kernel has fallen to `exp(-8)` of itself, so all but a part in three thousand of the volume is in.
     */
    const val VOLUME_REACH = 8.0
}
