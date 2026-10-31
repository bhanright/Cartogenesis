package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.BeltWindow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * A young belt laid in kilometers of ground, for the belts' replay and its rebound: a plateau
 * [eastWestKm] by [northSouthKm] centered at [centerLatitudeDegrees], its crust thickened
 * [THICKENING_KM] from the window's opening, on a continent of the standard column.
 *
 * The plateau is a rectangle on the ground and not on the grid: a point's east and north of the
 * center are its azimuthal-equidistant coordinates, and a cell carries its share of ground inside,
 * so the same plateau by a pole spans as many kilometers as at the equator and many more columns.
 * The continent falls away from the plateau's center by [CONTINENT_FALL_METERS_PER_KM], so no water
 * from beyond the plateau runs onto it and its rivers leave it at its edge; the ocean lies south of
 * [COAST_LATITUDE_DEGREES], far from either placement.
 */
internal class PlateauFixture(
    val config: WorldGenConfig,
    centerLatitudeDegrees: Double,
    eastWestKm: Double,
    northSouthKm: Double
) {
    val frame = GroundFrame.of(config)
    private val cellsAcross = config.width
    private val cellsDown = config.height
    private val cellCount = cellsAcross * cellsDown
    private val centerLatitude = centerLatitudeDegrees * PI / DEGREES_PER_HALF_TURN
    private val centerLongitude = PI
    private val halfEastWestKm = eastWestKm / 2
    private val halfNorthSouthKm = northSouthKm / 2

    /** Each cell's share of its ground inside the plateau, 0 to 1. */
    val share = FloatArray(cellCount)

    /** Each cell center's signed ground distance from the plateau's outline, km: negative inside. */
    val edgeDistanceKm = DoubleArray(cellCount)

    /** Each cell center's east and north of the plateau's center on the ground, km. */
    val eastKm = DoubleArray(cellCount)
    val northKm = DoubleArray(cellCount)

    /** The ground as the plate stage would hand it, in the height field's units: the plateau's crust standing on the continent. */
    val surface = FloatArray(cellCount)

    /** The window: the plateau's thickening, no wear, and an onset at the window's opening. */
    val window: BeltWindow

    /** The share of the planet's ground under the sea, the replay's provisional sea level. */
    val oceanShare: Float

    init {
        val scale = config.scale
        val isostasy = config.isostasy
        val freeboardMetersPerKm = (isostasy.mantleDensity - isostasy.continentalCrustDensity) / isostasy.mantleDensity * METERS_PER_KM
        val tectonic = FloatField(cellsAcross, cellsDown)
        val onset = FloatField(cellsAcross, cellsDown)
        val coastLatitude = COAST_LATITUDE_DEGREES * PI / DEGREES_PER_HALF_TURN
        var oceanGround = 0.0
        var ground = 0.0
        for (row in 0 until cellsDown) {
            val latitude = GroundLoads.latitudeOfRow(row, cellsDown)
            val halfDiagonalKm = hypot(config.cellHeightKm / 2, frame.eastWestStepKm[row] / 2)
            for (column in 0 until cellsAcross) {
                val cell = row * cellsAcross + column
                val (east, north) = tangentKm(latitude, GroundLoads.longitudeOfColumn(column, cellsAcross))
                eastKm[cell] = east
                northKm[cell] = north
                edgeDistanceKm[cell] = signedEdgeDistanceKm(east, north)
                share[cell] = when {
                    edgeDistanceKm[cell] < -halfDiagonalKm -> 1f
                    edgeDistanceKm[cell] > halfDiagonalKm -> 0f
                    else -> shareInside(row, column).toFloat()
                }
                ground += frame.cosLatitude[row]
                val altitudeMeters = if (latitude > coastLatitude) {
                    isostasy.continentalFreeboardMetres - CONTINENT_FALL_METERS_PER_KM * hypot(east, north)
                } else {
                    oceanGround += frame.cosLatitude[row]
                    // Every sea cell at its own depth: a floor all at one level ties the percentile.
                    -OCEAN_DEPTH_METERS - cell * OCEAN_FLOOR_STEP_METERS
                }
                tectonic.data[cell] = THICKENING_KM * share[cell]
                onset.data[cell] = if (share[cell] > 0f) WINDOW_MYR.toFloat() else NO_ONSET
                surface[cell] = scale.fieldAtAltitude((altitudeMeters + freeboardMetersPerKm * tectonic.data[cell]).toFloat())
            }
        }
        window = BeltWindow(tectonic, FloatField(cellsAcross, cellsDown), onset, WINDOW_MYR)
        oceanShare = (oceanGround / ground).toFloat()
    }

    /** The point's east and north of the plateau's center, km on the ground: its azimuthal-equidistant coordinates. */
    private fun tangentKm(latitude: Double, longitude: Double): Pair<Double, Double> {
        val angle = GroundLoads.angleBetween(centerLatitude, centerLongitude, latitude, longitude)
        val apart = longitude - centerLongitude
        val bearing = atan2(sin(apart) * cos(latitude), cos(centerLatitude) * sin(latitude) - sin(centerLatitude) * cos(latitude) * cos(apart))
        val distanceKm = angle * frame.radiusKm
        return distanceKm * sin(bearing) to distanceKm * cos(bearing)
    }

    /** The rectangle's signed distance at a point of the tangent plane, km: negative inside. */
    private fun signedEdgeDistanceKm(eastKm: Double, northKm: Double): Double {
        val beyondEast = abs(eastKm) - halfEastWestKm
        val beyondNorth = abs(northKm) - halfNorthSouthKm
        return hypot(max(beyondEast, 0.0), max(beyondNorth, 0.0)) + min(max(beyondEast, beyondNorth), 0.0)
    }

    /** The share of the cell's ground inside the plateau, by a grid of points over it, each weighed by its own ground. */
    private fun shareInside(row: Int, column: Int): Double {
        val rowAngle = PI / cellsDown
        val columnAngle = 2 * PI / cellsAcross
        val rowLatitude = GroundLoads.latitudeOfRow(row, cellsDown)
        val columnLongitude = GroundLoads.longitudeOfColumn(column, cellsAcross)
        var inside = 0.0
        var total = 0.0
        for (down in 0 until SAMPLES_A_SIDE) {
            val latitude = rowLatitude + rowAngle * (HALF - (down + HALF) / SAMPLES_A_SIDE)
            val weight = cos(latitude)
            for (across in 0 until SAMPLES_A_SIDE) {
                val (eastKm, northKm) = tangentKm(latitude, columnLongitude + columnAngle * ((across + HALF) / SAMPLES_A_SIDE - HALF))
                total += weight
                if (signedEdgeDistanceKm(eastKm, northKm) <= 0.0) inside += weight
            }
        }
        return inside / total
    }

    companion object {
        /** The crust the window thickens the plateau by, km: some 1,400 m of Airy's freeboard, a young range's. */
        const val THICKENING_KM = 10f

        /** The window, Myr: the history's exposure window, `TectonicsConfig.exposureWindowMyr`'s 40. */
        const val WINDOW_MYR = 40.0

        /** The coast, degrees: far south of both placements and of the plateau's whole bend. */
        const val COAST_LATITUDE_DEGREES = -40.0

        /**
         * How fast the continent falls away from the plateau, meters a km: a centimeter, so the
         * ground beyond the plateau drains away from it and is otherwise the standard column's.
         */
        const val CONTINENT_FALL_METERS_PER_KM = 0.01

        /** The ocean's floor, meters below the water, and the step between its cells that keeps any two from tying. */
        const val OCEAN_DEPTH_METERS = 4_000.0
        const val OCEAN_FLOOR_STEP_METERS = 1e-3

        private const val NO_ONSET = -1f

        /** The points a side a rim cell is sampled at, as `GroundLoads.addDisc` samples its rim. */
        private const val SAMPLES_A_SIDE = 8
        private const val HALF = 0.5
        private const val METERS_PER_KM = 1_000f
        private const val DEGREES_PER_HALF_TURN = 180.0
    }
}
