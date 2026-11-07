package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundDiscMean
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A shield's relief by wavelength: one instrument, read the same way on a generated world and on
 * Earth's shields on ETOPO5 (docs/DESIGN_LEDGER.md, CP2).
 *
 * **The windows.** Earth's shields are read in TH1-1c's nine boxes ([EARTH_BOXES]), drawn inside
 * shields, 0.25 to 4.8 million km² of admitted ground each. A world's are read in windows of the
 * same ground extent placed wholly inside its craton interiors ([placeWindows]), so that both sides
 * read the same sizes of ground and neither reads ground the other cannot: a world's interiors run
 * to its belts' edge, and a mean over the whole interior reads the belts' datum into it.
 *
 * **The blur.** Each window, Earth's and a world's, is parted at two scales by disc means on the
 * ground ([GroundDiscMean]) masked to the window's own admitted cells and nothing beyond its edge:
 * the texture, finer than [TEXTURE_WINDOW_KM] (`TectonicsConfig.textureCornerKm`); the held band,
 * between that and the craton's flexural wavelength, the relief a stiff plate holds up; and the long
 * band, broader than the wavelength, the relief the mantle carries. The windows are diameters. Each
 * is one disc, so the bands overlap: the scales are chosen, not sharp cuts, which is why [bandsAt]
 * can be read at other scales beside them. Each window is de-meaned about its own area-weighted mean.
 *
 * **The long band's sampling.** A disc of the long band's diameter inside a window that cannot hold
 * one whole is cut by the window's edge on every side, and its normalized mean is then the window's
 * own trend, not the band; so a window carries the long band only where its shorter ground side is
 * at least the disc's diameter ([carriesLongBand]). Even then the band is truncated at about twice
 * the window's shorter side, which is why the long band is compared pooled under one frozen mixture
 * of sizes ([frozenMixture]) and not continent by continent.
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
    class Spread(val areaKm2: Double, val total: Double, val texture: Double, val held: Double, val long: Double) {
        /** Each band's share of the group's variance, texture, held and long. */
        fun varianceShares(): DoubleArray {
            val sum = texture * texture + held * held + long * long
            return if (sum <= 0.0) DoubleArray(3) else doubleArrayOf(texture * texture / sum, held * held / sum, long * long / sum)
        }
    }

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
     * variances, so offsets between the groups are not counted. How Earth's boxes are pooled into a
     * continent, each box de-meaned, and how a world's windows of one size are.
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

        /** The shorter of the two, km: what decides whether a disc fits inside the box. */
        fun shorterSideKm(radiusKm: Double): Double = minOf(latitudeSpanKm(radiusKm), groundWidthKm(radiusKm))

        /** The box's ground extent, km²: the order windows are placed in, largest first. */
        fun extentKm2(radiusKm: Double): Double = latitudeSpanKm(radiusKm) * groundWidthKm(radiusKm)

        /** Whether [cellLatitudeDegrees] and [cellLongitudeDegreesEast] lie inside the box, its edges included. */
        fun holds(cellLatitudeDegrees: Double, cellLongitudeDegreesEast: Double): Boolean =
            cellLatitudeDegrees >= southDegrees && cellLatitudeDegrees <= northDegrees &&
                cellLongitudeDegreesEast >= westDegrees && cellLongitudeDegreesEast <= eastDegrees
    }

    /**
     * Whether a window of [box]'s extent holds one whole disc of [longWindowKm]'s diameter, and so
     * carries the long band (see the class comment).
     */
    fun carriesLongBand(box: ShieldBox, radiusKm: Double, longWindowKm: Double): Boolean = box.shorterSideKm(radiusKm) >= longWindowKm

    /**
     * TH1-1c's nine shield and platform boxes, each with the ground ETOPO5 averaged onto 512 rows
     * admits inside it (docs/DESIGN_LEDGER.md, TH1-1c and CP2).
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

    /** One window placed in a world: the box whose extent it has, the continent it lies in, its cells, its shape in cells. */
    class Placement(val box: ShieldBox, val continent: Int, val centerCell: Int, val rows: Int, val columns: Int, val cells: IntArray)

    /**
     * Windows of Earth's boxes' ground extents placed wholly inside [interior], a world's craton
     * interiors, on the continents [eligible] names ([continentOf] a cell's continent).
     *
     * For each box, largest extent first, a window `round(latitude span / cellHeightKm)` rows tall
     * and `round(ground width / eastWestStepKm[center row])` columns wide about its center cell (the
     * extra row or column of an even count falling south or east). A placement is admitted when every
     * cell of the window is interior and none lies in a window already placed, of any size. Centers
     * are tried in descending order of the interior's inscribed distance (`InlandWater.distanceKm`
     * from the cells not interior), ties by the lower cell index; each admitted center takes its
     * window and the search goes on down the list. Deterministic, with no seed.
     */
    fun placeWindows(config: WorldGenConfig, interior: BooleanArray, continentOf: IntArray, eligible: Set<Int>): List<Placement> {
        val frame = GroundFrame.of(config)
        val across = frame.cellsAcross
        val down = frame.cellsDown
        val inscribedKm = InlandWater.distanceKm(config, BooleanArray(interior.size) { !interior[it] })
        val centers = (0 until frame.cellCount).filter { interior[it] && continentOf[it] in eligible }
            .sortedWith(compareBy({ -inscribedKm[it] }, { it }))
        val free = BooleanArray(frame.cellCount) { interior[it] && continentOf[it] in eligible }
        // Free cells counted over every rectangle from the north-west corner: a window's count in four reads.
        val counts = IntArray((down + 1) * (across + 1))
        fun recount() {
            for (row in 0 until down) {
                var rowCount = 0
                for (column in 0 until across) {
                    if (free[row * across + column]) rowCount++
                    counts[(row + 1) * (across + 1) + column + 1] = counts[row * (across + 1) + column + 1] + rowCount
                }
            }
        }
        fun freeIn(top: Int, bottom: Int, left: Int, right: Int): Int =
            counts[(bottom + 1) * (across + 1) + right + 1] - counts[top * (across + 1) + right + 1] -
                counts[(bottom + 1) * (across + 1) + left] + counts[top * (across + 1) + left]
        recount()
        val placements = ArrayList<Placement>()
        for (box in EARTH_BOXES.sortedByDescending { it.extentKm2(frame.radiusKm) }) {
            val rows = (box.latitudeSpanKm(frame.radiusKm) / frame.cellHeightKm).roundToInt().coerceAtLeast(1)
            for (center in centers) {
                if (!free[center]) continue
                val centerRow = frame.rowOf(center)
                val columns = (box.groundWidthKm(frame.radiusKm) / frame.eastWestStepKm[centerRow]).roundToInt().coerceAtLeast(1)
                if (columns > across) continue
                val top = centerRow - (rows - 1) / 2
                val bottom = top + rows - 1
                if (top < 0 || bottom >= down) continue
                val left = Math.floorMod(frame.columnOf(center) - (columns - 1) / 2, across)
                val right = left + columns - 1
                val inside = if (right < across) freeIn(top, bottom, left, right)
                    else freeIn(top, bottom, left, across - 1) + freeIn(top, bottom, 0, right - across)
                if (inside != rows * columns) continue
                val cells = IntArray(rows * columns) { index -> (top + index / columns) * across + (left + index % columns) % across }
                for (cell in cells) free[cell] = false
                placements.add(Placement(box, continentOf[center], center, rows, columns, cells))
                recount()
            }
        }
        return placements
    }
}
