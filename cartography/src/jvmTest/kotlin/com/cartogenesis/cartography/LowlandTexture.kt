package com.cartogenesis.cartography

import com.cartogenesis.worldgen.math.ComplexFft
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Biome
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The texture of a world's lowlands in the Satellite style, read the way Earth's reference was read
 * from a satellite composite, so the two can be held against each other class by class.
 *
 * Earth's side is `EarthLowlandTexture`: NASA's Blue Marble Next Generation base mosaic, resampled
 * by ground area to the worlds' grid at 1,024 rows, masked by the Copernicus Global Land Service's
 * land cover and by slope from NOAA's ETOPO 2022. This side reads a world's ground colors before
 * the relief shading, with the snow's share set to zero (Earth's figures are taken over its
 * snow-free months), on the same terms:
 *
 *  - **Linear light.** Each color's sRGB bytes are decoded by the sRGB transfer function, and the
 *    luminance is the relative luminance of linear light, `0.2126 R + 0.7152 G + 0.0722 B`.
 *  - **Lowland masks.** A class is a biome ([LowlandClass]) on ground no steeper than
 *    [LOWLAND_SLOPE_DEGREES], read as Earth's was: a central difference a cell each way, east-west
 *    over the row's own ground step, each component carried back to a 12 km baseline by the
 *    continents' Hurst exponent. Lakes are left out, as Earth's cells more than half water were.
 *  - **Windows square on the ground**, [SMALL_WINDOW_SAMPLES] and [LARGE_WINDOW_SAMPLES] samples
 *    of the equator's cell width a side, each row resampled by ground area over the class's cells
 *    alone; a sample counts where the class covers half of it, and a window where the class
 *    covers half its samples. Centers step a quarter window each way.
 *  - **Spectra of fractional contrast:** luminance over the window's class mean less one, a
 *    least-squares plane removed, a periodic Hann taper both ways, and a Fourier transform,
 *    normalized so its sum is the taper-weighted variance; read as root-mean-square contrast in
 *    octave bands.
 *  - **The dark share:** the share of class cells darker than [DARK_STEPS] below the median of the
 *    class's cells within [DARK_RADIUS_KM] of them on the ground. A dark share, not a wetland share.
 *
 * Spreads are the 16th, 50th and 84th percentiles across windows, as Earth's are.
 */
internal object LowlandTexture {

    /** The five lowland classes Earth's reference reads, each the biome a world classifies it as. */
    enum class LowlandClass(val label: String, val biome: Biome) {
        RAINFOREST("rainforest", Biome.TROPICAL_RAINFOREST),
        SAVANNA("savanna", Biome.SAVANNA),
        BOREAL("boreal", Biome.TAIGA),
        TUNDRA("tundra", Biome.TUNDRA),
        STEPPE("steppe", Biome.GRASSLAND)
    }

    /** The octave bands the contrast is read in, longest first, as wavelengths in kilometers. */
    val BANDS_KM: List<Pair<Double, Double>> = listOf(1_000.0 to 500.0, 500.0 to 250.0, 250.0 to 125.0, 125.0 to 62.5)

    /** The steepest ground a lowland is read on, in degrees over the 12 km baseline: Earth's mask. */
    const val LOWLAND_SLOPE_DEGREES = 1.0

    /** Earth's two windows, in samples a side: 64 is 1,252 km, 32 is 626 km. */
    const val LARGE_WINDOW_SAMPLES = 64
    const val SMALL_WINDOW_SAMPLES = 32

    /** The share of a sample, or of a window's samples, the class must cover for it to count. */
    const val COVERAGE_LEAST = 0.5

    /** The dark share's neighborhood, a 200 km window, and the fewest neighbors a median is taken over. */
    const val DARK_RADIUS_KM = 100.0
    const val DARK_FEWEST_NEIGHBORS = 8

    /** How far below the neighborhood's median a cell must be to count as dark; 0.10 is the headline. */
    val DARK_STEPS = doubleArrayOf(0.05, 0.10, 0.20)
    const val HEADLINE_DARK_STEP = 0.10

    /** The fewest of a window's own cells its dark share is taken over. */
    const val WINDOW_DARK_FEWEST_CELLS = 20

    /** The slope's baseline and the continents' Hurst exponent, as `SatelliteGround` reads slope. */
    private const val SLOPE_BASELINE_KM = 12.0
    private const val CONTINENTAL_HURST_EXPONENT = 0.66

    private const val METRES_PER_KM = 1_000.0
    private const val DEGREES_PER_RADIAN = 180.0 / PI

    /** Three percentiles across windows: the 16th, the median and the 84th. */
    class Spread(val low: Double, val median: Double, val high: Double) {
        override fun toString(): String = "%.4f (%.4f-%.4f)".format(median, low, high)
    }

    /** One class of one world as read. */
    class Reading(
        val lowlandClass: LowlandClass,
        val cells: Int,
        val meanLinearRgb: DoubleArray,
        val meanLuminance: Double,
        /** The share of all class cells that are dark, at each of [DARK_STEPS]. */
        val darkShareOfCells: DoubleArray,
        val smallWindows: Int,
        val largeWindows: Int,
        /** Root-mean-square contrast per band of [BANDS_KM], across the small windows; null for a band longer than they resolve. */
        val smallBands: List<Spread?>,
        val largeBands: List<Spread?>,
        val smallDarkShare: Spread?,
        /** Every small window's band contrasts and dark share, so several worlds can be pooled. */
        val smallWindowBands: List<DoubleArray>,
        val smallWindowDarkShares: List<Double>,
        /** Every large window's band contrasts, for the longest band. */
        val largeWindowBands: List<DoubleArray>
    ) {
        val meanHex: String get() = hexOf(meanLinearRgb)
    }

    /**
     * The linear luminance of every land cell's ground in [surface], with the snow's share set to
     * zero and before the relief; NaN at sea and on lakes.
     */
    fun luminanceOf(world: WorldMap, surface: SatelliteSurface): DoubleArray {
        val land = world.sea.isLand
        val lakes = world.rivers.lakes
        val snowless = withoutSnow(surface)
        return DoubleArray(land.size) { cell ->
            if (!land[cell] || lakes.isLake(cell)) {
                Double.NaN
            } else {
                luminanceOfColor(SatelliteGround.groundColor(snowless, cell))
            }
        }
    }

    /** The ground color of each land cell with its snow taken off, packed ARGB; 0 at sea. */
    fun snowFreeColors(world: WorldMap, surface: SatelliteSurface): IntArray {
        val bare = withoutSnow(surface)
        val land = world.sea.isLand
        return IntArray(land.size) { cell -> if (land[cell]) SatelliteGround.groundColor(bare, cell) else 0 }
    }

    private fun withoutSnow(surface: SatelliteSurface): SatelliteSurface {
        val climate = IntArray(surface.climate.size) { surface.climate[it] and SNOW_BYTE_CLEARED }
        return surface.withClimate(climate)
    }

    /** The climate word with its third byte, the snow's share, cleared. */
    private const val SNOW_BYTE_CLEARED = 0xFF00FFFF.toInt()

    fun linearOfByte(value: Int): Double {
        val unit = value / 255.0
        return if (unit <= 0.04045) unit / 12.92 else ((unit + 0.055) / 1.055).pow(2.4)
    }

    fun byteOfLinear(linear: Double): Int {
        val clamped = linear.coerceIn(0.0, 1.0)
        val unit = if (clamped <= 0.0031308) 12.92 * clamped else 1.055 * clamped.pow(1.0 / 2.4) - 0.055
        return (unit * 255.0).roundToInt()
    }

    fun luminanceOfColor(argb: Int): Double =
        0.2126 * linearOfByte((argb shr 16) and 0xFF) + 0.7152 * linearOfByte((argb shr 8) and 0xFF) +
            0.0722 * linearOfByte(argb and 0xFF)

    fun hexOf(linearRgb: DoubleArray): String =
        "#%02X%02X%02X".format(byteOfLinear(linearRgb[0]), byteOfLinear(linearRgb[1]), byteOfLinear(linearRgb[2]))

    /**
     * Slope in degrees as Earth's reference read ETOPO: a central difference one cell each way,
     * east-west over the row's ground step, each component carried back to the 12 km baseline by
     * its own measured baseline. Altitude is the land's height above the shoreline; sea reads 0.
     */
    fun groundSlopeDegrees(world: WorldMap): DoubleArray {
        val frame = GroundFrame.of(world.config)
        val across = world.width
        val down = world.height
        val land = world.sea.isLand
        val relative = world.sea.relativeElevation.data
        val highest = world.config.scale.highestLandMetres
        fun altitude(column: Int, row: Int): Double {
            val wrapped = ((column % across) + across) % across
            val cell = row * across + wrapped
            return if (land[cell]) relative[cell].toDouble() * highest else 0.0
        }
        val northSouthKm = frame.cellHeightKm
        val northSouthCarry = (2.0 * northSouthKm / SLOPE_BASELINE_KM).pow(1.0 - CONTINENTAL_HURST_EXPONENT)
        val slope = DoubleArray(land.size)
        for (row in 0 until down) {
            val eastWestKm = frame.eastWestStepKm[row]
            val eastWestCarry = (2.0 * eastWestKm / SLOPE_BASELINE_KM).pow(1.0 - CONTINENTAL_HURST_EXPONENT)
            for (column in 0 until across) {
                val east = (altitude(column + 1, row) - altitude(column - 1, row)) / (2.0 * eastWestKm * METRES_PER_KM)
                val south = if (row in 1 until down - 1) {
                    (altitude(column, row + 1) - altitude(column, row - 1)) / (2.0 * northSouthKm * METRES_PER_KM)
                } else 0.0
                slope[row * across + column] =
                    atan(hypot(east * eastWestCarry, south * northSouthCarry)) * DEGREES_PER_RADIAN
            }
        }
        return slope
    }

    /** Where a class is read: its biome, on land that is not lake, no steeper than [LOWLAND_SLOPE_DEGREES]. */
    fun classMask(world: WorldMap, lowlandClass: LowlandClass, slopeDegrees: DoubleArray, luminance: DoubleArray): BooleanArray =
        BooleanArray(luminance.size) { cell ->
            !luminance[cell].isNaN() && world.climate.biome[cell] == lowlandClass.biome &&
                slopeDegrees[cell] <= LOWLAND_SLOPE_DEGREES
        }

    /**
     * The grassland cells the owner's floor of readability is held on: open herbaceous cover
     * outside the desert and tundra classes, which is the steppe's and the savanna's lowland cells
     * ([classMask]: their biomes, on ground no steeper than [LOWLAND_SLOPE_DEGREES], lakes left
     * out), read with the snow's share at zero and before the relief, as every class here is.
     */
    fun grasslandMask(world: WorldMap, slopeDegrees: DoubleArray, luminance: DoubleArray): BooleanArray {
        val steppe = classMask(world, LowlandClass.STEPPE, slopeDegrees, luminance)
        val savanna = classMask(world, LowlandClass.SAVANNA, slopeDegrees, luminance)
        return BooleanArray(luminance.size) { steppe[it] || savanna[it] }
    }

    /** One world's grassland cells and their mean linear luminance, weighted by each cell's ground area. */
    class GrasslandReading(val cells: Int, val meanLuminance: Double)

    /** [world]'s grassland ([grasslandMask]) read off [surface]: the area-weighted mean luminance the floor is held to. */
    fun grassland(world: WorldMap, surface: SatelliteSurface): GrasslandReading {
        val luminance = luminanceOf(world, surface)
        val mask = grasslandMask(world, groundSlopeDegrees(world), luminance)
        val frame = GroundFrame.of(world.config)
        var weighted = 0.0
        var area = 0.0
        var cells = 0
        for (cell in mask.indices) {
            if (!mask[cell]) continue
            val groundSquareKm = frame.eastWestStepKm[cell / world.width] * frame.cellHeightKm
            weighted += groundSquareKm * luminance[cell]
            area += groundSquareKm
            cells++
        }
        return GrasslandReading(cells, if (area > 0.0) weighted / area else Double.NaN)
    }

    /** The linear luminance of the owner's grassland floor, [SatelliteGround.GRASSLAND_READABILITY_FLOOR]. */
    val GRASSLAND_FLOOR_LUMINANCE: Double get() = luminanceOfColor(SatelliteGround.GRASSLAND_READABILITY_FLOOR)

    /** Every class of [world]'s Satellite ground, read; classes with no cells are left out. */
    fun read(
        world: WorldMap,
        surface: SatelliteSurface = SatelliteGround.of(world),
        classes: Collection<LowlandClass> = LowlandClass.entries
    ): List<Reading> = read(world, snowFreeColors(world, surface), classes)

    /** The [classes] of [world] read off ground [colors] drawn some other way, packed ARGB a cell; sea and lakes are left out. */
    fun read(world: WorldMap, colors: IntArray, classes: Collection<LowlandClass> = LowlandClass.entries): List<Reading> {
        val lakes = world.rivers.lakes
        val luminance = DoubleArray(colors.size) { cell ->
            if (!world.sea.isLand[cell] || lakes.isLake(cell)) Double.NaN else luminanceOfColor(colors[cell])
        }
        val slope = groundSlopeDegrees(world)
        return classes.mapNotNull { lowlandClass ->
            val mask = classMask(world, lowlandClass, slope, luminance)
            if (mask.none { it }) null else readClass(world, lowlandClass, mask, luminance, colors)
        }
    }

    private fun readClass(
        world: WorldMap,
        lowlandClass: LowlandClass,
        mask: BooleanArray,
        luminance: DoubleArray,
        colors: IntArray
    ): Reading {
        val frame = GroundFrame.of(world.config)
        val cells = mask.count { it }
        val meanRgb = DoubleArray(3)
        for (cell in mask.indices) {
            if (!mask[cell]) continue
            meanRgb[0] += linearOfByte((colors[cell] shr 16) and 0xFF)
            meanRgb[1] += linearOfByte((colors[cell] shr 8) and 0xFF)
            meanRgb[2] += linearOfByte(colors[cell] and 0xFF)
        }
        for (channel in 0..2) meanRgb[channel] /= cells
        val meanLuminance = 0.2126 * meanRgb[0] + 0.7152 * meanRgb[1] + 0.0722 * meanRgb[2]

        val medians = neighborhoodMedians(frame, mask, luminance)
        val darkOfCells = DoubleArray(DARK_STEPS.size) { index ->
            var dark = 0
            var counted = 0
            for (cell in mask.indices) {
                val median = medians[cell]
                if (median.isNaN()) continue
                counted++
                if (luminance[cell] < (1.0 - DARK_STEPS[index]) * median) dark++
            }
            if (counted > 0) dark.toDouble() / counted else Double.NaN
        }
        val dark = BooleanArray(mask.size) { cell ->
            !medians[cell].isNaN() && luminance[cell] < (1.0 - HEADLINE_DARK_STEP) * medians[cell]
        }
        val counted = BooleanArray(mask.size) { !medians[it].isNaN() }

        val small = windowsOf(frame, mask, luminance, dark, counted, SMALL_WINDOW_SAMPLES)
        val large = windowsOf(frame, mask, luminance, dark, counted, LARGE_WINDOW_SAMPLES)
        fun bands(windows: List<WindowReading>, samples: Int): List<Spread?> = BANDS_KM.indices.map { band ->
            val longestKm = BANDS_KM[band].first
            if (windows.isEmpty() || longestKm > samples * frame.cellWidthKm) null
            else spreadOf(windows.map { sqrt(it.bandVariance[band]) })
        }
        val darkShares = small.mapNotNull { it.darkShare }
        return Reading(
            lowlandClass, cells, meanRgb, meanLuminance, darkOfCells, small.size, large.size,
            bands(small, SMALL_WINDOW_SAMPLES), bands(large, LARGE_WINDOW_SAMPLES),
            if (darkShares.isEmpty()) null else spreadOf(darkShares),
            small.map { window -> DoubleArray(BANDS_KM.size) { sqrt(window.bandVariance[it]) } },
            darkShares,
            large.map { window -> DoubleArray(BANDS_KM.size) { sqrt(window.bandVariance[it]) } }
        )
    }

    /**
     * Each [mask] cell's fractional contrast against its neighborhood, luminance over the median of
     * the class's cells within [DARK_RADIUS_KM] less one, as Earth's plains were read; NaN off the
     * mask and where the neighborhood is too thin.
     */
    fun contrastOf(world: WorldMap, mask: BooleanArray, luminance: DoubleArray): DoubleArray {
        val medians = neighborhoodMedians(GroundFrame.of(world.config), mask, luminance)
        return DoubleArray(mask.size) { cell ->
            if (!mask[cell] || medians[cell].isNaN()) Double.NaN else luminance[cell] / medians[cell] - 1.0
        }
    }

    private class WindowReading(val bandVariance: DoubleArray, val darkShare: Double?)

    /**
     * The median luminance of the class's cells within [DARK_RADIUS_KM] of each class cell on the
     * ground, NaN where fewer than [DARK_FEWEST_NEIGHBORS] are: the reference's disc, rows a cell's
     * height apart and each row's reach by its own east-west step.
     */
    private fun neighborhoodMedians(frame: GroundFrame, mask: BooleanArray, luminance: DoubleArray): DoubleArray {
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val reachRows = floor(DARK_RADIUS_KM / frame.cellHeightKm).toInt()
        val medians = DoubleArray(mask.size) { Double.NaN }
        val values = DoubleArray((2 * reachRows + 1) * across)
        for (cell in mask.indices) {
            if (!mask[cell]) continue
            val row = cell / across
            val column = cell % across
            var count = 0
            for (rowOffset in -reachRows..reachRows) {
                val sourceRow = row + rowOffset
                if (sourceRow < 0 || sourceRow >= down) continue
                val downKm = rowOffset * frame.cellHeightKm
                val halfKm = sqrt(max(DARK_RADIUS_KM * DARK_RADIUS_KM - downKm * downKm, 0.0))
                val reachColumns = min(floor(halfKm / frame.eastWestStepKm[sourceRow]).toInt(), across / 2 - 1)
                for (columnOffset in -reachColumns..reachColumns) {
                    val sourceColumn = ((column + columnOffset) % across + across) % across
                    val source = sourceRow * across + sourceColumn
                    if (mask[source]) values[count++] = luminance[source]
                }
            }
            if (count >= DARK_FEWEST_NEIGHBORS) medians[cell] = medianOf(values, count)
        }
        return medians
    }

    private fun medianOf(values: DoubleArray, count: Int): Double {
        val sorted = values.copyOf(count)
        sorted.sort()
        return if (count % 2 == 1) sorted[count / 2] else 0.5 * (sorted[count / 2 - 1] + sorted[count / 2])
    }

    /**
     * Every window of [samples] a side that the class fills half of, over the whole world: centers
     * a quarter window apart down the rows and along each row on the ground, as the reference
     * steps them across its regions.
     */
    private fun windowsOf(
        frame: GroundFrame,
        mask: BooleanArray,
        luminance: DoubleArray,
        dark: BooleanArray,
        counted: BooleanArray,
        samples: Int
    ): List<WindowReading> {
        val stepSamples = samples / 4
        val readings = ArrayList<WindowReading>()
        var centerRow = samples / 2
        while (centerRow + samples / 2 <= frame.cellsDown) {
            val latitudeDegrees = 90.0 - (centerRow + 0.5) * 180.0 / frame.cellsDown
            val sampleDegrees = sampleLongitudeDegrees(frame, latitudeDegrees)
            // A window wider than half the parallel it sits on is not square on the ground.
            if (samples * sampleDegrees < 180.0) {
                val stepDegrees = stepSamples * sampleDegrees
                var centerLongitude = -180.0 + stepDegrees / 2.0
                while (centerLongitude < 180.0) {
                    readWindow(frame, mask, luminance, dark, counted, samples, centerRow, centerLongitude)?.let(readings::add)
                    centerLongitude += stepDegrees
                }
            }
            centerRow += stepSamples
        }
        return readings
    }

    /** How many degrees of longitude one sample spans on the ground at a latitude: the equator's cell width. */
    private fun sampleLongitudeDegrees(frame: GroundFrame, latitudeDegrees: Double): Double =
        frame.cellWidthKm / (frame.radiusKm * cos(latitudeDegrees / DEGREES_PER_RADIAN)) * DEGREES_PER_RADIAN

    private fun readWindow(
        frame: GroundFrame,
        mask: BooleanArray,
        luminance: DoubleArray,
        dark: BooleanArray,
        counted: BooleanArray,
        samples: Int,
        centerRow: Int,
        centerLongitude: Double
    ): WindowReading? {
        val across = frame.cellsAcross
        val degreesPerColumn = 360.0 / across
        val sampled = DoubleArray(samples * samples)
        val covered = BooleanArray(samples * samples)
        val firstRow = centerRow - samples / 2
        for (windowRow in 0 until samples) {
            val row = firstRow + windowRow
            if (row < 0 || row >= frame.cellsDown) continue
            val latitude = 90.0 - (row + 0.5) * 180.0 / frame.cellsDown
            val sampleDegrees = sampleLongitudeDegrees(frame, latitude)
            val westEdge = centerLongitude - samples / 2.0 * sampleDegrees
            val firstColumn = floor((westEdge + 180.0) / degreesPerColumn).toInt() - 1
            val lastColumn = ceil((westEdge + samples * sampleDegrees + 180.0) / degreesPerColumn).toInt() + 1
            for (sample in 0 until samples) {
                val sampleWest = westEdge + sample * sampleDegrees
                val sampleEast = sampleWest + sampleDegrees
                var overlapTotal = 0.0
                var overlapClass = 0.0
                var weighted = 0.0
                for (column in firstColumn..lastColumn) {
                    val columnWest = -180.0 + column * degreesPerColumn
                    val overlap = min(sampleEast, columnWest + degreesPerColumn) - max(sampleWest, columnWest)
                    if (overlap <= 0.0) continue
                    overlapTotal += overlap
                    val cell = row * across + ((column % across) + across) % across
                    if (!mask[cell]) continue
                    overlapClass += overlap
                    weighted += overlap * luminance[cell]
                }
                val index = windowRow * samples + sample
                if (overlapClass > 0.0) sampled[index] = weighted / overlapClass
                covered[index] = overlapTotal > 0.0 && overlapClass / overlapTotal >= COVERAGE_LEAST
            }
        }
        if (covered.count { it } < COVERAGE_LEAST * samples * samples) return null
        val bandVariance = bandVariances(sampled, covered, samples, frame.cellWidthKm)

        // The window's dark share over its own class cells: its rows, and the longitudes within
        // half its width of the center on the row the center sits on.
        val centerLatitude = 90.0 - (centerRow + 0.5) * 180.0 / frame.cellsDown
        val halfLongitude = samples / 2.0 * sampleLongitudeDegrees(frame, centerLatitude)
        var darkCells = 0
        var countedCells = 0
        for (windowRow in 0 until samples) {
            val row = firstRow + windowRow
            if (row < 0 || row >= frame.cellsDown) continue
            for (column in 0 until across) {
                val longitude = -180.0 + (column + 0.5) * degreesPerColumn
                val offset = ((longitude - centerLongitude + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
                if (kotlin.math.abs(offset) > halfLongitude) continue
                val cell = row * across + column
                if (!counted[cell]) continue
                countedCells++
                if (dark[cell]) darkCells++
            }
        }
        val darkShare = if (countedCells > WINDOW_DARK_FEWEST_CELLS) darkCells.toDouble() / countedCells else null
        return WindowReading(bandVariance, darkShare)
    }

    /**
     * The window's variance of fractional contrast in each band of [BANDS_KM]: the luminance over
     * its mean less one, a plane removed by least squares, a periodic Hann taper, and the power
     * normalized so its sum over every wavenumber is the taper-weighted variance.
     */
    fun bandVariances(sampled: DoubleArray, covered: BooleanArray, samples: Int, spacingKm: Double): DoubleArray {
        var mean = 0.0
        var coveredCount = 0
        for (index in sampled.indices) if (covered[index]) { mean += sampled[index]; coveredCount++ }
        mean /= coveredCount
        val contrast = DoubleArray(sampled.size)
        for (index in sampled.indices) if (covered[index]) contrast[index] = sampled[index] / mean - 1.0
        removePlane(contrast, covered, samples, spacingKm)

        val taper = DoubleArray(samples) { 0.5 - 0.5 * cos(2.0 * PI * it / samples) }
        val real = DoubleArray(samples * samples)
        val imaginary = DoubleArray(samples * samples)
        var taperSquaredOverCovered = 0.0
        for (row in 0 until samples) for (column in 0 until samples) {
            val index = row * samples + column
            val weight = taper[row] * taper[column]
            real[index] = if (covered[index]) weight * contrast[index] else 0.0
            if (covered[index]) taperSquaredOverCovered += weight * weight
        }
        fourier2d(real, imaginary, samples)
        val normalization = samples.toDouble() * samples * taperSquaredOverCovered
        val variance = DoubleArray(BANDS_KM.size)
        for (row in 0 until samples) for (column in 0 until samples) {
            val index = row * samples + column
            val power = (real[index] * real[index] + imaginary[index] * imaginary[index]) / normalization
            val cyclesPerKm = hypot(frequency(column, samples, spacingKm), frequency(row, samples, spacingKm))
            for (band in BANDS_KM.indices) {
                val (longestKm, shortestKm) = BANDS_KM[band]
                if (cyclesPerKm >= 1.0 / longestKm && cyclesPerKm < 1.0 / shortestKm) variance[band] += power
            }
        }
        return variance
    }

    /** numpy's `fftfreq`: the frequency of bin [index] of [samples], in cycles per kilometer. */
    private fun frequency(index: Int, samples: Int, spacingKm: Double): Double {
        val signed = if (index < (samples + 1) / 2) index else index - samples
        return signed / (samples * spacingKm)
    }

    private fun removePlane(contrast: DoubleArray, covered: BooleanArray, samples: Int, spacingKm: Double) {
        // The normal equations of a + b x + c y over the covered samples, solved by Cramer's rule.
        val sums = DoubleArray(9)
        val right = DoubleArray(3)
        for (row in 0 until samples) for (column in 0 until samples) {
            val index = row * samples + column
            if (!covered[index]) continue
            val basis = doubleArrayOf(1.0, column * spacingKm, row * spacingKm)
            for (i in 0..2) {
                right[i] += basis[i] * contrast[index]
                for (j in 0..2) sums[i * 3 + j] += basis[i] * basis[j]
            }
        }
        val coefficients = solve3(sums, right)
        for (row in 0 until samples) for (column in 0 until samples) {
            val index = row * samples + column
            if (covered[index]) {
                contrast[index] -= coefficients[0] + coefficients[1] * column * spacingKm + coefficients[2] * row * spacingKm
            }
        }
    }

    private fun solve3(matrix: DoubleArray, right: DoubleArray): DoubleArray {
        fun determinant(m: DoubleArray): Double =
            m[0] * (m[4] * m[8] - m[5] * m[7]) - m[1] * (m[3] * m[8] - m[5] * m[6]) + m[2] * (m[3] * m[7] - m[4] * m[6])
        val whole = determinant(matrix)
        if (kotlin.math.abs(whole) < 1e-300) return DoubleArray(3)
        return DoubleArray(3) { column ->
            val replaced = matrix.copyOf()
            for (row in 0..2) replaced[row * 3 + column] = right[row]
            determinant(replaced) / whole
        }
    }

    private fun fourier2d(real: DoubleArray, imaginary: DoubleArray, samples: Int) {
        val plan = ComplexFft(samples)
        val lineReal = DoubleArray(samples)
        val lineImaginary = DoubleArray(samples)
        for (row in 0 until samples) {
            for (column in 0 until samples) { lineReal[column] = real[row * samples + column]; lineImaginary[column] = imaginary[row * samples + column] }
            plan.forward(lineReal, lineImaginary)
            for (column in 0 until samples) { real[row * samples + column] = lineReal[column]; imaginary[row * samples + column] = lineImaginary[column] }
        }
        for (column in 0 until samples) {
            for (row in 0 until samples) { lineReal[row] = real[row * samples + column]; lineImaginary[row] = imaginary[row * samples + column] }
            plan.forward(lineReal, lineImaginary)
            for (row in 0 until samples) { real[row * samples + column] = lineReal[row]; imaginary[row * samples + column] = lineImaginary[row] }
        }
    }

    /** numpy's default percentile, linear between the two nearest ranks. */
    fun percentile(values: List<Double>, percent: Double): Double {
        val sorted = values.sorted()
        if (sorted.size == 1) return sorted[0]
        val position = percent / 100.0 * (sorted.size - 1)
        val lower = floor(position).toInt()
        val upper = min(lower + 1, sorted.size - 1)
        return sorted[lower] + (sorted[upper] - sorted[lower]) * (position - lower)
    }

    fun spreadOf(values: List<Double>): Spread =
        Spread(percentile(values, 16.0), percentile(values, 50.0), percentile(values, 84.0))

    /** For a reader's table: the band's label as Earth's CSV writes it, shortest first. */
    fun bandLabel(band: Int): String {
        val (longestKm, shortestKm) = BANDS_KM[band]
        fun km(value: Double) = if (value == floor(value)) "%.0f".format(value) else "%s".format(value)
        return "${km(shortestKm)}-${km(longestKm)} km"
    }
}
