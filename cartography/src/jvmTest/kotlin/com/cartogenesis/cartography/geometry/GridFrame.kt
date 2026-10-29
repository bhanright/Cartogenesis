package com.cartogenesis.cartography.geometry

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The grid a layer lies on, with the ground it stands for: how many cells across and down, and
 * how many kilometers each cell is wide and tall.
 *
 * Every bearing the guard reads is a bearing on the ground, `atan2(dy * cellHeightKm, dx *
 * cellWidthKm)`, with both spacings read from the world's own configuration. The world is an
 * equirectangular projection twice as wide as it is tall, so on a grid twice as many cells across
 * as down a cell is square at the equator and the grid's diagonals lie at 45 and 135 degrees on the
 * ground there; on a grid as many cells tall as wide a cell is twice as wide as it is tall and they
 * lie at `atan(cellHeight / cellWidth)`, 26.565 degrees, and its mirror, 153.435. The guard's tests
 * read the ratio off the config at every grid rather than assume it.
 *
 * **On the globe** ([onTheGlobe], every world's frame, [of]) a row is a parallel, and a cell's width
 * on the ground is [cellWidthKm] times the cosine of its latitude: a row at 75 degrees is a quarter
 * as long on the ground as the equator's, though both are as many cells. An outline keeps its
 * vertices where the sheet puts them, in map kilometers (x on the equator's ruler, y on a
 * meridian's), because the seam, the census's places and its pictures are positions on the sheet;
 * every length, bearing, angle and shape read off it is read on the ground. A step of `dx` map
 * kilometers east at latitude `phi` is `dx cos(phi)` kilometers ([eastScaleAt]), and a shape too
 * large for one latitude to stand for is laid on a plane tangent to the sphere at its middle
 * ([LocalPlane]). Read on the sheet instead, a shape that is natural on the ground near a pole is
 * stretched east to west by `1 / cos(phi)`, 3.9 times at 75 degrees, and its edges run along the
 * rows. A frame off the globe (the controls' canvases, which are planes) reads the sheet's
 * kilometers as they are, and reads exactly as the guard did before it knew the globe.
 *
 * The units the bars are stated in stay the equator's: a "cell width" is [cellWidthKm] and a "step"
 * along a grid bearing the equator's step, since the natural controls that set every bar are drawn
 * on planes of the equator's cells. The grid's own bearings on the ground move with latitude: the
 * diagonal of a cell `cellWidthKm cos(phi)` by `cellHeightKm` lies at `atan(cellHeight / (cellWidth
 * cos(phi)))` ([gridBearingsAt]). What is read on the sheet stays on the sheet: whether a line runs
 * along one row or column of cells ([LatticeRuns]), an arc fitted in cells, a comb's teeth.
 *
 * The grid wraps east to west and stops north and south. Bearings are undirected, 0 to 180
 * degrees, 0 east-west, increasing toward the south (rows count downward).
 */
internal class GridFrame(
    val cellsAcross: Int,
    val cellsDown: Int,
    val cellWidthKm: Double,
    val cellHeightKm: Double,
    /**
     * Whether the rows run from pole to pole of a sphere whose equator is [worldWidthKm] long, as a
     * world's do; false for a plane, as the controls' canvases are.
     */
    val onTheGlobe: Boolean = false
) {
    val cellCount: Int get() = cellsAcross * cellsDown
    val worldWidthKm: Double get() = cellsAcross * cellWidthKm

    /** How far the map runs down, in map kilometers: pole to pole on the globe. */
    val poleToPoleKm: Double get() = cellsDown * cellHeightKm

    /** The sphere's radius, in kilometers: the equator, [worldWidthKm], over two pi. */
    val radiusKm: Double get() = worldWidthKm / (2.0 * PI)

    /** The grid diagonal's bearing on the ground at the equator, in degrees: 45 on square cells. */
    val diagonalDegrees: Double = Math.toDegrees(atan(cellHeightKm / cellWidthKm))

    /**
     * The grid's four bearings on the ground at the equator, in degrees: east-west, the south-east
     * diagonal, north-south and the north-east diagonal (a line rising to the east runs at 180
     * minus the south-east one). Off the equator on the globe, [gridBearingsAt].
     */
    val gridBearings: DoubleArray =
        doubleArrayOf(0.0, diagonalDegrees, 90.0, 180.0 - diagonalDegrees)

    /**
     * How far apart the grid's own lines lie across each of [gridBearings], in kilometers: the
     * cell's height across a row, its width across a column, and the spacing of the diagonal
     * lattice lines, `width * height / sqrt(width^2 + height^2)`, across a diagonal. It is the
     * resolution of the raster across a line at that bearing: a run of length `L` lying within one
     * of these of the line is indistinguishable, on this grid, from lying exactly on it. The
     * equator's, the unit [BearingIsotropy]'s prior is stated in.
     */
    val latticeSpacingKm: DoubleArray = doubleArrayOf(
        cellHeightKm,
        cellWidthKm * cellHeightKm / hypot(cellWidthKm, cellHeightKm),
        cellWidthKm,
        cellWidthKm * cellHeightKm / hypot(cellWidthKm, cellHeightKm)
    )

    /**
     * Which pairs of [gridBearings] meet at a right angle on the sheet.
     *
     * East-west meets north-south at 90 degrees on the ground and on the sheet, and the two
     * diagonals meet at 90 degrees on the ground on square cells at the equator. On cells twice as
     * wide as tall, or off the equator on the globe, they meet at more than 90 degrees on the ground
     * and at 90 on a raster drawn a cell to a square pixel, which is how the census reads a corner:
     * it is the raster's own, and judged as that reader sees it.
     */
    val perpendicularPairs: List<Pair<Int, Int>> = listOf(0 to 2, 1 to 3)

    /**
     * How wide one cell is across a line at [bearingDegrees], in kilometers, at the equator: its
     * width and height projected onto the line's normal. A traced raster edge lies within half of
     * this of the line it stands for, so it is the raster's own uncertainty across a line at that
     * bearing: the cell's height across an east-west line, its width across a north-south one.
     * Off the equator on the globe, the overload that takes the latitude's place on the map.
     */
    fun cellAcrossKm(bearingDegrees: Double): Double {
        val radians = Math.toRadians(bearingDegrees)
        return cellWidthKm * abs(sin(radians)) + cellHeightKm * abs(cos(radians))
    }

    /**
     * [cellAcrossKm] at [yKm] down the map: the cell there is `cellWidthKm cos(phi)` wide on the
     * ground, so across a north-south line it is that and not the equator's width.
     */
    fun cellAcrossKm(bearingDegrees: Double, yKm: Double): Double {
        if (!onTheGlobe) return cellAcrossKm(bearingDegrees)
        val radians = Math.toRadians(bearingDegrees)
        return cellWidthKm * eastScaleAt(yKm) * abs(sin(radians)) + cellHeightKm * abs(cos(radians))
    }

    /**
     * How long a map kilometer east is on the ground at [yKm] down the map: the cosine of the
     * latitude there, which is the sine of the colatitude `pi y / poleToPoleKm`. 1 off the globe.
     *
     * Read from the generator's own frame ([GroundFrame.cosLatitudeAtRowPosition], at the row
     * position [yKm] stands at), so the guard measures a row's ground by the figure the generator
     * builds it with: at a row's center the two are the same bits.
     */
    fun eastScaleAt(yKm: Double): Double =
        if (!onTheGlobe) 1.0
        else GroundFrame.cosLatitudeAtRowPosition((yKm / cellHeightKm).coerceIn(0.0, cellsDown.toDouble()), cellsDown)

    /**
     * The east part, on the ground, of a step of [dxKm] map kilometers east between rows at
     * [fromYKm] and [toYKm]: scaled at the latitude midway between them, which is the step on a
     * plane tangent at its middle to second order in the step.
     */
    fun groundEastKm(dxKm: Double, fromYKm: Double, toYKm: Double): Double =
        if (!onTheGlobe) dxKm else dxKm * eastScaleAt(0.5 * (fromYKm + toYKm))

    /** The length on the ground of a step of [dxKm] east and [dyKm] south from [fromYKm] down the map. */
    fun groundLengthKm(dxKm: Double, dyKm: Double, fromYKm: Double): Double =
        if (!onTheGlobe) lengthOf(dxKm, dyKm) else lengthOf(groundEastKm(dxKm, fromYKm, fromYKm + dyKm), dyKm)

    /** The undirected ground bearing of a step of [dxKm], [dyKm] from [fromYKm], in degrees in 0 until 180. */
    fun groundBearingDegrees(dxKm: Double, dyKm: Double, fromYKm: Double): Double =
        bearingDegrees(groundEastKm(dxKm, fromYKm, fromYKm + dyKm), dyKm)

    /**
     * The grid diagonal's bearing on the ground at [yKm], in degrees: the diagonal of a cell
     * `cellWidthKm cos(phi)` wide and [cellHeightKm] tall. [diagonalDegrees] off the globe; it
     * rises toward 90 at the poles, where a cell is all height.
     */
    fun diagonalDegreesAt(yKm: Double): Double =
        if (!onTheGlobe) diagonalDegrees else Math.toDegrees(atan2(cellHeightKm, cellWidthKm * eastScaleAt(yKm)))

    /** The grid's four bearings on the ground at [yKm], in [gridBearings]' order. */
    fun gridBearingsAt(yKm: Double): DoubleArray {
        if (!onTheGlobe) return gridBearings
        val diagonal = diagonalDegreesAt(yKm)
        return doubleArrayOf(0.0, diagonal, 90.0, 180.0 - diagonal)
    }

    /** The grid bearing [index], in [gridBearings]' order, on the ground at [yKm]. */
    fun gridBearingAt(index: Int, yKm: Double): Double = when (index) {
        0 -> 0.0
        1 -> diagonalDegreesAt(yKm)
        2 -> 90.0
        else -> 180.0 - diagonalDegreesAt(yKm)
    }

    /** The column and row of a cell, and back. */
    fun columnOf(cell: Int): Int = cell % cellsAcross
    fun rowOf(cell: Int): Int = cell / cellsAcross

    /** The undirected bearing of a step of [dxKm], [dyKm] already on the ground, in degrees in 0 until 180. */
    fun bearingDegrees(dxKm: Double, dyKm: Double): Double {
        var degrees = Math.toDegrees(atan2(dyKm, dxKm))
        while (degrees < 0.0) degrees += 180.0
        while (degrees >= 180.0) degrees -= 180.0
        return degrees
    }

    /** The smallest undirected difference between two bearings, in degrees, 0 to 90. */
    fun bearingGapDegrees(a: Double, b: Double): Double {
        val difference = abs(a - b) % 180.0
        return if (difference > 90.0) 180.0 - difference else difference
    }

    /**
     * The shorter of the two ways east or west across [dxKm] map kilometers, on a world that wraps
     * at [worldWidthKm]: between -half and +half its width.
     */
    fun wrappedEastwardKm(dxKm: Double): Double = dxKm - worldWidthKm * floor(dxKm / worldWidthKm + 0.5)

    /**
     * Where a point of the map lies on the unit sphere, into [out] from [at] (three values): x and
     * y in the equator's plane, z toward the north pole.
     */
    fun unitVector(xKm: Double, yKm: Double, out: DoubleArray, at: Int = 0) {
        val longitude = xKm / radiusKm
        val colatitude = PI * (yKm / poleToPoleKm).coerceIn(0.0, 1.0)
        val across = sin(colatitude)
        out[at] = across * cos(longitude)
        out[at + 1] = across * sin(longitude)
        out[at + 2] = cos(colatitude)
    }

    /** Every vertex of [xs], [ys] on the unit sphere, three values to a vertex. */
    fun unitVectors(xs: DoubleArray, ys: DoubleArray): DoubleArray {
        val out = DoubleArray(3 * xs.size)
        for (vertex in xs.indices) unitVector(xs[vertex], ys[vertex], out, 3 * vertex)
        return out
    }

    /** A copy of this frame read as a plane: the same cells, no latitude. */
    fun flat(): GridFrame = GridFrame(cellsAcross, cellsDown, cellWidthKm, cellHeightKm, onTheGlobe = false)

    /** A copy of this frame at a different grid over the same world. */
    fun atGrid(cellsAcross: Int, cellsDown: Int): GridFrame = GridFrame(
        cellsAcross, cellsDown,
        this.cellWidthKm * this.cellsAcross / cellsAcross,
        this.cellHeightKm * this.cellsDown / cellsDown,
        onTheGlobe
    )

    override fun toString(): String =
        "%dx%d, cell %.3f x %.3f km (height/width %.4f, diagonal %.3f deg)%s".format(
            cellsAcross, cellsDown, cellWidthKm, cellHeightKm, cellHeightKm / cellWidthKm,
            diagonalDegrees, if (onTheGlobe) " at the equator, on the globe" else ", a plane"
        )

    companion object {
        /** A world's frame: its grid, on the globe whose poles its rows run between. */
        fun of(config: WorldGenConfig): GridFrame =
            GridFrame(config.width, config.height, config.cellWidthKm, config.cellHeightKm, onTheGlobe = true)
    }
}

/**
 * A plane tangent to the globe at one point of the map, for reading a shape on the ground: the
 * stereographic projection from the point opposite, x east and y south at the point of tangency,
 * in kilometers.
 *
 * Stereographic because it is conformal and takes every circle on the sphere to a circle on the
 * plane (Snyder 1987, *Map Projections: A Working Manual*, USGS Professional Paper 1395, chapter
 * 21), so an angle, a right angle and a round arc on the ground are the same on the plane, and the
 * detectors that fit circles and rectangles read the ground's shape and not a projection's. Its
 * scale is 1 at the point and `1 / cos^2(c / 2)` at an arc `c` from it: 1.003 at 700 km on an
 * Earth of 6,371 km, so a shape a few hundred kilometers across lies on it as it lies on the ground.
 */
internal class LocalPlane private constructor(
    private val frame: GridFrame,
    private val centreX: Double,
    private val centreY: Double,
    private val centreZ: Double
) {
    // The tangent point's east and north, unit vectors.
    private val eastX: Double
    private val eastY: Double
    private val northX: Double
    private val northY: Double
    private val northZ: Double
    private val twiceRadiusKm = 2.0 * frame.radiusKm

    init {
        val across = sqrt(centreX * centreX + centreY * centreY)
        if (across > 1e-12) {
            eastX = -centreY / across
            eastY = centreX / across
        } else {
            // At a pole every way is south; east is taken as the zero meridian's normal.
            eastX = 0.0
            eastY = 1.0
        }
        // North completes a right-handed east, north, outward frame: the outward point crossed with east.
        northX = -centreZ * eastY
        northY = centreZ * eastX
        northZ = centreX * eastY - centreY * eastX
    }

    /** The plane's x, kilometers east of the tangent point, of the unit vector [x], [y], [z]. */
    fun eastKm(x: Double, y: Double, z: Double): Double =
        twiceRadiusKm * (x * eastX + y * eastY) / (1.0 + x * centreX + y * centreY + z * centreZ)

    /** The plane's y, kilometers south of the tangent point, of the unit vector [x], [y], [z]. */
    fun southKm(x: Double, y: Double, z: Double): Double =
        -twiceRadiusKm * (x * northX + y * northY + z * northZ) / (1.0 + x * centreX + y * centreY + z * centreZ)

    /**
     * The map position, in map kilometers, of a point of the plane: x the one nearest [nearXKm] of
     * the positions a world's width apart, so a shape carried across the seam keeps its side of it.
     */
    fun mapPosition(eastKm: Double, southKm: Double, nearXKm: Double): Pair<Double, Double> {
        val distance = hypot(eastKm, southKm)
        val arc = 2.0 * atan(distance / twiceRadiusKm)
        val alongEast = if (distance > 0.0) eastKm / distance else 0.0
        val alongNorth = if (distance > 0.0) -southKm / distance else 0.0
        val x = cos(arc) * centreX + sin(arc) * (alongEast * eastX + alongNorth * northX)
        val y = cos(arc) * centreY + sin(arc) * (alongEast * eastY + alongNorth * northY)
        val z = cos(arc) * centreZ + sin(arc) * (alongNorth * northZ)
        val longitudeKm = atan2(y, x) * frame.radiusKm
        val mapX = nearXKm + frame.wrappedEastwardKm(longitudeKm - nearXKm)
        val mapY = acos(z.coerceIn(-1.0, 1.0)) / PI * frame.poleToPoleKm
        return mapX to mapY
    }

    companion object {
        /** The plane tangent at the direction [x], [y], [z] (normalized here). */
        fun at(frame: GridFrame, x: Double, y: Double, z: Double): LocalPlane {
            val length = sqrt(x * x + y * y + z * z)
            return LocalPlane(frame, x / length, y / length, z / length)
        }

        /** The plane tangent at a point of the map. */
        fun atMap(frame: GridFrame, xKm: Double, yKm: Double): LocalPlane {
            val point = DoubleArray(3)
            frame.unitVector(xKm, yKm, point)
            return at(frame, point[0], point[1], point[2])
        }

        /**
         * The plane tangent at the middle of the unit vectors in [vectors] from [from] to [to]
         * inclusive (indices wrapped by [count]): their mean, normalized. A set that spreads round
         * the whole sphere has no middle, and is laid at its first point.
         */
        fun atMiddleOf(frame: GridFrame, vectors: DoubleArray, from: Int, to: Int, count: Int): LocalPlane {
            var x = 0.0
            var y = 0.0
            var z = 0.0
            var index = from
            while (true) {
                val at = 3 * (index % count)
                x += vectors[at]
                y += vectors[at + 1]
                z += vectors[at + 2]
                if (index == to) break
                index++
            }
            if (x * x + y * y + z * z < 1e-12) {
                val at = 3 * (from % count)
                return at(frame, vectors[at], vectors[at + 1], vectors[at + 2])
            }
            return at(frame, x, y, z)
        }
    }
}
