package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundDiscMean
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A shield's relief by wavelength: one instrument, read the same way on a generated world and on
 * Earth's shields on ETOPO5 (docs/DESIGN_LEDGER.md, CP2).
 *
 * **The windows.** Earth's shields are read in TH1-1c's nine boxes ([EARTH_BOXES]), drawn inside
 * shields; a world's in its craton interiors. On both sides windows of the same ground extents, the
 * nine boxes' and a square of the craton's flexural wavelength ([windowSizes]), are placed by one
 * rule ([placeWindows]) in one kind of mask: the admitted cells, and a containment index no window
 * may cross (Earth's box, a world's continent). So each size is a population of windows on each
 * side, and each size is compared with Earth's windows of that size alone: a small window
 * truncates the long band, but it truncates Earth's the same.
 *
 * **The blur.** Each window, Earth's and a world's, is parted at two scales by disc means on the
 * ground ([GroundDiscMean]) masked to the window's own admitted cells and nothing beyond its edge:
 * the texture, finer than [TEXTURE_WINDOW_KM] (`TectonicsConfig.textureCornerKm`); the held band,
 * between that and the craton's flexural wavelength, the relief a stiff plate holds up; and the long
 * band, broader than the wavelength, the relief the mantle carries. The windows are diameters. Each
 * is one disc, so the bands overlap: the scales are chosen, not sharp cuts, which is why the bands
 * are read at other scales beside them. Each window is de-meaned about its own area-weighted mean.
 *
 * **The long band's sampling.** A disc of the long band's diameter inside a window whose admitted
 * cells cannot hold one whole is cut by the window's edge or its holes, and its normalized mean is
 * then the window's own trend at the wavelength, not the band ([holdsWholeDisc]); that is read too,
 * since it is truncated alike on both sides, and named so in print.
 */
internal object ShieldBands {

    /**
     * The texture's corner, km: the generation's own (`TectonicsConfig.textureCornerKm`), so the
     * held band starts where the stage's shape starts.
     */
    const val TEXTURE_WINDOW_KM = 200.0

    /**
     * Three bands of an elevation field, meters, one entry per cell, row-major: [texture] finer than
     * the short window, [held] between the windows, [long] the long window's mean itself. They sum
     * to the elevation on the mask and are zero elsewhere.
     */
    class Bands(val texture: DoubleArray, val held: DoubleArray, val long: DoubleArray)

    /**
     * [elevationMetres] parted at [TEXTURE_WINDOW_KM] and [longWindowKm], each the diameter of a disc
     * mean on the ground over [mask]'s cells ([GroundDiscMean.maskedMean]).
     */
    fun bandsAt(config: WorldGenConfig, elevationMetres: DoubleArray, mask: BooleanArray, longWindowKm: Double): Bands {
        val frame = GroundFrame.of(config)
        val short = GroundDiscMean(frame, TEXTURE_WINDOW_KM / 2.0).maskedMean(elevationMetres, mask)
        val long = GroundDiscMean(frame, longWindowKm / 2.0).maskedMean(elevationMetres, mask)
        val texture = DoubleArray(elevationMetres.size) { if (mask[it]) elevationMetres[it] - short[it] else 0.0 }
        val held = DoubleArray(elevationMetres.size) { if (mask[it]) short[it] - long[it] else 0.0 }
        val longBand = DoubleArray(elevationMetres.size) { if (mask[it]) long[it] else 0.0 }
        return Bands(texture, held, longBand)
    }

    /**
     * A group's spreads, meters: the area-weighted standard deviation of the elevation and of each
     * band over the group's cells, each about its own mean over the group, and the group's area.
     */
    class Spread(val areaKm2: Double, val total: Double, val texture: Double, val held: Double, val long: Double)

    /**
     * The spreads of [elevationMetres] and [bands] over each group [group] names, a cell's group its
     * entry there and -1 for none; each cell weighs the cosine of its latitude.
     */
    fun spreadsByGroup(config: WorldGenConfig, elevationMetres: DoubleArray, bands: Bands, group: IntArray): Map<Int, Spread> {
        val fields = listOf(elevationMetres, bands.texture, bands.held, bands.long)
        val weight = HashMap<Int, Double>()
        val sums = HashMap<Int, DoubleArray>()
        val squares = HashMap<Int, DoubleArray>()
        for (cell in group.indices) {
            val id = group[cell]
            if (id < 0) continue
            val cellWeight = cos(PI / 2 - (cell / config.width + 0.5) / config.height * PI)
            weight.merge(id, cellWeight, Double::plus)
            val sum = sums.getOrPut(id) { DoubleArray(fields.size) }
            val square = squares.getOrPut(id) { DoubleArray(fields.size) }
            for (index in fields.indices) {
                val value = fields[index][cell]
                sum[index] += cellWeight * value
                square[index] += cellWeight * value * value
            }
        }
        val cellKm2 = config.cellWidthKm * config.cellHeightKm
        return weight.keys.associateWith { id ->
            val total = weight.getValue(id)
            val spreads = DoubleArray(fields.size) { index ->
                val mean = sums.getValue(id)[index] / total
                sqrt(maxOf(0.0, squares.getValue(id)[index] / total - mean * mean))
            }
            Spread(total * cellKm2, spreads[0], spreads[1], spreads[2], spreads[3])
        }
    }

    /**
     * One window's spreads: [elevationMeters] parted by disc means masked to [cells] alone at
     * [TEXTURE_WINDOW_KM] and [longWindowKm], each band about the window's own area-weighted mean.
     */
    fun windowSpread(config: WorldGenConfig, elevationMeters: DoubleArray, cells: IntArray, longWindowKm: Double): Spread {
        val frame = GroundFrame.of(config)
        val mask = BooleanArray(frame.cellCount).also { for (cell in cells) it[cell] = true }
        val short = GroundDiscMean(frame, TEXTURE_WINDOW_KM / 2.0).maskedMeanAt(elevationMeters, mask, cells)
        val long = GroundDiscMean(frame, longWindowKm / 2.0).maskedMeanAt(elevationMeters, mask, cells)
        val bands = Bands(DoubleArray(frame.cellCount), DoubleArray(frame.cellCount), DoubleArray(frame.cellCount))
        val group = IntArray(frame.cellCount) { -1 }
        for ((index, cell) in cells.withIndex()) {
            bands.texture[cell] = elevationMeters[cell] - short[index]
            bands.held[cell] = short[index] - long[index]
            bands.long[cell] = long[index]
            group[cell] = 0
        }
        return spreadsByGroup(config, elevationMeters, bands, group).getValue(0)
    }

    /**
     * Several groups pooled as one, each still about its own mean: the area-weighted mean of their
     * variances, so offsets between the groups are not counted. How a size's windows are pooled, on
     * Earth and on a world.
     */
    fun pooledAboutEachMean(groups: List<Spread>): Spread {
        val area = groups.sumOf { it.areaKm2 }
        fun pooled(of: (Spread) -> Double) = sqrt(groups.sumOf { it.areaKm2 * of(it) * of(it) } / area)
        return Spread(area, pooled { it.total }, pooled { it.texture }, pooled { it.held }, pooled { it.long })
    }

    /**
     * Figures read in windows of several of Earth's box sizes, pooled under Earth's own mixture of
     * them: each size's figure weighs its box's admitted area on Earth ([ShieldBox.earthAreaKm2]),
     * whatever ground the windows of that size cover, and a size with no figure drops out with its
     * weight. The pooled spread is the root of the weighted mean variance. NaN where no size has one.
     */
    fun frozenMixture(figures: Map<ShieldBox, Double>): Double {
        val weight = figures.keys.sumOf { it.earthAreaKm2 }
        if (weight <= 0.0) return Double.NaN
        return sqrt(figures.entries.sumOf { (box, figure) -> box.earthAreaKm2 * figure * figure } / weight)
    }

    /** The median of [values], the mean of the middle two where there are an even number. */
    fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        return (sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2.0
    }

    /**
     * The sampling distribution of the median of [draws] values drawn with replacement from
     * [values], each equally likely: every median it can take with its probability, ascending.
     * Enumerated exactly over the draws' count patterns, each weighed by its multinomial
     * coefficient, so no sampling noise enters a bar read off it.
     */
    fun medianOfDraws(values: List<Double>, draws: Int): List<Pair<Double, Double>> {
        val sorted = values.sorted()
        val probabilities = HashMap<Double, Double>()
        val counts = IntArray(sorted.size)
        val logFactorial = DoubleArray(draws + 1).also { for (n in 1..draws) it[n] = it[n - 1] + ln(n.toDouble()) }
        val logEach = -draws * ln(sorted.size.toDouble())
        fun valueAt(rank: Int): Double {
            var passed = 0
            for (index in sorted.indices) {
                passed += counts[index]
                if (rank < passed) return sorted[index]
            }
            return sorted.last()
        }
        fun fill(index: Int, left: Int) {
            if (index == sorted.size - 1) {
                counts[index] = left
                var logWeight = logFactorial[draws] + logEach
                for (count in counts) logWeight -= logFactorial[count]
                val median = (valueAt((draws - 1) / 2) + valueAt(draws / 2)) / 2.0
                probabilities.merge(median, exp(logWeight), Double::plus)
                return
            }
            for (count in 0..left) {
                counts[index] = count
                fill(index + 1, left - count)
            }
        }
        fill(0, draws)
        return probabilities.entries.sortedBy { it.key }.map { it.key to it.value }
    }

    /** The smallest value of [distribution] (value to probability, ascending) at which its cumulative probability reaches [share]. */
    fun quantile(distribution: List<Pair<Double, Double>>, share: Double): Double {
        var cumulative = 0.0
        for ((value, probability) in distribution) {
            cumulative += probability
            if (cumulative >= share - QUANTILE_ROUNDING) return value
        }
        return distribution.last().first
    }

    /** The probability [distribution] puts at or beyond [value] on [value]'s side of its median. */
    fun tailProbability(distribution: List<Pair<Double, Double>>, value: Double): Double {
        val middle = quantile(distribution, 0.5)
        return if (value >= middle) distribution.filter { it.first >= value - QUANTILE_ROUNDING }.sumOf { it.second }
        else distribution.filter { it.first <= value + QUANTILE_ROUNDING }.sumOf { it.second }
    }

    /** What a cumulative probability or a median summed in double may be off by and still count as reaching its mark. */
    private const val QUANTILE_ROUNDING = 1e-9

    /**
     * One of TH1-1c's shield and platform boxes on Earth: its continent, its edges in degrees north
     * and east (0 to 360), and the ground inside it that the instrument admits on Earth, km² (the
     * crust above the 2,000 m isobath beyond 400 km of it, ETOPO5 at 512 rows).
     */
    class ShieldBox(
        val name: String,
        val continent: String,
        val southDegrees: Double,
        val northDegrees: Double,
        val westDegrees: Double,
        val eastDegrees: Double,
        val earthAreaKm2: Double
    ) {
        private val centerLatitudeRadians = (southDegrees + northDegrees) / 2.0 * PI / 180.0

        /** The box's north-south extent on a planet of [radiusKm], km. */
        fun latitudeSpanKm(radiusKm: Double): Double = (northDegrees - southDegrees) * PI / 180.0 * radiusKm

        /** The box's east-west extent at its own center latitude, km. */
        fun groundWidthKm(radiusKm: Double): Double = (eastDegrees - westDegrees) * PI / 180.0 * radiusKm * cos(centerLatitudeRadians)

        /** Whether [cellLatitudeDegrees] and [cellLongitudeDegreesEast] lie inside the box, its edges included. */
        fun holds(cellLatitudeDegrees: Double, cellLongitudeDegreesEast: Double): Boolean =
            cellLatitudeDegrees >= southDegrees && cellLatitudeDegrees <= northDegrees &&
                cellLongitudeDegreesEast >= westDegrees && cellLongitudeDegreesEast <= eastDegrees
    }

    /**
     * TH1-1c's nine shield and platform boxes, each with the ground ETOPO5 averaged onto 512 rows
     * admits inside it (docs/DESIGN_LEDGER.md, TH1-1c and CP2). Fennoscandia's and the Russian
     * Platform's overlap between 28 and 35 degrees east and 58 and 62 north; [earthGround] gives each
     * of those cells to the box listed first.
     */
    val EARTH_BOXES: List<ShieldBox> = listOf(
        ShieldBox("Canadian Shield", "North America", 48.0, 64.0, 255.0, 295.0, 4.32e6),
        ShieldBox("Fennoscandia", "Europe", 58.0, 70.0, 12.0, 35.0, 1.30e6),
        ShieldBox("Russian Platform", "Europe", 48.0, 62.0, 28.0, 55.0, 2.60e6),
        ShieldBox("West Siberia", "Asia", 55.0, 68.0, 65.0, 85.0, 1.55e6),
        ShieldBox("West African craton", "Africa", 8.0, 26.0, 345.0, 360.0, 2.75e6),
        ShieldBox("Yilgarn-Pilbara", "Australia", -34.0, -20.0, 115.0, 125.0, 1.02e6),
        ShieldBox("Guiana-Amazonia", "South America", -12.0, 6.0, 295.0, 310.0, 3.07e6),
        ShieldBox("Dharwar", "Asia", 12.0, 20.0, 75.0, 82.0, 0.25e6),
        ShieldBox("Kalahari-Congo", "Africa", -28.0, 0.0, 15.0, 30.0, 4.77e6)
    )

    /**
     * A window's ground extent: its north-south span and its east-west width, km, and the Earth box
     * it is the extent of, or null for the square of the flexural wavelength, which is no box's.
     */
    class WindowSize(val name: String, val latitudeSpanKm: Double, val groundWidthKm: Double, val box: ShieldBox?) {
        /** The extent's area, km²: the order the sizes are listed in, largest first. */
        val extentKm2: Double = latitudeSpanKm * groundWidthKm

        /** The shorter side, km: below the long band's diameter no window of this size can hold its disc. */
        val shorterSideKm: Double = minOf(latitudeSpanKm, groundWidthKm)
    }

    /**
     * The sizes windows are read at, largest first: the nine boxes' extents on a planet of
     * [radiusKm], each at its own center latitude, and a square [wavelengthKm] on a side, the long
     * band's own threshold, a size the model's interiors may hold where they cannot hold
     * Fennoscandia's 1,336 by 1,122 km.
     */
    fun windowSizes(radiusKm: Double, wavelengthKm: Double): List<WindowSize> =
        (EARTH_BOXES.map { WindowSize(it.name, it.latitudeSpanKm(radiusKm), it.groundWidthKm(radiusKm), it) } +
            WindowSize(WAVELENGTH_SQUARE, wavelengthKm, wavelengthKm, null))
            .sortedByDescending { it.extentKm2 }

    /** The name the square of the flexural wavelength is printed and keyed under. */
    const val WAVELENGTH_SQUARE = "the wavelength's square"

    /**
     * The least share of a window's cells that must be admitted, the rest its holes, on Earth and on
     * a world alike: 0.84, Earth's own. Each of Earth's boxes is partly ground the instrument does
     * not admit (the Baltic in Fennoscandia, the drowned and the near-coast ground in West Africa),
     * and a window bars nothing by label, so a world's windows may hold the same share of holes as
     * Earth's boxes do and no more. Read on ETOPO5 at 512 rows, one box a cell: the least share by
     * cells among the seven boxes that hold one whole disc of the wavelength is Fennoscandia's, 1,886
     * of its 2,244 cells, 0.8405, rounded down to the hundredth. By area the least is West Africa's,
     * 0.8614, and the floor would be 0.86; it is read by cells, as a window's admission counts them. The others: the
     * Canadian Shield 0.9875, the Russian Platform and West Siberia 1, Guiana-Amazonia 0.9179,
     * Kalahari-Congo 0.9628; Yilgarn-Pilbara (0.6371) and Dharwar (0.3696) hold no whole disc. An
     * instrument setting tied to that figure, so `ShieldReliefTest` prints its readings at 0.7 and
     * 0.9 beside it (docs/DESIGN_LEDGER.md, CP2).
     */
    const val HOLE_FLOOR = 0.84

    /**
     * One window placed: its size, the group it lies in (Earth's box, a world's continent), its center
     * cell, its shape in cells, all its cells and the admitted ones among them, which alone it reads.
     */
    class Placement(val size: WindowSize, val group: Int, val centerCell: Int, val rows: Int, val columns: Int, val cells: IntArray, val admittedCells: IntArray)

    /**
     * Windows of each of [sizes] placed in [admitted] ground, one size at a time.
     *
     * A window of a size is `round(latitude span / cellHeightKm)` rows tall and `round(ground width /
     * eastWestStepKm[center row])` columns wide about its center cell (the extra row or column of an
     * even count falling south or east). It is placed when three things hold on its cells, kept
     * apart: **containment**, every cell's [containment] index is the center's (a window never
     * crosses a box's edge or a continent's coast); **occupancy**, no cell lies in a window of the
     * same size already placed; and **admission**, at least [holeFloor] of its cells are admitted.
     * Only a cell not admitted is a hole, and the window reads its admitted cells alone. Centers are
     * the admitted cells of the groups [eligible] names, tried in descending order of their distance
     * from the nearest cell that is not one (`InlandWater.distanceKm`), ties by the lower cell index;
     * each placed center takes its window and the search goes on down the list. Deterministic, with
     * no seed.
     *
     * **Each size alone.** Windows of different sizes may overlap: the sizes are compared apart,
     * each with Earth's windows of that size, so a size competes for ground only with its own. Placed
     * largest first under one occupancy for every size, as the fix round placed them, Earth's nine
     * boxes held ten windows in all and never more than two of a size, since each box's first
     * window sits at its middle and leaves strips too narrow for the next size: no size had a
     * population on Earth's side, and nothing could be compared (docs/DESIGN_LEDGER.md, CP2).
     */
    fun placeWindows(
        config: WorldGenConfig,
        admitted: BooleanArray,
        containment: IntArray,
        eligible: Set<Int>,
        sizes: List<WindowSize>,
        holeFloor: Double = HOLE_FLOOR
    ): List<Placement> {
        val frame = GroundFrame.of(config)
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val usable = BooleanArray(frame.cellCount) { admitted[it] && containment[it] in eligible }
        val inscribedKm = InlandWater.distanceKm(config, BooleanArray(frame.cellCount) { !usable[it] })
        val centers = (0 until frame.cellCount).filter { usable[it] }.sortedWith(compareBy({ -inscribedKm[it] }, { it }))
        val tables = CellCounts(across, down)
        val admittedCounts = tables.of { admitted[it] }
        val containedCounts = eligible.associateWith { group -> tables.of { containment[it] == group } }
        val placements = ArrayList<Placement>()
        for (size in sizes) {
            val occupied = BooleanArray(frame.cellCount)
            var occupiedCounts = tables.of { false }
            val rows = (size.latitudeSpanKm / frame.cellHeightKm).roundToInt().coerceAtLeast(1)
            for (center in centers) {
                if (occupied[center]) continue
                val centerRow = frame.rowOf(center)
                val columns = (size.groundWidthKm / frame.eastWestStepKm[centerRow]).roundToInt().coerceAtLeast(1)
                if (columns > across) continue
                val top = centerRow - (rows - 1) / 2
                val bottom = top + rows - 1
                if (top < 0 || bottom >= down) continue
                val left = Math.floorMod(frame.columnOf(center) - (columns - 1) / 2, across)
                val right = left + columns - 1
                val cellCount = rows * columns
                val group = containment[center]
                if (tables.count(containedCounts.getValue(group), top, bottom, left, right) != cellCount) continue
                if (tables.count(occupiedCounts, top, bottom, left, right) != 0) continue
                if (tables.count(admittedCounts, top, bottom, left, right) < holeFloor * cellCount - ADMITTED_SHARE_ROUNDING) continue
                val cells = IntArray(cellCount) { index -> (top + index / columns) * across + (left + index % columns) % across }
                placements.add(Placement(size, group, center, rows, columns, cells, cells.filter { admitted[it] }.toIntArray()))
                for (cell in cells) occupied[cell] = true
                occupiedCounts = tables.of { occupied[it] }
            }
        }
        return placements
    }

    /** What a window's admitted count, a whole number, may fall short of its share's real-valued mark by and still reach it. */
    private const val ADMITTED_SHARE_ROUNDING = 1e-9

    /** Counts of the cells a test holds over every rectangle from the north-west corner: a window's count in four reads, wrapping east and west. */
    private class CellCounts(private val across: Int, private val down: Int) {
        fun of(holds: (Int) -> Boolean): IntArray {
            val counts = IntArray((down + 1) * (across + 1))
            for (row in 0 until down) {
                var rowCount = 0
                for (column in 0 until across) {
                    if (holds(row * across + column)) rowCount++
                    counts[(row + 1) * (across + 1) + column + 1] = counts[row * (across + 1) + column + 1] + rowCount
                }
            }
            return counts
        }

        fun count(counts: IntArray, top: Int, bottom: Int, left: Int, right: Int): Int {
            fun rectangle(first: Int, last: Int) = counts[(bottom + 1) * (across + 1) + last + 1] - counts[top * (across + 1) + last + 1] -
                counts[(bottom + 1) * (across + 1) + first] + counts[top * (across + 1) + first]
            return if (right < across) rectangle(left, right) else rectangle(left, across - 1) + rectangle(0, right - across)
        }
    }

    /**
     * Whether some cell of [admittedCells] has its whole disc of [radiusKm] in [admittedCells], by the
     * disc's own membership ([GroundDiscMean.isMember]): whether a window reads the long band at that
     * scale or only its own trend there. Asked of the window's admitted ground, not its extent, since
     * a box's extent can hold the disc where its holes leave no whole disc anywhere (Fennoscandia's
     * box at the wavelength).
     */
    fun holdsWholeDisc(frame: GroundFrame, admittedCells: IntArray, radiusKm: Double): Boolean {
        val disc = GroundDiscMean(frame, radiusKm)
        val across = frame.cellsAcross
        val inWindow = HashSet<Int>(admittedCells.size * 2).also { set -> admittedCells.forEach { set.add(it) } }
        // The rows farthest from the center first: a center near the window's edge fails there at once.
        val offsets = (-disc.rowReach..disc.rowReach).sortedByDescending { abs(it) }
        for (center in admittedCells) {
            val centerRow = frame.rowOf(center)
            val centerColumn = frame.columnOf(center)
            val fits = offsets.all { offset ->
                val row = centerRow + offset
                if (row < 0 || row >= frame.cellsDown || !disc.isMember(center, row * across + centerColumn)) return@all true
                var widestGap = 0
                while (widestGap < frame.halfTurnColumns && disc.isMember(center, row * across + Math.floorMod(centerColumn + widestGap + 1, across))) widestGap++
                (widestGap downTo 0).all { gap ->
                    row * across + Math.floorMod(centerColumn + gap, across) in inWindow && row * across + Math.floorMod(centerColumn - gap, across) in inWindow
                }
            }
            if (fits) return true
        }
        return false
    }

    /**
     * Earth's ground as the instrument admits it: [admitted], crust above the 2,000 m isobath
     * beyond 400 km of it; and [boxOf], each cell's box in [EARTH_BOXES] (a cell two boxes hold
     * given to the one listed first) or -1 outside them all. One entry per cell, row-major.
     */
    class EarthGround(val admitted: BooleanArray, val boxOf: IntArray)

    /**
     * Earth's admitted ground and box index on [config]'s grid from [elevationMetres], ETOPO5's
     * elevation averaged onto that grid, one entry per cell, row-major from the north, the first
     * column's center half a cell east of 0 degrees.
     */
    fun earthGround(config: WorldGenConfig, elevationMetres: DoubleArray): EarthGround {
        val crust = BooleanArray(elevationMetres.size) { elevationMetres[it] > EARTH_CRUST_ISOBATH_METRES }
        val edgeKm = InlandWater.distanceKm(config, BooleanArray(elevationMetres.size) { !crust[it] })
        val admitted = BooleanArray(elevationMetres.size) { crust[it] && edgeKm[it] > EARTH_INTERIOR_KM }
        val boxOf = IntArray(elevationMetres.size) { cell ->
            val latitude = 90.0 - (cell / config.width + 0.5) * 180.0 / config.height
            val longitude = (cell % config.width + 0.5) * 360.0 / config.width
            EARTH_BOXES.indexOfFirst { it.holds(latitude, longitude) }
        }
        return EarthGround(admitted, boxOf)
    }

    /** Where Earth's continental crust ends, meters: TH1-1c's isobath, the continental slope's foot. */
    private const val EARTH_CRUST_ISOBATH_METRES = -2_000.0

    /** How far in from the crust's edge Earth's admitted ground starts, km: the model's interiors' own 400 km. */
    private const val EARTH_INTERIOR_KM = 400.0

    /**
     * One window read: its placement, its spreads at each scale (a share of the flexural wavelength
     * to the spreads with the long disc of that diameter), and whether its admitted cells hold one
     * whole disc at each.
     */
    class WindowReading(val placement: Placement, val spreads: Map<Double, Spread>, val holdsDisc: Map<Double, Boolean>)

    /** [placements] read on [elevationMetres] at each of [scales], shares of [wavelengthKm]. */
    fun readWindows(config: WorldGenConfig, elevationMetres: DoubleArray, placements: List<Placement>, wavelengthKm: Double, scales: List<Double>): List<WindowReading> {
        val frame = GroundFrame.of(config)
        return placements.map { placement ->
            WindowReading(
                placement,
                scales.associateWith { windowSpread(config, elevationMetres, placement.admittedCells, it * wavelengthKm) },
                scales.associateWith { holdsWholeDisc(frame, placement.admittedCells, it * wavelengthKm / 2.0) }
            )
        }
    }

    /**
     * One size's population at one scale: how many windows and how many of them hold the disc, the
     * figures pooled about each window's own mean ([pooledAboutEachMean]), and the spread between
     * the windows, the area-weighted root-mean-square deviation of their held and long figures from
     * the pooled ones. A description of where the windows lie, not a calibrated uncertainty of the
     * pooled figure: a few spatially dependent windows calibrate nothing.
     */
    class SizeFigure(val windows: Int, val holdingDisc: Int, val pooled: Spread, val heldBetween: Double, val longBetween: Double)

    /** [readings] gathered by size at [scale]: each size's population, by the size's name, which every world's list of sizes shares. */
    fun figuresBySize(readings: List<WindowReading>, scale: Double): Map<String, SizeFigure> =
        readings.groupBy { it.placement.size.name }.mapValues { (_, ofSize) ->
            val spreads = ofSize.map { it.spreads.getValue(scale) }
            val pooled = pooledAboutEachMean(spreads)
            val area = spreads.sumOf { it.areaKm2 }
            fun between(of: (Spread) -> Double) = sqrt(spreads.sumOf { it.areaKm2 * (of(it) - of(pooled)) * (of(it) - of(pooled)) } / area)
            SizeFigure(ofSize.size, ofSize.count { it.holdsDisc.getValue(scale) }, pooled, between { it.held }, between { it.long })
        }
}
