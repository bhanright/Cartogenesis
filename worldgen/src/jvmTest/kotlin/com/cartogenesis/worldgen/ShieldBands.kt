package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A shield's relief by wavelength: one instrument, read the same way on a generated world and on
 * Earth's shields on ETOPO5 (docs/DESIGN_LEDGER.md, CP2).
 *
 * The ground is parted at two scales by box means on the ground masked to the crust: the texture,
 * finer than [TEXTURE_WINDOW_KM] (`TectonicsConfig.textureCornerKm`); the held band, between that
 * and the craton's flexural wavelength, the relief a stiff plate holds up; and the long band,
 * broader than the wavelength, the relief the mantle carries. Each window is one box pass, so the
 * bands overlap as the generation's own box split does: the scales are chosen, not sharp cuts, which
 * is why [bandsAt] can be read at other scales beside them.
 *
 * The box is a length on the ground: [windowKm] tall in rows, and as wide on the ground on every row,
 * its radius across growing as one over the cosine of the row's latitude up to half the row. It
 * averages the crust's cells only (a normalized convolution), so the ocean floor four and a half
 * kilometers under a continent's edge does not leak into its interior's bands. It is the
 * instrument's blur and not the generation's; the two need not agree, and the model and Earth are
 * read by this one.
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
     * to the elevation on the crust and are zero elsewhere.
     */
    class Bands(val texture: DoubleArray, val held: DoubleArray, val long: DoubleArray)

    /** [elevationMetres] parted at [TEXTURE_WINDOW_KM] and [longWindowKm], each a box mean on the ground over [crust]. */
    fun bandsAt(config: WorldGenConfig, elevationMetres: DoubleArray, crust: BooleanArray, longWindowKm: Double): Bands {
        val short = groundMean(config, elevationMetres, crust, TEXTURE_WINDOW_KM)
        val long = groundMean(config, elevationMetres, crust, longWindowKm)
        val texture = DoubleArray(elevationMetres.size) { if (crust[it]) elevationMetres[it] - short[it] else 0.0 }
        val held = DoubleArray(elevationMetres.size) { if (crust[it]) short[it] - long[it] else 0.0 }
        val longBand = DoubleArray(elevationMetres.size) { if (crust[it]) long[it] else 0.0 }
        return Bands(texture, held, longBand)
    }

    /**
     * The mean of [field] over [mask]'s cells inside a box [windowKm] on a side on the ground round
     * each cell, and zero where the box holds none of them. The box is `2 r + 1` rows tall, `r` the
     * half-window in rows rounded, cut off at the poles rather than folded over them; across, each
     * row's own half-window in its cells, which are the equator's width times the cosine of the
     * row's latitude, rounded, at least one cell and at most half the row less one, wrapping east
     * and west. Prefix sums in double, so a mean is exact to the field's own rounding.
     */
    fun groundMean(config: WorldGenConfig, field: DoubleArray, mask: BooleanArray, windowKm: Double): DoubleArray {
        val cellsAcross = config.width
        val cellsDown = config.height
        val halfRows = (windowKm / 2.0 / config.cellHeightKm).roundToInt().coerceAtLeast(1)
        // Down each column first: the masked sums and the masked counts over the rows of the window.
        val columnSum = DoubleArray(cellsAcross * cellsDown)
        val columnCount = DoubleArray(cellsAcross * cellsDown)
        val prefixSum = DoubleArray(cellsDown + 1)
        val prefixCount = DoubleArray(cellsDown + 1)
        for (column in 0 until cellsAcross) {
            for (row in 0 until cellsDown) {
                val cell = row * cellsAcross + column
                val inside = mask[cell]
                prefixSum[row + 1] = prefixSum[row] + if (inside) field[cell] else 0.0
                prefixCount[row + 1] = prefixCount[row] + if (inside) 1.0 else 0.0
            }
            for (row in 0 until cellsDown) {
                val first = (row - halfRows).coerceAtLeast(0)
                val pastLast = (row + halfRows + 1).coerceAtMost(cellsDown)
                columnSum[row * cellsAcross + column] = prefixSum[pastLast] - prefixSum[first]
                columnCount[row * cellsAcross + column] = prefixCount[pastLast] - prefixCount[first]
            }
        }
        // Then along each row, over the row's own half-window.
        val result = DoubleArray(cellsAcross * cellsDown)
        val rowSum = DoubleArray(cellsAcross + 1)
        val rowCount = DoubleArray(cellsAcross + 1)
        for (row in 0 until cellsDown) {
            val latitude = PI / 2 - (row + 0.5) / cellsDown * PI
            val rowCellKm = config.cellWidthKm * maxOf(cos(latitude), LEAST_COSINE)
            val halfColumns = (windowKm / 2.0 / rowCellKm).roundToInt().coerceIn(1, cellsAcross / 2 - 1)
            val rowStart = row * cellsAcross
            for (column in 0 until cellsAcross) {
                rowSum[column + 1] = rowSum[column] + columnSum[rowStart + column]
                rowCount[column + 1] = rowCount[column] + columnCount[rowStart + column]
            }
            for (column in 0 until cellsAcross) {
                var sum = 0.0
                var count = 0.0
                // The window [column - half, column + half], wrapped, as at most two runs of the row.
                val first = column - halfColumns
                val last = column + halfColumns
                if (first < 0) {
                    sum += rowSum[cellsAcross] - rowSum[first + cellsAcross] + rowSum[last + 1]
                    count += rowCount[cellsAcross] - rowCount[first + cellsAcross] + rowCount[last + 1]
                } else if (last >= cellsAcross) {
                    sum += rowSum[cellsAcross] - rowSum[first] + rowSum[last - cellsAcross + 1]
                    count += rowCount[cellsAcross] - rowCount[first] + rowCount[last - cellsAcross + 1]
                } else {
                    sum += rowSum[last + 1] - rowSum[first]
                    count += rowCount[last + 1] - rowCount[first]
                }
                result[rowStart + column] = if (count > 0.0) sum / count else 0.0
            }
        }
        return result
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
     * Several groups pooled as one, each still about its own mean: the area-weighted mean of their
     * variances, so offsets between the groups are not counted. How Earth's boxes are pooled into a
     * continent, each box de-meaned.
     */
    fun pooledAboutEachMean(groups: List<Spread>): Spread {
        val area = groups.sumOf { it.areaKm2 }
        fun pooled(of: (Spread) -> Double) = sqrt(groups.sumOf { it.areaKm2 * of(it) * of(it) } / area)
        return Spread(area, pooled { it.total }, pooled { it.texture }, pooled { it.held }, pooled { it.long })
    }

    /** The median of [values], the mean of the middle two where there are an even number. */
    fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        return (sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2.0
    }

    /** The cosine a row's cells are never counted narrower than: about 87 degrees, the last rows by a pole. */
    private const val LEAST_COSINE = 0.05
}
