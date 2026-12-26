package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldScale
import com.cartogenesis.worldgen.pipeline.AtmosphereLevels
import com.cartogenesis.worldgen.pipeline.AtmosphereRemap
import com.cartogenesis.worldgen.pipeline.BoundaryLayer
import com.cartogenesis.worldgen.pipeline.SphericalGrid
import com.cartogenesis.worldgen.pipeline.WaveResponse
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The free troposphere's wind ([BoundaryLayer.freeTroposphereWindMps]) carries the stationary waves'
 * wind up to the map whole, over the poles as everywhere else.
 */
class FreeTroposphereWindTest {

    private val scale = WorldScale()
    private val coarse = SphericalGrid.forAtmosphere(scale)
    private val groundColumns = 256
    private val groundRows = 128
    private val ground = SphericalGrid.forGround(groundColumns, groundRows, scale)

    /**
     * A wave wind that is a solid-body rotation about an axis in the equator's plane blows straight
     * across both poles at its full speed, and the circulation under it is still, so the free
     * troposphere's wind is that rotation on the map. Carried up as its eastward and northward
     * components, each a scalar, it was forced to zero at the poles, where those components turn
     * with the meridian: the rows beside each pole read about a fifth of the wind's speed on the
     * standard worlds. The bar is a hundredth of the speed, room for the filters' damping of a
     * wave this long, which is a few parts in ten thousand.
     */
    @Test
    fun `the waves' wind crosses the poles at its own speed`() {
        val rotation = SphereFields.Rotation(doubleArrayOf(2e-6, 1e-6, 0.5e-6), scale.radiusMeters)
        val levels = AtmosphereLevels.equalMass(BoundaryLayer.LEVEL_COUNT)
        val eastward = SphereFields.atCenters(coarse, rotation::eastward)
        val northwardAtFaces = SphereFields.atFaces(coarse, rotation::northward)
        val response = WaveResponse(coarse, levels, DoubleArray(coarse.cellCount)) {
            WaveResponse.Fields(
                eastward = Array(levels.levelCount) { eastward },
                northwardAtFaces = Array(levels.levelCount) { northwardAtFaces },
                geopotential = emptyArray(),
                verticalMotion = emptyArray(),
                temperature = emptyArray(),
                surfaceVerticalMotion = DoubleArray(0)
            )
        }
        val still = FloatArray(groundRows * groundColumns)
        val half = BoundaryLayer.Half(
            beltEastwardMps = still, beltSouthwardMps = still, beltPressurePa = DoubleArray(still.size),
            eddyPressureCoarsePa = DoubleArray(coarse.cellCount), eddyPressurePa = still,
            eastwardMps = still, southwardMps = still, response = response
        )
        val atmosphere = BoundaryLayer.Atmosphere(
            AtmosphereRemap(groundColumns, groundRows, coarse), levels, 1.2, DoubleArray(coarse.cellCount), half, half,
            DoubleArray(coarse.rows)
        )

        val wind = BoundaryLayer.freeTroposphereWindMps(atmosphere, half)
        var fastest = 0.0
        var worstAtPoles = 0.0
        var worstElsewhere = 0.0
        for (cell in still.indices) {
            val row = cell / groundColumns
            val latitude = ground.latitudeRadians[row]
            val longitude = SphereFields.longitude(ground, cell % groundColumns)
            val exactEast = rotation.eastward(latitude, longitude)
            val exactNorth = rotation.northward(latitude, longitude)
            fastest = maxOf(fastest, sqrt(exactEast * exactEast + exactNorth * exactNorth))
            val miss = maxOf(abs(wind.eastwardMps[cell] - exactEast), abs(-wind.southwardMps[cell] - exactNorth))
            if (row < POLAR_ROWS || row >= groundRows - POLAR_ROWS) worstAtPoles = maxOf(worstAtPoles, miss) else worstElsewhere = maxOf(worstElsewhere, miss)
        }
        println(
            "FREE WIND a wind across the poles: off by %.2e of its speed within %d rows of a pole, %.2e elsewhere"
                .format(worstAtPoles / fastest, POLAR_ROWS, worstElsewhere / fastest)
        )
        assertTrue(worstAtPoles / fastest < BAR_SHARE_OF_SPEED, "the wind beside the poles is off by ${worstAtPoles / fastest} of its speed")
        assertTrue(worstElsewhere / fastest < BAR_SHARE_OF_SPEED, "the wind away from the poles is off by ${worstElsewhere / fastest} of its speed")
    }

    private companion object {
        /** The rows at each end of the map read as beside a pole: the band the scalar carrying tore. */
        const val POLAR_ROWS = 3

        /** A hundredth of the wind's speed; see the test's own comment. */
        const val BAR_SHARE_OF_SPEED = 0.01
    }
}
